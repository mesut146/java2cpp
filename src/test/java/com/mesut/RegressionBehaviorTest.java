package com.mesut;

import org.junit.Test;

import java.nio.file.Path;

import static org.junit.Assert.assertEquals;

/**
 * Regression coverage for translation bugs that produced invalid C++ or wrong
 * runtime results: labeled loops, for-init lists, comma switch labels, boxed
 * switch selectors, class literals, constructor delegation, field initializers,
 * static fields, and local/anonymous/inner class plumbing.
 */
public class RegressionBehaviorTest {

    private static final String CONTROL_FLOW = """
            package r;
            public class Flow {
                int go() {
                    int total = 0;
                    outer:
                    for (int i = 0, j = 1; i < 3; i++, j++) {
                        for (int k = 0; k < 3; k++) {
                            if (k == 1) continue outer;
                            total += i + j + k;
                        }
                    }
                    return total;
                }
                int commaLabels(int n) {
                    switch (n) {
                        case 1, 2: return 10;
                        case 3: return 30;
                        default: return 0;
                    }
                }
                int boxed(Integer n) {
                    switch (n) {
                        case 1: return 5;
                        default: return 0;
                    }
                }
                Class<?> cls() { return String.class; }
            }
            """;

    private static final String CONTROL_FLOW_MAIN = """
            #include "common.h"
            #include "r/Flow.h"
            #include <cstdio>
            int main(){
                r::Flow f;
                int a = f.go();
                int b = f.commaLabels(2);
                int c = f.commaLabels(3);
                int d = f.boxed(1);
                bool cls = *f.cls()->getName() == "java.lang.String";
                printf("a=%d b=%d c=%d d=%d cls=%d\\n", a, b, c, d, (int)cls);
                return (a == 9 && b == 10 && c == 30 && d == 5 && cls) ? 0 : 1;
            }
            """;

    @Test
    public void controlFlowConstructs() throws Exception {
        Path compiler = CppTestSupport.compiler();
        Path out = CppTestSupport.convert(CONTROL_FLOW, "r", "Flow", "flow");
        CppTestSupport.compile(out, compiler, "src/r/Flow.cpp", CONTROL_FLOW_MAIN, "flow_test")
                .assertOk("control flow");
        CppTestSupport.runMerged(out.resolve("flow_test")).assertOk("control flow");
    }

    private static final String INIT = """
            package r;
            public class Init {
                static final String a = "x", b = "y";
                static final int X = compute();
                static int order = 0;
                static { order = order * 10 + 1; }
                static { order = order * 10 + 2; }
                int f = 5;
                String g = "init";
                Init() { this(7); }
                Init(int v) { f = v; }
                static int compute() { return 42; }
            }
            """;

    private static final String INIT_MAIN = """
            #include "common.h"
            #include "r/Init.h"
            #include <cstdio>
            int main(){
                r::Init o;
                bool ok = o.f == 7 && *o.g == "init"
                        && *r::Init::a() == "x" && *r::Init::b() == "y"
                        && r::Init::X == 42 && r::Init::order == 12;
                printf("f=%d g=%s a=%s b=%s X=%d order=%d\\n", o.f, o.g->c_str(),
                        r::Init::a()->c_str(), r::Init::b()->c_str(), r::Init::X, r::Init::order);
                return ok ? 0 : 1;
            }
            """;

    @Test
    public void initializersAndDelegation() throws Exception {
        Path compiler = CppTestSupport.compiler();
        Path out = CppTestSupport.convert(INIT, "r", "Init", "init");
        CppTestSupport.compile(out, compiler, "src/r/Init.cpp", INIT_MAIN, "init_test")
                .assertOk("initializers");
        CppTestSupport.runMerged(out.resolve("init_test")).assertOk("initializers");
    }

    private static final String CLASSES = """
            package r;
            public class Shapes {
                interface I { int add(int a, int b); }
                int anon() {
                    I i = new I() { public int add(int a, int b) { return a + b; } };
                    return i.add(2, 3);
                }
                int local(int x) {
                    final int base = x;
                    class Helper implements I {
                        int v;
                        Helper(int v) { this.v = v; }
                        public int add(int a, int b) { return a + b + base + v; }
                    }
                    I h = new Helper(4);
                    return h.add(1, 2);
                }
                int inner() {
                    Child c = new Child(3);
                    return c.get();
                }
                class Child {
                    int x;
                    Child(int x) { this.x = x; }
                    int get() { return x + 1; }
                }
            }
            """;

