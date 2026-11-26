package com.mesut;

import org.junit.Test;

import javax.tools.ToolProvider;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertEquals;

/** JRE-mode containers, arrays, strings, boxed values, enums and reflection. */
public class JreCollectionsRuntimeTest {

    private static final String PROGRAM = """
            package c;
            import java.io.File;
            import java.nio.file.Files;
            import java.nio.file.Path;
            import java.nio.file.Paths;
            import java.util.*;
            public class C {
                enum Color {
                    RED, GREEN;
                    int code() { return ordinal() + 1; }
                }
                static class Point {
                    int x;
                    Point(int x) { this.x = x; }
                    public String toString() { return "P" + x; }
                }
                static int test() {
                    int r = 0;
                    List<String> xs = new ArrayList<String>();
                    xs.add("bb"); xs.add("a"); xs.add("ccc");
                    xs.sort(new Comparator<String>() {
                        public int compare(String a, String b) { return a.length() - b.length(); }
                    });
                    r += xs.get(0).length();
                    xs.removeIf(s -> s.length() > 2);
                    r += xs.size();
                    Collections.sort(xs);
                    Collections.reverse(xs);
                    r += Collections.max(xs).length();
                    r += Collections.frequency(xs, "a");
                    Collections.addAll(xs, "z", "y");
                    r += xs.size();
                    r += xs.subList(0, 1).size();
                    r += xs.indexOf("y");

                    Map<String, Integer> m = new HashMap<String, Integer>();
                    m.put("a", 1);
                    m.computeIfAbsent("b", k -> 5);
                    m.merge("a", 2, (oldV, newV) -> oldV + newV);
                    r += m.get("a") + m.get("b") + m.size() + m.keySet().size();
                    r += m.getOrDefault("z", 3);
                    r += m.values().size();
                    r += m.containsValue(3) ? 1 : 0;
                    r += m.containsValue(1) ? 1 : 0;
                    r += Collections.singletonMap("k", 7).get("k");
                    r += Collections.unmodifiableMap(m).size();
                    r += Collections.singletonList("q").size();
                    r += Collections.emptyList().size();
                    r += Collections.nCopies(2, "n").size();

                    Set<String> set = new HashSet<String>();
                    set.add("x"); set.add("x");
                    r += set.size();
                    r += Collections.frequency(set, "x");

                    //JVM collection toString(): "[a, bb]" / "{x=1, y=2}"
                    List<String> words = new ArrayList<String>();
                    words.add("a"); words.add("bb");
                    r += words.toString().equals("[a, bb]") ? 1 : 0;
                    List<Integer> nums = new ArrayList<Integer>();
                    nums.add(1); nums.add(2);
                    r += nums.toString().equals("[1, 2]") ? 1 : 0;
                    Set<Integer> ord = new LinkedHashSet<Integer>();
                    ord.add(3); ord.add(1);
                    r += ord.toString().equals("[3, 1]") ? 1 : 0;
                    Map<String, Integer> lm = new LinkedHashMap<String, Integer>();
                    lm.put("x", 1); lm.put("y", 2);
                    r += lm.toString().equals("{x=1, y=2}") ? 1 : 0;
                    r += new ArrayList<String>().toString().equals("[]") ? 1 : 0;
                    System.out.println(words);
                    System.out.println(nums);
                    System.out.println(lm);

                    //JVM collection equality semantics (AbstractList/Set/Map)
                    List<String> words2 = new ArrayList<String>();
                    words2.add("a"); words2.add("bb");
                    r += words.equals(words2) ? 1 : 0;
                    r += words.equals("x") ? 1 : 0;
                    r += (words.hashCode() == words2.hashCode()) ? 1 : 0;
                    Set<Integer> ord2 = new LinkedHashSet<Integer>();
                    ord2.add(1); ord2.add(3);
                    r += ord.equals(ord2) ? 1 : 0;
                    r += ord.equals(words) ? 1 : 0;
                    r += (ord.hashCode() == ord2.hashCode()) ? 1 : 0;
                    Map<String, Integer> lm2 = new HashMap<String, Integer>();
                    lm2.put("y", 2); lm2.put("x", 1);
                    r += lm.equals(lm2) ? 1 : 0;
                    r += lm.equals(words) ? 1 : 0;
                    r += (lm.hashCode() == lm2.hashCode()) ? 1 : 0;

                    //reverseOrder(inner) must wrap the inner comparator; naturalOrder()
                    List<String> byLen = new ArrayList<String>();
                    byLen.add("ab"); byLen.add("c"); byLen.add("de");
                    Collections.sort(byLen, Collections.reverseOrder(new Comparator<String>() {
                        public int compare(String x, String y) { return x.length() - y.length(); }
                    }));
                    r += byLen.toString().equals("[ab, de, c]") ? 1 : 0;
                    Collections.sort(byLen, Comparator.naturalOrder());
                    r += byLen.toString().equals("[ab, c, de]") ? 1 : 0;

                    //wildcard instanceof goes through the family tag classes
                    Object ow = words;
                    r += (ow instanceof List<?>) ? 1 : 0;
                    r += (ow instanceof Set<?>) ? 1 : 0;
                    r += (ow instanceof Collection<?>) ? 1 : 0;
                    r += (ow instanceof Map<?, ?>) ? 1 : 0;

                    String s = "ab";
                    r += s.repeat(3).length();
                    r += String.join(",", xs).length();
                    r += String.format("%s-%d", "v", 7).length();

                    String csv = "a,b,";
                    r += csv.split(",", -1).length;
                    r += csv.split(",").length;
                    r += "a1b22".split("[0-9]").length;
                    r += "a1b22".replaceAll("[0-9]", "").length();
                    r += "a1b22".replaceFirst("1", "X").length();
                    r += "a1b22".matches("[a-z0-9]+") ? 1 : 0;
                    int digits = 0;
                    for (char ch : "a1b22".toCharArray()) {
                        if (Character.isDigit(ch)) digits++;
                    }
                    r += digits;

                    StringBuilder sb = new StringBuilder("abc");
                    sb.insert(0, "z");
                    sb.reverse();
                    sb.delete(0, 1);
                    r += sb.length() + sb.indexOf("b") + sb.charAt(0);

                    r += Objects.requireNonNullElse(null, "d").length();
                    r += Integer.compare(1, 2) + Integer.signum(-3);
                    r += Long.parseLong("4");
                    r += Double.parseDouble("2.5") > 2.0 ? 1 : 0;
                    r += Boolean.parseBoolean("true") ? 1 : 0;
                    r += Character.isDigit('7') ? 1 : 0;

                    r += Arrays.equals(new int[]{1, 2}, new int[]{1, 2}) ? 1 : 0;
                    int[] fill = new int[3];
                    Arrays.fill(fill, 9);
                    r += fill[2];
                    r += Arrays.hashCode(new int[]{1});

                    int[] arr = {3, 1, 2};
                    Arrays.sort(arr);
                    r += arr[0];
                    r += Arrays.toString(arr).length();
                    int[] copy = Arrays.copyOfRange(arr, 0, 2);
                    r += copy.length;

                    Color[] cs = Color.values();
                    r += cs.length;
                    r += Color.valueOf("RED").code();
                    r += Color.GREEN.ordinal();
                    r += Color.RED.name().length();

                    Object o = new Point(3);
                    r += o.getClass().getName().length();
                    r += (o instanceof Point) ? 1 : 0;

                    Path p = Paths.get("build-jre-coll", "a.txt");
                    try {
                        Files.createDirectories(p.getParent());
                        Files.writeString(p, "x\\ny\\n");
                        r += Files.readString(p).length();
                        r += Files.readAllLines(p).size();
                        r += (int) Files.size(p);
                        r += Files.deleteIfExists(p) ? 1 : 0;
                    }
                    catch (Exception e) {
                        r += e.getMessage() == null ? 1 : 0;
                    }

                    File f = new File("build-jre-coll");
                    r += f.exists() ? 1 : 0;
                    r += f.isDirectory() ? 1 : 0;
                    r += f.getName().equals("build-jre-coll") ? 1 : 0;
                    r += f.getAbsoluteFile().getParent().length() > 0 ? 1 : 0;
                    File[] kids = f.listFiles();
                    r += kids == null ? 0 : kids.length;
                    r += f.delete() ? 1 : 0;
                    return r;
                }
            }
            """;

