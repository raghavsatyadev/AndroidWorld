package android.util;

/** Compile-only stub of the platform class; the device provides the real one. */
public final class Base64 {
    public static final int DEFAULT = 0;
    public static final int NO_WRAP = 2;

    public static String encodeToString(byte[] input, int flags) {
        throw new UnsupportedOperationException("stub");
    }

    public static byte[] decode(String str, int flags) {
        throw new UnsupportedOperationException("stub");
    }
}
