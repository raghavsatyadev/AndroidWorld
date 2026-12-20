package io.github.raghavsatyadev.androidworld.core.devicehelper;

import android.net.LocalServerSocket;
import android.net.LocalSocket;
import android.os.Looper;
import android.util.Base64;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * On-device UI automation helper run via
 * {@code CLASSPATH=<pushed jar> app_process / io.github.raghavsatyadev.androidworld.core.devicehelper.UiAgentMain ...}.
 *
 * <p>Modes:
 * <ul>
 *   <li>{@code serve <socketName>}: keeps a warm {@code UiAutomation} connection open and serves
 *       line-delimited commands ({@code tree}, {@code type <base64>}, {@code ping}, {@code quit})
 *       over an abstract UNIX socket until {@code quit} or stdin EOF.</li>
 *   <li>{@code tree}: one-shot UI tree read to stdout.</li>
 *   <li>{@code type <base64>}: one-shot UTF-8 text injection.</li>
 * </ul>
 */
public final class UiAgentMain {

    static final String READY_HEADER = "ANDROIDWORLD-UI-AGENT 1";

    private UiAgentMain() {
    }

    public static void main(String[] args) {
        if (args.length == 0) {
            System.out.println("{\"ok\":false,\"error\":\"missing command\"}");
            System.exit(1);
            return;
        }
        UiAccessibilityReader reader = null;
        try {
            Looper.prepareMainLooper();
            reader = UiAccessibilityReader.connect();
            String mode = args[0];
            if ("serve".equals(mode) && args.length >= 2) {
                serve(args[1], reader);
            } else if ("tree".equals(mode)) {
                System.out.println(reader.readTreeJson());
                System.out.flush();
            } else if ("type".equals(mode) && args.length >= 2) {
                System.out.println(handleType(args[1], reader));
                System.out.flush();
            } else {
                System.out.println(errorJson("unknown command: " + mode));
                System.out.flush();
                System.exit(1);
            }
        } catch (Throwable error) {
            System.out.println(errorJson(String.valueOf(error)));
            System.out.flush();
            System.exit(1);
        } finally {
            if (reader != null) {
                reader.disconnect();
            }
        }
        System.exit(0);
    }

    private static UiTextInjector cachedTextInjector;
    private static String textInjectorError;
    private static boolean textInjectorAttempted;

    private static synchronized UiTextInjector textInjector() {
        if (!textInjectorAttempted) {
            textInjectorAttempted = true;
            try {
                cachedTextInjector = UiTextInjector.create();
            } catch (Throwable error) {
                cachedTextInjector = null;
                textInjectorError = String.valueOf(error);
            }
        }
        return cachedTextInjector;
    }

    private static void serve(String socketName, UiAccessibilityReader reader) throws IOException {
        final AtomicBoolean running = new AtomicBoolean(true);
        final LocalServerSocket server = new LocalServerSocket(socketName);

        // Exit cleanly when the host closes the ADB shell stream so no orphan daemon stays on the device.
        Thread stdinWatcher = new Thread(() -> {
            try {
                while (System.in.read() != -1) {
                    // Drain any keep-alive bytes until EOF.
                }
            } catch (IOException ignored) {
                // Stream closed.
            } finally {
                running.set(false);
                closeQuietly(server);
            }
        }, "androidworld-stdin-watch");
        stdinWatcher.setDaemon(true);
        stdinWatcher.start();

        System.out.println(READY_HEADER);
        System.out.flush();

        try {
            while (running.get()) {
                LocalSocket client;
                try {
                    client = server.accept();
                } catch (IOException acceptError) {
                    if (!running.get()) {
                        break;
                    }
                    throw acceptError;
                }
                handleClient(client, reader, running, server);
            }
        } finally {
            closeQuietly(server);
        }
    }

