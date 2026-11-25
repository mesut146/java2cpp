package com.mesut;

import org.junit.Test;

import javax.tools.ToolProvider;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

/**
 * Two Java-legal inheritance shapes that broke the generated C++ base list:
 *
 *  1. a class that lists an interface and its superinterface
 *     (`implements Sized, Shape` with `Sized extends Shape`) must not emit
 *     both as direct C++ bases -- the repeated base is ambiguous;
 *  2. an interface that redeclares a public Object method (`toString`,
 *     `equals`, `hashCode`) must not emit it pure -- JLS 9.4.1 makes the
 *     redeclaration a no-op, and a pure declaration would leave every
 *     implementer abstract with no final overrider.
 *
 * Both tests compile and run the generated C++ and compare against a real JVM.
 */
public class InterfaceBaseDedupTest {

    private static final String DUP_JAVA = """
            package d;
            interface Shape {
                int area();
                default String describe() { return "a" + area(); }
            }
            interface Sized extends Shape { int size(); }
            class Both implements Sized, Shape {
                public int area() { return 4; }
                public int size() { return 5; }
            }
            public class D {
                static int test() {
                    Both b = new Both();
                    Shape s = b;
                    Sized z = b;
                    Object o = b;
                    return s.area() + z.size() + (o == b ? 100 : 0) + s.describe().length();
                }
            }
            """;

    private static final String NAMED_JAVA = """
            package q;
            interface Named {
                String toString();
                boolean equals(Object o);
                int hashCode();
            }
            class Plain implements Named {
                public int tag() { return 7; }
            }
            public class Q {
                static int test() {
                    Plain p = new Plain();
                    Named n = p;
                    Object o = p;
                    return p.tag() + (o.equals(o) ? 10 : 0) + (o == n ? 100 : 0)
                            + (n.equals(p) ? 1000 : 0);
                }
            }
            """;

    private static final String RUNNER = """
            package %s;
            public class Runner {
                public static void main(String[] a) {
                    System.out.println(%s.test());
                }
            }
            """;

    private static final String MAIN = """
            #include "common.h"
            #include "%s/%s.h"
            #include <cstdio>
            int main(){
                printf("%%d\\n", %s::%s::test());
                return 0;
            }
            """;

    /** Convert, compile, run both the JVM and the generated C++, compare. */
    private static void assertMatchesJvm(String java, String pkg, String cls, String prefix,
                                         String headerToCheck, String mustNotContain)
            throws Exception {
        Path compiler = CppTestSupport.compiler();

        // ground truth from a real JVM
        Path javaSrc = Files.createTempDirectory("j2cpp-" + prefix + "-javasrc");
        Files.createDirectories(javaSrc.resolve(pkg));
        Path javaFile = javaSrc.resolve(pkg + "/" + cls + ".java");
        Files.write(javaFile, java.getBytes(StandardCharsets.UTF_8));
        Files.write(javaSrc.resolve(pkg + "/Runner.java"),
                String.format(RUNNER, pkg, cls).getBytes(StandardCharsets.UTF_8));
        Path classes = Files.createTempDirectory("j2cpp-" + prefix + "-classes");
        assertEquals("javac failed", 0, ToolProvider.getSystemJavaCompiler()
                .run(null, null, null, "-d", classes.toString(), javaFile.toString(),
                        javaSrc.resolve(pkg + "/Runner.java").toString()));
        Process jp = new ProcessBuilder("java", "-cp", classes.toString(), pkg + ".Runner")
                .redirectErrorStream(true).start();
        String expected = new String(jp.getInputStream().readAllBytes(),
                StandardCharsets.UTF_8).trim();

        Path out = CppTestSupport.convertNoMappers(java, pkg, cls, prefix);

        if (headerToCheck != null) {
            String header = CppTestSupport.generated(out, pkg + "/" + headerToCheck);
            assertFalse("generated header must not contain \"" + mustNotContain + "\":\n" + header,
                    header.contains(mustNotContain));
        }

        String main = String.format(MAIN, pkg, cls, pkg, cls);
        CppTestSupport.compile(out, compiler, "src/" + pkg + "/" + cls + ".cpp", main,
                prefix + "_test").assertOk(prefix);
        CppTestSupport.RunResult actual = CppTestSupport.runMerged(out.resolve(prefix + "_test"));
        actual.assertOk(prefix);
        assertEquals("C++ output must match Java:\n" + actual.output,
                expected, actual.output.trim());
    }

    @Test
    public void superinterfaceListedAlongsideSubinterfaceIsNotASecondBase() throws Exception {
        assertMatchesJvm(DUP_JAVA, "d", "D", "dedup", "Both.h", "public Shape");
    }

    @Test
    public void interfaceObjectMethodRedeclarationIsInheritedNotPure() throws Exception {
        assertMatchesJvm(NAMED_JAVA, "q", "Q", "named", "Named.h", "= 0;");
    }
}
