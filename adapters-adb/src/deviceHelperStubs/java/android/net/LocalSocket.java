package android.net;

import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Compile-only stub of the platform class; the device provides the real one. */
public class LocalSocket implements Closeable {
    public InputStream getInputStream() throws IOException {
        throw new UnsupportedOperationException("stub");
    }

    public OutputStream getOutputStream() throws IOException {
        throw new UnsupportedOperationException("stub");
    }

    @Override
    public void close() throws IOException {
        throw new UnsupportedOperationException("stub");
    }
}
