package com.mesut;

import org.junit.Test;

import java.nio.file.Path;


/** Verifies that a record generates fields, constructor, accessors and method bodies. */
public class RecordBehaviorTest {

    private static final String JAVA =
            "package r;\n" +
            "public class Rect {\n" +
            "    public record Circle(double radius) {\n" +
            "        public double scaled(double k) { return radius * k; }\n" +
            "    }\n" +
            "}\n";

    private static final String MAIN =
            "#include \"common.h\"\n" +
            "#include \"r/Rect_Circle.h\"\n" +
            "#include <cstdio>\n" +
            "int main(){\n" +
            "    r::Rect_Circle c(2.0);\n" +
            "    printf(\"r=%f scaled=%f\\n\", c.radius(), c.scaled(3.0));\n" +
            "    return (c.radius() == 2.0 && c.scaled(3.0) == 6.0) ? 0 : 1;\n" +
            "}\n";

    @Test
    public void recordAccessorsAndMethods() throws Exception {
        Path compiler = CppTestSupport.compiler();

        Path out = CppTestSupport.convert(JAVA, "r", "Rect", "rec");

        CppTestSupport.compile(out, compiler, "src/r/Rect.cpp", MAIN, "rec_test")
                .assertOk("rec");
        CppTestSupport.runMerged(out.resolve("rec_test")).assertOk("rec");
    }

    //record deconstruction patterns: o instanceof Point(int x, int y),
    //nested patterns, && guards, and sibling ifs reusing the same names
    private static final String PATTERN_JAVA =
            "package r;\n" +
            "public class Pat {\n" +
            "    public record Point(int x, int y) {}\n" +
            "    public record Line(Point a, Point b) {}\n" +
            "    static int test(Object o) {\n" +
            "        int r = 0;\n" +
            "        if (o instanceof Point(int x, int y)) {\n" +
            "            r += x + y;\n" +
            "        }\n" +
            "        if (o instanceof Point(int x, int y) && x > y) {\n" +
            "            r += 100;\n" +
            "        }\n" +
            "        if (o instanceof Line(Point(int ax, int ay), Point(int bx, int by))) {\n" +
            "            r += ax * 1000 + ay * 100 + bx * 10 + by;\n" +
            "        }\n" +
            "        Object n = new Line(new Point(0, 0), new Point(0, 0));\n" +
            "        if (n instanceof Point(int x, int y)) {\n" +
            "            r += 7;\n" +
            "        }\n" +
            "        return r;\n" +
            "    }\n" +
            "    static int run() {\n" +
            "        return test(new Point(3, 4)) + test(new Line(new Point(1, 2), new Point(5, 6)))\n" +
            "                + test(new Point(9, 2));\n" +
            "    }\n" +
            "}\n";

    private static final String PATTERN_MAIN =
            "#include \"common.h\"\n" +
            "#include \"r/Pat.h\"\n" +
            "#include <cstdio>\n" +
            "int main(){\n" +
            "    int v = r::Pat::run();\n" +
            "    printf(\"v=%d\\n\", v);\n" +
            "    return v == 1374 ? 0 : 1;\n" +
            "}\n";

    @Test
    public void recordDeconstructionPatterns() throws Exception {
        Path compiler = CppTestSupport.compiler();

        Path out = CppTestSupport.convert(PATTERN_JAVA, "r", "Pat", "pat");

        CppTestSupport.compile(out, compiler, "src/r/Pat.cpp", PATTERN_MAIN, "pat_test")
                .assertOk("record patterns");
        CppTestSupport.runMerged(out.resolve("pat_test")).assertOk("record patterns");
    }
}
