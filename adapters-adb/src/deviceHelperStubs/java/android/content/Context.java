package android.content;

import android.content.pm.PackageManager;

/** Compile-only stub of the platform class; the device provides the real one. */
public abstract class Context {
    public static final String CLIPBOARD_SERVICE = "clipboard";
    public static final String INPUT_SERVICE = "input";

    public abstract PackageManager getPackageManager();

    public abstract Object getSystemService(String name);
}
