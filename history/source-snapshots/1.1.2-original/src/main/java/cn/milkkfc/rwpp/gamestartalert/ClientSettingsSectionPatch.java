package cn.milkkfc.rwpp.gamestartalert;

import io.github.rwml.api.ClassFilePatch;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Exposes registered SettingsSections with category "rwpp-client" in the
 * built-in RWPP 2.2.2 client settings page. RWPP 2.2.2's public SettingsSections
 * renderer currently appends third-party sections only to the graphics page,
 * so this patch mirrors that renderer in the client category.
 */
public final class ClientSettingsSectionPatch implements ClassFilePatch {
    private static final String TARGET = "io/github/rwpp/ui/SettingsScreen";
    private static final String METHOD_NAME = "Content$lambda$44$0$0$3$0$0$0";
    private static final String METHOD_DESC = "(Ljava/util/List;ILio/github/rwpp/config/Settings;Ljava/util/List;"
            + "Lio/github/rwpp/logic/hotkeys/HotkeyConflictReport;"
            + "Lcom/corrodinggames/rts/gameFramework/GameEngine;"
            + "Landroidx/compose/runtime/MutableState;Lio/github/rwpp/AppContext;"
            + "Lio/github/rwpp/api/config/ConfigIO;Landroidx/compose/runtime/State;"
            + "Lio/github/rwpp/ui/SettingsScreen;Landroidx/compose/runtime/MutableState;"
            + "Landroidx/compose/foundation/lazy/LazyItemScope;"
            + "Landroidx/compose/runtime/Composer;I)Lkotlin/Unit;";
    private static final String RENDER_METHOD = "$rwpp$renderClientSettingsSections";
    private static final String RENDER_DESC = "(Ljava/util/List;Landroidx/compose/runtime/Composer;)V";

    @Override
    public byte[] transform(String internalName, byte[] classfileBuffer, ClassLoader loader) {
        if (!TARGET.equals(internalName)) return classfileBuffer;

        try {
            ClassReader reader = new ClassReader(classfileBuffer);
            ClassNode node = new ClassNode(Opcodes.ASM9);
            reader.accept(node, ClassReader.EXPAND_FRAMES);

            MethodNode targetMethod = null;
            for (MethodNode method : node.methods) {
                if (METHOD_NAME.equals(method.name) && METHOD_DESC.equals(method.desc)) {
                    targetMethod = method;
                    break;
                }
            }
            if (targetMethod == null) {
                System.err.println("[GameStartAlert] RWPP 2.2.2 SettingsScreen signature not found; client settings patch skipped.");
                return classfileBuffer;
            }

            if (hasRenderCall(targetMethod)) return classfileBuffer;

            AbstractInsnNode insertionPoint = findClientCoreGroupCall(targetMethod);
            if (insertionPoint == null) {
                System.err.println("[GameStartAlert] RWPP 2.2.2 client setting group was not found; patch skipped.");
                return classfileBuffer;
            }

            addRendererMethod(node);
            InsnList call = new InsnList();
            // The 10th captured argument is State<List<SettingsSection>>;
            // the 14th is the active Compose Composer.
            call.add(new VarInsnNode(Opcodes.ALOAD, 9));
            call.add(new MethodInsnNode(
                    Opcodes.INVOKEINTERFACE,
                    "androidx/compose/runtime/State",
                    "getValue",
                    "()Ljava/lang/Object;",
                    true
            ));
            call.add(new TypeInsnNode(Opcodes.CHECKCAST, "java/util/List"));
            call.add(new VarInsnNode(Opcodes.ALOAD, 13));
            call.add(new MethodInsnNode(Opcodes.INVOKESTATIC, node.name, RENDER_METHOD, RENDER_DESC, false));
            targetMethod.instructions.insert(insertionPoint, call);

            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            byte[] transformed = writer.toByteArray();
            System.out.println("[GameStartAlert] Added rwpp-client SettingsSection rendering to RWPP 2.2.2 SettingsScreen.");
            return transformed;
        } catch (Throwable error) {
            System.err.println("[GameStartAlert] Failed to patch RWPP 2.2.2 SettingsScreen; settings UI will remain unchanged.");
            error.printStackTrace();
            return classfileBuffer;
        }
    }

    private static boolean hasRenderCall(MethodNode method) {
        for (AbstractInsnNode insn : method.instructions) {
            if (insn instanceof MethodInsnNode call
                    && call.getOpcode() == Opcodes.INVOKESTATIC
                    && call.owner.equals(TARGET)
                    && call.name.equals(RENDER_METHOD)
                    && call.desc.equals(RENDER_DESC)) {
                return true;
            }
        }
        return false;
    }

