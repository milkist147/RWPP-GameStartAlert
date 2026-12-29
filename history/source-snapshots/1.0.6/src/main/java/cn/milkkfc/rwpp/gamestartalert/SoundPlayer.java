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

    static void play(int choice, String customPath, ExtensionContext context) {
        if (choice <= 0) return;
        Thread thread = new Thread(() -> {
            try {
                if (choice == 6) {
                    playWindowsVoice(context);
                } else if (choice == 7) {
                    playCustom(customPath);
                } else {
                    playSynth(choice);
                }
            } catch (Throwable t) {
                context.log("GameStartAlert: sound playback failed (choice=" + choice + ").", t);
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

    private static void playCustom(String path) throws Exception {
        if (path == null || path.isBlank()) throw new IOException("Custom WAV path is empty.");
        File file = Path.of(path.trim()).toFile();
        if (!file.isFile()) throw new IOException("Custom WAV not found: " + file);
        playFile(file);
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

    private static void playFile(File file) throws Exception {
        try (AudioInputStream input = AudioSystem.getAudioInputStream(file)) {
            Clip clip = AudioSystem.getClip();
            clip.open(input);
            clip.start();
            while (clip.isRunning()) Thread.sleep(25);
            clip.close();
        }
    }

    private static final class Tone {
        final double frequency; final int durationMs;
        Tone(double frequency, int durationMs) { this.frequency = frequency; this.durationMs = durationMs; }
    }
}
