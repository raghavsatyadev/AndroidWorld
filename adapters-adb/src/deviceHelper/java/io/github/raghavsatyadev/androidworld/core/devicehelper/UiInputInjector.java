package io.github.raghavsatyadev.androidworld.core.devicehelper;

import android.app.UiAutomation;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.KeyEvent;
import android.view.MotionEvent;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Fast on-device touch and key event injector over the warm {@link UiAutomation} connection.
 *
 * <p>Uses Android's three-argument {@code injectInputEvent(InputEvent, boolean, boolean)} with
 * {@code waitForAnimations = false} so taps, swipes, and key presses avoid blocking up to 5 seconds
 * on ongoing window animations, with clean cancel and animation-sync retry if the start event is
 * refused during a transition.
 */
final class UiInputInjector {

    private static final int VIRTUAL_KEYBOARD = -1;
    private static final long SWIPE_STEP_MS = 8;

    private static volatile Method injectNoAnimWait = findInjectNoAnimWait();
    private static volatile Method syncInputTransactions = findSyncInputTransactions();

    private UiInputInjector() {
    }

    static boolean inject(UiAutomation automation, InputEvent event, boolean sync) {
        Method method = injectNoAnimWait;
        if (method == null) {
            return automation.injectInputEvent(event, sync);
        }
        try {
            return (Boolean) method.invoke(automation, event, sync, false);
        } catch (IllegalAccessException | IllegalArgumentException fallback) {
            injectNoAnimWait = null;
            return automation.injectInputEvent(event, sync);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException) {
                throw (RuntimeException) cause;
            }
            if (cause instanceof Error) {
                throw (Error) cause;
            }
            throw new IllegalStateException("injectInputEvent failed", cause);
        }
    }

    static boolean tap(UiAutomation automation, float x, float y) {
        long downTime = SystemClock.uptimeMillis();
        if (!injectTouch(automation, MotionEvent.ACTION_DOWN, downTime, x, y, 0, true)) {
            injectTouch(automation, MotionEvent.ACTION_CANCEL, downTime, x, y, MotionEvent.FLAG_CANCELED, false);
            if (!retryAfterSync(automation)) {
                return false;
            }
            downTime = SystemClock.uptimeMillis();
            if (!injectTouch(automation, MotionEvent.ACTION_DOWN, downTime, x, y, 0, true)) {
                injectTouch(automation, MotionEvent.ACTION_CANCEL, downTime, x, y, MotionEvent.FLAG_CANCELED, false);
                return false;
            }
        }
        return injectTouch(automation, MotionEvent.ACTION_UP, downTime, x, y, 0, true);
    }

    static boolean longPress(UiAutomation automation, float x, float y, int durationMs) {
        int holdMs = Math.max(200, Math.min(durationMs, 10_000));
        long downTime = SystemClock.uptimeMillis();
        if (!injectTouch(automation, MotionEvent.ACTION_DOWN, downTime, x, y, 0, true)) {
            injectTouch(automation, MotionEvent.ACTION_CANCEL, downTime, x, y, MotionEvent.FLAG_CANCELED, false);
            if (!retryAfterSync(automation)) {
                return false;
            }
            downTime = SystemClock.uptimeMillis();
            if (!injectTouch(automation, MotionEvent.ACTION_DOWN, downTime, x, y, 0, true)) {
                injectTouch(automation, MotionEvent.ACTION_CANCEL, downTime, x, y, MotionEvent.FLAG_CANCELED, false);
                return false;
            }
        }
        SystemClock.sleep(holdMs);
        return injectTouch(automation, MotionEvent.ACTION_UP, downTime, x, y, 0, true);
    }

    static boolean swipe(UiAutomation automation, float x1, float y1, float x2, float y2, int durationMs) {
        int totalMs = Math.max(50, Math.min(durationMs, 5_000));
        int steps = Math.max(2, (int) (totalMs / SWIPE_STEP_MS));
        long downTime = SystemClock.uptimeMillis();
        if (!injectTouch(automation, MotionEvent.ACTION_DOWN, downTime, x1, y1, 0, true)) {
            injectTouch(automation, MotionEvent.ACTION_CANCEL, downTime, x1, y1, MotionEvent.FLAG_CANCELED, false);
            if (!retryAfterSync(automation)) {
                return false;
            }
            downTime = SystemClock.uptimeMillis();
            if (!injectTouch(automation, MotionEvent.ACTION_DOWN, downTime, x1, y1, 0, true)) {
                injectTouch(automation, MotionEvent.ACTION_CANCEL, downTime, x1, y1, MotionEvent.FLAG_CANCELED, false);
                return false;
            }
        }
        for (int i = 1; i <= steps; i++) {
            long targetTime = downTime + ((long) totalMs * i) / steps;
            long wait = targetTime - SystemClock.uptimeMillis();
            if (wait > 0) {
                SystemClock.sleep(wait);
            }
            float t = (float) i / (float) steps;
            float cx = x1 + (x2 - x1) * t;
            float cy = y1 + (y2 - y1) * t;
            if (!injectTouch(automation, MotionEvent.ACTION_MOVE, downTime, cx, cy, 0, i == steps)) {
                injectTouch(automation, MotionEvent.ACTION_CANCEL, downTime, cx, cy, MotionEvent.FLAG_CANCELED, false);
                return false;
            }
        }
        return injectTouch(automation, MotionEvent.ACTION_UP, downTime, x2, y2, 0, true);
    }

    static boolean pressKey(UiAutomation automation, int keyCode) {
        long downTime = SystemClock.uptimeMillis();
        if (!injectKeyEvent(automation, KeyEvent.ACTION_DOWN, downTime, keyCode, 0, true)) {
            injectKeyEvent(automation, KeyEvent.ACTION_UP, downTime, keyCode, KeyEvent.FLAG_CANCELED, false);
            if (!retryAfterSync(automation)) {
                return false;
            }
            downTime = SystemClock.uptimeMillis();
            if (!injectKeyEvent(automation, KeyEvent.ACTION_DOWN, downTime, keyCode, 0, true)) {
                injectKeyEvent(automation, KeyEvent.ACTION_UP, downTime, keyCode, KeyEvent.FLAG_CANCELED, false);
                return false;
            }
        }
        return injectKeyEvent(automation, KeyEvent.ACTION_UP, downTime, keyCode, 0, true);
    }

    private static boolean retryAfterSync(UiAutomation automation) {
        if (injectNoAnimWait == null) {
            return false;
        }
        Method sync = syncInputTransactions;
        if (sync == null) {
            return false;
        }
        try {
            sync.invoke(automation);
            return true;
        } catch (Throwable ignored) {
            syncInputTransactions = null;
            return false;
        }
    }

    private static boolean injectTouch(
        UiAutomation automation,
        int action,
        long downTime,
        float x,
        float y,
        int flags,
        boolean sync
    ) {
        MotionEvent.PointerProperties[] props = new MotionEvent.PointerProperties[1];
        props[0] = new MotionEvent.PointerProperties();
        props[0].id = 0;
        props[0].toolType = MotionEvent.TOOL_TYPE_FINGER;

        MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[1];
        coords[0] = new MotionEvent.PointerCoords();
        coords[0].x = x;
        coords[0].y = y;
        coords[0].pressure = 1.0f;
        coords[0].size = 1.0f;

        MotionEvent event = MotionEvent.obtain(
            downTime,
            SystemClock.uptimeMillis(),
            action,
            1,
            props,
            coords,
            0,
            0,
            1.0f,
            1.0f,
            0,
            0,
            InputDevice.SOURCE_TOUCHSCREEN,
            flags
        );
        event.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        try {
            return inject(automation, event, sync);
        } finally {
            event.recycle();
        }
    }

    private static boolean injectKeyEvent(
        UiAutomation automation,
        int action,
        long downTime,
        int keyCode,
        int flags,
        boolean sync
    ) {
        KeyEvent event = new KeyEvent(
            downTime,
            SystemClock.uptimeMillis(),
            action,
            keyCode,
            0,
            0,
            VIRTUAL_KEYBOARD,
            0,
            flags,
            InputDevice.SOURCE_KEYBOARD
        );
        return inject(automation, event, sync);
    }

    private static Method findInjectNoAnimWait() {
        try {
            return UiAutomation.class.getMethod("injectInputEvent", InputEvent.class, boolean.class, boolean.class);
        } catch (NoSuchMethodException | SecurityException ignored) {
            return null;
        }
    }

    private static Method findSyncInputTransactions() {
        try {
            return UiAutomation.class.getMethod("syncInputTransactions");
        } catch (NoSuchMethodException | SecurityException ignored) {
            return null;
        }
    }
}
