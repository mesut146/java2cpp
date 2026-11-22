package com.mesut;

import org.junit.Test;

import javax.tools.ToolProvider;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertEquals;

/** JRE-mode Optional, StringJoiner, regex and stream behaviour. */
public class JreFunctionalApiRuntimeTest {

    private static final String PROGRAM = """
            package s;
            import java.util.*;
            import java.util.regex.*;
            public class S {
                static int test() {
                    int r = 0;
                    Optional<String> o = Optional.of("hello");
                    r += o.map(s -> s.length()).orElse(0);
                    r += o.filter(s -> s.startsWith("h")).isPresent() ? 1 : 0;
                    r += o.filter(s -> s.startsWith("x")).isPresent() ? 1 : 0;
                    r += Optional.<String>ofNullable(null).orElse("d").length();
                    r += Optional.ofNullable("a").orElseGet(() -> "zz").length();
                    r += Optional.<String>empty().isPresent() ? 1 : 0;
                    r += Optional.of(3).map(v -> v + 1).orElse(0);

                    StringJoiner sj = new StringJoiner(", ", "[", "]");
                    sj.add("a").add("b");
                    r += sj.toString().length();
                    StringJoiner empty = new StringJoiner(",");
                    r += empty.length();
                    StringJoiner merged = new StringJoiner("-");
                    merged.add("q").merge(sj);
                    r += merged.toString().length();

                    Pattern p = Pattern.compile("[0-9]+");
                    Matcher m = p.matcher("a12b345c");
                    r += m.find() ? 1 : 0;
                    r += m.group().length();
                    r += m.find() ? 1 : 0;
                    r += m.group().length();
                    r += m.matches() ? 1 : 0;
                    r += p.matcher("123").matches() ? 1 : 0;
                    r += Pattern.matches("[a-z]+", "abc") ? 1 : 0;
                    r += m.replaceAll("#").length();

                    List<String> words = new ArrayList<>();
                    words.addInc("one");
                    words.add("two");
                    words.add("three");
                    r += words.stream().filter(w -> w.length() > 3).findFirst().orElse("").length();
                    r += words.stream().anyMatch(w -> w.equals("two")) ? 1 : 0;
                    return r;
                }
            }
            """;

    @Test
    public void optionalJoinerRegexAndStreamsMatchJvm() throws Exception {
        String program = PROGRAM.replace(" words.addInc(\"one\");", " words.add(\"one\");");
        Path javaSrc = Files.createTempDirectory("j2cpp-jrefunc-javasrc");
        Files.createDirectories(javaSrc.resolve("s"));
        Path file = javaSrc.resolve("s/S.java");
        Files.write(file, program.getBytes(StandardCharsets.UTF_8));
        String runner = """
                package s;
                public class Runner {
                    public static void main(String[] a) {
                        System.out.println(S.test());
                    }
                }
                """;
        Files.write(javaSrc.resolve("s/Runner.java"), runner.getBytes(StandardCharsets.UTF_8));
        Path classes = Files.createTempDirectory("j2cpp-jrefunc-classes");
        assertEquals("javac failed", 0, ToolProvider.getSystemJavaCompiler()
                .run(null, null, null, "-d", classes.toString(), file.toString(),
                        javaSrc.resolve("s/Runner.java").toString()));
        Process jp = new ProcessBuilder("java", "-cp", classes.toString(), "s.Runner")
                .redirectErrorStream(true).start();
        String expected = new String(jp.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();

        Path compiler = CppTestSupport.compiler();
        Path out = CppTestSupport.convertNoMappers(program, "s", "S", "jrefunc");
        CppTestSupport.compile(out, compiler, "src/s/S.cpp", """
                #include "common.h"
                #include "s/S.h"
                #include <cstdio>
                int main(){
                    printf("%d\\n", s::S::test());
                    return 0;
                }
                """, "jrefunc_test").assertOk("JRE functional API test");
        CppTestSupport.RunResult actual = CppTestSupport.runMerged(out.resolve("jrefunc_test"));
        actual.assertOk("JRE functional API test");
        assertEquals("C++ output must match JVM:\n" + actual.output,
                expected, actual.output.trim());
    }
}