    private static final String CLASSES_MAIN = """
            #include "common.h"
            #include "r/Shapes.h"
            #include <cstdio>
            int main(){
                r::Shapes s;
                int a = s.anon();
                int b = s.local(10);
                int c = s.inner();
                printf("a=%d b=%d c=%d\\n", a, b, c);
                return (a == 5 && b == 17 && c == 4) ? 0 : 1;
            }
            """;

    @Test
    public void localAnonymousAndInnerClasses() throws Exception {
        Path compiler = CppTestSupport.compiler();
        Path out = CppTestSupport.convert(CLASSES, "r", "Shapes", "shapes");
        CppTestSupport.compile(out, compiler, "src/r/Shapes.cpp", CLASSES_MAIN, "shapes_test")
                .assertOk("classes");
        CppTestSupport.runMerged(out.resolve("shapes_test")).assertOk("classes");
    }

    private static final String MAPPED_SUPER = """
            package r;
            import java.util.ArrayList;
            public class MyList extends ArrayList<String> {
                public boolean add(String s) { return super.add(s); }
            }
            """;

    private static final String MAPPED_SUPER_MAIN = """
            #include "common.h"
            #include "r/MyList.h"
            #include <cstdio>
            int main(){
                r::MyList l;
                bool added = l.add(new std::string("a"));
                printf("added=%d size=%d\\n", (int)added, (int)l.size());
                return (added && l.size() == 1) ? 0 : 1;
            }
            """;

    @Test
    public void overrideOfMappedSuperclassMethod() throws Exception {
        Path compiler = CppTestSupport.compiler();
        Path out = CppTestSupport.convert(MAPPED_SUPER, "r", "MyList", "mylist");
        CppTestSupport.compile(out, compiler, "src/r/MyList.cpp", MAPPED_SUPER_MAIN, "mylist_test")
                .assertOk("mapped super");
        CppTestSupport.runMerged(out.resolve("mylist_test")).assertOk("mapped super");
    }

    /** The translator must not emit its own header twice. */
    @Test
    public void selfIncludeAppearsOnce() throws Exception {
        Path out = CppTestSupport.convert(CONTROL_FLOW, "r", "Flow", "flowinc");
        String cpp = CppTestSupport.generated(out, "src/r/Flow.cpp");
        int first = cpp.indexOf("#include \"r/Flow.h\"");
        assertEquals("self include missing: " + cpp, 0, first < 0 ? 1 : 0);
        assertEquals("self include duplicated: " + cpp,
                -1, cpp.indexOf("#include \"r/Flow.h\"", first + 1));
    }

    private static final String KEYWORDS = """
            package r;
            public class Keywords {
                static int template = 3;
                int template2 = 4;
                int get() {
                    int template = 5;
                    return template + Keywords.template + template2;
                }
            }
            """;

    private static final String KEYWORDS_MAIN = """
            #include "common.h"
            #include "r/Keywords.h"
            #include <cstdio>
            int main(){
                r::Keywords k;
                int v = k.get();
                printf("v=%d\\n", v);
                return v == 12 ? 0 : 1;
            }
            """;

    /** Java identifiers that are C++ keywords must be renamed consistently. */
    @Test
    public void cppKeywordsAreRenamed() throws Exception {
        Path compiler = CppTestSupport.compiler();
        Path out = CppTestSupport.convert(KEYWORDS, "r", "Keywords", "keywords");
        CppTestSupport.compile(out, compiler, "src/r/Keywords.cpp", KEYWORDS_MAIN, "keywords_test")
                .assertOk("keyword renaming");
        CppTestSupport.runMerged(out.resolve("keywords_test")).assertOk("keyword renaming");
    }

    private static final String FUNCTIONS = """
            package r;
            import java.util.function.IntUnaryOperator;
            public class Functions {
                int apply(int x) {
                    IntUnaryOperator f = v -> v + 1;
                    return f.applyAsInt(x);
                }
                String text() {
                    return \"\"\"
                        hello
                        world
                        \"\"\";
                }
                long shift(long x, int s) { return x >>> s; }
                String cat(int a, int b) { return a + b + "x" + a + b; }
            }
            """;

    private static final String FUNCTIONS_MAIN = """
            #include "common.h"
            #include "r/Functions.h"
            #include <cstdio>
            int main(){
                r::Functions o;
                int a = o.apply(5);
                std::string t = *o.text();
                long sh = o.shift(-1L, 1);
                std::string c = *o.cat(1, 2);
                printf("a=%d sh=%ld c=%s\\n", a, sh, c.c_str());
                return (a == 6 && sh == 9223372036854775807L && c == "3x12"
                        && t == "hello\\nworld\\n") ? 0 : 1;
            }
            """;

