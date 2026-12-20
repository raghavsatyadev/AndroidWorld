package android.app;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.graphics.Bitmap;
import android.view.InputEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.util.List;

/** Compile-only stub of the platform class; the device provides the real one. */
public final class UiAutomation {
    public static final int FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES = 0x00000001;

    public AccessibilityServiceInfo getServiceInfo() {
        throw new UnsupportedOperationException("stub");
    }

    public void setServiceInfo(AccessibilityServiceInfo info) {
        throw new UnsupportedOperationException("stub");
    }

    public List<AccessibilityWindowInfo> getWindows() {
        throw new UnsupportedOperationException("stub");
    }

    public AccessibilityNodeInfo getRootInActiveWindow() {
        throw new UnsupportedOperationException("stub");
    }

    public AccessibilityNodeInfo findFocus(int focus) {
        throw new UnsupportedOperationException("stub");
    }

    public boolean clearCache() {
        throw new UnsupportedOperationException("stub");
    }

    public boolean injectInputEvent(InputEvent event, boolean sync) {
        throw new UnsupportedOperationException("stub");
    }

    public Bitmap takeScreenshot() {
        throw new UnsupportedOperationException("stub");
    }
}
