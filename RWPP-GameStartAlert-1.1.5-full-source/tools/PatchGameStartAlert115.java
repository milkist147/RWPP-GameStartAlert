import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;

/** Builds 1.1.5 from the complete 1.1.4 OGG-capable extension JAR. */
public final class PatchGameStartAlert115 {
    private static final String SOUND_PLAYER = "cn/milkkfc/rwpp/gamestartalert/SoundPlayer";
    private static final String HELPER = "cn/milkkfc/rwpp/gamestartalert/OggPcmPlayback";
    private static final String WAIT_HELPER = "cn/milkkfc/rwpp/gamestartalert/ClipPlaybackWaiter";
    private static final String SESSION_DESC =
            "Lcn/milkkfc/rwpp/gamestartalert/AudioDiagnosticLogger$Session;";
    private static final String METHOD_DESC = "(Ljava/io/File;" + SESSION_DESC + ")V";
    private static final String HELPER_ENTRY = HELPER + ".class";
    private static final String WAIT_HELPER_ENTRY = WAIT_HELPER + ".class";
    private static final String OLD_VERSION = "1.1.4";
    private static final String NEW_VERSION = "1.1.5";

    private PatchGameStartAlert115() {
    }

    private static String updateVersion(String value) {
        return value == null ? null : value.replace(OLD_VERSION, NEW_VERSION);
    }

    private static byte[] patchClass(byte[] input, String entryName) throws IOException {
        ClassReader reader = new ClassReader(input);
        ClassNode node = new ClassNode(Opcodes.ASM9);
        reader.accept(node, 0);

        for (FieldNode field : node.fields) {
            if (field.value instanceof String value) {
                field.value = updateVersion(value);
            }
        }

        boolean replacedPlaybackMethod = false;
        for (MethodNode method : node.methods) {
            for (AbstractInsnNode instruction = method.instructions.getFirst();
                 instruction != null; instruction = instruction.getNext()) {
                if (instruction instanceof LdcInsnNode ldc && ldc.cst instanceof String value) {
                    ldc.cst = updateVersion(value);
                } else if (instruction instanceof InvokeDynamicInsnNode indy) {
                    for (int i = 0; i < indy.bsmArgs.length; i++) {
                        if (indy.bsmArgs[i] instanceof String value) {
                            indy.bsmArgs[i] = updateVersion(value);
                        }
                    }
                }
            }

            if (node.name.equals(SOUND_PLAYER)
                    && method.name.equals("playFile")
                    && method.desc.equals(METHOD_DESC)) {
                method.instructions.clear();
                method.tryCatchBlocks.clear();
                method.localVariables = null;
                InsnList replacement = new InsnList();
                replacement.add(new VarInsnNode(Opcodes.ALOAD, 0));
                replacement.add(new VarInsnNode(Opcodes.ALOAD, 1));
                replacement.add(new MethodInsnNode(
                        Opcodes.INVOKESTATIC, HELPER, "play", METHOD_DESC, false));
                replacement.add(new InsnNode(Opcodes.RETURN));
                method.instructions.add(replacement);
                method.maxStack = 2;
                method.maxLocals = 2;
                replacedPlaybackMethod = true;
            }
        }

        if (node.name.equals(SOUND_PLAYER) && !replacedPlaybackMethod) {
            throw new IOException("Could not locate SoundPlayer.playFile(File, Session) in " + entryName);
        }
        ClassWriter writer = new ClassWriter(reader, 0);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static byte[] readAll(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        input.transferTo(output);
        return output.toByteArray();
    }

    private static byte[] patchTextResource(byte[] bytes) {
        String text = new String(bytes, StandardCharsets.UTF_8)
                .replace("version=" + OLD_VERSION, "version=" + NEW_VERSION)
                .replace(OLD_VERSION + " 游戏开始提醒", NEW_VERSION + " 游戏开始提醒")
                .replace("自定义 OGG PCM 解码与播放诊断日志",
                        "自定义 OGG PCM 解码与事件驱动播放诊断日志");
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static void addClass(JarOutputStream output, Set<String> entries,
                                 Path classesDir, String entry) throws IOException {
        if (!entries.add(entry)) {
            throw new IOException("Duplicate class entry while writing output: " + entry);
        }
        Path classFile = classesDir.resolve(entry);
        if (!Files.isRegularFile(classFile)) {
            throw new IOException("Compiled class not found: " + classFile);
        }
        output.putNextEntry(new JarEntry(entry));
        output.write(Files.readAllBytes(classFile));
        output.closeEntry();
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 3) {
            throw new IllegalArgumentException("Usage: PatchGameStartAlert115 <base-1.1.4.jar> "
                    + "<compiled-classes-dir> <output-1.1.5.jar>");
        }
        Path baseJar = Path.of(args[0]);
        Path classesDir = Path.of(args[1]);
        Path outputJar = Path.of(args[2]);
        if (!Files.isRegularFile(baseJar)) {
            throw new IOException("Base extension JAR not found: " + baseJar);
        }
        Files.createDirectories(outputJar.toAbsolutePath().getParent());

        Set<String> writtenEntries = new HashSet<>();
        boolean soundPlayerPatched = false;
        boolean metadataUpdated = false;
        try (JarFile input = new JarFile(baseJar.toFile());
             JarOutputStream output = new JarOutputStream(Files.newOutputStream(outputJar))) {
            var entries = input.entries();
            while (entries.hasMoreElements()) {
                JarEntry oldEntry = entries.nextElement();
                String name = oldEntry.getName();
                // Replace helper classes with the newly compiled versions.
                if (name.equals(HELPER_ENTRY) || name.equals(WAIT_HELPER_ENTRY)) {
                    continue;
                }
                byte[] bytes;
                try (InputStream stream = input.getInputStream(oldEntry)) {
                    bytes = readAll(stream);
                }
                if (name.endsWith(".class")) {
                    bytes = patchClass(bytes, name);
                    if (name.equals(SOUND_PLAYER + ".class")) soundPlayerPatched = true;
                } else if (name.equals("META-INF/extension.properties")) {
                    bytes = patchTextResource(bytes);
                    metadataUpdated = true;
                }
                if (!writtenEntries.add(name)) {
                    throw new IOException("Duplicate entry in base JAR: " + name);
                }
                JarEntry newEntry = new JarEntry(name);
                if (oldEntry.getTime() >= 0) newEntry.setTime(oldEntry.getTime());
                output.putNextEntry(newEntry);
                output.write(bytes);
                output.closeEntry();
            }
            if (!soundPlayerPatched) throw new IOException("SoundPlayer.class was not found in base JAR.");
            if (!metadataUpdated) throw new IOException("META-INF/extension.properties was not found in base JAR.");
            addClass(output, writtenEntries, classesDir, HELPER_ENTRY);
            addClass(output, writtenEntries, classesDir, WAIT_HELPER_ENTRY);
        }
        System.out.println("Created: " + outputJar.toAbsolutePath());
        System.out.println("Entries written: " + writtenEntries.size());
        System.out.println("Patched SoundPlayer.playFile(File, Session)");
        System.out.println("Added native OGG PCM decoder and event-driven Clip waiter");
        System.out.println("Version: " + NEW_VERSION);
    }
}
