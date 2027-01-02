# Desktop release (`packageReleaseMsi` etc.): ProGuard shrinks and optimizes but does not obfuscate
# (see build.gradle.kts), on top of Compose's default rules. Unlike R8 on Android it does not read
# the libraries' own rules, so libraries that load classes by name, through ServiceLoader or from
# native code are kept whole here (a kept class is never optimized either).

# Readable stack traces in the app log.
-keepattributes SourceFile, LineNumberTable, Exceptions

# --- Optimization must not touch what the JDK or serialization reaches by reflection. ---
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}
# ServiceLoader providers (META-INF/services): JDBC drivers (sqlite) are found by interface.
-keep class * implements java.sql.Driver { *; }

# --- Our code: kotlinx.serialization (MCP server, settings) reaches parts of it by name, and the
# on-device helper jar is read as a resource next to these classes. ---
-keep class io.github.raghavsatyadev.androidworld.** { *; }
# AppKit desktop helpers and FileKit reach JNA structures and Win32/macOS/Linux callbacks by reflection.
-keep class io.github.raghavsatyadev.appkit.desktop.** { *; }
-keep class io.github.vinceglb.filekit.** { *; }
-dontwarn io.github.vinceglb.filekit.**

# --- Native code calls back into these (JNI, JNA). ---
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
-keep class org.sqlite.** { *; }
-keep class org.jetbrains.skiko.** { *; }
-keep class org.jetbrains.skia.** { *; }

# --- Shrinking drops interfaces that default methods call through (VerifyError in JobSupport). ---
-keep class kotlinx.coroutines.** { *; }

# --- Loaded by name or through ServiceLoader. ---
-keep class org.jcodec.** { *; }
-keep class kotlinx.datetime.** { *; }

# --- kotlinx.serialization: serializers are found through the companion's serializer(). ---
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod, RuntimeVisibleAnnotations
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    static ** Companion;
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class **$$serializer { *; }
-keep class kotlinx.serialization.** { *; }

# --- Optional parts of libraries that the app never reaches. ---
-dontwarn org.sqlite.**
-dontwarn org.jcodec.**
-dontwarn com.android.ddmlib.**
-dontwarn javax.annotation.**
-dontwarn com.google.zxing.**
-dontwarn org.graalvm.**
-dontwarn com.oracle.svm.**

# --- Embedded emulator screen (gRPC): providers come through ServiceLoader, Netty and protobuf
# reach their classes by reflection, and the generated messages are parsed by reflection. ---
-keep class io.grpc.** { *; }
-keep class com.google.protobuf.** { *; }
-keep class com.android.emulator.control.** { *; }
-keep class com.google.common.** { *; }
-dontwarn io.grpc.netty.shaded.**
-dontwarn com.google.common.**
-dontwarn com.google.protobuf.**
-dontwarn java.lang.invoke.**