    private static void handleClient(
        LocalSocket client,
        UiAccessibilityReader reader,
        AtomicBoolean running,
        LocalServerSocket server
    ) {
        try (LocalSocket socket = client;
             BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))) {
            String line;
            while (running.get() && (line = in.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                String response;
                if ("tree".equals(trimmed)) {
                    response = reader.readTreeJson();
                } else if ("shot".equals(trimmed)) {
                    response = reader.takeScreenshotJson();
                } else if ("ping".equals(trimmed)) {
                    response = "{\"ok\":true}";
                } else if ("quit".equals(trimmed)) {
                    running.set(false);
                    out.write("{\"ok\":true}\n");
                    out.flush();
                    closeQuietly(server);
                    return;
                } else if (trimmed.startsWith("type ")) {
                    response = handleType(trimmed.substring(5), reader);
                } else if (trimmed.startsWith("tap ")) {
                    response = handleTap(trimmed.substring(4), reader);
                } else if (trimmed.startsWith("longpress ")) {
                    response = handleLongPress(trimmed.substring(10), reader);
                } else if (trimmed.startsWith("swipe ")) {
                    response = handleSwipe(trimmed.substring(6), reader);
                } else if (trimmed.startsWith("key ")) {
                    response = handleKey(trimmed.substring(4), reader);
                } else {
                    response = errorJson("unknown command");
                }
                out.write(response);
                out.write('\n');
                out.flush();
            }
        } catch (Throwable ignored) {
            // Client disconnected; keep accepting subsequent requests.
        }
    }

    private static String handleType(String encoded, UiAccessibilityReader reader) {
        UiTextInjector textInjector = textInjector();
        if (textInjector == null) {
            return errorJson(textInjectorError != null ? textInjectorError : "text injector unavailable");
        }
        try {
            byte[] bytes = Base64.decode(encoded, Base64.DEFAULT);
            String text = new String(bytes, StandardCharsets.UTF_8);
            boolean ok = textInjector.typeText(reader, text);
            return ok ? "{\"ok\":true}" : errorJson("type failed");
        } catch (Throwable error) {
            return errorJson(String.valueOf(error));
        }
    }

    private static String handleTap(String raw, UiAccessibilityReader reader) {
        try {
            String[] parts = raw.trim().split("\\s+");
            if (parts.length < 2) {
                return errorJson("tap requires x y");
            }
            float x = Float.parseFloat(parts[0]);
            float y = Float.parseFloat(parts[1]);
            boolean ok = UiInputInjector.tap(reader.automation(), x, y);
            return ok ? "{\"ok\":true}" : errorJson("tap refused");
        } catch (Throwable error) {
            return errorJson(String.valueOf(error));
        }
    }

    private static String handleLongPress(String raw, UiAccessibilityReader reader) {
        try {
            String[] parts = raw.trim().split("\\s+");
            if (parts.length < 2) {
                return errorJson("longpress requires x y [durationMs]");
            }
            float x = Float.parseFloat(parts[0]);
            float y = Float.parseFloat(parts[1]);
            int durationMs = parts.length >= 3 ? Integer.parseInt(parts[2]) : 800;
            boolean ok = UiInputInjector.longPress(reader.automation(), x, y, durationMs);
            return ok ? "{\"ok\":true}" : errorJson("longpress refused");
        } catch (Throwable error) {
            return errorJson(String.valueOf(error));
        }
    }

    private static String handleSwipe(String raw, UiAccessibilityReader reader) {
        try {
            String[] parts = raw.trim().split("\\s+");
            if (parts.length < 5) {
                return errorJson("swipe requires x1 y1 x2 y2 durationMs");
            }
            float x1 = Float.parseFloat(parts[0]);
            float y1 = Float.parseFloat(parts[1]);
            float x2 = Float.parseFloat(parts[2]);
            float y2 = Float.parseFloat(parts[3]);
            int durationMs = Integer.parseInt(parts[4]);
            boolean ok = UiInputInjector.swipe(reader.automation(), x1, y1, x2, y2, durationMs);
            return ok ? "{\"ok\":true}" : errorJson("swipe refused");
        } catch (Throwable error) {
            return errorJson(String.valueOf(error));
        }
    }

    private static String handleKey(String raw, UiAccessibilityReader reader) {
        try {
            int keyCode = Integer.parseInt(raw.trim());
            boolean ok = UiInputInjector.pressKey(reader.automation(), keyCode);
            return ok ? "{\"ok\":true}" : errorJson("key refused");
        } catch (Throwable error) {
            return errorJson(String.valueOf(error));
        }
    }

    private static String errorJson(String message) {
        StringBuilder sb = new StringBuilder(message.length() + 24);
        sb.append("{\"ok\":false,\"error\":\"");
        UiAccessibilityReader.escapeJson(sb, message);
        sb.append("\"}");
        return sb.toString();
    }

    private static void closeQuietly(LocalServerSocket server) {
        try {
            server.close();
        } catch (IOException ignored) {
            // Ignore close errors during shutdown.
        }
    }
}
