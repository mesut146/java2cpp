package com.mesut;

import com.mesut.j2cpp.Cmd;
import com.mesut.j2cpp.Config;
import org.junit.Assume;

import javax.tools.ToolProvider;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;

/** Shared harness for the compile-and-run tests: convert Java, compile with g++, run. */
final class CppTestSupport {

    private CppTestSupport() {
    }

    public static final class RunResult {
        public final int exit;
        public final String output;
        public final String stdout;
        public final String stderr;

        private RunResult(int exit, String output, String stdout, String stderr) {
            this.exit = exit;
            this.output = output;
            this.stdout = stdout;
            this.stderr = stderr;
        }

        public void assertOk(String label) {
            assertEquals(label + "\n" + output, 0, exit);
        }
    }

    private static Path cachedCompiler;

    /** Find g++ (wrapped with ccache when available) or skip the test. */
    public static Path compiler() {
        Path compiler = Arrays.stream(System.getenv("PATH").split(":"))
                .map(Path::of).map(d -> d.resolve("g++")).filter(Files::isExecutable)
                .findFirst().orElse(null);
        Assume.assumeTrue("g++ is not available", compiler != null);
        if (System.getenv("J2CPP_NO_CCACHE") != null) return compiler;
        if (cachedCompiler != null) return cachedCompiler;
        Path ccache = Arrays.stream(System.getenv("PATH").split(":"))
                .map(Path::of).map(d -> d.resolve("ccache")).filter(Files::isExecutable)
                .findFirst().orElse(null);
        if (ccache == null) return compiler;
        try {
            Path dir = Files.createTempDirectory("j2cpp-ccache");
            Path wrapper = dir.resolve("g++");
            Files.write(wrapper, ("#!/bin/sh\nexport CCACHE_NOHASHDIR=1\n"
                    + "export CCACHE_SLOPPINESS=include_file_mtime,include_file_ctime,time_macros\n"
                    + "exec " + ccache + " " + compiler + " \"$@\"\n")
                    .getBytes(StandardCharsets.UTF_8));
            wrapper.toFile().setExecutable(true);
            cachedCompiler = wrapper;
            return cachedCompiler;
        }
        catch (IOException e) {
            return compiler;
        }
    }

    /** Write a single Java source into a temp tree and convert it with mappers. */
    public static Path convert(String java, String pkg, String cls, String prefix) throws IOException {
        return convert(java, pkg, cls, prefix, true);
    }

    /** Convert in the default JRE mode (no mappers) to exercise stub headers. */
    public static Path convertNoMappers(String java, String pkg, String cls, String prefix)
            throws IOException {
        return convert(java, pkg, cls, prefix, false);
    }

    /** Convert a source that depends on a compiled classpath jar or directory. */
    public static Path convertWithClasspath(String java, String pkg, String cls, String prefix,
                                            Path classpath) throws IOException {
        Path src = Files.createTempDirectory("j2cpp-" + prefix + "-src");
        Path dir = src.resolve(pkg);
        Files.createDirectories(dir);
        Files.write(dir.resolve(cls + ".java"), java.getBytes(StandardCharsets.UTF_8));
        Path out = Files.createTempDirectory("j2cpp-" + prefix + "-out");
        Cmd.main(new String[]{"-mappers", "-src", src.toString(), "-out", out.toString(),
                "-cp", classpath.toString()});
        return out;
    }

    private static Path convert(String java, String pkg, String cls, String prefix,
                                boolean useMappers) throws IOException {
        Path src = Files.createTempDirectory("j2cpp-" + prefix + "-src");
        Path dir = src.resolve(pkg);
        Files.createDirectories(dir);
        Files.write(dir.resolve(cls + ".java"), java.getBytes(StandardCharsets.UTF_8));
        Path out = Files.createTempDirectory("j2cpp-" + prefix + "-out");
        String[] args = useMappers
                ? new String[]{"-mappers", "-src", src.toString(), "-out", out.toString()}
                : new String[]{"-src", src.toString(), "-out", out.toString()};
        boolean old = Config.useMappers;
        try {
            Config.useMappers = useMappers;
            Cmd.main(args);
        }
        finally {
            Config.useMappers = old;
        }
        return out;
    }

