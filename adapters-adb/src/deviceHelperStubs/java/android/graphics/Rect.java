package android.graphics;

/** Compile-only stub of the platform class; the device provides the real one. */
public final class Rect {
    public int left;
    public int top;
    public int right;
    public int bottom;

    public Rect() {
    }

    public int width() {
        return right - left;
    }

    public int height() {
        return bottom - top;
    }
}
