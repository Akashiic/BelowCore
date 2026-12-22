package com.akashiic.bellow.core.limits;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.launchwrapper.IClassTransformer;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

import cpw.mods.fml.relauncher.FMLLaunchHandler;
import cpw.mods.fml.relauncher.Side;

/**
 * Makes other mods use the real floor and ceiling of the world where their code says 0 and 256.
 * <p>
 * Every place is listed by hand in {@code height_limits.txt} (see {@link HeightLimitTable}); nothing is guessed. The
 * listed number moves by the floor of the world ({@code 0} in a vanilla world) or by the extra height above 256, so a
 * world without extra layers runs exactly the original code. A method that does not look as listed is left untouched
 * and reported once in the log. {@code -Dbellow.heightLimits=false} turns all of it off.
 */
public class HeightLimitTransformer implements IClassTransformer {

    private static final Logger LOG = LogManager.getLogger("AkashicBellow");
    private static final String NO_METHOD = "method not found";
    private static final String LIMITS = "com/akashiic/bellow/compat/HeightLimits";

    /** Lines that did not fit the installed version of the mod, for the self test. */
    public static final List<String> PROBLEMS = Collections.synchronizedList(new ArrayList<>());

    private final Map<String, List<HeightLimitTable.Entry>> table;

    public HeightLimitTransformer() {
        this(readTable());
    }

    HeightLimitTransformer(Map<String, List<HeightLimitTable.Entry>> table) {
        this.table = table;
    }

    private static Map<String, List<HeightLimitTable.Entry>> readTable() {
        if ("false".equals(System.getProperty("bellow.heightLimits"))) return Collections.emptyMap();
        try (InputStream in = HeightLimitTransformer.class.getResourceAsStream("/height_limits.txt")) {
            return HeightLimitTable.load(in);
        } catch (Exception e) {
            LOG.error("Could not read height_limits.txt; other mods keep their Y 0..255 limits", e);
            return Collections.emptyMap();
        }
    }

