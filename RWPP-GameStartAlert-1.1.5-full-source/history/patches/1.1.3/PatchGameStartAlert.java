import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

public final class PatchGameStartAlert {
    private static String rewrite(String value) {
        if (value == null) return null;
        return value
                .replace("1.1.2", "1.1.3")
                .replace(".WAV", ".OGG")
                .replace(".wav", ".ogg")
                .replace("WAV", "OGG")
                .replace("wav", "ogg");
    }

    private static void patchClass(Path path) throws IOException {
        byte[] input = Files.readAllBytes(path);
        ClassReader reader = new ClassReader(input);
        ClassNode node = new ClassNode(Opcodes.ASM9);
        reader.accept(node, 0);

        for (FieldNode field : node.fields) {
            if (field.value instanceof String s) field.value = rewrite(s);
        }

        boolean patchedOggType = false;
        for (MethodNode method : node.methods) {
            for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof LdcInsnNode ldc && ldc.cst instanceof String s) {
                    ldc.cst = rewrite(s);
                } else if (insn instanceof InvokeDynamicInsnNode indy) {
                    for (int i = 0; i < indy.bsmArgs.length; i++) {
                        if (indy.bsmArgs[i] instanceof String s) indy.bsmArgs[i] = rewrite(s);
                    }
                }

                // The 1.1.2 WAV validator checks AudioFileFormat.Type.WAVE.
                // Switch only this check to the Vorbis SPI's OGG file type.
                if (method.name.equals("validateWaveFile") && insn instanceof FieldInsnNode field
                        && field.getOpcode() == Opcodes.GETSTATIC
                        && field.owner.equals("javax/sound/sampled/AudioFileFormat$Type")
                        && field.name.equals("WAVE")) {
                    field.owner = "javazoom/spi/vorbis/sampled/file/VorbisFileFormatType";
                    field.name = "OGG";
                    patchedOggType = true;
                }
            }
        }

        if (node.name.equals("cn/milkkfc/rwpp/gamestartalert/GameStartAlertExtension") && !patchedOggType) {
            throw new IOException("Could not locate WAV-to-OGG validation field in " + path);
        }

        ClassWriter writer = new ClassWriter(reader, 0);
        node.accept(writer);
        Files.write(path, writer.toByteArray());
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        int count = 0;
        try (var paths = Files.walk(root)) {
            for (Path path : paths.filter(p -> p.toString().endsWith(".class")).toList()) {
                patchClass(path);
                count++;
            }
        }
        System.out.println("Patched class files: " + count);
    }
}
