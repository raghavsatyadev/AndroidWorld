package android.os;

/** Compile-only stub of the platform class; the device provides the real one. */
public class Build {
    public static class VERSION {
        /** Non-constant initializer so javac emits GETSTATIC instead of inlining 0. */
        public static final int SDK_INT;

        static {
            SDK_INT = 0;
        }
    }
}
