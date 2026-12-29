package cn.milkkfc.rwpp.gamestartalert;

import io.github.rwml.api.ExtensionContext;

import javax.sound.sampled.*;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Built-in alert tones synthesized as PCM; custom WAV and Windows SAPI voice are also supported. */
final class SoundPlayer {
    private static final float SAMPLE_RATE = 44100f;
    private static final AudioFormat FORMAT = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
    private SoundPlayer() {}

    static void play(int choice, String customPath, ExtensionContext context, String triggerSource) {
        // In the diagnostic build, record every sound request so that a stale
        // selection/configuration can be distinguished from a WAV decoder failure.
        Thread thread = new Thread(() -> {
            AudioDiagnosticLogger.Session diagnostic = AudioDiagnosticLogger.begin(
                    triggerSource, choice, customPath, context
            );
            try {
                if (choice <= 0) {
                    diagnostic.info("RESULT: sound is disabled; no playback attempted.");
                    return;
                }
                if (choice == 6) {
                    diagnostic.info("Selected sound is Windows SAPI voice; custom WAV path is not used.");
                    playWindowsVoice(context);
                    diagnostic.success("Windows SAPI voice playback routine completed.");
                } else if (choice == 7) {
                    playCustom(customPath, diagnostic);
                    diagnostic.success("Custom WAV playback completed without an exception.");
                } else {
                    diagnostic.info("Selected built-in sound option " + choice + "; custom WAV path is not used.");
                    playSynth(choice);
                    diagnostic.success("Built-in sound playback routine completed.");
                }
            } catch (Throwable t) {
                diagnostic.failure("Playback failed", t);
                context.log("GameStartAlert: sound playback failed (choice=" + choice + ", source=" + triggerSource + ").", t);
            } finally {
                diagnostic.finish();
            }
        }, "GameStartAlert-Sound");
        thread.setDaemon(true);
        thread.start();
    }

    private static void playSynth(int choice) throws Exception {
        Tone[] tones;
        switch (choice) {
            case 1: // clean two-note confirmation
                tones = new Tone[]{new Tone(880, 150), new Tone(1175, 210)}; break;
            case 2: // radio call: short double chirp
                tones = new Tone[]{new Tone(1050, 90), new Tone(720, 90), new Tone(1050, 170)}; break;
            case 3: // rising sci-fi sequence
                tones = new Tone[]{new Tone(520, 110), new Tone(740, 110), new Tone(980, 160), new Tone(1320, 210)}; break;
            case 4: // alert siren pair
                tones = new Tone[]{new Tone(660, 260), new Tone(880, 260), new Tone(660, 260), new Tone(880, 360)}; break;
            case 5: // sonar ping
                tones = new Tone[]{new Tone(1400, 330), new Tone(1050, 190)}; break;
            default: return;
        }
        for (Tone tone : tones) {
            playTone(tone.frequency, tone.durationMs);
            Thread.sleep(choice == 2 ? 45 : 70);
        }
    }

    private static void playTone(double frequency, int durationMs) throws Exception {
        int count = (int) (SAMPLE_RATE * durationMs / 1000.0);
        byte[] pcm = new byte[count * 2];
        for (int i = 0; i < count; i++) {
            double t = i / SAMPLE_RATE;
            double edge = Math.min(1.0, Math.min(i / (SAMPLE_RATE * 0.012), (count - i) / (SAMPLE_RATE * 0.025)));
            double sample = Math.sin(2.0 * Math.PI * frequency * t) * edge * 0.68;
            short value = (short) (sample * Short.MAX_VALUE);
            pcm[i * 2] = (byte) (value & 0xff);
            pcm[i * 2 + 1] = (byte) ((value >>> 8) & 0xff);
        }
        try (AudioInputStream stream = new AudioInputStream(new ByteArrayInputStream(pcm), FORMAT, count)) {
            Clip clip = AudioSystem.getClip();
            clip.open(stream);
            clip.start();
            Thread.sleep(durationMs + 20L);
            clip.close();
        }
    }

