package com.mesut;

import org.junit.Test;

import javax.tools.ToolProvider;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertEquals;

/**
 * A Java class has exactly one java.lang.Object; C++ must model that with
 * virtual inheritance of the runtime Object root. The classic break is a
 * "diamond" (class extends Base implements Shape) where Object is reached
 * through both the superclass and the interface: without virtual bases the
 * two Object subobjects diverge and a dispatch through the interface view
 * lands on the empty one.
 */
public class SharedObjectRootTest {

    private static final String JAVA = """
            package r;
            interface Shape { int area(); }
            class Base implements Shape {
                public int area() { return 3; }
                public String toString() { return "Base"; }
            }
            class Square extends Base implements Shape {
                public int area() { return 57; }
            }
            public class R {
                static int test() {
                    Square sq = new Square();
                    Shape shape = sq;
                    Object viaShape = shape;
                    Object viaBase = (Base) sq;
                    return sq.area() + shape.area()
                            + viaShape.toString().length()
                            + viaBase.getClass().getName().length();
                }
            }
            """;

    private static final String RUNNER = """
            package r;
            public class Runner {
                public static void main(String[] a) {
                    System.out.println(R.test());
                }
            }
            """;

    private static final String MAIN = """
            #include "common.h"
            #include "r/R.h"
            #include <cstdio>
            int main(){
                printf("%d\\n", r::R::test());
                return 0;
            }
            """;

    @Test
    public void oneObjectSubobjectAcrossClassAndInterfacePaths() throws Exception {
        Path compiler = CppTestSupport.compiler();

        // ground truth from a real JVM
        Path javaSrc = Files.createTempDirectory("j2cpp-sor-javasrc");
        Files.createDirectories(javaSrc.resolve("r"));
        Path javaFile = javaSrc.resolve("r/R.java");
        Files.write(javaFile, JAVA.getBytes(StandardCharsets.UTF_8));
        Files.write(javaSrc.resolve("r/Runner.java"), RUNNER.getBytes(StandardCharsets.UTF_8));
        Path classes = Files.createTempDirectory("j2cpp-sor-classes");
        assertEquals("javac failed", 0, ToolProvider.getSystemJavaCompiler()
                .run(null, null, null, "-d", classes.toString(), javaFile.toString(),
                        javaSrc.resolve("r/Runner.java").toString()));
        Process jp = new ProcessBuilder("java", "-cp", classes.toString(), "r.Runner")
                .redirectErrorStream(true).start();
        String expected = new String(jp.getInputStream().readAllBytes(),
                StandardCharsets.UTF_8).trim();

        Path out = CppTestSupport.convertNoMappers(JAVA, "r", "R", "sor");

        // the shared root must be a virtual base on the interface edge too
        String iface = CppTestSupport.generated(out, "r/Shape.h");
        CppTestSupport.assertContains(iface, "public virtual java::lang::Object");

        CppTestSupport.compile(out, compiler, "src/r/R.cpp", MAIN, "sor_test")
                .assertOk("shared Object root");
        CppTestSupport.RunResult actual =
                CppTestSupport.runMerged(out.resolve("sor_test"));
        actual.assertOk("shared Object root");
        assertEquals("C++ output must match Java:\n" + actual.output,
                expected, actual.output.trim());
    }
}
