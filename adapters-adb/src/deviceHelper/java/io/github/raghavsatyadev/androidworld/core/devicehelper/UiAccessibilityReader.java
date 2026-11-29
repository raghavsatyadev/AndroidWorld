package io.github.raghavsatyadev.androidworld.core.devicehelper;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.UiAutomation;
import android.graphics.Rect;
import android.os.Build;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import android.view.InputEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;

/**
 * Keeps a single warm {@link UiAutomation} connection open so UI tree reads take tens of
 * milliseconds instead of seconds, without suppressing TalkBack or other accessibility services.
 */
final class UiAccessibilityReader {

    private static final int PREFETCH =
        AccessibilityNodeInfo.FLAG_PREFETCH_DESCENDANTS_DEPTH_FIRST
            | AccessibilityNodeInfo.FLAG_PREFETCH_UNINTERRUPTIBLE;
    private static final int FIRST_WINDOWS_RETRIES = 10;
    private static final int HOLLOW_TREE_RETRIES = 12;
    private static final long RETRY_SLEEP_MS = 20;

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
        return automation.injectInputEvent(event, sync);
    }

    String readTreeJson() {
        clearCache();
        TreeOutput out = captureOnce();
        for (int i = 0; out.nodeCount <= out.windowCount && i < HOLLOW_TREE_RETRIES; i++) {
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

        if (windows != null && !windows.isEmpty()) {
            for (AccessibilityWindowInfo window : windows) {
                if (window == null) {
                    continue;
                }
                AccessibilityNodeInfo root = getWindowRoot(window);
                if (root == null) {
                    continue;
                }
                windowCount++;
                walk(root, -1, sb, count);
            }
        }
        if (count[0] == 0) {
            AccessibilityNodeInfo active = automation.getRootInActiveWindow();
            if (active != null) {
                windowCount = 1;
                walk(active, -1, sb, count);
            }
        }
        sb.append("]}");
        return new TreeOutput(sb.toString(), windowCount, count[0]);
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

    private static void walk(AccessibilityNodeInfo node, int parentIndex, StringBuilder sb, int[] count) {
        if (!node.isVisibleToUser()) {
            return;
        }
        int myIndex = count[0]++;
        if (myIndex > 0) {
            sb.append(',');
        }
        appendNode(node, parentIndex, sb);

        int childCount = node.getChildCount();
        for (int i = 0; i < childCount; i++) {
            AccessibilityNodeInfo child;
            try {
                child = getChild(node, i);
            } catch (Throwable ignored) {
                child = null;
            }
            if (child != null) {
                walk(child, myIndex, sb, count);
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

        StringBuilder flags = new StringBuilder(9);
        if (node.isClickable()) flags.append('c');
        if (node.isLongClickable()) flags.append('l');
        if (node.isFocusable()) flags.append('f');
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

    private static final class TreeOutput {
        final String json;
        final int windowCount;
        final int nodeCount;

        TreeOutput(String json, int windowCount, int nodeCount) {
            this.json = json;
            this.windowCount = windowCount;
            this.nodeCount = nodeCount;
        }
    }
}
