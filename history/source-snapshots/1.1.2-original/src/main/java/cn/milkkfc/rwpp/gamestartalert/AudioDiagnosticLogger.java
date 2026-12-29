package cn.milkkfc.rwpp.gamestartalert;

import io.github.rwml.api.ExtensionContext;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.Clip;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.Line;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.AudioSystem;
import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Appends detailed diagnostic information for every sound request.
 * The primary output file is located in the Rusted Warfare working directory.
 */
final class AudioDiagnosticLogger {
    static final String FILE_NAME = "GameStartAlert-custom-wav-diagnostic.log";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
    private static final Object LOCK = new Object();

    private AudioDiagnosticLogger() {}

    static void logStartup(ExtensionContext context) {
        Path primary = gameDirectory();
        append(context, primary, "\n========== GameStartAlert 1.1.2 loaded =========="
                + "\nTimestamp: " + now()
                + "\nuser.dir: " + System.getProperty("user.dir")
                + "\nGame working directory: " + primary
                + "\nExtension data directory: " + context.dataDirectory()
                + "\nDiagnostic file: " + primary.resolve(FILE_NAME)
                + "\n=================================================\n");
    }

    static Session begin(String source, int choice, String configuredPath, ExtensionContext context) {
        Session session = new Session(source, choice, configuredPath, context);
        session.info("------------------------------------------------------------");
        session.info("Attempt timestamp: " + now());
        session.info("Trigger source: " + source);
        session.info("Selected sound option index: " + choice
                + " (7 means custom WAV; 6 means Windows voice; 0 means disabled)");
        session.info("Configured custom WAV path: " + (configuredPath == null ? "<null>" : configuredPath));
        session.info("user.dir: " + System.getProperty("user.dir"));
        session.info("Diagnostic output: " + session.logFile);
        return session;
    }

    private static Path gameDirectory() {
        try {
            String workingDirectory = System.getProperty("user.dir", ".");
            return Path.of(workingDirectory).toAbsolutePath().normalize();
        } catch (Throwable ignored) {
            return Path.of(".").toAbsolutePath().normalize();
        }
    }

    private static String now() {
        return LocalDateTime.now().format(TIME);
    }

    private static void append(ExtensionContext context, Path directory, String message) {
        Path logFile = directory.resolve(FILE_NAME);
        try {
            Files.createDirectories(directory);
            synchronized (LOCK) {
                Files.writeString(logFile, message + System.lineSeparator(), StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND);
            }
        } catch (Throwable error) {
            safeContextLog(context, "GameStartAlert: could not write diagnostic file at " + logFile, error);
            if (context != null) {
                // Last-resort fallback is still within the extension's own data folder.
                try {
                    Path fallback = context.dataDirectory().resolve(FILE_NAME);
                    Files.createDirectories(fallback.getParent());
                    synchronized (LOCK) {
                        Files.writeString(fallback, message + System.lineSeparator(), StandardCharsets.UTF_8,
                                StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND);
                    }
                    safeContextLog(context, "GameStartAlert: diagnostic log fallback path: " + fallback, null);
                } catch (Throwable fallbackError) {
                    safeContextLog(context, "GameStartAlert: fallback diagnostic log write also failed.", fallbackError);
                }
            }
        }
    }

    private static void safeContextLog(ExtensionContext context, String message, Throwable error) {
        if (context == null) return;
        try {
            if (error == null) context.log(message);
            else context.log(message, error);
        } catch (Throwable ignored) {
            // Diagnostics must never prevent the original sound playback flow.
        }
    }

    static final class Session {
        private final ExtensionContext context;
        private final Path logFile;
        private boolean finished;

        private Session(String source, int choice, String configuredPath, ExtensionContext context) {
            this.context = context;
            this.logFile = gameDirectory().resolve(FILE_NAME);
        }

        synchronized void info(String message) {
            write("[" + now() + "] INFO " + message);
        }

        synchronized void success(String message) {
            write("[" + now() + "] SUCCESS " + message);
        }

        synchronized void failure(String message, Throwable error) {
            write("[" + now() + "] FAILURE " + message + ": " + error);
            StringWriter buffer = new StringWriter();
            error.printStackTrace(new PrintWriter(buffer));
            write(buffer.toString());
        }

        synchronized void finish() {
            if (finished) return;
            finished = true;
            write("[" + now() + "] END attempt finished.");
        }

        void logMixerDiagnostics(AudioFormat format) {
            info("STAGE: inspect Java Sound mixers for Clip support.");
            DataLine.Info requestedLine = new DataLine.Info(Clip.class, format);
            try {
                info("AudioSystem.isLineSupported(Clip, sourceFormat)="
                        + AudioSystem.isLineSupported(requestedLine));
            } catch (Throwable error) {
                failure("AudioSystem.isLineSupported threw", error);
            }

            Mixer.Info[] mixers;
            try {
                mixers = AudioSystem.getMixerInfo();
                info("Java Sound mixer count: " + mixers.length);
            } catch (Throwable error) {
                failure("AudioSystem.getMixerInfo threw", error);
                return;
            }
            if (mixers.length == 0) info("WARNING: Java Sound reported no mixers.");
            for (int index = 0; index < mixers.length; index++) {
                Mixer.Info mixerInfo = mixers[index];
                try {
                    Mixer mixer = AudioSystem.getMixer(mixerInfo);
                    boolean supports = mixer.isLineSupported(requestedLine);
                    info("Mixer[" + index + "]: name=" + mixerInfo.getName()
                            + ", vendor=" + mixerInfo.getVendor()
                            + ", version=" + mixerInfo.getVersion()
                            + ", description=" + mixerInfo.getDescription()
                            + ", supportsClipForSourceFormat=" + supports);
                } catch (Throwable error) {
                    failure("Could not inspect mixer[" + index + "] " + mixerInfo.getName(), error);
                }
            }
        }

        private void write(String message) {
            append(context, logFile.getParent(), message);
        }
    }
}
