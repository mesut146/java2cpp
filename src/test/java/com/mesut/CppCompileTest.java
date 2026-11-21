package com.mesut;

import com.mesut.j2cpp.Cmd;
import com.mesut.j2cpp.Config;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Compiles generated C++ to verify that mapper includes, the generated header and
 * the runtime helper header are wired up correctly.
 */
@Category(SlowTest.class)
public class CppCompileTest {

    private static Path cachedSamples;
    private static Path fixturesOut;

    @BeforeClass
    public static void convertSmallFixtures() throws Exception {
        Path src = Files.createTempDirectory("j2cpp-compile-src");
        Files.createDirectories(src.resolve("demo"));
        Files.createDirectories(src.resolve("p"));
        Files.write(src.resolve("demo/HelperUse.java"), (
                "package demo;\n" +
                "public class HelperUse {\n" +
                "    public String test(String s) {\n" +
                "        String a = s.toUpperCase();\n" +
                "        String b = s.replace(\"x\", \"y\");\n" +
                "        String[] parts = s.split(\",\");\n" +
                "        return b;\n" +
                "    }\n" +
                "}\n").getBytes(StandardCharsets.UTF_8));
        Files.write(src.resolve("demo/StrFeatures.java"), (
                "package demo;\n" +
                "public class StrFeatures {\n" +
                "    public String test(String s, int n) {\n" +
                "        String joined = s + \"x\" + n;\n" +
                "        String formatted = String.format(\"%s\", s);\n" +
                "        return joined;\n" +
                "    }\n" +
                "}\n").getBytes(StandardCharsets.UTF_8));
        Files.write(src.resolve("p/A.java"), (
                "package p;\n" +
                "public class A {\n" +
                "    void m() {\n" +
                "        int[] xs = new int[5];\n" +
                "        int[][] ys = new int[2][3];\n" +
                "        xs[0] = 1;\n" +
                "    }\n" +
                "}\n").getBytes(StandardCharsets.UTF_8));
        fixturesOut = Files.createTempDirectory("j2cpp-compile-out");
        Config.useMappers = true;
        Cmd.main(new String[]{"-mappers", "-src", src.toString(), "-out", fixturesOut.toString()});
    }

    private Path generated(String pkg, String className) {
        return fixturesOut.resolve("src/" + pkg + "/" + className + ".cpp");
    }

    private void compile(Path compiler, Path out, Path generated) throws Exception {
        ProcessBuilder builder = new ProcessBuilder(
                compiler.toString(), "-std=c++17", "-fsyntax-only",
                "-I" + Path.of("cppRt").toAbsolutePath(), "-I" + out, generated.toString())
                .redirectErrorStream(true);
        builder.environment().put("CCACHE_BASEDIR", out.toString());
        Process process = builder.start();
        String log = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertEquals("generated C++ did not compile:\n" + log,
                0, process.waitFor(60, TimeUnit.SECONDS) ? process.exitValue() : -1);
    }

    @Test
    public void generatedSourceCompiles() throws Exception {
        compile(CppTestSupport.compiler(), fixturesOut, generated("demo", "HelperUse"));
    }

    @Test
    public void stringConcatAndStaticCallCompile() throws Exception {
        Path generated = generated("demo", "StrFeatures");
        String cpp = new String(Files.readAllBytes(generated), StandardCharsets.UTF_8);
        assertTrue("string concat was not rewritten: " + cpp, cpp.contains("CppHelper::concat"));
        assertTrue("static call was not mapped: " + cpp, cpp.contains("CppHelper::format"));
        compile(CppTestSupport.compiler(), fixturesOut, generated);
    }

    private static synchronized Path convertSamples() throws Exception {
        if (cachedSamples == null) {
            Path src = Path.of("src/test/resources/samples").toAbsolutePath();
            Path out = Files.createTempDirectory("j2cpp-samples-out");
            Config.useMappers = true;
            Cmd.main(new String[]{"-mappers", "-src", src.toString(), "-out", out.toString()});
            cachedSamples = out;
        }
        return cachedSamples;
    }

    @Test
    public void genericSampleCompiles() throws Exception {
        Path compiler = CppTestSupport.compiler();

        Path out = convertSamples();
        Path header = out.resolve("base/Generic.h");
        Path generated = out.resolve("src/base/Generic.cpp");
        String h = new String(Files.readAllBytes(header), StandardCharsets.UTF_8);
        String cpp = new String(Files.readAllBytes(generated), StandardCharsets.UTF_8);
        assertTrue("class template missing: " + h, h.contains("template <class T, class V>"));
        assertTrue("type arguments were dropped: " + cpp, cpp.contains("std::vector<"));
        assertTrue("dependent base call not qualified: " + cpp, cpp.contains("this->add("));
        compile(compiler, out, generated);
    }

