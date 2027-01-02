package cn.milkkfc.rwpp.gamestartalert;

import io.github.rwml.api.ExtensionContext;
import io.github.rwpp.api.game.audio.GameSound;
import io.github.rwpp.api.game.audio.GameSoundPool;
import io.github.rwpp.api.game.audio.GameSoundPoolImpl;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

/** All alert sounds are decoded and played through the public RWPP audio API. */
final class GameStartAudio {
    private static final float VOLUME = 1.0f;
    private static final float SAMPLE_RATE = 44_100.0f;
    private static final long MAX_CUSTOM_AUDIO_BYTES = 32L * 1024L * 1024L;

    private final GameSoundPool soundPool = new GameSoundPoolImpl();
    private final Path gameDirectory;
    private final Path voiceWavPath;

    GameStartAudio(ExtensionContext context) {
        this.gameDirectory = Path.of(System.getProperty("user.dir", ".")).toAbsolutePath().normalize();
        this.voiceWavPath = context.dataDirectory().resolve("game-start-voice.wav");
    }

    void play(int choice, String customPath, ExtensionContext context, String triggerSource) {
        AudioDiagnosticLogger.Session log = AudioDiagnosticLogger.begin(
                triggerSource, choice, customPath, context);
        try {
            if (choice <= 0) {
                log.info("Selected sound is disabled; no sound was requested.");
                return;
            }

            GameSound sound;
            if (choice == 6) {
                log.info("Loading prepared Windows SAPI voice WAV through GameSoundPool.");
                if (!Files.isRegularFile(voiceWavPath)) {
                    throw new IOException("Windows SAPI voice WAV is not ready yet: " + voiceWavPath);
                }
                byte[] bytes = readLimited(voiceWavPath, MAX_CUSTOM_AUDIO_BYTES);
                String key = "gamestartalert:sapi:" + sha256(bytes);
                sound = soundPool.newSound(new ByteArrayInputStream(bytes), key);
                log.info("SAPI WAV path=" + voiceWavPath + ", bytes=" + bytes.length + ", cacheKey=" + key);
            } else if (choice == 7 || choice == 8) {
                Path resolved = resolveCustomPath(customPath);
                log.info("Configured path (raw): " + (customPath == null ? "<null>" : customPath));
                log.info("Resolved absolute path: " + resolved);
                File file = resolved.toFile();
                log.info("File exists=" + file.exists() + ", isFile=" + file.isFile()
                        + ", canRead=" + file.canRead() + ", lengthBytes=" + file.length());
                validateOgg(file);
                byte[] bytes = readLimited(resolved, MAX_CUSTOM_AUDIO_BYTES);
                String key = "gamestartalert:custom-ogg:" + sha256(bytes);
                log.info("Loading custom OGG through GameSoundPool; bytes=" + bytes.length + ", cacheKey=" + key);
                sound = soundPool.newSound(new ByteArrayInputStream(bytes), key);
            } else {
                byte[] wav = buildToneWav(choice);
                String key = "gamestartalert:builtin:" + choice;
                log.info("Loading built-in PCM WAV through GameSoundPool; bytes=" + wav.length + ", cacheKey=" + key);
                sound = soundPool.newSound(new ByteArrayInputStream(wav), key);
            }

            log.info("Calling GameSound.play(volume=" + VOLUME + ").");
            sound.play(VOLUME);
            log.success("GameSoundPool loaded the selected audio and GameSound.play returned successfully.");
        } catch (Throwable error) {
            log.failure("RWPP audio playback failed", error);
            try {
                context.log("GameStartAlert 1.2.5: RWPP audio playback failed (choice=" + choice + ").", error);
            } catch (Throwable ignored) {}
        } finally {
            log.finish();
        }
    }

    private Path resolveCustomPath(String rawPath) throws IOException {
        String normalized = rawPath == null ? "" : rawPath.trim();
        if (normalized.length() >= 2 && normalized.startsWith("\"") && normalized.endsWith("\"")) {
            normalized = normalized.substring(1, normalized.length() - 1).trim();
        }
        if (normalized.isEmpty()) throw new IOException("Custom OGG path is empty.");
        Path path;
        try {
            path = Path.of(normalized);
        } catch (Throwable error) {
            throw new IOException("The configured OGG path is invalid: " + normalized, error);
        }
        return (path.isAbsolute() ? path : gameDirectory.resolve(path)).toAbsolutePath().normalize();
    }

