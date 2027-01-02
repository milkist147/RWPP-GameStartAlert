import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public final class VerifyToneWav {
    private static int u16(byte[] data, int offset) {
        return ByteBuffer.wrap(data, offset, 2).order(ByteOrder.LITTLE_ENDIAN).getShort() & 0xffff;
    }
    private static int i32(byte[] data, int offset) {
        return ByteBuffer.wrap(data, offset, 4).order(ByteOrder.LITTLE_ENDIAN).getInt();
    }
    private static String ascii(byte[] data, int offset, int length) {
        return new String(data, offset, length, java.nio.charset.StandardCharsets.US_ASCII);
    }
    public static void main(String[] args) throws Exception {
        Class<?> audio = Class.forName("cn.milkkfc.rwpp.gamestartalert.GameStartAudio");
        Method build = audio.getDeclaredMethod("buildToneWav", int.class);
        build.setAccessible(true);
        for (int option = 1; option <= 5; option++) {
            byte[] wav = (byte[]) build.invoke(null, option);
            if (!"RIFF".equals(ascii(wav, 0, 4)) || !"WAVE".equals(ascii(wav, 8, 4)))
                throw new AssertionError("Invalid RIFF/WAVE signature for option " + option);
            if (!"fmt ".equals(ascii(wav, 12, 4)) || !"data".equals(ascii(wav, 36, 4)))
                throw new AssertionError("Invalid WAV chunks for option " + option);
            if (u16(wav, 20) != 1 || u16(wav, 22) != 1 || i32(wav, 24) != 44100 || u16(wav, 34) != 16)
                throw new AssertionError("Unexpected PCM format for option " + option);
            if (i32(wav, 40) != wav.length - 44 || i32(wav, 4) != wav.length - 8)
                throw new AssertionError("Invalid WAV length for option " + option);
            System.out.println("PASS: built-in WAV option " + option + " (" + wav.length + " bytes)");
        }
    }
}
