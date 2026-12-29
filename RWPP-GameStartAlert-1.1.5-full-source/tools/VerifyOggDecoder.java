import com.corrodinggames.rts.java.audio.lwjgl.OggInputStream;

import java.io.BufferedInputStream;
import java.io.FileInputStream;
import java.io.InputStream;

/** Small offline smoke test for the same game-native Vorbis decoder used by 1.1.4. */
public final class VerifyOggDecoder {
    private VerifyOggDecoder() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 1) {
            throw new IllegalArgumentException("Usage: VerifyOggDecoder <audio.ogg>");
        }

        try (InputStream file = new BufferedInputStream(new FileInputStream(args[0]))) {
            OggInputStream decoder = new OggInputStream(file);
            try {
                int sampleRate = decoder.getSampleRate();
                int channels = decoder.getChannels();
                byte[] buffer = new byte[8192];
                long decodedBytes = 0L;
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
                        if (++zeroReads > 100_000) {
                            throw new IllegalStateException("Decoder stopped producing PCM data.");
                        }
                        Thread.yield();
                        continue;
                    }
                    zeroReads = 0;
                    decodedBytes += count;
                }

                int frameSize = channels * 2;
                if (sampleRate <= 0 || channels < 1 || channels > 2 || decodedBytes == 0
                        || decodedBytes % frameSize != 0) {
                    throw new IllegalStateException("Invalid decoded PCM result: rate=" + sampleRate
                            + ", channels=" + channels + ", bytes=" + decodedBytes);
                }

                System.out.println("OGG/Vorbis decode: PASS");
                System.out.println("Sample rate: " + sampleRate + " Hz");
                System.out.println("Channels: " + channels);
                System.out.println("PCM format: signed 16-bit little-endian");
                System.out.println("Decoded bytes: " + decodedBytes);
                System.out.println("Decoded frames: " + (decodedBytes / frameSize));
                System.out.println("Decoder reached end: " + decoder.atEnd());
            } finally {
                decoder.close();
            }
        }
    }
}
