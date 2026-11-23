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

    private static final String UTILITIES = """
            package u;
            import java.util.*;
            public class U {
                static int test() {
                    int r = 0;
                    List<String> xs = new ArrayList<>();
                    xs.add("b");
                    xs.add("a");
                    List<String> ys = new ArrayList<>();
                    ys.add("c");
                    xs.addAll(ys);
                    r += xs.size();
                    r += xs.contains("c") ? 1 : 0;
                    r += xs.indexOf("c") + xs.lastIndexOf("a");
                    Collections.sort(xs);
                    for (String x : xs) r += x.length();
                    for (String x : xs) r += x.charAt(0);
                    xs.replaceAll(v -> v.toUpperCase());
                    r += xs.get(0).length();
                    xs.removeIf(v -> v.equals("A"));
                    r += xs.size();

                    Map<String, Integer> m = new HashMap<>();
                    m.put("a", 1);
                    m.putIfAbsent("a", 9);
                    r += m.get("a");
                    m.putIfAbsent("b", 2);
                    r += m.get("b");
                    m.computeIfPresent("a", (k, v) -> v + 10);
                    r += m.get("a");
                    m.compute("b", (k, v) -> v + 20);
                    r += m.get("b");
                    m.replace("a", 99);
                    r += m.get("a");
                    r += m.remove("a", 99) ? 1 : 0;
                    r += m.size();
                    r += m.keySet().size() + m.values().size() + m.entrySet().size();

                    int[] arr = {5, 3, 1};
                    Arrays.sort(arr);
                    r += Arrays.binarySearch(arr, 3);
                    r += Arrays.copyOf(arr, 5).length;
                    r += Arrays.copyOfRange(arr, 1, 3).length;
                    r += Arrays.equals(arr, new int[]{1, 3, 5}) ? 1 : 0;
                    r += Arrays.hashCode(arr) == Arrays.hashCode(new int[]{1, 3, 5}) ? 1 : 0;
                    r += Arrays.toString(arr).length();

                    r += Integer.parseInt("ff", 16);
                    r += Integer.toHexString(255).length();
                    r += Integer.toBinaryString(5).length();
                    r += Long.parseLong("5");
                    r += Double.parseDouble("1.5") > 1.0 ? 1 : 0;
                    r += Boolean.parseBoolean("TRUE") ? 1 : 0;
                    r += Boolean.toString(true).length();
                    r += Character.toUpperCase('a') == 'A' ? 1 : 0;
                    r += "x".repeat(4).length();
                    r += Objects.hash("a", "b") == Objects.hash("a", "b") ? 1 : 0;
                    return r;
                }
            }
            """;

    @Test
    public void collectionUtilitiesAndStringHelpersMatchJvm() throws Exception {
        Path javaSrc = Files.createTempDirectory("j2cpp-jreutil-javasrc");
        Files.createDirectories(javaSrc.resolve("u"));
        Path file = javaSrc.resolve("u/U.java");
        Files.write(file, UTILITIES.getBytes(StandardCharsets.UTF_8));
        String runner = """
                package u;
                public class Runner {
                    public static void main(String[] a) {
                        System.out.println(U.test());
                    }
                }
                """;
        Files.write(javaSrc.resolve("u/Runner.java"), runner.getBytes(StandardCharsets.UTF_8));
        Path classes = Files.createTempDirectory("j2cpp-jreutil-classes");
        assertEquals("javac failed", 0, ToolProvider.getSystemJavaCompiler()
                .run(null, null, null, "-d", classes.toString(), file.toString(),
                        javaSrc.resolve("u/Runner.java").toString()));
        Process jp = new ProcessBuilder("java", "-cp", classes.toString(), "u.Runner")
                .redirectErrorStream(true).start();
        String expected = new String(jp.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();

        Path compiler = CppTestSupport.compiler();
        Path out = CppTestSupport.convertNoMappers(UTILITIES, "u", "U", "jreutil");
        CppTestSupport.compile(out, compiler, "src/u/U.cpp", """
                #include "common.h"
                #include "u/U.h"
                #include <cstdio>
                int main(){
                    printf("%d\\n", u::U::test());
                    return 0;
                }
                """, "jreutil_test").assertOk("JRE utility test");
        CppTestSupport.RunResult actual = CppTestSupport.runMerged(out.resolve("jreutil_test"));
        actual.assertOk("JRE utility test");
        assertEquals("C++ output must match JVM:\n" + actual.output,
                expected, actual.output.trim());
    }

    private static final String METHOD_REFERENCES = """
            package v;
            import java.util.*;
            import java.util.function.*;
            public class V {
                interface Greeter { String greet(String name); }
                static class Util {
                    static int twice(int x) { return x * 2; }
                    int addOne(int x) { return x + 1; }
                    String upper(String s) { return s.toUpperCase(); }
                }
                static int test() {
                    int r = 0;
                    Function<Integer, Integer> twice = Util::twice;
                    r += twice.apply(4);
                    Util u = new Util();
                    Function<Integer, Integer> addOne = u::addOne;
                    r += addOne.apply(9);
                    Function<String, String> upper = String::toUpperCase;
                    r += upper.apply("ab").length();
                    Greeter g = name -> "hi " + name;
                    r += g.greet("xx").length();
                    Supplier<List<String>> listFactory = ArrayList::new;
                    List<String> made = listFactory.get();
                    made.add("p");
                    r += made.size();
                    BiFunction<Integer, Integer, Integer> sum = Integer::sum;
                    r += sum.apply(2, 3);
                    Consumer<String> sink = s -> {};
                    sink.accept("x");
                    Predicate<String> blank = String::isBlank;
                    r += blank.test(" ") ? 1 : 0;

                    List<String> ws = new ArrayList<>(Arrays.asList("bb", "a", "ccc"));
                    Collections.sort(ws);
                    r += ws.get(0).length();
                    ws.removeIf(String::isEmpty);
                    r += ws.size();
                    ws.forEach(s -> System.out.print(""));
                    for (String w : ws) r += w.length();

                    Map<String, Integer> lens = new HashMap<>();
                    for (String w : ws) lens.computeIfAbsent(w, k -> k.length());
                    r += lens.size() + lens.get("bb");

                    int[] nums = {1, 2, 3, 4};
                    int even = 0;
                    for (int n : nums) if (n % 2 == 0) even += n;
                    r += even;
                    r += Arrays.stream(nums).sum();
                    return r;
                }
            }
            """;

    private static final String METHOD_REFERENCES_MAIN = """
            #include "common.h"
            #include "v/V.h"
            #include <cstdio>
            int main(){
                printf("%d\\n", v::V::test());
                return 0;
            }
            """;

    @Test
    public void methodReferencesAndStreamsMatchJvm() throws Exception {
        Path javaSrc = Files.createTempDirectory("j2cpp-jremref-javasrc");
        Files.createDirectories(javaSrc.resolve("v"));
        Path file = javaSrc.resolve("v/V.java");
        Files.write(file, METHOD_REFERENCES.getBytes(StandardCharsets.UTF_8));
        String runner = """
                package v;
                public class Runner {
                    public static void main(String[] a) {
                        System.out.println(V.test());
                    }
                }
                """;
        Files.write(javaSrc.resolve("v/Runner.java"), runner.getBytes(StandardCharsets.UTF_8));
        Path classes = Files.createTempDirectory("j2cpp-jremref-classes");
        assertEquals("javac failed", 0, ToolProvider.getSystemJavaCompiler()
                .run(null, null, null, "-d", classes.toString(), file.toString(),
                        javaSrc.resolve("v/Runner.java").toString()));
        Process jp = new ProcessBuilder("java", "-cp", classes.toString(), "v.Runner")
                .redirectErrorStream(true).start();
        String expected = new String(jp.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();

        Path compiler = CppTestSupport.compiler();
        Path out = CppTestSupport.convertNoMappers(METHOD_REFERENCES, "v", "V", "jremref");
        CppTestSupport.compile(out, compiler, "src/v/V.cpp", METHOD_REFERENCES_MAIN, "jremref_test")
                .assertOk("JRE method reference test");
        CppTestSupport.RunResult actual = CppTestSupport.runMerged(out.resolve("jremref_test"));
        actual.assertOk("JRE method reference test");
        assertEquals("C++ output must match JVM:\n" + actual.output,
                expected, actual.output.trim());
    }

    private static final String JDK_HELPERS = """
            package h;
            import java.util.*;
            public class H {
                static int test() {
                    int r = 0;
                    r += "  x  ".stripLeading().length();
                    r += "  x  ".stripTrailing().length();
                    r += "\\tx\\ty".strip().length();
                    int lines = 0;
                    for (String line : "a\\nb\\nc".lines().toList()) lines += line.length();
                    r += lines;
                    r += System.currentTimeMillis() > 0 ? 1 : 0;
                    r += System.nanoTime() != 0 ? 1 : 0;
                    r += "a".formatted().length();
                    r += "x\\n".indent(2).length();

                    int[] src = {1, 2, 3, 4, 5};
                    System.arraycopy(src, 0, src, 1, 4);
                    r += src[0] + src[1] + src[4];

                    List<Integer> a = new ArrayList<>(Arrays.asList(1, 2, 3));
                    List<Integer> b = new ArrayList<>(Arrays.asList(4, 5));
                    Collections.shuffle(a);
                    r += a.size() + b.size();
                    r += Collections.disjoint(a, b) ? 1 : 0;
                    r += Collections.disjoint(a, new ArrayList<>(Arrays.asList(1))) ? 1 : 0;

                    String sep = System.getProperty("line.separator");
                    r += sep == null ? 0 : sep.length();
                    r += System.getProperty("missing", "fallback").length();
                    return r;
                }

                static int caught(int which) {
                    try {
                        if (which == 0) throw new java.io.IOException("io");
                        throw new IllegalStateException("st");
                    }
                    catch (java.io.IOException | IllegalStateException multi) {
                        return multi.getMessage().length();
                    }
                }
            }
            """;

    private static final String JDK_HELPERS_MAIN = """
            #include "common.h"
            #include "h/H.h"
            #include <cstdio>
            int main(){
                printf("%d %d %d %d\\n", h::H::test(),
                        h::H::caught(0), h::H::caught(1), h::H::caught(2));
                return 0;
            }
            """;

    @Test
    public void jdkHelpersAndMultiCatchMatchJvm() throws Exception {
        String program = JDK_HELPERS;
        Path javaSrc = Files.createTempDirectory("j2cpp-jrejdk-javasrc");
        Files.createDirectories(javaSrc.resolve("h"));
        Path file = javaSrc.resolve("h/H.java");
        Files.write(file, program.getBytes(StandardCharsets.UTF_8));
        String runner = """
                package h;
                public class Runner {
                    public static void main(String[] a) {
                        System.out.println(H.test() + " " + H.caught(0)
                                + " " + H.caught(1) + " " + H.caught(2));
                    }
                }
                """;
        Files.write(javaSrc.resolve("h/Runner.java"), runner.getBytes(StandardCharsets.UTF_8));
        Path classes = Files.createTempDirectory("j2cpp-jrejdk-classes");
        assertEquals("javac failed", 0, ToolProvider.getSystemJavaCompiler()
                .run(null, null, null, "-d", classes.toString(), file.toString(),
                        javaSrc.resolve("h/Runner.java").toString()));
        Process jp = new ProcessBuilder("java", "-cp", classes.toString(), "h.Runner")
                .redirectErrorStream(true).start();
        String expected = new String(jp.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();

        Path compiler = CppTestSupport.compiler();
        Path out = CppTestSupport.convertNoMappers(program, "h", "H", "jrejdk");
        CppTestSupport.compile(out, compiler, "src/h/H.cpp", JDK_HELPERS_MAIN, "jrejdk_test")
                .assertOk("JRE JDK helper test");
        CppTestSupport.RunResult actual = CppTestSupport.runMerged(out.resolve("jrejdk_test"));
        actual.assertOk("JRE JDK helper test");
        assertEquals("C++ output must match JVM:\n" + actual.output,
                expected, actual.output.trim());
    }
}