    private static void playCustom(String path, AudioDiagnosticLogger.Session diagnostic) throws Exception {
        diagnostic.info("STAGE: validate custom path.");
        if (path == null || path.isBlank()) {
            throw new IOException("Custom WAV path is empty (null or blank).");
        }
        String cleanedPath = path.trim();
        // Windows Explorer's "Copy as path" commonly includes surrounding quotes.
        if (cleanedPath.length() >= 2 && cleanedPath.startsWith("\"") && cleanedPath.endsWith("\"")) {
            cleanedPath = cleanedPath.substring(1, cleanedPath.length() - 1);
        }
        diagnostic.info("Configured path (raw): " + path);
        diagnostic.info("Configured path (trimmed/unquoted): " + cleanedPath);
        Path resolved = Path.of(cleanedPath).toAbsolutePath().normalize();
        File file = resolved.toFile();
        diagnostic.info("Resolved absolute path: " + resolved);
        diagnostic.info("File exists=" + file.exists()
                + ", isFile=" + file.isFile()
                + ", canRead=" + file.canRead()
                + ", lengthBytes=" + (file.exists() ? file.length() : -1));
        if (!file.isFile()) throw new IOException("Custom WAV path does not point to an existing regular file: " + resolved);
        if (!file.canRead()) throw new IOException("Custom WAV file exists but is not readable: " + resolved);
        if (!file.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".wav")) {
            diagnostic.info("WARNING: selected file name does not end with .wav; playback will still be attempted by content.");
        }
        playFile(file, diagnostic);
    }

    private static void playWindowsVoice(ExtensionContext context) throws Exception {
        if (!System.getProperty("os.name", "").toLowerCase().contains("windows")) {
            throw new IOException("Windows SAPI voice is only available on Windows.");
        }
        Path wav = context.dataDirectory().resolve("game-start-voice.wav");
        Files.createDirectories(wav.getParent());
        String escaped = wav.toAbsolutePath().toString().replace("'", "''");
        String script = "$v=New-Object -ComObject SAPI.SpVoice; $s=New-Object -ComObject SAPI.SpFileStream; $s.Open('" + escaped + "',3); $v.AudioOutputStream=$s; $v.Speak('指挥官，战斗已经开始！'); $s.Close()";
        Process process = new ProcessBuilder("powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass", "-Command", script)
                .redirectErrorStream(true).start();
        int exit = process.waitFor();
        if (exit != 0 || !Files.isRegularFile(wav)) throw new IOException("Windows SAPI could not create the voice WAV (exit=" + exit + ").");
        playFile(wav.toFile());
    }

    /** Used by generated Windows SAPI speech; detailed custom-WAV diagnostics are handled above. */
    private static void playFile(File file) throws Exception {
        try (AudioInputStream input = AudioSystem.getAudioInputStream(file)) {
            Clip clip = AudioSystem.getClip();
            clip.open(input);
            clip.start();
            while (clip.isRunning()) Thread.sleep(25);
            clip.close();
        }
    }

    private static void playFile(File file, AudioDiagnosticLogger.Session diagnostic) throws Exception {
        diagnostic.info("STAGE: inspect audio file metadata.");
        AudioFileFormat fileFormat = AudioSystem.getAudioFileFormat(file);
        AudioFormat format = fileFormat.getFormat();
        diagnostic.info("Audio file type: " + fileFormat.getType());
        diagnostic.info("Audio format: " + format);
        diagnostic.info("Audio format fields: encoding=" + format.getEncoding()
                + ", sampleRate=" + format.getSampleRate()
                + ", sampleSizeBits=" + format.getSampleSizeInBits()
                + ", channels=" + format.getChannels()
                + ", frameSizeBytes=" + format.getFrameSize()
                + ", frameRate=" + format.getFrameRate()
                + ", bigEndian=" + format.isBigEndian()
                + ", properties=" + format.properties());
        diagnostic.info("Frame length: " + fileFormat.getFrameLength());
        diagnostic.logMixerDiagnostics(format);

        diagnostic.info("STAGE: open AudioInputStream.");
        try (AudioInputStream input = AudioSystem.getAudioInputStream(file)) {
            diagnostic.info("AudioInputStream opened. Stream format=" + input.getFormat()
                    + ", frameLength=" + input.getFrameLength());
            diagnostic.info("STAGE: acquire Java Sound Clip.");
            Clip clip = AudioSystem.getClip();
            diagnostic.info("Clip acquired: class=" + clip.getClass().getName()
                    + ", lineInfo=" + clip.getLineInfo());
            clip.addLineListener(event -> diagnostic.info("Clip line event: " + event.getType()
                    + ", lineInfo=" + event.getLine().getLineInfo()));
            boolean opened = false;
            try {
                diagnostic.info("STAGE: Clip.open(AudioInputStream).");
                clip.open(input);
                opened = true;
                diagnostic.info("Clip opened successfully. frameLength=" + clip.getFrameLength()
                        + ", microsecondLength=" + clip.getMicrosecondLength()
                        + ", isOpen=" + clip.isOpen());
                diagnostic.info("STAGE: Clip.start().");
                long startMillis = System.currentTimeMillis();
                clip.start();
                diagnostic.info("Clip.start() returned. isRunning=" + clip.isRunning()
                        + ", isActive=" + clip.isActive());
                long timeoutMillis = Math.max(30_000L, clip.getMicrosecondLength() / 1000L + 10_000L);
                while (clip.isRunning()) {
                    if (System.currentTimeMillis() - startMillis > timeoutMillis) {
                        throw new IOException("Clip remained running beyond timeout " + timeoutMillis + " ms.");
                    }
                    Thread.sleep(25);
                }
                diagnostic.info("Clip playback loop ended after "
                        + (System.currentTimeMillis() - startMillis) + " ms; isRunning=" + clip.isRunning());
            } finally {
                if (opened) {
                    diagnostic.info("STAGE: close Clip.");
                    clip.close();
                    diagnostic.info("Clip closed. isOpen=" + clip.isOpen());
                } else {
                    diagnostic.info("Clip was not opened; nothing to close.");
                }
            }
        }
    }

    private static final class Tone {
        final double frequency; final int durationMs;
        Tone(double frequency, int durationMs) { this.frequency = frequency; this.durationMs = durationMs; }
    }
}
