package io.github.raghavsatyadev.androidworld.core.devicehelper;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.UiAutomation;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.Build;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Base64;
import android.view.InputEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.FutureTask;

/**
 * Keeps a single warm {@link UiAutomation} connection open so UI tree reads, screenshots, and
 * input injection take tens of milliseconds instead of seconds, without suppressing TalkBack or
 * other accessibility services.
 *
 * <p>Uses batched concurrent child reads (up to 8 daemon workers) and foreground-window root
 * stabilization for fast, complete captures.
 */
final class UiAccessibilityReader {

    private static final int PREFETCH =
        AccessibilityNodeInfo.FLAG_PREFETCH_DESCENDANTS_DEPTH_FIRST
            | AccessibilityNodeInfo.FLAG_PREFETCH_UNINTERRUPTIBLE;
    private static final int FIRST_WINDOWS_RETRIES = 10;
    private static final int HOLLOW_TREE_RETRIES = 12;
    private static final long RETRY_SLEEP_MS = 20;
    private static final int MAX_DEPTH = 128;
    private static final int MAX_NODES = 5_000;
    private static final int CHILD_READ_BATCH = 8;

    private static final ExecutorService CHILD_READERS = Executors.newFixedThreadPool(
        CHILD_READ_BATCH,
        task -> {
            Thread t = new Thread(task, "androidworld-a11y-read");
            t.setDaemon(true);
            return t;
        }
    );

    private final HandlerThread thread;
    private final UiAutomation automation;

    private UiAccessibilityReader(HandlerThread thread, UiAutomation automation) {
        this.thread = thread;
        this.automation = automation;
    }

    static UiAccessibilityReader connect() throws Exception {
        HandlerThread thread = new HandlerThread("androidworld-uiautomation");
        thread.start();
        Object connection = Class.forName("android.app.UiAutomationConnection")
            .getDeclaredConstructor()
            .newInstance();
        Class<?> connectionInterface = Class.forName("android.app.IUiAutomationConnection");
        UiAutomation automation = UiAutomation.class
            .getDeclaredConstructor(Looper.class, connectionInterface)
            .newInstance(thread.getLooper(), connection);
        Method connect = UiAutomation.class.getDeclaredMethod("connect", int.class);
        connect.setAccessible(true);
        try {
            connect.invoke(automation, UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES);
        } catch (InvocationTargetException e) {
            thread.quitSafely();
            Throwable cause = e.getCause();
            if (cause instanceof Exception) {
                throw (Exception) cause;
            }
            throw e;
        }
        AccessibilityServiceInfo info = automation.getServiceInfo();
        if (info != null) {
            info.flags |= AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
                | AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS
                | AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS;
            automation.setServiceInfo(info);
        }
        return new UiAccessibilityReader(thread, automation);
    }

    UiAutomation automation() {
        return automation;
    }

    void disconnect() {
        try {
            Method disconnect = UiAutomation.class.getDeclaredMethod("disconnect");
            disconnect.setAccessible(true);
            disconnect.invoke(automation);
        } catch (Throwable ignored) {
            // Best-effort shutdown.
        }
        thread.quitSafely();
    }