    private static AbstractInsnNode findClientCoreGroupCall(MethodNode method) {
        boolean sawClientCategoryTag = false;
        for (AbstractInsnNode insn : method.instructions) {
            if (insn instanceof LdcInsnNode ldc && "RWPP_CORE".equals(ldc.cst)) {
                sawClientCategoryTag = true;
            }
            if (sawClientCategoryTag && insn instanceof MethodInsnNode call
                    && call.getOpcode() == Opcodes.INVOKESTATIC
                    && call.owner.equals("io/github/rwpp/api/ui/aero/AeroSettingsKt")
                    && call.name.equals("AeroSettingGroup")) {
                return insn;
            }
        }
        return null;
    }

    private static void addRendererMethod(ClassNode owner) {
        for (MethodNode method : owner.methods) {
            if (method.name.equals(RENDER_METHOD) && method.desc.equals(RENDER_DESC)) return;
        }

        MethodNode method = new MethodNode(
                Opcodes.ASM9,
                Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC,
                RENDER_METHOD,
                RENDER_DESC,
                null,
                null
        );
        InsnList code = method.instructions;
        LabelNode loop = new LabelNode();
        LabelNode done = new LabelNode();

        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new MethodInsnNode(Opcodes.INVOKEINTERFACE, "java/util/List", "iterator", "()Ljava/util/Iterator;", true));
        code.add(new VarInsnNode(Opcodes.ASTORE, 2));

        code.add(loop);
        code.add(new FrameNode(Opcodes.F_APPEND, 1, new Object[]{"java/util/Iterator"}, 0, null));
        code.add(new VarInsnNode(Opcodes.ALOAD, 2));
        code.add(new MethodInsnNode(Opcodes.INVOKEINTERFACE, "java/util/Iterator", "hasNext", "()Z", true));
        code.add(new JumpInsnNode(Opcodes.IFEQ, done));

        code.add(new VarInsnNode(Opcodes.ALOAD, 2));
        code.add(new MethodInsnNode(Opcodes.INVOKEINTERFACE, "java/util/Iterator", "next", "()Ljava/lang/Object;", true));
        code.add(new TypeInsnNode(Opcodes.CHECKCAST, "io/github/rwpp/api/ui/navigation/SettingsSection"));
        code.add(new VarInsnNode(Opcodes.ASTORE, 3));

        code.add(new LdcInsnNode("rwpp-client"));
        code.add(new VarInsnNode(Opcodes.ALOAD, 3));
        code.add(new MethodInsnNode(
                Opcodes.INVOKEVIRTUAL,
                "io/github/rwpp/api/ui/navigation/SettingsSection",
                "getCategory",
                "()Ljava/lang/String;",
                false
        ));
        code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "java/lang/String", "equals", "(Ljava/lang/Object;)Z", false));
        code.add(new JumpInsnNode(Opcodes.IFEQ, loop));

        // Mirror the native SettingsSections graphics renderer: keep each
        // third-party section's Compose identity stable and invoke its content.
        code.add(new VarInsnNode(Opcodes.ALOAD, 1));
        code.add(new LdcInsnNode(114396901));
        code.add(new VarInsnNode(Opcodes.ALOAD, 3));
        code.add(new MethodInsnNode(
                Opcodes.INVOKEVIRTUAL,
                "io/github/rwpp/api/ui/navigation/SettingsSection",
                "getId",
                "()Ljava/lang/String;",
                false
        ));
        code.add(new MethodInsnNode(
                Opcodes.INVOKEINTERFACE,
                "androidx/compose/runtime/Composer",
                "startMovableGroup",
                "(ILjava/lang/Object;)V",
                true
        ));
        code.add(new VarInsnNode(Opcodes.ALOAD, 3));
        code.add(new MethodInsnNode(
                Opcodes.INVOKEVIRTUAL,
                "io/github/rwpp/api/ui/navigation/SettingsSection",
                "getContent",
                "()Lkotlin/jvm/functions/Function2;",
                false
        ));
        code.add(new VarInsnNode(Opcodes.ALOAD, 1));
        code.add(new InsnNode(Opcodes.ICONST_0));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "java/lang/Integer", "valueOf", "(I)Ljava/lang/Integer;", false));
        code.add(new MethodInsnNode(
                Opcodes.INVOKEINTERFACE,
                "kotlin/jvm/functions/Function2",
                "invoke",
                "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;",
                true
        ));
        code.add(new InsnNode(Opcodes.POP));
        code.add(new VarInsnNode(Opcodes.ALOAD, 1));
        code.add(new MethodInsnNode(
                Opcodes.INVOKEINTERFACE,
                "androidx/compose/runtime/Composer",
                "endMovableGroup",
                "()V",
                true
        ));
        code.add(new JumpInsnNode(Opcodes.GOTO, loop));

        code.add(done);
        code.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        code.add(new InsnNode(Opcodes.RETURN));
        method.maxStack = 3;
        method.maxLocals = 4;
        owner.methods.add(method);
    }
}