    @Test
    public void arrayCreationCompiles() throws Exception {
        Path compiler = CppTestSupport.compiler();

        Path out = fixturesOut;
        Path generated = generated("p", "A");
        String cpp = new String(Files.readAllBytes(generated), StandardCharsets.UTF_8);
        assertTrue("make1 not emitted: " + cpp, cpp.contains("arrays::make1"));
        assertTrue("make2 not emitted: " + cpp, cpp.contains("arrays::make2"));
        compile(compiler, out, generated);
    }

    @Test
    public void listMapperSampleCompiles() throws Exception {
        Path compiler = CppTestSupport.compiler();

        Path out = convertSamples();
        Path generated = out.resolve("src/mapper/ListTest.cpp");
        String cpp = new String(Files.readAllBytes(generated), StandardCharsets.UTF_8);
        assertTrue("contains was not mapped: " + cpp, cpp.contains("std::find("));
        assertTrue("toArray was not mapped: " + cpp, cpp.contains("CppHelper::toArray("));
        compile(compiler, out, generated);
    }

    @Test
    public void renamedIdentifiersAndConstructorsCompile() throws Exception {
        Path compiler = CppTestSupport.compiler();

        Path out = convertSamples();
        String renamerHeader = new String(Files.readAllBytes(out.resolve("base/Renamer.h")), StandardCharsets.UTF_8);
        String fieldsHeader = new String(Files.readAllBytes(out.resolve("base/Fields.h")), StandardCharsets.UTF_8);
        assertTrue("C++ keyword method not renamed: " + renamerHeader, renamerHeader.contains("bool_renamed"));
        assertTrue("constructor given a return type: " + fieldsHeader, fieldsHeader.contains("Fields(int dummy);"));
        compile(compiler, out, out.resolve("src/base/Renamer.cpp"));
        compile(compiler, out, out.resolve("src/base/Fields.cpp"));
        compile(compiler, out, out.resolve("src/base/SuperCall.cpp"));
    }

    @Test
    public void nestedTypeHeadersCompile() throws Exception {
        Path compiler = CppTestSupport.compiler();

        Path out = convertSamples();
        String castHeader = new String(Files.readAllBytes(out.resolve("base/Cast.h")), StandardCharsets.UTF_8);
        String enumHeader = new String(Files.readAllBytes(out.resolve("base/Enum1.h")), StandardCharsets.UTF_8);
        assertTrue("inner class not forward declared: " + castHeader,
                castHeader.contains("class Cast_Derived;"));
        assertTrue("enum outside its namespace: " + enumHeader, enumHeader.contains("namespace base"));
        for (String name : new String[]{"Enum1", "SwitchTest", "iface", "Inner1", "Inner2Test"}) {
            compile(compiler, out, out.resolve("src/base/" + name + ".cpp"));
        }
    }

    @Test
    public void allSampleSourcesCompile() throws Exception {
        Path compiler = CppTestSupport.compiler();

        Path root = Path.of("src/test/resources/samples").toAbsolutePath();
        Path out = convertSamples();
        try (var sources = Files.walk(root)) {
            for (Path java : sources.filter(p -> p.toString().endsWith(".java")).sorted().toArray(Path[]::new)) {
                String rel = root.relativize(java).toString();
                Path cpp = out.resolve("src/" + rel.substring(0, rel.length() - 5) + ".cpp");
                assertTrue("no C++ output generated for " + rel, Files.exists(cpp));
            }
        }
        List<Path> cppFiles;
        try (var files = Files.walk(out.resolve("src"))) {
            cppFiles = files.filter(p -> p.toString().endsWith(".cpp")).sorted().toList();
        }
        compileParallel(compiler, out, cppFiles);
    }

    private void compileParallel(Path compiler, Path out, List<Path> sources) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        ConcurrentLinkedQueue<Throwable> errors = new ConcurrentLinkedQueue<>();
        List<Future<?>> futures = new ArrayList<>();
        for (Path source : sources) {
            futures.add(pool.submit(() -> {
                try {
                    compile(compiler, out, source);
                }
                catch (Throwable t) {
                    errors.add(t);
                }
            }));
        }
        for (Future<?> future : futures) future.get();
        pool.shutdown();
        assertTrue("parallel compile failures: " + errors.toString(), errors.isEmpty());
    }

    @Test
    public void integerMapperSampleCompiles() throws Exception {
        Path compiler = CppTestSupport.compiler();

        Path out = convertSamples();
        Path generated = out.resolve("src/mapper/IntegerTest.cpp");
        String cpp = new String(Files.readAllBytes(generated), StandardCharsets.UTF_8);
        assertTrue("Integer methods were not mapped: " + cpp, cpp.contains("std::to_string(127)"));
        compile(compiler, out, generated);
    }
}
