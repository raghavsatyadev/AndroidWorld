package android.net;

import java.io.Closeable;
import java.io.IOException;

/** Compile-only stub of the platform class; the device provides the real one. */
public class LocalServerSocket implements Closeable {
    public LocalServerSocket(String name) throws IOException {
        throw new UnsupportedOperationException("stub");
    }

    public LocalSocket accept() throws IOException {
        throw new UnsupportedOperationException("stub");
    }

    @Override
    public void close() throws IOException {
        throw new UnsupportedOperationException("stub");
    }
}
