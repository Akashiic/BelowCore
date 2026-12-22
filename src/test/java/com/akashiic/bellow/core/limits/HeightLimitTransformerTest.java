package com.akashiic.bellow.core.limits;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.BasicVerifier;

import com.akashiic.bellow.api.DeepConstants;

class HeightLimitTransformerTest {

    /** Limits of the kind mods have; "any" moves them to the widest world without needing one. */
    public static class Sample {

        public static boolean above(int y) {
            return y > 0;
        }

        public static boolean inside(int y) {
            return y >= 0 && y < 256;
        }

        public static double top(double y) {
            return Math.min(y, 255.0);
        }

        public static boolean twice(int y) {
            return y > 5 && y != 5;
        }
    }

    private static final String SAMPLE = Sample.class.getName();

    private static byte[] bytes(Class<?> type) throws IOException {
        try (InputStream in = type.getResourceAsStream(
            type.getName()
                .substring(
                    type.getName()
                        .lastIndexOf('.') + 1)
                + ".class")) {
            return read(in);
        }
    }

    private static byte[] read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        for (int n; (n = in.read(buffer)) > 0;) out.write(buffer, 0, n);
        return out.toByteArray();
    }

    private static Map<String, List<HeightLimitTable.Entry>> table(String... lines) throws IOException {
        return HeightLimitTable.load(
            new ByteArrayInputStream(
                String.join("\n", lines)
                    .getBytes(StandardCharsets.UTF_8)));
    }

    /** The sample class with the lines applied, loaded (and so verified) by the JVM. */
    private static Class<?> patched(String... lines) throws IOException {
        byte[] changed = new HeightLimitTransformer(table(lines)).transform(SAMPLE, SAMPLE, bytes(Sample.class));
        return new ClassLoader(null) {

            Class<?> define() {
                return defineClass(SAMPLE, changed, 0, changed.length);
            }
        }.define();
    }

    private static Object call(Class<?> type, String method, Class<?> argument, Object value)
        throws ReflectiveOperationException {
        return type.getMethod(method, argument)
            .invoke(null, value);
    }

    private static String line(String method, String edits) {
        return SAMPLE.replace('.', '/') + " " + method + " any " + edits;
    }

    @Test
    void movesTheListedLimits() throws Exception {
        int min = DeepConstants.ABSOLUTE_MIN_Y, max = DeepConstants.ABSOLUTE_MAX_Y;
        Class<?> c = patched(
            line("above(I)Z", "lo:z#0/1"),
            line("inside(I)Z", "lo:z#0/1 hi:256#0/1"),
            line("top(D)D", "hi:255.0#0/1"),
            line("twice(I)Z", "lo:5#1/2"));
        assertEquals(true, call(c, "above", int.class, min + 1));
        assertEquals(false, call(c, "above", int.class, min));
        assertEquals(true, call(c, "inside", int.class, min));
        assertEquals(false, call(c, "inside", int.class, min - 1));
        assertEquals(true, call(c, "inside", int.class, max - 1));
        assertEquals(false, call(c, "inside", int.class, max));
        assertEquals(max - 1.0, call(c, "top", double.class, 1000.0));
        assertEquals(false, call(c, "twice", int.class, 5)); // the first 5 did not move
        assertEquals(true, call(c, "twice", int.class, 6));
    }

    @Test
    void leavesAMethodThatLooksDifferentAlone() throws Exception {
        byte[] original = bytes(Sample.class);
        for (String line : new String[] { line("above(I)Z", "lo:z#0/2"), line("inside(I)Z", "lo:z#0/1 hi:255#0/1"),
            line("missing(I)Z", "lo:z#0/1") }) {
            assertSame(original, new HeightLimitTransformer(table(line)).transform(SAMPLE, SAMPLE, original), line);
        }
        assertArrayEquals(
            original,
            new HeightLimitTransformer(Collections.emptyMap()).transform(SAMPLE, SAMPLE, original));
    }

    @Test
    void theShippedTableIsReadable() throws Exception {
        try (InputStream in = HeightLimitTable.class.getResourceAsStream("/height_limits.txt")) {
            assertNotNull(in);
            assertTrue(
                HeightLimitTable.load(in)
                    .size() > 150);
        }
    }

    /**
     * Every line of the table against the real jars: {@code ./gradlew test -Pbellow.modsDir=<folder of mods>}. A mod
     * missing from the folder fails too, so use the folder of the whole pack.
     */
    @Test
    void theShippedTableFitsThePack() throws Exception {
        String folder = System.getProperty("bellow.modsDir");
        assumeTrue(folder != null, "no -Pbellow.modsDir");
        Map<String, List<HeightLimitTable.Entry>> table;
        try (InputStream in = HeightLimitTable.class.getResourceAsStream("/height_limits.txt")) {
            table = HeightLimitTable.load(in);
        }
        List<String> problems = new ArrayList<>();
        Set<String> missing = new HashSet<>(table.keySet());
        File[] jars = new File(folder).listFiles((dir, name) -> name.endsWith(".jar"));
        assertNotNull(jars);
        for (File jar : jars) {
            try (ZipFile zip = new ZipFile(jar)) {
                for (ZipEntry e : Collections.list(zip.entries())) {
                    if (!e.getName()
                        .endsWith(".class")) continue;
                    String name = e.getName()
                        .substring(
                            0,
                            e.getName()
                                .length() - 6)
                        .replace('/', '.');
                    if (!table.containsKey(name)) continue;
                    missing.remove(name);
                    ClassNode node = new ClassNode();
                    try (InputStream in = zip.getInputStream(e)) {
                        new ClassReader(read(in)).accept(node, 0);
                    }
                    for (HeightLimitTable.Entry entry : table.get(name)) {
                        String problem = HeightLimitTransformer.apply(node, entry);
                        if (problem != null) problems.add(jar.getName() + ": " + entry + ": " + problem);
                    }
                    ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
                    node.accept(writer);
                    ClassNode changed = new ClassNode();
                    new ClassReader(writer.toByteArray()).accept(changed, 0);
                    for (MethodNode m : changed.methods) {
                        try {
                            new Analyzer<>(new BasicVerifier()).analyze(changed.name, m);
                        } catch (AnalyzerException wrong) {
                            problems.add(name + "." + m.name + m.desc + ": " + wrong.getMessage());
                        }
                    }
                }
            }
        }
        for (String name : missing) problems.add(name + ": class not found in " + folder);
        assertNull(problems.isEmpty() ? null : String.join("\n", problems));
    }
}
