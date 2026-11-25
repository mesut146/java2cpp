package com.mesut;

import org.junit.Test;

import javax.tools.ToolProvider;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Object.toString() must follow the JVM: getClass().getName() + "@" +
 * Integer.toHexString(hashCode()). The hash is identity-based, so it differs
 * between the JVM and the generated C++; both outputs are normalized by
 * stripping the hex suffix before comparing. print(Object)/valueOf(Object)
 * route through toString() and are exercised as well.
 */
public class ObjectToStringTest {

    private static final String JAVA = """
            package t;
            class NoToString {
                public int tag() { return 3; }
            }
            public class T {
                static String test() {
                    Object o = new Object();
                    NoToString n = new NoToString();
                    return o.toString() + "|" + n.toString() + "|" + String.valueOf(n)
                            + "|" + new RuntimeException("boom").toString()
                            + "|" + o.getClass().getName() + "|" + n.getClass().getName()
                            + "|" + n.tag();
                }
            }
            """;

    private static final String RUNNER = """
            package t;
            public class Runner {
                public static void main(String[] a) {
                    System.out.println(T.test());
                    System.out.println(new NoToString());
                }
            }
            """;

    private static final String MAIN = """
            #include "common.h"
            #include "jre/java/lang/System.h"
            #include "t/T.h"
            #include "t/NoToString.h"
            int main(){
                java::lang::System::out->println(t::T::test());
                java::lang::System::out->println(new t::NoToString());
                return 0;
            }
            """;

    private static final Pattern HASH_SUFFIX = Pattern.compile("@[0-9a-f]+");

    private static String normalize(String s) {
        return HASH_SUFFIX.matcher(s).replaceAll("@H");
    }

    @Test
    public void objectToStringMatchesJvmUpToIdentityHash() throws Exception {
        Path compiler = CppTestSupport.compiler();

        // ground truth from a real JVM
        Path javaSrc = Files.createTempDirectory("j2cpp-ostr-javasrc");
        Files.createDirectories(javaSrc.resolve("t"));
        Path javaFile = javaSrc.resolve("t/T.java");
        Files.write(javaFile, JAVA.getBytes(StandardCharsets.UTF_8));
        Files.write(javaSrc.resolve("t/Runner.java"), RUNNER.getBytes(StandardCharsets.UTF_8));
        Path classes = Files.createTempDirectory("j2cpp-ostr-classes");
        assertEquals("javac failed", 0, ToolProvider.getSystemJavaCompiler()
                .run(null, null, null, "-d", classes.toString(), javaFile.toString(),
                        javaSrc.resolve("t/Runner.java").toString()));
        Process jp = new ProcessBuilder("java", "-cp", classes.toString(), "t.Runner")
                .redirectErrorStream(true).start();
        String expected = new String(jp.getInputStream().readAllBytes(),
                StandardCharsets.UTF_8).trim();

        Path out = CppTestSupport.convertNoMappers(JAVA, "t", "T", "ostr");
        CppTestSupport.compile(out, compiler, "src/t/T.cpp", MAIN, "ostr_test")
                .assertOk("Object.toString");
        CppTestSupport.RunResult actual = CppTestSupport.runMerged(out.resolve("ostr_test"));
        actual.assertOk("Object.toString");

        // the identity hash must really be there: name@hex, not a bare name
        assertTrue("expected name@hex in output:\n" + actual.output,
                HASH_SUFFIX.matcher(actual.output).find());
        assertEquals("C++ output must match Java (hash normalized):\n" + actual.output,
                normalize(expected), normalize(actual.output.trim()));
    }
}
