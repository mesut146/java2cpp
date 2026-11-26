package com.mesut;

import org.junit.Test;

import java.nio.file.Path;


/** Verifies that an inner class can read and write an enclosing field at runtime. */
public class InnerClassBehaviorTest {

    private static final String JAVA =
            "package i;\n" +
            "public class Inner {\n" +
            "    int value = 10;\n" +
            "    class Child {\n" +
            "        int read() { return value; }\n" +
            "        void write(int v) { value = v; }\n" +
            "    }\n" +
            "    int test() {\n" +
            "        Child c = new Child();\n" +
            "        int a = c.read();\n" +
            "        c.write(99);\n" +
            "        return a * 100 + value;\n" +
            "    }\n" +
            "}\n";

    private static final String MAIN =
            "#include \"common.h\"\n" +
            "#include \"i/Inner.h\"\n" +
            "#include <cstdio>\n" +
            "int main(){\n" +
            "    i::Inner o; o.value = 10;\n" +
            "    int r = o.test();\n" +
            "    printf(\"r=%d value=%d\\n\", r, o.value);\n" +
            "    return (r == 1099 && o.value == 99) ? 0 : 1;\n" +
            "}\n";

    @Test
    public void innerClassAccessesOuterField() throws Exception {
        Path compiler = CppTestSupport.compiler();

        Path out = CppTestSupport.convert(JAVA, "i", "Inner", "inner");

        CppTestSupport.compile(out, compiler, "src/i/Inner.cpp", MAIN, "inner_test")
                .assertOk("inner");
        CppTestSupport.runMerged(out.resolve("inner_test")).assertOk("inner");
    }

    //qualified Outer.this (direct, two levels deep, inside a lambda) and
    //qualified Outer.super must resolve through the _parent_ref chain
    private static final String QUALIFIED_JAVA =
            "package i;\n" +
            "public class Qual {\n" +
            "    static class Base {\n" +
            "        String name() { return \"base\"; }\n" +
            "    }\n" +
            "    int v = 7;\n" +
            "    String lam = \"\";\n" +
            "    class Outer extends Base {\n" +
            "        int v = 3;\n" +
            "        class Inner extends Base {\n" +
            "            int v = 1;\n" +
            "            String name() { return \"inner+\" + Outer.super.name(); }\n" +
            "            int all() { return v + Outer.this.v + Qual.this.v; }\n" +
            "        }\n" +
            "        void run() {\n" +
            "            Runnable r = () -> { lam = \"lam \" + Qual.this.v + \"/\" + Outer.this.v; };\n" +
            "            r.run();\n" +
            "        }\n" +
            "    }\n" +
            "    int test() {\n" +
            "        Outer o = new Outer();\n" +
            "        Outer.Inner i = o.new Inner();\n" +
            "        o.run();\n" +
            "        return i.all() * 100 + v + i.name().length() + lam.length();\n" +
            "    }\n" +
            "}\n";

    private static final String QUALIFIED_MAIN =
            "#include \"common.h\"\n" +
            "#include \"i/Qual.h\"\n" +
            "#include <cstdio>\n" +
            "int main(){\n" +
            "    i::Qual q;\n" +
            "    int r = q.test();\n" +
            "    printf(\"r=%d\\n\", r);\n" +
            "    return r == 1124 ? 0 : 1;\n" +
            "}\n";

    @Test
    public void qualifiedThisAndSuperResolveThroughParentChain() throws Exception {
        Path compiler = CppTestSupport.compiler();

        Path out = CppTestSupport.convert(QUALIFIED_JAVA, "i", "Qual", "qual");

        CppTestSupport.compile(out, compiler, "src/i/Qual.cpp", QUALIFIED_MAIN, "qual_test")
                .assertOk("qualified this/super");
        CppTestSupport.runMerged(out.resolve("qual_test")).assertOk("qualified this/super");
    }
}
