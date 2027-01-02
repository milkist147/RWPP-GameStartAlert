package cn.milkkfc.rwpp.gamestartalert;

import io.github.rwml.api.ExtensionContext;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Diagnostic log for GameSoundPool loading and playback. */
final class AudioDiagnosticLogger {
    static final String FILE_NAME = "GameStartAlert-custom-ogg-diagnostic.log";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
    private static final Object LOCK = new Object();

    private AudioDiagnosticLogger() {}

    static void logStartup(ExtensionContext context) {
        append(context, "========== GameStartAlert 1.2.5 loaded ==========");
        append(context, "Timestamp: " + now());
        append(context, "user.dir: " + System.getProperty("user.dir"));
        append(context, "Extension data directory: " + context.dataDirectory());
        append(context, "Audio backend: RWPP GameSoundPool / GameSoundPoolImpl");
        append(context, "Diagnostic file: " + logPath());
        append(context, "================================================");
    }

    static Session begin(String triggerSource, int optionIndex, String customPath, ExtensionContext context) {
        Session session = new Session(context);
        session.info("------------------------------------------------------------");
        session.info("Attempt timestamp: " + now());
        session.info("Trigger source: " + (triggerSource == null ? "unknown" : triggerSource));
        session.info("Selected sound option index: " + optionIndex
                + " (0=disabled, 6=Windows SAPI voice, 7=single custom OGG, 8=random OGG library)");
        session.info("Configured custom OGG path: " + (customPath == null ? "<null>" : customPath));
        session.info("Audio backend: RWPP GameSoundPool");
        return session;
    }

    static void note(ExtensionContext context, String message) {
        append(context, "[" + now() + "] INFO " + message);
    }

    static final class Session {
        private final ExtensionContext context;
        private boolean finished;

        private Session(ExtensionContext context) {
            this.context = context;
        }

        synchronized void info(String message) {
            append(context, "[" + now() + "] INFO " + message);
        }

        synchronized void success(String message) {
            append(context, "[" + now() + "] SUCCESS " + message);
        }

        synchronized void failure(String message, Throwable error) {
            append(context, "[" + now() + "] FAILURE " + message
                    + (error == null ? "" : ": " + error));
            if (error != null) {
                StringWriter buffer = new StringWriter();
                error.printStackTrace(new PrintWriter(buffer));
                append(context, buffer.toString());
            }
        }

        synchronized void finish() {
            if (finished) return;
            finished = true;
            append(context, "[" + now() + "] END attempt finished.");
        }
    }

    private static Path gameDirectory() {
        try {
            return Path.of(System.getProperty("user.dir", ".")).toAbsolutePath().normalize();
        } catch (Throwable ignored) {
            return Path.of(".").toAbsolutePath().normalize();
        }
    }

    private static Path logPath() {
        return gameDirectory().resolve(FILE_NAME);
    }

    private static String now() {
        return LocalDateTime.now().format(TIME);
    }

    private static void append(ExtensionContext context, String message) {
        Path target = logPath();
        String line = message + System.lineSeparator();
        try {
            Files.createDirectories(target.getParent());
            synchronized (LOCK) {
                Files.writeString(target, line, StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND);
            }
        } catch (Throwable error) {
            if (context != null) {
                try {
                    context.log("GameStartAlert: unable to write diagnostic log to " + target, error);
                } catch (Throwable ignored) {}
                try {
                    Path fallback = context.dataDirectory().resolve(FILE_NAME);
                    Files.createDirectories(fallback.getParent());
                    synchronized (LOCK) {
                        Files.writeString(fallback, line, StandardCharsets.UTF_8,
                                StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND);
                    }
                } catch (Throwable ignored) {}
            }
        }
    }
}
