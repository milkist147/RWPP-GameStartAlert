package cn.milkkfc.rwpp.gamestartalert;

import com.corrodinggames.rts.java.audio.lwjgl.OggInputStream;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Plays custom OGG/Vorbis alerts through the game's own OGG decoder.
 *
 * The Java Sound OGG reader only exposes the compressed VORBISENC stream.
 * Passing that stream directly to Clip.open() is invalid. This class instead
 * uses the same OggInputStream implementation that the game uses for OGG
 * audio assets, collects the complete decoded 16-bit PCM stream, and only
 * then hands that PCM data to Java Sound Clip.
 */
final class OggPcmPlayback {
    private static final int PCM_BITS = 16;
    private static final int READ_BUFFER_SIZE = 8192;
    private static final int MAX_ZERO_READS = 100_000;
    private static final long MAX_DECODED_BYTES = 64L * 1024L * 1024L;

    private OggPcmPlayback() {
    }

    static void play(File file, AudioDiagnosticLogger.Session log) throws Exception {
        if (file == null || !file.isFile() || !file.canRead()) {
            throw new IOException("Custom OGG file is missing or unreadable: " + file);
        }

        AudioFileFormat fileFormat = AudioSystem.getAudioFileFormat(file);
        log.info("Audio file type: " + fileFormat.getType());
        log.info("Compressed audio format (Java Sound metadata): " + fileFormat.getFormat());
        if (!"OGG".equalsIgnoreCase(fileFormat.getType().toString())) {
            throw new UnsupportedAudioFileException(
                    "Selected file is not recognized as an OGG audio file: " + fileFormat.getType());
        }

        byte[] pcmBytes;
        float sampleRate;
        int channels;
        int decoderReportedLength;

        log.info("STAGE: decode OGG with the game's native OggInputStream.");
        log.info("Native OGG decoder class: " + OggInputStream.class.getName());
        try (InputStream fileInput = new BufferedInputStream(new FileInputStream(file))) {
            OggInputStream decoder = new OggInputStream(fileInput);
            try {
                sampleRate = decoder.getSampleRate();
                channels = decoder.getChannels();
                decoderReportedLength = decoder.getLength();
                log.info("Native decoder source format: sampleRate=" + sampleRate
                        + ", channels=" + channels
                        + ", decoderLengthField=" + decoderReportedLength);

                if (sampleRate <= 0.0f || channels < 1 || channels > 2) {
                    throw new UnsupportedAudioFileException(
                            "Unsupported OGG stream properties: sampleRate=" + sampleRate
                                    + ", channels=" + channels + ". Mono or stereo is required.");
                }

                try (ByteArrayOutputStream decoded = new ByteArrayOutputStream()) {
                    byte[] buffer = new byte[READ_BUFFER_SIZE];
                    long total = 0L;
                    int zeroReads = 0;
                    while (true) {
                        int count = decoder.read(buffer);
                        if (count < 0) {
                            break;
                        }
                        if (count == 0) {
                            if (decoder.atEnd()) {
                                break;
                            }
                            if (++zeroReads > MAX_ZERO_READS) {
                                throw new IOException("The game's OGG decoder stopped producing PCM data.");
                            }
                            Thread.yield();
                            continue;
                        }
                        zeroReads = 0;
                        total += count;
                        if (total > MAX_DECODED_BYTES) {
                            throw new IOException("Decoded OGG audio exceeds the safety limit of "
                                    + MAX_DECODED_BYTES + " bytes.");
                        }
                        decoded.write(buffer, 0, count);
                    }
                    pcmBytes = decoded.toByteArray();
                    log.info("Native OGG decode completed: decodedPcmBytes=" + pcmBytes.length
                            + ", decoderAtEnd=" + decoder.atEnd());
                }
            } finally {
                decoder.close();
            }
        }

        int frameSize = channels * (PCM_BITS / 8);
        if (pcmBytes.length == 0) {
            throw new IOException("The game's OGG decoder returned no PCM audio data.");
        }
        if (pcmBytes.length % frameSize != 0) {
            throw new IOException("Decoded PCM data is not frame-aligned: byteCount=" + pcmBytes.length
                    + ", frameSize=" + frameSize);
        }

        long frameLength = pcmBytes.length / frameSize;
        AudioFormat pcmFormat = new AudioFormat(
                AudioFormat.Encoding.PCM_SIGNED,
                sampleRate,
                PCM_BITS,
                channels,
                frameSize,
                sampleRate,
                false
        );
        log.info("Decoded audio format: " + pcmFormat);
        log.info("Decoded PCM frame count: " + frameLength);
        log.info("Decoded PCM duration (ms): " + (frameLength * 1000.0 / sampleRate));

        boolean lineSupported = AudioSystem.isLineSupported(new DataLine.Info(Clip.class, pcmFormat));
        log.info("AudioSystem.isLineSupported(Clip, decodedPcmFormat)=" + lineSupported);
        log.logMixerDiagnostics(pcmFormat);

        try (AudioInputStream pcmStream = new AudioInputStream(
                new ByteArrayInputStream(pcmBytes), pcmFormat, frameLength)) {
            Clip clip = null;
            boolean clipOpened = false;
            try {
                log.info("STAGE: acquire Java Sound Clip for decoded PCM.");
                clip = AudioSystem.getClip();
                log.info("Clip acquired: class=" + clip.getClass().getName()
                        + ", lineInfo=" + clip.getLineInfo());
                ClipPlaybackWaiter playbackWaiter = new ClipPlaybackWaiter(log::info);
                clip.addLineListener(playbackWaiter);

                log.info("STAGE: Clip.open(decoded PCM AudioInputStream).");
                clip.open(pcmStream);
                clipOpened = true;
                log.info("Clip opened successfully: frameLength=" + clip.getFrameLength()
                        + ", durationUs=" + clip.getMicrosecondLength()
                        + ", isOpen=" + clip.isOpen());

                playbackWaiter.startAndWait(clip);
            } finally {
                if (clip != null) {
                    if (clipOpened) {
                        log.info("STAGE: close PCM Clip after playback completion or error.");
                    }
                    try {
                        clip.close();
                        log.info("Clip closed; isOpen=" + clip.isOpen());
                    } catch (Throwable closeError) {
                        log.info("WARNING: could not close Clip cleanly: " + closeError);
                    }
                }
            }
        }
        log.info("OGG Vorbis was fully decoded to PCM before Clip playback.");
    }
}