    /** Read a generated source or header relative to the output directory. */
    public static String generated(Path out, String relativePath) throws IOException {
        return new String(Files.readAllBytes(out.resolve(relativePath)), StandardCharsets.UTF_8);
    }

    /** Read the conversion log. */
    public static String log(Path out) throws IOException {
        return generated(out, "log.txt");
    }

    //jre runtime objects, built once per distinct runtime content and reused by
    //every test: the jre/ .cpps are compiled against a stub common.h (they only
    //need the lib/ stubs and jre/ headers), so one build serves the whole suite
    private static final Map<String, List<Path>> JRE_OBJECTS = new ConcurrentHashMap<>();
    private static Path jreObjDir;
    private static Path jreStubDir;

    private static List<Path> jreObjects(Path out, Path compiler) throws Exception {
        Path jreDir = out.resolve("jre");
        if (!Files.isDirectory(jreDir)) return List.of();//mapper mode ships no jre tree
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        md.update(compiler.toAbsolutePath().toString().getBytes(StandardCharsets.UTF_8));
        List<Path> jreFiles;
        try (var walk = Files.walk(jreDir)) {
            jreFiles = walk.filter(Files::isRegularFile).sorted().toList();
        }
        //the jre tree decides what gets compiled; the only project-specific
        //inputs are the lib/ stub headers the jre headers include (stable JDK
        //stubs), so hash exactly those, not all of lib/ (lib_common.h varies
        //per converted project and would defeat the cache)
        java.util.Set<String> libIncludes = new java.util.TreeSet<>();
        java.util.regex.Pattern libInc =
                java.util.regex.Pattern.compile("#include \"(lib/[^\"]+)\"");
        for (Path p : jreFiles) {
            md.update(p.getFileName().toString().getBytes(StandardCharsets.UTF_8));
            md.update(Files.readAllBytes(p));
            if (p.toString().endsWith(".h")) {
                for (String line : Files.readAllLines(p, StandardCharsets.UTF_8)) {
                    java.util.regex.Matcher m = libInc.matcher(line);
                    if (m.find()) libIncludes.add(m.group(1));
                }
            }
        }
        for (String inc : libIncludes) {
            md.update(inc.getBytes(StandardCharsets.UTF_8));
            Path f = out.resolve(inc);
            if (Files.isRegularFile(f)) md.update(Files.readAllBytes(f));
            else md.update(":missing".getBytes(StandardCharsets.UTF_8));
        }
        String key = HexFormat.of().formatHex(md.digest());
        List<Path> hit = JRE_OBJECTS.get(key);
        if (hit != null) return hit;
        synchronized (JRE_OBJECTS) {
            hit = JRE_OBJECTS.get(key);
            if (hit != null) return hit;
            if (jreObjDir == null) jreObjDir = Files.createTempDirectory("j2cpp-jre-objs");
            if (jreStubDir == null) {
                jreStubDir = Files.createTempDirectory("j2cpp-jre-stub");
                Files.write(jreStubDir.resolve("common.h"),
                        "#pragma once\n".getBytes(StandardCharsets.UTF_8));
            }
            Path dir = jreObjDir.resolve(key);
            Files.createDirectories(dir);
            List<Path> cpps;
            try (var walk = Files.walk(jreDir)) {
                cpps = walk.filter(p -> p.toString().endsWith(".cpp")).sorted().toList();
            }
            final List<Path> objs = new ArrayList<>();
            for (int i = 0; i < cpps.size(); i++) {
                objs.add(dir.resolve(String.format("%03d-%s.o", i, cpps.get(i).getFileName())));
            }
            int threads = Math.max(1, Math.min(4,
                    Runtime.getRuntime().availableProcessors() / 2));
            java.util.concurrent.ExecutorService pool =
                    java.util.concurrent.Executors.newFixedThreadPool(threads);
            try {
                java.util.List<java.util.concurrent.Future<?>> futures = new ArrayList<>();
                for (int i = 0; i < cpps.size(); i++) {
                    final Path cpp = cpps.get(i);
                    final Path obj = objs.get(i);
                    futures.add(pool.submit(() -> {
                        if (Files.exists(obj)) return null;
                        List<String> cmd = List.of(compiler.toString(), "-std=c++17",
                                "-I" + jreStubDir, "-I" + out.toString(),
                                "-I" + Path.of("cppRt").toAbsolutePath().toString(),
                                "-c", cpp.toString(), "-o", obj.toString());
                        ProcessBuilder b = new ProcessBuilder(cmd).redirectErrorStream(true);
                        b.environment().put("CCACHE_BASEDIR", out.toString());
                        Process p = b.start();
                        String log = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                        int exit = p.waitFor(120, TimeUnit.SECONDS) ? p.exitValue() : -1;
                        if (exit != 0) {
                            throw new RuntimeException("jre runtime compile failed (" + cpp + "):\n" + log);
                        }
                        return null;
                    }));
                }
                for (java.util.concurrent.Future<?> f : futures) f.get();
            } catch (java.util.concurrent.ExecutionException e) {
                throw new RuntimeException(e.getCause());
            } finally {
                pool.shutdown();
            }
            JRE_OBJECTS.put(key, objs);
            return objs;
        }
    }

