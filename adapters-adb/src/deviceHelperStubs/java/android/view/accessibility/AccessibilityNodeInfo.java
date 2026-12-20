package android.view.accessibility;

import android.graphics.Rect;
import android.os.Bundle;

/** Compile-only stub of the platform class; the device provides the real one. */
public class AccessibilityNodeInfo {
    public static final int FOCUS_INPUT = 1;
    public static final int ACTION_SET_TEXT = 0x00200000;
    public static final String ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE = "ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE";
    public static final int FLAG_PREFETCH_DESCENDANTS_DEPTH_FIRST = 1 << 4;
    public static final int FLAG_PREFETCH_UNINTERRUPTIBLE = 1 << 5;

    public int getChildCount() {
        throw new UnsupportedOperationException("stub");
    }

    public AccessibilityNodeInfo getChild(int index) {
        throw new UnsupportedOperationException("stub");
    }

    public AccessibilityNodeInfo getChild(int index, int prefetchingStrategy) {
        throw new UnsupportedOperationException("stub");
    }

    public CharSequence getClassName() {
        throw new UnsupportedOperationException("stub");
    }

    public String getViewIdResourceName() {
        throw new UnsupportedOperationException("stub");
    }

    public CharSequence getText() {
        throw new UnsupportedOperationException("stub");
    }

    public CharSequence getContentDescription() {
        throw new UnsupportedOperationException("stub");
    }

    public CharSequence getPackageName() {
        throw new UnsupportedOperationException("stub");
    }

    public void getBoundsInScreen(Rect outBounds) {
        throw new UnsupportedOperationException("stub");
    }

    public boolean isVisibleToUser() {
        throw new UnsupportedOperationException("stub");
    }

    public boolean isClickable() {
        throw new UnsupportedOperationException("stub");
    }

    public boolean isLongClickable() {
        throw new UnsupportedOperationException("stub");
    }

    public boolean isFocusable() {
        throw new UnsupportedOperationException("stub");
    }

    public boolean isFocused() {
        throw new UnsupportedOperationException("stub");
    }

    public boolean isEditable() {
        throw new UnsupportedOperationException("stub");
    }

    public boolean isEnabled() {
        throw new UnsupportedOperationException("stub");
    }

    public boolean isCheckable() {
        throw new UnsupportedOperationException("stub");
    }

    public boolean isChecked() {
        throw new UnsupportedOperationException("stub");
    }

    public boolean isSelected() {
        throw new UnsupportedOperationException("stub");
    }

    public boolean isScrollable() {
        throw new UnsupportedOperationException("stub");
    }

    public boolean isPassword() {
        throw new UnsupportedOperationException("stub");
    }

    public boolean refresh() {
        throw new UnsupportedOperationException("stub");
    }

    public boolean performAction(int action, Bundle arguments) {
        throw new UnsupportedOperationException("stub");
    }

    public void recycle() {
        throw new UnsupportedOperationException("stub");
    }
}