    /** Lambdas become functor structs; text blocks and unsigned shift are translated. */
    @Test
    public void lambdasTextBlocksAndShifts() throws Exception {
        Path compiler = CppTestSupport.compiler();
        Path out = CppTestSupport.convert(FUNCTIONS, "r", "Functions", "functions");
        CppTestSupport.compile(out, compiler, "src/r/Functions.cpp", FUNCTIONS_MAIN, "functions_test")
                .assertOk("lambdas and text blocks");
        CppTestSupport.runMerged(out.resolve("functions_test")).assertOk("lambdas and text blocks");
    }

    private static final String PATTERN = """
            package r;
            public class Patterns {
                interface Shape {}
                static class Circle implements Shape { int r = 2; }
                static class Square implements Shape { int s = 3; }
                int area(Object o) {
                    if (o instanceof Circle c) {
                        return c.r * c.r;
                    }
                    if (o instanceof Shape s) {
                        return 1;
                    }
                    return -1;
                }
            }
            """;

    private static final String PATTERN_MAIN = """
            #include "common.h"
            #include "r/Patterns.h"
            #include "r/Patterns_Circle.h"
            #include <cstdio>
            int main(){
                r::Patterns p;
                r::Patterns_Circle c;
                int a = p.area(&c);
                int b = p.area(nullptr);
                printf("a=%d b=%d\\n", a, b);
                return (a == 4 && b == -1) ? 0 : 1;
            }
            """;

    /** Pattern variables are declared before the test and used in the body. */
    @Test
    public void instanceofPatterns() throws Exception {
        Path compiler = CppTestSupport.compiler();
        Path out = CppTestSupport.convert(PATTERN, "r", "Patterns", "patterns");
        CppTestSupport.compile(out, compiler,
                        java.util.Arrays.asList(out.resolve("src/r/Patterns.cpp")),
                        PATTERN_MAIN, "patterns_test")
                .assertOk("instanceof patterns");
        CppTestSupport.runMerged(out.resolve("patterns_test")).assertOk("instanceof patterns");
    }

    /** Every converted source class is forward declared in common.h. */
    @Test
    public void commonHeaderForwardsSourceClasses() throws Exception {
        Path out = CppTestSupport.convert(CONTROL_FLOW, "r", "Flow", "forwards");
        String common = CppTestSupport.generated(out, "common.h");
        CppTestSupport.assertContains(common, "class Flow;");
    }

    /** A second conversion in the same JVM must not inherit the first run's stubs. */
    @Test
    public void consecutiveConversionsDoNotLeakState() throws Exception {
        String withStub = """
                package r;
                public class UsesDate {
                    public long stamp() { return new java.util.Date().getTime(); }
                }
                """;
        Path first = CppTestSupport.convert(withStub, "r", "UsesDate", "leak1");
        org.junit.Assert.assertTrue("expected a Date stub in the first run",
                java.nio.file.Files.exists(first.resolve("lib/java/util/Date.h")));

        Path second = CppTestSupport.convert(CONTROL_FLOW, "r", "Flow", "leak2");
        org.junit.Assert.assertFalse("stub leaked into second conversion",
                java.nio.file.Files.exists(second.resolve("lib/java/util/Date.h")));
    }

    private static final String RECORDS = """
            package r;
            public class Model {
                interface Named { String name(); }
                enum Color implements Named {
                    RED("r"), GREEN("g");
                    private final String label;
                    Color(String label) { this.label = label; }
                    public String name() { return label; }
                }
                record Point(int x, int y) {
                    Point {
                        if (x < 0) throw new IllegalArgumentException("neg");
                    }
                    public String toString() { return "P" + x + "," + y; }
                }
            }
            """;

    private static final String RECORDS_MAIN = """
            #include "common.h"
            #include "r/Model.h"
            #include "r/Model_Color.h"
            #include "r/Model_Point.h"
            #include <cstdio>
            int main(){
                r::Model_Point p(3, 4);
                std::string t = *p.toString();
                bool eq = p.equals(new r::Model_Point(3, 4));
                r::Model_Color* c = r::Model_Color::RED;
                std::string n = *c->name();
                printf("t=%s eq=%d n=%s ord=%d\\n", t.c_str(), (int)eq, n.c_str(), c->ordinal());
                return (t == "P3,4" && eq && n == "r" && c->ordinal() == 0) ? 0 : 1;
            }
            """;