    static void validateOgg(File file) throws IOException {
        if (file == null || !file.isFile() || !file.canRead()) {
            throw new IOException("The selected OGG file does not exist or cannot be read.");
        }
        if (!file.getName().toLowerCase(Locale.ROOT).endsWith(".ogg")) {
            throw new IOException("The selected file must have the .ogg extension.");
        }
        if (file.length() < 64L || file.length() > MAX_CUSTOM_AUDIO_BYTES) {
            throw new IOException("The OGG file size is outside the supported range (64 bytes to 32 MiB).");
        }
        byte[] header = new byte[4];
        try (var input = Files.newInputStream(file.toPath())) {
            int read = input.read(header);
            if (read != 4 || header[0] != 'O' || header[1] != 'g' || header[2] != 'g' || header[3] != 'S') {
                throw new IOException("The file does not begin with the OggS container signature.");
            }
        }
    }

    private static byte[] readLimited(Path file, long maxBytes) throws IOException {
        long size = Files.size(file);
        if (size <= 0 || size > maxBytes) {
            throw new IOException("Audio file size is invalid or exceeds the limit: " + size + " bytes.");
        }
        return Files.readAllBytes(file);
    }

    private static String sha256(byte[] bytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            StringBuilder result = new StringBuilder(digest.length * 2);
            for (byte value : digest) result.append(String.format(Locale.ROOT, "%02x", value & 0xff));
            return result.toString();
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime.", impossible);
        }
    }

    private static byte[] buildToneWav(int choice) throws IOException {
        Tone[] tones = switch (choice) {
            case 1 -> new Tone[]{new Tone(880, 150), new Tone(1175, 210)};
            case 2 -> new Tone[]{new Tone(520, 110), new Tone(740, 110), new Tone(980, 160), new Tone(1320, 210)};
            case 3 -> new Tone[]{new Tone(1050, 90), new Tone(720, 90), new Tone(1050, 170)};
            case 4 -> new Tone[]{new Tone(660, 260), new Tone(880, 260), new Tone(660, 260), new Tone(880, 360)};
            case 5 -> new Tone[]{new Tone(1400, 330), new Tone(1050, 190)};
            default -> throw new IOException("Unknown built-in sound option: " + choice);
        };

        ByteArrayOutputStream pcm = new ByteArrayOutputStream();
        for (int t = 0; t < tones.length; t++) {
            Tone tone = tones[t];
            appendTone(pcm, tone.frequency, tone.durationMs);
            if (t + 1 < tones.length) appendSilence(pcm, choice == 2 ? 45 : 70);
        }
        byte[] data = pcm.toByteArray();
        ByteArrayOutputStream wav = new ByteArrayOutputStream(44 + data.length);
        writeAscii(wav, "RIFF");
        writeIntLE(wav, 36 + data.length);
        writeAscii(wav, "WAVE");
        writeAscii(wav, "fmt ");
        writeIntLE(wav, 16);
        writeShortLE(wav, 1); // PCM
        writeShortLE(wav, 1); // mono
        writeIntLE(wav, (int) SAMPLE_RATE);
        writeIntLE(wav, (int) SAMPLE_RATE * 2);
        writeShortLE(wav, 2);
        writeShortLE(wav, 16);
        writeAscii(wav, "data");
        writeIntLE(wav, data.length);
        wav.write(data);
        return wav.toByteArray();
    }

    private static void appendTone(OutputStream output, double frequency, int durationMs) throws IOException {
        int sampleCount = (int) (SAMPLE_RATE * durationMs / 1000.0);
        ByteBuffer samples = ByteBuffer.allocate(sampleCount * 2).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < sampleCount; i++) {
            double seconds = i / SAMPLE_RATE;
            double fadeIn = Math.min(1.0, i / (SAMPLE_RATE * 0.012));
            double fadeOut = Math.min(1.0, (sampleCount - i) / (SAMPLE_RATE * 0.025));
            double envelope = Math.max(0.0, Math.min(fadeIn, fadeOut));
            double sample = Math.sin(2.0 * Math.PI * frequency * seconds) * envelope * 0.68;
            samples.putShort((short) (sample * Short.MAX_VALUE));
        }
        output.write(samples.array());
    }

    private static void appendSilence(OutputStream output, int durationMs) throws IOException {
        int sampleCount = (int) (SAMPLE_RATE * durationMs / 1000.0);
        output.write(new byte[sampleCount * 2]);
    }

    private static void writeAscii(OutputStream output, String value) throws IOException {
        output.write(value.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
    }

    private static void writeIntLE(OutputStream output, int value) throws IOException {
        output.write(value & 0xff);
        output.write((value >>> 8) & 0xff);
        output.write((value >>> 16) & 0xff);
        output.write((value >>> 24) & 0xff);
    }

    private static void writeShortLE(OutputStream output, int value) throws IOException {
        output.write(value & 0xff);
        output.write((value >>> 8) & 0xff);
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