    void clearCache() {
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                automation.clearCache();
                return;
            }
            Class<?> clientClass = Class.forName("android.view.accessibility.AccessibilityInteractionClient");
            Object client = clientClass.getMethod("getInstance").invoke(null);
            try {
                Method perConnection = clientClass.getMethod("clearCache", int.class);
                Field idField = automation.getClass().getDeclaredField("mConnectionId");
                idField.setAccessible(true);
                perConnection.invoke(client, idField.getInt(automation));
            } catch (NoSuchMethodException olderApi) {
                clientClass.getMethod("clearCache").invoke(client);
            }
        } catch (Throwable ignored) {
            // Keep reading even if a vendor build changes AccessibilityInteractionClient internals.
        }
    }

    AccessibilityNodeInfo focusedInput() {
        clearCache();
        return automation.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
    }

    boolean injectInputEvent(InputEvent event, boolean sync) {
        return UiInputInjector.inject(automation, event, sync);
    }

    String takeScreenshotJson() {
        Bitmap bitmap = null;
        try {
            bitmap = automation.takeScreenshot();
            if (bitmap == null) {
                return "{\"ok\":false,\"error\":\"screenshot unavailable\"}";
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream(65536);
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                return "{\"ok\":false,\"error\":\"png compression failed\"}";
            }
            String b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
            StringBuilder sb = new StringBuilder(b64.length() + 24);
            sb.append("{\"ok\":true,\"png\":\"");
            sb.append(b64);
            sb.append("\"}");
            return sb.toString();
        } catch (Throwable error) {
            StringBuilder sb = new StringBuilder(64);
            sb.append("{\"ok\":false,\"error\":\"");
            escapeJson(sb, String.valueOf(error));
            sb.append("\"}");
            return sb.toString();
        } finally {
            if (bitmap != null) {
                try {
                    bitmap.recycle();
                } catch (Throwable ignored) {
                    // Best-effort cleanup.
                }
            }
        }
    }

    String readTreeJson() {
        clearCache();
        TreeOutput out = captureOnce();
        for (int i = 0; !out.isComplete() && i < HOLLOW_TREE_RETRIES; i++) {
            SystemClock.sleep(RETRY_SLEEP_MS);
            clearCache();
            out = captureOnce();
        }
        if (out.nodeCount == 0) {
            return "{\"ok\":false,\"error\":\"empty ui tree\"}";
        }
        return out.json;
    }

    private TreeOutput captureOnce() {
        List<AccessibilityWindowInfo> windows = automation.getWindows();
        for (int i = 0; (windows == null || windows.isEmpty()) && i < FIRST_WINDOWS_RETRIES; i++) {
            SystemClock.sleep(RETRY_SLEEP_MS);
            windows = automation.getWindows();
        }

        StringBuilder sb = new StringBuilder(8192);
        sb.append("{\"ok\":true,\"nodes\":[");
        int[] count = new int[1];
        int windowCount = 0;
        boolean foregroundRootMissing = false;

        if (windows != null && !windows.isEmpty()) {
            for (AccessibilityWindowInfo window : windows) {
                if (window == null) {
                    continue;
                }
                try {
                    boolean foreground = isForegroundWindow(window);
                    AccessibilityNodeInfo root = getWindowRoot(window);
                    if (root == null) {
                        if (foreground) {
                            foregroundRootMissing = true;
                        }
                        continue;
                    }
                    try {
                        windowCount++;
                        walk(root, -1, 0, sb, count);
                    } finally {
                        recycleQuietly(root);
                    }
                } finally {
                    recycleQuietly(window);
                }
            }
        }
        if (count[0] == 0) {
            AccessibilityNodeInfo active = automation.getRootInActiveWindow();
            if (active != null) {
                try {
                    windowCount = 1;
                    foregroundRootMissing = false;
                    walk(active, -1, 0, sb, count);
                } finally {
                    recycleQuietly(active);
                }
            }
        }
        sb.append("]}");
        return new TreeOutput(sb.toString(), windowCount, count[0], foregroundRootMissing);
    }

    private static boolean isForegroundWindow(AccessibilityWindowInfo window) {
        try {
            return window.isActive() || window.isFocused();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static AccessibilityNodeInfo getWindowRoot(AccessibilityWindowInfo window) {
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                return window.getRoot(PREFETCH);
            } catch (Throwable ignored) {
                return window.getRoot();
            }
        }
        return window.getRoot();
    }

    private static AccessibilityNodeInfo getChild(AccessibilityNodeInfo node, int index) {
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                return node.getChild(index, PREFETCH);
            } catch (Throwable ignored) {
                return node.getChild(index);
            }
        }
        return node.getChild(index);
    }

    private static void walk(AccessibilityNodeInfo node, int parentIndex, int depth, StringBuilder sb, int[] count) {
        if (depth > MAX_DEPTH || count[0] >= MAX_NODES || !node.isVisibleToUser()) {
            return;
        }
        int myIndex = count[0]++;
        if (myIndex > 0) {
            sb.append(',');
        }
        appendNode(node, parentIndex, sb);

        if (depth == MAX_DEPTH || count[0] >= MAX_NODES) {
            return;
        }

        int childCount = node.getChildCount();
        if (childCount <= 0) {
            return;
        }
        if (childCount == 1) {
            AccessibilityNodeInfo child = safeGetChild(node, 0);
            if (child != null) {
                try {
                    walk(child, myIndex, depth + 1, sb, count);
                } finally {
                    recycleQuietly(child);
                }
            }
            return;
        }

        // Batch concurrent sibling reads in groups of up to CHILD_READ_BATCH while preserving depth-first order.
        for (int start = 0; start < childCount && count[0] < MAX_NODES; start += CHILD_READ_BATCH) {
            int batchSize = Math.min(CHILD_READ_BATCH, childCount - start);
            List<FutureTask<AccessibilityNodeInfo>> tasks = new ArrayList<>(batchSize);
            for (int offset = 0; offset < batchSize; offset++) {
                final int idx = start + offset;
                FutureTask<AccessibilityNodeInfo> task = new FutureTask<>(() -> safeGetChild(node, idx));
                tasks.add(task);
                CHILD_READERS.execute(task);
            }
            for (int offset = 0; offset < batchSize; offset++) {
                AccessibilityNodeInfo child = awaitChild(tasks.get(offset));
                if (child != null) {
                    try {
                        if (count[0] < MAX_NODES) {
                            walk(child, myIndex, depth + 1, sb, count);
                        }
                    } finally {
                        recycleQuietly(child);
                    }
                }
            }
        }
    }

    private static AccessibilityNodeInfo safeGetChild(AccessibilityNodeInfo node, int index) {
        try {
            return getChild(node, index);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static AccessibilityNodeInfo awaitChild(FutureTask<AccessibilityNodeInfo> task) {
        boolean interrupted = false;
        try {
            while (true) {
                try {
                    return task.get();
                } catch (InterruptedException e) {
                    interrupted = true;
                } catch (ExecutionException e) {
                    return null;
                }
            }
        } finally {
            if (interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private static void appendNode(AccessibilityNodeInfo node, int parentIndex, StringBuilder sb) {
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        sb.append("{\"p\":").append(parentIndex);
        appendField(sb, "cls", node.getClassName());
        appendField(sb, "id", node.getViewIdResourceName());
        appendField(sb, "text", node.getText());
        appendField(sb, "desc", node.getContentDescription());
        appendField(sb, "pkg", node.getPackageName());
        sb.append(",\"b\":[")
            .append(bounds.left).append(',')
            .append(bounds.top).append(',')
            .append(bounds.right).append(',')
            .append(bounds.bottom).append(']');

        StringBuilder flags = new StringBuilder(11);
        if (node.isClickable()) flags.append('c');
        if (node.isLongClickable()) flags.append('l');
        if (node.isFocusable()) flags.append('f');
        if (node.isFocused()) flags.append('F');
        if (node.isEditable()) flags.append('E');
        if (node.isEnabled()) flags.append('e');
        if (node.isCheckable()) flags.append('k');
        if (node.isChecked()) flags.append('K');
        if (node.isSelected()) flags.append('s');
        if (node.isScrollable()) flags.append('S');
        if (node.isPassword()) flags.append('p');
        if (flags.length() > 0) {
            sb.append(",\"f\":\"").append(flags).append('"');
        }
        sb.append('}');
    }

    private static void appendField(StringBuilder sb, String key, CharSequence value) {
        if (value == null || value.length() == 0) {
            return;
        }
        sb.append(",\"").append(key).append("\":\"");
        escapeJson(sb, value);
        sb.append('"');
    }

    static void escapeJson(StringBuilder sb, CharSequence value) {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
    }

    private static void recycleQuietly(AccessibilityNodeInfo node) {
        try {
            node.recycle();
        } catch (Throwable ignored) {
            // Android 14+ treats recycle as a no-op; older APIs may throw if already recycled.
        }
    }

    private static void recycleQuietly(AccessibilityWindowInfo window) {
        try {
            window.recycle();
        } catch (Throwable ignored) {
            // Best-effort cleanup.
        }
    }

    private static final class TreeOutput {
        final String json;
        final int windowCount;
        final int nodeCount;
        final boolean foregroundRootMissing;

        TreeOutput(String json, int windowCount, int nodeCount, boolean foregroundRootMissing) {
            this.json = json;
            this.windowCount = windowCount;
            this.nodeCount = nodeCount;
            this.foregroundRootMissing = foregroundRootMissing;
        }

        boolean isComplete() {
            return nodeCount > windowCount && !foregroundRootMissing;
        }
    }
}