    /** Names of the classes in the table, for the self test. */
    public static Set<String> classes() {
        return readTable().keySet();
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null) return null;
        List<HeightLimitTable.Entry> entries = table.get(transformedName);
        if (entries == null) return bytes;
        try {
            ClassNode node = new ClassNode();
            new ClassReader(bytes).accept(node, 0);
            int patched = 0;
            for (HeightLimitTable.Entry entry : entries) {
                String problem = apply(node, entry);
                if (problem == null) patched++;
                else if (problem == NO_METHOD && FMLLaunchHandler.side() == Side.SERVER) {
                    // Forge has already taken the client-only methods out of the class
                    LOG.debug("{} is not on this side", entry);
                } else {
                    PROBLEMS.add(entry + ": " + problem);
                    LOG.warn("Height limits of {} not changed: {}", entry, problem);
                }
            }
            if (patched == 0) return bytes;
            // Only straight-line code is added, so the stack map frames of the class stay valid.
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            LOG.debug("World height limits applied to {} ({} methods)", transformedName, patched);
            return writer.toByteArray();
        } catch (Exception e) {
            PROBLEMS.add(transformedName + ": " + e);
            LOG.error("Could not apply the world height limits to " + transformedName, e);
            return bytes;
        }
    }

    /** Applies one line of the table to the class: all of it or, with the reason returned, nothing. */
    static String apply(ClassNode node, HeightLimitTable.Entry entry) {
        MethodNode method = null;
        for (MethodNode m : node.methods) {
            if (m.name.equals(entry.name) && m.desc.equals(entry.desc)) method = m;
        }
        if (method == null) return NO_METHOD;
        Map<AbstractInsnNode, HeightLimitTable.Shift> sites = new IdentityHashMap<>();
        for (HeightLimitTable.Edit edit : entry.edits) {
            List<AbstractInsnNode> found = sites(method, edit.site);
            if (found.size() != edit.count) {
                return "expected " + edit.count + " of '" + edit.site + "', found " + found.size();
            }
            sites.put(found.get(edit.index), edit.shift);
        }
        for (Map.Entry<AbstractInsnNode, HeightLimitTable.Shift> site : sites.entrySet()) {
            AbstractInsnNode insn = site.getKey();
            InsnList shift = amount(node, method, entry.world, site.getValue());
            if (insn instanceof JumpInsnNode) {
                // "y > 0" becomes "y > floor": IFEQ..IFLE and IF_ICMPEQ..IF_ICMPLE are in the same order
                method.instructions.insertBefore(insn, shift);
                ((JumpInsnNode) insn).setOpcode(insn.getOpcode() - Opcodes.IFEQ + Opcodes.IF_ICMPEQ);
            } else {
                Object constant = constant(insn);
                if (constant instanceof Double) {
                    shift.add(new InsnNode(Opcodes.I2D));
                    shift.add(new InsnNode(Opcodes.DADD));
                } else if (constant instanceof Float) {
                    shift.add(new InsnNode(Opcodes.I2F));
                    shift.add(new InsnNode(Opcodes.FADD));
                } else {
                    shift.add(new InsnNode(Opcodes.IADD));
                }
                method.instructions.insert(insn, shift);
            }
        }
        return null;
    }

    /** The places of a method that match a site of the table, in code order. */
    static List<AbstractInsnNode> sites(MethodNode method, String site) {
        List<AbstractInsnNode> found = new ArrayList<>();
        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (site.equals(siteOf(insn))) found.add(insn);
        }
        return found;
    }

    static String siteOf(AbstractInsnNode insn) {
        int op = insn.getOpcode();
        if (op >= Opcodes.IFEQ && op <= Opcodes.IFLE) {
            AbstractInsnNode before = insn.getPrevious();
            while (before != null && before.getOpcode() < 0) before = before.getPrevious();
            // the second half of a long, float or double comparison
            if (before != null && before.getOpcode() >= Opcodes.LCMP && before.getOpcode() <= Opcodes.DCMPG)
                return null;
            return op <= Opcodes.IFNE ? "e" : "z";
        }
        if (insn instanceof MethodInsnNode) {
            MethodInsnNode call = (MethodInsnNode) insn;
            if (!call.desc.equals("()I")) return null;
            switch (call.name) {
                case "func_72800_K":
                case "func_72940_L":
                case "getHeight":
                case "getActualHeight":
                    return "h";
                default:
                    return null;
            }
        }
        if (op == Opcodes.ILOAD) return "i" + ((VarInsnNode) insn).var;
        if (op == Opcodes.GETFIELD || op == Opcodes.GETSTATIC) {
            FieldInsnNode field = (FieldInsnNode) insn;
            return field.desc.equals("I") ? "f." + field.name : null;
        }
        Object constant = constant(insn);
        return constant == null ? null : constant instanceof Float ? constant + "f" : constant.toString();
    }

    private static Object constant(AbstractInsnNode insn) {
        int op = insn.getOpcode();
        if (op >= Opcodes.ICONST_M1 && op <= Opcodes.ICONST_5) return op - Opcodes.ICONST_0;
        if (op >= Opcodes.FCONST_0 && op <= Opcodes.FCONST_2) return (float) (op - Opcodes.FCONST_0);
        if (op == Opcodes.DCONST_0 || op == Opcodes.DCONST_1) return (double) (op - Opcodes.DCONST_0);
        if (op == Opcodes.BIPUSH || op == Opcodes.SIPUSH) return ((IntInsnNode) insn).operand;
        if (op == Opcodes.LDC) {
            Object value = ((LdcInsnNode) insn).cst;
            if (value instanceof Integer || value instanceof Float || value instanceof Double) return value;
        }
        return null;
    }

    /** Pushes the int a listed place moves by. */
    private static InsnList amount(ClassNode node, MethodNode method, String path, HeightLimitTable.Shift shift) {
        InsnList list = new InsnList();
        if (path.equals("any")) {
            list.add(new LdcInsnNode(shift.widest));
            return list;
        }
        String type = node.name;
        int end = path.indexOf('.');
        String root = end < 0 ? path : path.substring(0, end);
        int slot = 0;
        if (!root.equals("this")) {
            slot = Integer.parseInt(root.substring(1));
            int at = (method.access & Opcodes.ACC_STATIC) != 0 ? 0 : 1;
            for (Type argument : Type.getArgumentTypes(method.desc)) {
                if (at == slot) type = argument.getInternalName();
                at += argument.getSize();
            }
        }
        list.add(new VarInsnNode(Opcodes.ALOAD, slot));
        while (end >= 0) {
            int colon = path.indexOf(':', end);
            int close = path.indexOf(';', colon);
            String desc = path.substring(colon + 1, close + 1);
            list.add(new FieldInsnNode(Opcodes.GETFIELD, type, path.substring(end + 1, colon), desc));
            type = desc.substring(1, desc.length() - 1);
            end = path.indexOf('.', close);
        }
        list.add(new MethodInsnNode(Opcodes.INVOKESTATIC, LIMITS, shift.method, "(Ljava/lang/Object;)I", false));
        return list;
    }
}
