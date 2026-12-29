package cn.milkkfc.rwpp.gamestartalert;

import io.github.rwml.api.ExtensionContext;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Built-in alert tones, Windows SAPI voice, and custom OGG/Vorbis playback. */
final class SoundPlayer {
    private static final float SAMPLE_RATE = 44_100f;
    private static final AudioFormat FORMAT = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);

    private SoundPlayer() {
    }

    static void play(int choice, String customPath, ExtensionContext context, String triggerSource) {
        Thread thread = new Thread(() -> {
            AudioDiagnosticLogger.Session log = AudioDiagnosticLogger.begin(
                    triggerSource, choice, customPath, context);
            try {
                if (choice <= 0) {
                    log.info("Selected sound option is disabled; no sound will be played.");
                    return;
                }
                if (choice == 6) {
                    playWindowsVoice(context, log);
                    log.success("Windows voice playback routine completed.");
                } else if (choice == 7) {
                    playCustom(customPath, log);
                    log.success("Custom OGG playback completed without an exception.");
                } else {
                    playSynth(choice);
                    log.success("Built-in sound playback routine completed.");
                }
            } catch (Throwable error) {
                log.failure("Playback failed", error);
                try {
                    context.log("GameStartAlert: sound playback failed (choice=" + choice + ").", error);
                } catch (Throwable ignored) {
                    // Keep diagnostic and playback threads isolated from host logging errors.
                }
            } finally {
                log.finish();
            }
        }, "GameStartAlert-Sound");
        thread.setDaemon(true);
        thread.start();
    }

    private static void playSynth(int choice) throws Exception {
        Tone[] tones;
        switch (choice) {
            case 1 -> tones = new Tone[]{new Tone(880, 150), new Tone(1175, 210)};
            case 2 -> tones = new Tone[]{new Tone(1050, 90), new Tone(720, 90), new Tone(1050, 170)};
            case 3 -> tones = new Tone[]{new Tone(520, 110), new Tone(740, 110),
                    new Tone(980, 160), new Tone(1320, 210)};
            case 4 -> tones = new Tone[]{new Tone(660, 260), new Tone(880, 260),
                    new Tone(660, 260), new Tone(880, 360)};
            case 5 -> tones = new Tone[]{new Tone(1400, 330), new Tone(1050, 190)};
            default -> { return; }
        }
        for (Tone tone : tones) {
            playTone(tone.frequency, tone.durationMs);
            Thread.sleep(choice == 2 ? 45L : 70L);
        }
    }

    private static void playTone(double frequency, int durationMs) throws Exception {
        int count = (int) (SAMPLE_RATE * durationMs / 1000.0);
        byte[] pcm = new byte[count * 2];
        for (int i = 0; i < count; i++) {
            double t = i / SAMPLE_RATE;
            double edge = Math.min(1.0,
                    Math.min(i / (SAMPLE_RATE * 0.012), (count - i) / (SAMPLE_RATE * 0.025)));
            double sample = Math.sin(2.0 * Math.PI * frequency * t) * edge * 0.68;
            short value = (short) (sample * Short.MAX_VALUE);
            pcm[i * 2] = (byte) (value & 0xff);
            pcm[i * 2 + 1] = (byte) ((value >>> 8) & 0xff);
        }
        try (AudioInputStream stream = new AudioInputStream(
                new ByteArrayInputStream(pcm), FORMAT, count)) {
            Clip clip = AudioSystem.getClip();
            try {
                clip.open(stream);
                ClipPlaybackWaiter waiter = new ClipPlaybackWaiter(message -> { });
                clip.addLineListener(waiter);
                waiter.startAndWait(clip);
            } finally {
                clip.close();
            }
        }
    }

    private static void playCustom(String rawPath, AudioDiagnosticLogger.Session log) throws Exception {
        log.info("STAGE: validate custom path.");
        String raw = rawPath == null ? "" : rawPath;
        String normalized = raw.trim();
        if (normalized.length() >= 2 && normalized.startsWith("\"") && normalized.endsWith("\"")) {
            normalized = normalized.substring(1, normalized.length() - 1).trim();
        }
        log.info("Configured path (raw): " + raw);
        log.info("Configured path (trimmed/unquoted): " + normalized);
        if (normalized.isEmpty()) throw new IOException("Custom OGG path is empty.");

        Path configured = Path.of(normalized);
        Path resolved = configured.isAbsolute()
                ? configured.toAbsolutePath().normalize()
                : gameDirectory().resolve(configured).toAbsolutePath().normalize();
        log.info("Resolved absolute path: " + resolved);
        File file = resolved.toFile();
        log.info("File exists=" + file.exists() + ", isFile=" + file.isFile()
                + ", canRead=" + file.canRead() + ", lengthBytes=" + file.length());
        OggPcmPlayback.play(file, log);
    }

    private static void playWindowsVoice(ExtensionContext context, AudioDiagnosticLogger.Session log)
            throws Exception {
        if (!System.getProperty("os.name", "").toLowerCase().contains("windows")) {
            throw new IOException("Windows SAPI voice is only available on Windows.");
        }
        Path wav = context.dataDirectory().resolve("game-start-voice.wav");
        Files.createDirectories(wav.getParent());
        String escaped = wav.toAbsolutePath().toString().replace("'", "''");
        String script = "$v=New-Object -ComObject SAPI.SpVoice; "
                + "$s=New-Object -ComObject SAPI.SpFileStream; "
                + "$s.Open('" + escaped + "',3); $v.AudioOutputStream=$s; "
                + "$v.Speak('指挥官，战斗已经开始！'); $s.Close()";
        Process process = new ProcessBuilder("powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass",
                "-Command", script).redirectErrorStream(true).start();
        int exit = process.waitFor();
        if (exit != 0 || !Files.isRegularFile(wav)) {
            throw new IOException("Windows SAPI could not create the voice WAV (exit=" + exit + ").");
        }
        log.info("Windows SAPI WAV created: " + wav.toAbsolutePath());
        playFile(wav.toFile());
    }

    /** Used only for the temporary WAV emitted by Windows SAPI. */
    private static void playFile(File file) throws Exception {
        try (AudioInputStream stream = AudioSystem.getAudioInputStream(file)) {
            Clip clip = AudioSystem.getClip();
            try {
                clip.open(stream);
                ClipPlaybackWaiter waiter = new ClipPlaybackWaiter(message -> { });
                clip.addLineListener(waiter);
                waiter.startAndWait(clip);
            } finally {
                clip.close();
            }
        }
    }

    /** Patched entry point retained for the custom OGG playback pipeline. */
    private static void playFile(File file, AudioDiagnosticLogger.Session log) throws Exception {
        OggPcmPlayback.play(file, log);
    }

    private static Path gameDirectory() {
        return Path.of(System.getProperty("user.dir", ".")).toAbsolutePath().normalize();
    }

    private static final class Tone {
        final double frequency;
        final int durationMs;
        Tone(double frequency, int durationMs) {
            this.frequency = frequency;
            this.durationMs = durationMs;
        }
    }
}
