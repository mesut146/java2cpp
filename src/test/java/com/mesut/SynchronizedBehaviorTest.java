package com.mesut;

import org.junit.Test;

import javax.tools.ToolProvider;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertEquals;

/**
 * synchronized lowers to a lock on the object's intrinsic monitor
 * (std::recursive_mutex j2cpp_monitor on the Object root): synchronized
 * blocks evaluate the monitor once and lock it for the body, synchronized
 * instance methods lock this, synchronized static methods lock a per-method
 * static mutex. The monitor is reentrant, so a synchronized method calling
 * another synchronized method on the same object must not deadlock.
 */
public class SynchronizedBehaviorTest {

    private static final String PROGRAM = """
            package s;
            public class S {
                public static class Counter {
                    public int n = 0;
                    public synchronized void inc() { n++; }
                    public synchronized int bump() { inc(); return n; }
                    public synchronized int outer() { synchronized (this) { return n += 100; } }
                    public static int s = 0;
                    public static synchronized void sinc() { s++; }
                    public static synchronized int sget() { sinc(); return s; }
                }
                public static class Box {
                    public int v;
                    public Box(int v) { this.v = v; }
                }
                public static int test() {
                    int r = 0;
                    Counter c = new Counter();
                    synchronized (c) { c.n += 10; }
                    r += c.n;
                    r += c.bump();
                    r += c.outer();
                    Box b = new Box(5);
                    synchronized (b) {
                        synchronized (b) { b.v += 2; }
                    }
                    r += b.v;
                    Counter.sget();
                    Counter.sget();
                    r += Counter.s;
                    System.out.println("n=" + c.n + " s=" + Counter.s + " v=" + b.v + " r=" + r);
                    return r;
                }
            }
            """;

    private static final String RUNNER = """
            package s;
            public class Runner {
                public static void main(String[] a) {
                    System.out.println(S.test());
                }
            }
            """;

    private static final String MAIN = """
            #include "common.h"
            #include "s/S.h"
            #include <cstdio>
            int main(){
                printf("%d\\n", s::S::test());
                return 0;
            }
            """;

    private static String jvmOutput() throws Exception {
        Path javaSrc = Files.createTempDirectory("j2cpp-sync-javasrc");
        Files.createDirectories(javaSrc.resolve("s"));
        Path file = javaSrc.resolve("s/S.java");
        Files.write(file, PROGRAM.getBytes(StandardCharsets.UTF_8));
        Files.write(javaSrc.resolve("s/Runner.java"), RUNNER.getBytes(StandardCharsets.UTF_8));
        Path classes = Files.createTempDirectory("j2cpp-sync-classes");
        assertEquals("javac failed", 0, ToolProvider.getSystemJavaCompiler()
                .run(null, null, null, "-d", classes.toString(), file.toString(),
                        javaSrc.resolve("s/Runner.java").toString()));
        Process jp = new ProcessBuilder("java", "-cp", classes.toString(), "s.Runner")
                .redirectErrorStream(true).start();
        return new String(jp.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
    }

    @Test
    public void synchronizedMatchesJvmJreMode() throws Exception {
        String expected = jvmOutput();
        Path compiler = CppTestSupport.compiler();
        Path out = CppTestSupport.convertNoMappers(PROGRAM, "s", "S", "syncjre");
        CppTestSupport.compile(out, compiler, "src/s/S.cpp", MAIN, "syncjre_test")
                .assertOk("synchronized JRE test");
        CppTestSupport.RunResult actual = CppTestSupport.runMerged(out.resolve("syncjre_test"));
        actual.assertOk("synchronized JRE test");
        assertEquals("C++ output must match JVM:\n" + actual.output,
                expected, actual.output.trim());
    }

    @Test
    public void synchronizedMatchesJvmMapperMode() throws Exception {
        String expected = jvmOutput();
        Path compiler = CppTestSupport.compiler();
        Path out = CppTestSupport.convert(PROGRAM, "s", "S", "syncmap");
        CppTestSupport.compile(out, compiler, "src/s/S.cpp", MAIN, "syncmap_test")
                .assertOk("synchronized mapper test");
        CppTestSupport.RunResult actual = CppTestSupport.runMerged(out.resolve("syncmap_test"));
        actual.assertOk("synchronized mapper test");
        assertEquals("C++ output must match JVM:\n" + actual.output,
                expected, actual.output.trim());
    }
}