    /** Compile generated sources plus a small main() and link an executable. */
    public static RunResult compile(Path out, Path compiler, List<Path> sources,
                                    String main, String exeName) throws Exception {
        Path mainFile = null;
        List<String> command = new ArrayList<>();
        command.add(compiler.toString());
        command.add("-std=c++17");
        command.add("-I" + Path.of("cppRt").toAbsolutePath());
        command.add("-I" + out.toString());
        if (main != null) {
            mainFile = out.resolve("main.cpp");
            Files.write(mainFile, main.getBytes(StandardCharsets.UTF_8));
            command.add(mainFile.toString());
        }
        for (Path source : sources) {
            command.add(source.toString());
        }
        for (Path obj : jreObjects(out, compiler)) {
            command.add(obj.toString());
        }
        Path exe = out.resolve(exeName);
        command.add("-o");
        command.add(exe.toString());
        ProcessBuilder builder = new ProcessBuilder(command).redirectErrorStream(true);
        builder.environment().put("CCACHE_BASEDIR", out.toString());
        Process cp = builder.start();
        String log = new String(cp.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int exit = cp.waitFor(60, TimeUnit.SECONDS) ? cp.exitValue() : -1;
        assertEquals("compile/link failed:\n" + log, 0, exit);
        return new RunResult(exit, log, log, "");
    }

    /** Compile a single generated source and link it with main(). */
    public static RunResult compile(Path out, Path compiler, String sourceRelative,
                                    String main, String exeName) throws Exception {
        return compile(out, compiler, Arrays.asList(out.resolve(sourceRelative)), main, exeName);
    }

    /**
     * Syntax-check generated sources without linking. Headers are compiled one
     * by one for the nested-type test, so include the runtime dirs as well.
     */
    public static RunResult compileOnly(Path out, Path compiler, List<Path> sources,
                                        String... extraFlags) throws Exception {
        List<String> command = new ArrayList<>();
        command.add(compiler.toString());
        command.add("-std=c++17");
        command.add("-fsyntax-only");
        command.add("-I" + Path.of("cppRt").toAbsolutePath());
        command.add("-I" + out.toString());
        command.add("-I" + out.resolve("src").toString());
        command.add("-I" + out.resolve("cppRt").toString());
        command.add("-I" + out.resolve("jre").toString());
        command.add("-I" + out.resolve("lib").toString());
        command.addAll(Arrays.asList(extraFlags));
        for (Path source : sources) {
            command.add(source.toString());
        }
        ProcessBuilder builder = new ProcessBuilder(command).redirectErrorStream(true);
        builder.environment().put("CCACHE_BASEDIR", out.toString());
        Process cp = builder.start();
        String log = new String(cp.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new RunResult(cp.waitFor(60, TimeUnit.SECONDS) ? cp.exitValue() : -1, log, log, "");
    }

    /** Run an executable, merging stdout and stderr. */
    public static RunResult runMerged(Path exe) throws Exception {
        Process run = new ProcessBuilder(exe.toString()).redirectErrorStream(true).start();
        String log = new String(run.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new RunResult(run.waitFor(60, TimeUnit.SECONDS) ? run.exitValue() : -1, log, log, "");
    }

    /** Run an executable, keeping stdout and stderr separate. */
    public static RunResult runSeparate(Path exe) throws Exception {
        Path out = Files.createTempFile("j2cpp-run", ".out");
        Path err = Files.createTempFile("j2cpp-run", ".err");
        try {
            Process run = new ProcessBuilder(exe.toString())
                    .redirectOutput(out.toFile())
                    .redirectError(err.toFile())
                    .start();
            int exit = run.waitFor(60, TimeUnit.SECONDS) ? run.exitValue() : -1;
            String stdout = new String(Files.readAllBytes(out), StandardCharsets.UTF_8);
            String stderr = new String(Files.readAllBytes(err), StandardCharsets.UTF_8);
            return new RunResult(exit, stdout + stderr, stdout, stderr);
        }
        finally {
            Files.deleteIfExists(out);
            Files.deleteIfExists(err);
        }
    }

    public static void assertContains(String text, String fragment) {
        org.junit.Assert.assertTrue("missing \"" + fragment + "\" in:\n" + text,
                text.contains(fragment));
    }

    /** Write content to a fresh temp dir as pkg/cls.java and return the file path. */
    public static Path writeSource(String pkg, String cls, String content) throws IOException {
        Path dir = Files.createTempDirectory("j2cpp-javasrc");
        Files.createDirectories(dir.resolve(pkg));
        Path file = dir.resolve(pkg + "/" + cls + ".java");
        Files.write(file, content.getBytes(StandardCharsets.UTF_8));
        return file;
    }

    /** Compile sources with the system javac into a fresh classes dir; returns the dir. */
    public static Path javac(Path... sources) {
        Path classes;
        try {
            classes = Files.createTempDirectory("j2cpp-javac-classes");
        }
        catch (IOException e) {
            throw new RuntimeException(e);
        }
        List<String> args = new ArrayList<>(List.of("-encoding", "UTF-8", "-d", classes.toString()));
        for (Path source : sources) args.add(source.toString());
        assertEquals("javac failed", 0, ToolProvider.getSystemJavaCompiler()
                .run(null, null, null, args.toArray(new String[0])));
        return classes;
    }

    /** Run a JVM main class with stdout+stderr merged; returns the trimmed output. */
    public static String runJava(Path classes, String mainClass) throws Exception {
        Process jp = new ProcessBuilder("java", "-cp", classes.toString(), mainClass)
                .redirectErrorStream(true).start();
        return new String(jp.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
    }

    /**
     * JVM ground truth for a convert-and-compare test: writes the program as
     * pkg/cls.java and the runner as pkg/Runner.java, compiles both with javac
     * and runs pkg.Runner; returns the trimmed output.
     */
    public static String jvmRun(String program, String cls, String runner, String pkg)
            throws Exception {
        Path javaSrc = Files.createTempDirectory("j2cpp-jvm-javasrc");
        Files.createDirectories(javaSrc.resolve(pkg));
        Path file = javaSrc.resolve(pkg + "/" + cls + ".java");
        Files.write(file, program.getBytes(StandardCharsets.UTF_8));
        Path runnerFile = javaSrc.resolve(pkg + "/Runner.java");
        Files.write(runnerFile, runner.getBytes(StandardCharsets.UTF_8));
        return runJava(javac(file, runnerFile), pkg + ".Runner");
    }
}
