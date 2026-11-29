package io.github.raghavsatyadev.androidworld.core.devicehelper;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.os.PersistableBundle;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.ArrayDeque;

/**
 * Injects arbitrary UTF-8 text (Unicode, spaces, newlines) into the currently focused field.
 *
 * <p>Primary path: copies the text to the device clipboard (suppressing Android 13+'s clipboard
 * preview overlay), injects {@link KeyEvent#KEYCODE_PASTE} via {@code UiAutomation}, waits briefly
 * for the focused field to accept the paste, and restores the previous clipboard contents. Falls
 * back to {@link AccessibilityNodeInfo#ACTION_SET_TEXT} if the device has no clipboard service.
 */
final class UiTextInjector {

    private static final int SOURCE_KEYBOARD = 0x00000101;
    private static final long FOCUS_WAIT_MS = 400;
    private static final long PASTE_WAIT_MS = 600;
    private static final long POLL_MS = 15;
    private static final int FIELD_SEARCH_LIMIT = 1500;
    private static final String SUPPRESS_CLIPBOARD_OVERLAY = "com.android.systemui.SUPPRESS_CLIPBOARD_OVERLAY";

    private final ClipboardManager clipboard;

    private UiTextInjector(ClipboardManager clipboard) {
        this.clipboard = clipboard;
    }

    static UiTextInjector create() throws Exception {
        Context context = new ShellContext(SystemContext.get());
        ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        return new UiTextInjector(clipboard);
    }

    synchronized boolean typeText(UiAccessibilityReader reader, String text) {
        AccessibilityNodeInfo focus = awaitFocusedInput(reader);
        if (clipboard != null) {
            return pasteText(reader, focus, text);
        }
        if (focus != null) {
            Bundle args = new Bundle();
            args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
            return focus.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args);
        }
        return false;
    }

    private boolean pasteText(UiAccessibilityReader reader, AccessibilityNodeInfo focus, String text) {
        AccessibilityNodeInfo field = focus == null ? null : focusedEditableIn(focus);
        AccessibilityNodeInfo watched = field != null ? field : focus;
        String before = textOf(watched);

        ClipData saved = null;
        try {
            saved = clipboard.getPrimaryClip();
        } catch (Throwable ignored) {
            // Some builds deny reading a background clip; pasting still works.
        }

        clipboard.setPrimaryClip(quietClip(text));
        try {
            if (!injectKey(reader, KeyEvent.KEYCODE_PASTE)) {
                return false;
            }
            // WebView and some Compose fields read the clipboard asynchronously after KEYCODE_PASTE returns.
            long deadline = SystemClock.uptimeMillis() + PASTE_WAIT_MS;
            while (SystemClock.uptimeMillis() < deadline) {
                String now = currentText(reader, field);
                if (!now.equals(before)) {
                    break;
                }
                SystemClock.sleep(POLL_MS);
            }
            return true;
        } finally {
            try {
                ClipData restore = saved != null ? quietClip(saved) : quietClip("");
                clipboard.setPrimaryClip(restore);
            } catch (Throwable ignored) {
                // Best-effort clipboard restore.
            }
        }
    }

    private static boolean injectKey(UiAccessibilityReader reader, int keyCode) {
        long now = SystemClock.uptimeMillis();
        KeyEvent down = new KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, 0, -1, 0, 0, SOURCE_KEYBOARD);
        KeyEvent up = new KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0, 0, -1, 0, 0, SOURCE_KEYBOARD);
        return reader.injectInputEvent(down, true) && reader.injectInputEvent(up, true);
    }

    private static ClipData quietClip(String text) {
        return quietClip(ClipData.newPlainText(null, text));
    }

    private static ClipData quietClip(ClipData clip) {
        if (Build.VERSION.SDK_INT >= 33 && clip.getDescription() != null) {
            PersistableBundle existing = clip.getDescription().getExtras();
            PersistableBundle extras = existing == null ? new PersistableBundle() : new PersistableBundle(existing);
            extras.putBoolean(SUPPRESS_CLIPBOARD_OVERLAY, true);
            clip.getDescription().setExtras(extras);
        }
        return clip;
    }

    private static AccessibilityNodeInfo awaitFocusedInput(UiAccessibilityReader reader) {
        long deadline = SystemClock.uptimeMillis() + FOCUS_WAIT_MS;
        AccessibilityNodeInfo node = reader.focusedInput();
        while (node == null && SystemClock.uptimeMillis() < deadline) {
            SystemClock.sleep(POLL_MS);
            node = reader.focusedInput();
        }
        return node;
    }

    private static AccessibilityNodeInfo focusedEditableIn(AccessibilityNodeInfo focus) {
        if (focus.isEditable()) {
            return null;
        }
        ArrayDeque<AccessibilityNodeInfo> queue = new ArrayDeque<>();
        queue.add(focus);
        for (int seen = 0; !queue.isEmpty() && seen < FIELD_SEARCH_LIMIT; seen++) {
            AccessibilityNodeInfo current = queue.poll();
            if (current != focus && current.isFocused() && current.isEditable()) {
                return current;
            }
            int childCount = current.getChildCount();
            for (int i = 0; i < childCount; i++) {
                AccessibilityNodeInfo child = current.getChild(i);
                if (child != null) {
                    queue.add(child);
                }
            }
        }
        return null;
    }

    private static String currentText(UiAccessibilityReader reader, AccessibilityNodeInfo field) {
        if (field == null) {
            return textOf(reader.focusedInput());
        }
        return field.refresh() ? textOf(field) : "";
    }

    private static String textOf(AccessibilityNodeInfo node) {
        CharSequence text = node == null ? null : node.getText();
        return text == null ? "" : text.toString();
    }
}
