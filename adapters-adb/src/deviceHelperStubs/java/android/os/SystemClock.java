package android.os;

/** Compile-only stub of the platform class; the device provides the real one. */
public final class SystemClock {
    public static long uptimeMillis() {
        throw new UnsupportedOperationException("stub");
    }

    public static void sleep(long ms) {
        throw new UnsupportedOperationException("stub");
    }
}
