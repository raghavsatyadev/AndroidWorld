package android.view;

/** Compile-only stub of the platform class; the device provides the real one. */
public final class MotionEvent extends InputEvent {
    public static final int ACTION_DOWN = 0;
    public static final int ACTION_UP = 1;
    public static final int ACTION_MOVE = 2;
    public static final int ACTION_CANCEL = 3;
    public static final int FLAG_CANCELED = 0x20;
    public static final int TOOL_TYPE_FINGER = 1;

    public static final class PointerProperties {
        public int id;
        public int toolType;
    }

    public static final class PointerCoords {
        public float x;
        public float y;
        public float pressure;
        public float size;
    }

    public static MotionEvent obtain(
        long downTime,
        long eventTime,
        int action,
        int pointerCount,
        PointerProperties[] pointerProperties,
        PointerCoords[] pointerCoords,
        int metaState,
        int buttonState,
        float xPrecision,
        float yPrecision,
        int deviceId,
        int edgeFlags,
        int source,
        int flags
    ) {
        throw new UnsupportedOperationException("stub");
    }

    public void setSource(int source) {
        throw new UnsupportedOperationException("stub");
    }

    public void recycle() {
        throw new UnsupportedOperationException("stub");
    }
}