    /** Compact constructors, user toString overrides and enum interfaces. */
    @Test
    public void recordsAndEnumInterfaces() throws Exception {
        Path compiler = CppTestSupport.compiler();
        Path out = CppTestSupport.convert(RECORDS, "r", "Model", "records");
        CppTestSupport.compile(out, compiler,
                        java.util.Arrays.asList(out.resolve("src/r/Model.cpp")),
                        RECORDS_MAIN, "records_test")
                .assertOk("records");
        CppTestSupport.runMerged(out.resolve("records_test")).assertOk("records");
    }

    /** CLI include/exclude filters are honored. */
    @Test
    public void cliFiltersSelectClasses() throws Exception {
        Path src = java.nio.file.Files.createTempDirectory("j2cpp-filter-src");
        java.nio.file.Files.createDirectories(src.resolve("r"));
        java.nio.file.Files.write(src.resolve("r/Keep.java"),
                "package r; public class Keep { public int v() { return 1; } }"
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        java.nio.file.Files.write(src.resolve("r/Drop.java"),
                "package r; public class Drop { public int v() { return 2; } }"
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        Path out = java.nio.file.Files.createTempDirectory("j2cpp-filter-out");

        boolean old = com.mesut.j2cpp.Config.useMappers;
        int status;
        try {
            status = com.mesut.j2cpp.Cmd.execute(new String[]{
                    "-src", src.toString(), "-out", out.toString(),
                    "-include-class", "r.Keep"});
        }
        finally {
            com.mesut.j2cpp.Config.useMappers = old;
        }
        assertEquals("conversion failed", 0, status);
        org.junit.Assert.assertTrue("Keep not converted",
                java.nio.file.Files.exists(out.resolve("src/r/Keep.cpp")));
        org.junit.Assert.assertFalse("Drop should have been excluded",
                java.nio.file.Files.exists(out.resolve("src/r/Drop.cpp")));
    }

    private static final String JRE_MODEL = """
            package r;
            public class Model {
                interface Named { String name(); }
                enum Color implements Named {
                    RED("r"), GREEN("g");
                    private final String label;
                    Color(String label) { this.label = label; }
                    public String name() { return label; }
                }
                static class Base { int x; Base(int x) { this.x = x; } int v() { return x; } }
                static class Sub extends Base { Sub(int x) { super(x); } int v() { return x * 2; } }
                static class Shapes {
                    interface I { int add(int a, int b); }
                    int anon() { I i = new I() { public int add(int a, int b) { return a + b; } }; return i.add(2, 3); }
                    int local(int x) {
                        final int base = x;
                        class Helper implements I {
                            int v;
                            Helper(int v) { this.v = v; }
                            public int add(int a, int b) { return a + b + base + v; }
                        }
                        I h = new Helper(4);
                        return h.add(1, 2);
                    }
                }
                record Point(int x, int y) {
                    Point { if (x < 0) throw new IllegalArgumentException("neg"); }
                    public String toString() { return "P" + x + "," + y; }
                }
                public static int main(String[] a) {
                    Shapes s = new Shapes();
                    int r = s.anon() + s.local(10);
                    Base b = new Sub(3);
                    r += b.v();
                    r += Color.RED.name().length();
                    r += new Point(3, 4).toString().length();
                    return r;
                }
            }
            """;

    private static final String JRE_MODEL_MAIN = """
            #include "common.h"
            #include "r/Model.h"
            #include "r/Model_Color.h"
            #include "r/Model_Point.h"
            #include <cstdio>
            int main(){ int r = r::Model::main(nullptr); printf("r=%d\\n", r); return r == 33 ? 0 : 1; }
            """;

    /** The JRE (default) mode must support records, enums and local/anonymous classes. */
    @Test
    public void jreModeCoversRecordsEnumsAndClasses() throws Exception {
        Path compiler = CppTestSupport.compiler();
        Path out = CppTestSupport.convertNoMappers(JRE_MODEL, "r", "Model", "jremodel");
        CppTestSupport.assertContains(CppTestSupport.generated(out, "r/Model_Point.h"),
                "java::lang::String* toString()");
        CppTestSupport.compile(out, compiler, "src/r/Model.cpp", JRE_MODEL_MAIN, "jremodel_test")
                .assertOk("JRE records/enums/classes");
        CppTestSupport.runMerged(out.resolve("jremodel_test")).assertOk("JRE records/enums/classes");
    }
}
