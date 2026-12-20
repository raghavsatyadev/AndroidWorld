package android.view.accessibility;

import android.graphics.Rect;

/** Compile-only stub of the platform class; the device provides the real one. */
public final class AccessibilityWindowInfo {
    public static final int TYPE_APPLICATION = 1;
    public static final int TYPE_INPUT_METHOD = 2;
    public static final int TYPE_SYSTEM = 3;

    public int getType() {
        throw new UnsupportedOperationException("stub");
    }

    public void getBoundsInScreen(Rect outBounds) {
        throw new UnsupportedOperationException("stub");
    }

    public AccessibilityNodeInfo getRoot() {
        throw new UnsupportedOperationException("stub");
    }

    public AccessibilityNodeInfo getRoot(int prefetchingStrategy) {
        throw new UnsupportedOperationException("stub");
    }

    public boolean isActive() {
        throw new UnsupportedOperationException("stub");
    }

    public boolean isFocused() {
        throw new UnsupportedOperationException("stub");
    }

    public void recycle() {
        throw new UnsupportedOperationException("stub");
    }
}
