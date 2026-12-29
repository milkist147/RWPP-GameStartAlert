package cn.milkkfc.rwpp.gamestartalert;

import io.github.rwml.api.ExtensionContext;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.Mixer;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** File-based diagnostic logger for custom alert audio and playback attempts. */
final class AudioDiagnosticLogger {
    static final String FILE_NAME = "GameStartAlert-custom-ogg-diagnostic.log";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
    private static final Object LOCK = new Object();

    private AudioDiagnosticLogger() {
    }

    static void logStartup(ExtensionContext context) {
        Path gameDir = gameDirectory();
        String header = "========== GameStartAlert 1.1.5 loaded ==========" + System.lineSeparator()
                + "Timestamp: " + now() + System.lineSeparator()
                + "user.dir: " + System.getProperty("user.dir") + System.lineSeparator()
                + "Game working directory: " + gameDir + System.lineSeparator()
                + "Extension data directory: " + context.dataDirectory() + System.lineSeparator()
                + "Diagnostic file: " + gameDir.resolve(FILE_NAME) + System.lineSeparator()
                + "=================================================";
        append(context, gameDir, header);
    }

    static Session begin(String triggerSource, int optionIndex, String customPath, ExtensionContext context) {
        Session session = new Session(context);
        session.info("------------------------------------------------------------");
        session.info("Attempt timestamp: " + now());
        session.info("Trigger source: " + (triggerSource == null ? "unknown" : triggerSource));
        session.info("Selected sound option index: " + optionIndex
                + " (7 means custom OGG; 6 means Windows voice; 0 means disabled)");
        session.info("Configured custom OGG path: " + (customPath == null ? "<null>" : customPath));
        session.info("user.dir: " + System.getProperty("user.dir"));
        session.info("Diagnostic output: " + session.logFile);
        return session;
    }

    private static Path gameDirectory() {
        try {
            return Path.of(System.getProperty("user.dir", ".")).toAbsolutePath().normalize();
        } catch (Throwable ignored) {
            return Path.of(".").toAbsolutePath().normalize();
        }
    }

    private static String now() {
        return LocalDateTime.now().format(TIME);
    }

    private static void append(ExtensionContext context, Path directory, String text) {
        Path target = directory.resolve(FILE_NAME);
        try {
            Files.createDirectories(directory);
            synchronized (LOCK) {
                Files.writeString(target, text + System.lineSeparator(), StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND);
            }
        } catch (Throwable error) {
            safeContextLog(context, "GameStartAlert: could not append diagnostic log to " + target, error);
            try {
                Path fallback = context.dataDirectory().resolve(FILE_NAME);
                Files.createDirectories(fallback.getParent());
                synchronized (LOCK) {
                    Files.writeString(fallback, text + System.lineSeparator(), StandardCharsets.UTF_8,
                            StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND);
                }
                safeContextLog(context, "GameStartAlert: diagnostic log fallback path: " + fallback, null);
            } catch (Throwable fallbackError) {
                safeContextLog(context, "GameStartAlert: fallback diagnostic log write also failed.", fallbackError);
            }
        }
    }

    private static void safeContextLog(ExtensionContext context, String message, Throwable error) {
        if (context == null) return;
        try {
            if (error == null) context.log(message);
            else context.log(message, error);
        } catch (Throwable ignored) {
            // Logging must never break the audio playback path.
        }
    }

    static final class Session {
        private final ExtensionContext context;
        private final Path logFile;
        private boolean finished;

        private Session(ExtensionContext context) {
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
            write("[" + now() + "] FAILURE " + message + (error == null ? "" : ": " + error));
            if (error != null) {
                StringWriter buffer = new StringWriter();
                error.printStackTrace(new PrintWriter(buffer));
                write(buffer.toString());
            }
        }

        synchronized void finish() {
            if (finished) return;
            finished = true;
            write("[" + now() + "] END attempt finished.");
        }

        void logMixerDiagnostics(AudioFormat format) {
            info("STAGE: inspect Java Sound mixers for Clip support.");
            DataLine.Info clipInfo = new DataLine.Info(Clip.class, format);
            try {
                info("AudioSystem.isLineSupported(Clip, sourceFormat)="
                        + AudioSystem.isLineSupported(clipInfo));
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
            for (int i = 0; i < mixers.length; i++) {
                Mixer.Info mixerInfo = mixers[i];
                try {
                    Mixer mixer = AudioSystem.getMixer(mixerInfo);
                    boolean supported = mixer.isLineSupported(clipInfo);
                    info("Mixer[" + i + "]: name=" + mixerInfo.getName()
                            + ", vendor=" + mixerInfo.getVendor()
                            + ", version=" + mixerInfo.getVersion()
                            + ", description=" + mixerInfo.getDescription()
                            + ", supportsClipForSourceFormat=" + supported);
                } catch (Throwable error) {
                    failure("Mixer[" + i + "] check failed for " + mixerInfo.getName(), error);
                }
            }
        }

        private void write(String message) {
            append(context, logFile.getParent(), message);
        }
    }
}