    private static final String RUNNER = """
            package c;
            public class Runner {
                public static void main(String[] a) {
                    System.out.println(C.test());
                }
            }
            """;

    private static final String MAIN = """
            #include "common.h"
            #include "c/C.h"
            #include <cstdio>
            int main(){
                printf("%d\\n", c::C::test());
                return 0;
            }
            """;

    @Test
    public void collectionsAndArraysMatchJvm() throws Exception {
        Path javaSrc = Files.createTempDirectory("j2cpp-jrecoll-javasrc");
        Files.createDirectories(javaSrc.resolve("c"));
        Path file = javaSrc.resolve("c/C.java");
        Files.write(file, PROGRAM.getBytes(StandardCharsets.UTF_8));
        Files.write(javaSrc.resolve("c/Runner.java"), RUNNER.getBytes(StandardCharsets.UTF_8));
        Path classes = Files.createTempDirectory("j2cpp-jrecoll-classes");
        assertEquals("javac failed", 0, ToolProvider.getSystemJavaCompiler()
                .run(null, null, null, "-d", classes.toString(), file.toString(),
                        javaSrc.resolve("c/Runner.java").toString()));
        Process jp = new ProcessBuilder("java", "-cp", classes.toString(), "c.Runner")
                .redirectErrorStream(true).start();
        String expected = new String(jp.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();

        Path compiler = CppTestSupport.compiler();
        Path out = CppTestSupport.convertNoMappers(PROGRAM, "c", "C", "jrecoll");
        CppTestSupport.compile(out, compiler, "src/c/C.cpp", MAIN, "jrecoll_test")
                .assertOk("JRE collections test");
        CppTestSupport.RunResult actual = CppTestSupport.runMerged(out.resolve("jrecoll_test"));
        actual.assertOk("JRE collections test");
        assertEquals("C++ output must match JVM:\n" + actual.output,
                expected, actual.output.trim());
    }

    private static final String GENERIC = """
            package g;
            import java.util.*;
            import java.util.function.*;

            public class Generic {
                static class Box<T> {
                    T value;
                    Box(T value) { this.value = value; }
                    T get() { return value; }
                    void set(T value) { this.value = value; }
                }
                static class StrBox extends Box<String> {
                    StrBox(String value) { super(value); }
                }
                record Pair<A, B>(A first, B second) {
                    A left() { return first; }
                }
                public static int run() {
                    int r = 0;
                    Box<String> b = new StrBox("hello");
                    r += b.get().length();
                    Box<Integer> n = new Box<Integer>(7);
                    r += n.get();
                    n.set(9);
                    r += n.get();

                    Pair<String, Integer> p = new Pair<String, Integer>("ab", 5);
                    r += p.first().length() + p.second() + p.left().length();
                    r += p.toString().length();

                    Function<String, Integer> len = s -> s.length();
                    Predicate<String> empty = s -> s.isEmpty();
                    Supplier<String> sup = () -> "ok";
                    BiFunction<Integer, Integer, Integer> add = (a, c) -> a + c;
                    r += len.apply("abc");
                    r += empty.test("") ? 1 : 0;
                    r += sup.get().length();
                    r += add.apply(2, 3);

                    List<String> xs = new ArrayList<String>();
                    xs.add("bbb");
                    xs.add("a");
                    Collections.sort(xs, (a, c) -> a.length() - c.length());
                    r += xs.get(0).length();
                    r += Collections.max(xs, (a, c) -> a.length() - c.length()).length();
                    r += Collections.min(xs, (a, c) -> a.length() - c.length()).length();

                    Map<String, Integer> m = new HashMap<String, Integer>();
                    m.put("a", 1);
                    m.computeIfAbsent("b", k -> 5);
                    m.merge("a", 2, (oldV, newV) -> oldV + newV);
                    r += m.get("a") + m.get("b") + m.size();
                    r += m.keySet().size() + m.values().size() + m.entrySet().size();
                    for (Map.Entry<String, Integer> e : m.entrySet()) {
                        r += e.getKey().length() + e.getValue();
                    }
                    for (String key : m.keySet()) r += key.length();
                    for (Integer value : m.values()) r += value;
                    r += m.containsValue(3) ? 1 : 0;
                    return r;
                }
            }
            """;

    private static final String GENERIC_MAIN = """
            #include "common.h"
            #include "g/Generic.h"
            #include <cstdio>
            int main(){
                printf("%d\\n", g::Generic::run());
                return 0;
            }
            """;

    @Test
    public void genericClassesAndFunctionalInterfacesMatchJvm() throws Exception {
        Path javaSrc = Files.createTempDirectory("j2cpp-jregeneric-javasrc");
        Files.createDirectories(javaSrc.resolve("g"));
        Path file = javaSrc.resolve("g/Generic.java");
        Files.write(file, GENERIC.getBytes(StandardCharsets.UTF_8));
        String runner = """
                package g;
                public class Runner {
                    public static void main(String[] a) {
                        System.out.println(Generic.run());
                    }
                }
                """;
        Files.write(javaSrc.resolve("g/Runner.java"), runner.getBytes(StandardCharsets.UTF_8));
        Path classes = Files.createTempDirectory("j2cpp-jregeneric-classes");
        assertEquals("javac failed", 0, ToolProvider.getSystemJavaCompiler()
                .run(null, null, null, "-d", classes.toString(), file.toString(),
                        javaSrc.resolve("g/Runner.java").toString()));
        Process jp = new ProcessBuilder("java", "-cp", classes.toString(), "g.Runner")
                .redirectErrorStream(true).start();
        String expected = new String(jp.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();

        Path compiler = CppTestSupport.compiler();
        Path out = CppTestSupport.convertNoMappers(GENERIC, "g", "Generic", "jregeneric");
        CppTestSupport.compile(out, compiler, "src/g/Generic.cpp", GENERIC_MAIN, "jregeneric_test")
                .assertOk("JRE generic test");
        CppTestSupport.RunResult actual = CppTestSupport.runMerged(out.resolve("jregeneric_test"));
        actual.assertOk("JRE generic test");
        assertEquals("C++ output must match JVM:\n" + actual.output,
                expected, actual.output.trim());
    }

    private static final String ENUM_BODIES = """
            package e;
            public class E {
                enum Op {
                    ADD("+") {
                        int apply(int a, int b) { return a + b; }
                    },
                    MUL("*") {
                        int apply(int a, int b) { return a * b; }
                    };
                    final String symbol;
                    Op(String symbol) { this.symbol = symbol; }
                    abstract int apply(int a, int b);
                }
                interface Greeter {
                    String hi();
                    default String twice() { return hi() + hi(); }
                }
                static class En implements Greeter {
                    public String hi() { return "y"; }
                    int viaSuper() { return ((Greeter) this).twice().length(); }
                }
                public static int test() {
                    int r = 0;
                    r += Op.ADD.apply(2, 4);
                    r += Op.MUL.apply(2, 4);
                    r += Op.ADD.symbol.length();
                    r += Op.values().length;
                    r += Op.valueOf("MUL").ordinal();
                    r += new En().viaSuper();
                    return r;
                }
            }
            """;

    private static final String ENUM_MAIN = """
            #include "common.h"
            #include "e/E.h"
            #include <cstdio>
            int main(){
                printf("%d\\n", e::E::test());
                return 0;
            }
            """;

    @Test
    public void enumConstantBodiesAndDefaultMethodsMatchJvm() throws Exception {
        String program = ENUM_BODIES;
        Path javaSrc = Files.createTempDirectory("j2cpp-jreenum-javasrc");
        Files.createDirectories(javaSrc.resolve("e"));
        Path file = javaSrc.resolve("e/E.java");
        Files.write(file, program.getBytes(StandardCharsets.UTF_8));
        String runner = """
                package e;
                public class Runner {
                    public static void main(String[] a) {
                        System.out.println(E.test());
                    }
                }
                """;
        Files.write(javaSrc.resolve("e/Runner.java"), runner.getBytes(StandardCharsets.UTF_8));
        Path classes = Files.createTempDirectory("j2cpp-jreenum-classes");
        assertEquals("javac failed", 0, ToolProvider.getSystemJavaCompiler()
                .run(null, null, null, "-d", classes.toString(), file.toString(),
                        javaSrc.resolve("e/Runner.java").toString()));
        Process jp = new ProcessBuilder("java", "-cp", classes.toString(), "e.Runner")
                .redirectErrorStream(true).start();
        String expected = new String(jp.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();

        Path compiler = CppTestSupport.compiler();
        Path out = CppTestSupport.convertNoMappers(program, "e", "E", "jreenum");
        CppTestSupport.compile(out, compiler, "src/e/E.cpp", ENUM_MAIN, "jreenum_test")
                .assertOk("JRE enum body test");
        CppTestSupport.RunResult actual = CppTestSupport.runMerged(out.resolve("jreenum_test"));
        actual.assertOk("JRE enum body test");
        assertEquals("C++ output must match JVM:\n" + actual.output,
                expected, actual.output.trim());
    }

    private static final String FACTORIES = """
            package p;
            import java.util.*;
            public class P {
                static int test() {
                    int r = 0;
                    List<String> a = List.of("x", "y", "z");
                    r += a.size() + a.get(0).length();
                    r += List.of().size();
                    List<Integer> c = List.of(1, 2);
                    r += c.get(1);
                    Set<String> s = Set.of("q", "r");
                    r += s.size() + (s.contains("q") ? 1 : 0);
                    r += Set.of().size();
                    Map<String, Integer> m = Map.of("a", 1, "b", 2);
                    r += m.size() + m.get("a") + (m.containsKey("b") ? 1 : 0);
                    r += Map.of().size();
                    r += List.copyOf(a).size();
                    r += Set.copyOf(s).size();
                    r += Map.copyOf(m).size();
                    List<String> mutable = new ArrayList<>(a);
                    mutable.add("w");
                    r += mutable.size();
                    r += Boolean.TRUE.booleanValue() ? 1 : 0;
                    r += Boolean.FALSE.booleanValue() ? 1 : 0;
                    r += Objects.requireNonNull("v", "msg").length();
                    r += Objects.requireNonNull(Integer.valueOf(3), "num");
                    r += Objects.hash("a", "b");
                    r += Objects.hashCode("a");
                    r += Arrays.asList("m", "n").size();
                    r += Arrays.asList(1, 2, 3).size();
                    return r;
                }
            }
            """;

    private static final String FACTORIES_MAIN = """
            #include "common.h"
            #include "p/P.h"
            #include <cstdio>
            int main(){
                printf("%d\\n", p::P::test());
                return 0;
            }
            """;

    @Test
    public void collectionFactoriesAndBoxedConstantsMatchJvm() throws Exception {
        Path javaSrc = Files.createTempDirectory("j2cpp-jrefact-javasrc");
        Files.createDirectories(javaSrc.resolve("p"));
        Path file = javaSrc.resolve("p/P.java");
        Files.write(file, FACTORIES.getBytes(StandardCharsets.UTF_8));
        String runner = """
                package p;
                public class Runner {
                    public static void main(String[] a) {
                        System.out.println(P.test());
                    }
                }
                """;
        Files.write(javaSrc.resolve("p/Runner.java"), runner.getBytes(StandardCharsets.UTF_8));
        Path classes = Files.createTempDirectory("j2cpp-jrefact-classes");
        assertEquals("javac failed", 0, ToolProvider.getSystemJavaCompiler()
                .run(null, null, null, "-d", classes.toString(), file.toString(),
                        javaSrc.resolve("p/Runner.java").toString()));
        Process jp = new ProcessBuilder("java", "-cp", classes.toString(), "p.Runner")
                .redirectErrorStream(true).start();
        String expected = new String(jp.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();

        Path compiler = CppTestSupport.compiler();
        Path out = CppTestSupport.convertNoMappers(FACTORIES, "p", "P", "jrefact");
        CppTestSupport.compile(out, compiler, "src/p/P.cpp", FACTORIES_MAIN, "jrefact_test")
                .assertOk("JRE factories test");
        CppTestSupport.RunResult actual = CppTestSupport.runMerged(out.resolve("jrefact_test"));
        actual.assertOk("JRE factories test");
        assertEquals("C++ output must match JVM:\n" + actual.output,
                expected, actual.output.trim());
    }

    private static final String QUEUES = """
            package q;
            import java.util.*;
            public class Q {
                static int test() {
                    int r = 0;

                    Deque<String> dq = new ArrayDeque<>();
                    dq.addLast("a");
                    dq.addFirst("bb");
                    dq.push("ccc");
                    r += dq.size() + dq.peekFirst().length() + dq.peekLast().length();
                    r += dq.pop().length() + dq.size();
                    dq.offer("z");
                    r += dq.poll().length();

                    Queue<Integer> qq = new LinkedList<>();
                    qq.offer(1);
                    qq.offer(2);
                    r += qq.peek() + qq.poll() + qq.size();
                    r += qq.isEmpty() ? 1 : 0beda;
                    ((LinkedList<Integer>) qq).addFirst(9);
                    r += qq.peek();

                    Map<String, Integer> linked = new LinkedHashMap<>();
                    linked.put("b", 2);
                    linked.put("a", 1);
                    String firstKey = "";
                    for (String k : linked.keySet()) {
                        firstKey = k;
                        break;
                    }
                    r += firstKey.length();

                    Set<String> ls = new LinkedHashSet<>();
                    ls.add("q");
                    ls.add("q");
                    ls.add("r");
                    for (String v : ls) r += v.length();

                    TreeMap<String, Integer> tm = new TreeMap<>();
                    tm.put("b", 2);
                    tm.put("a", 1);
                    tm.put("c", 3);
                    r += tm.firstKey().length() + tm.lastKey().length() + tm.size();
                    r += tm.get("b");
                    r += tm.containsKey("z") ? 1 : 0;

                    TreeSet<Integer> ts = new TreeSet<>();
                    ts.add(3);
                    ts.add(1);
                    ts.add(1);
                    ts.add(2);
                    r += ts.size();
                    r += ts.contains(2) ? 1 : 0;
                    for (Integer v : ts) r += v;

                    List<Integer> nums = new ArrayList<>(Set.of(1, 2, 3));
                    Collections.sort(nums, Collections.reverseOrder());
                    r += nums.get(0);
                    Collections.sort(nums, new Comparator<Integer>() {
                        public int compare(Integer a, Integer b) { return b - a; }
                    });
                    r += nums.get(0);
                    r += Collections.emptyMap().size();
                    r += Collections.emptySet().size();
                    r += Collections.unmodifiableSet(ls).size();
                    r += Collections.unmodifiableCollection(nums).size();
                    r += wildcardFamily(new ArrayList<String>());
                    r += wildcardFamily(new HashSet<Integer>());
                    r += wildcardFamily(new HashMap<String, Integer>());
                    r += wildcardFamily("text");

                    return r;
                }

                static int wildcardFamily(Object o) {
                    int n = 0;
                    if (o instanceof List<?> l) n += l.size() + 1;
                    if (o instanceof Set<?> s) n += s.size() + 2;
                    if (o instanceof Map<?, ?> m) n += m.size() + 3;
                    if (o instanceof Collection<?> c) n += c.size() + 4;
                    return n;
                }
            }
            """;

    private static final String QUEUES_MAIN = """
            #include "common.h"
            #include "q/Q.h"
            #include <cstdio>
            int main(){
                printf("%d\\n", q::Q::test());
                return 0;
            }
            """;

    @Test
    public void queuesDequesAndOrderedCollectionsMatchJvm() throws Exception {
        String program = QUEUES.replace("0beda", "0");
        Path javaSrc = Files.createTempDirectory("j2cpp-jrequeue-javasrc");
        Files.createDirectories(javaSrc.resolve("q"));
        Path file = javaSrc.resolve("q/Q.java");
        Files.write(file, program.getBytes(StandardCharsets.UTF_8));
        String runner = """
                package q;
                public class Runner {
                    public static void main(String[] a) {
                        System.out.println(Q.test());
                    }
                }
                """;
        Files.write(javaSrc.resolve("q/Runner.java"), runner.getBytes(StandardCharsets.UTF_8));
        Path classes = Files.createTempDirectory("j2cpp-jrequeue-classes");
        assertEquals("javac failed", 0, ToolProvider.getSystemJavaCompiler()
                .run(null, null, null, "-d", classes.toString(), file.toString(),
                        javaSrc.resolve("q/Runner.java").toString()));
        Process jp = new ProcessBuilder("java", "-cp", classes.toString(), "q.Runner")
                .redirectErrorStream(true).start();
        String expected = new String(jp.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();

        Path compiler = CppTestSupport.compiler();
        Path out = CppTestSupport.convertNoMappers(program, "q", "Q", "jrequeue");
        CppTestSupport.compile(out, compiler, "src/q/Q.cpp", QUEUES_MAIN, "jrequeue_test")
                .assertOk("JRE queue test");
        CppTestSupport.RunResult actual = CppTestSupport.runMerged(out.resolve("jrequeue_test"));
        actual.assertOk("JRE queue test");
        assertEquals("C++ output must match JVM:\n" + actual.output,
                expected, actual.output.trim());
    }
}
