package android.accessibilityservice;

/** Compile-only stub of the platform class; the device provides the real one. */
public class AccessibilityServiceInfo {
    public static final int FLAG_INCLUDE_NOT_IMPORTANT_VIEWS = 0x00000002;
    public static final int FLAG_REPORT_VIEW_IDS = 0x00000010;
    public static final int FLAG_RETRIEVE_INTERACTIVE_WINDOWS = 0x00000040;

    public int flags;
    public int eventTypes;
}
