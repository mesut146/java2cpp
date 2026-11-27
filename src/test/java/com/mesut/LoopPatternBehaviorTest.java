package com.mesut;

import org.junit.Test;

import java.nio.file.Path;

import static org.junit.Assert.assertEquals;

/**
 * A pattern in a while/do condition must be re-tested (and re-bound) on every
 * iteration, exactly like Java: the declarations are hoisted INSIDE a
 * while(true) loop and a continue jumps back to the test. Covered shapes:
 * plain while, do-while (test after body), plain continue, labeled continue.
 */
public class LoopPatternBehaviorTest {

    private static final String PROGRAM = """
            package w;
            public class W {
                public static class Base { }
                public static class Sub extends Base {
                    public int len() { return 3; }
                }
                public static int whileLoop(Object o) {
                    int n = 0;
                    while (o instanceof Sub s) {
                        n += s.len();
                        o = new Base();
                    }
                    return n;
                }
                public static int doLoop(Object o) {
                    int n = 0;
                    do {
                        n++;
                        if (n == 1) o = new Base();
                    } while (o instanceof Sub s);
                    return n;
                }
                public static int continueLoop(Object o) {
                    int n = 0;
                    while (o instanceof Sub s) {
                        n += s.len();
                        o = new Base();
                        continue;
                    }
                    return n;
                }
                public static int labeled(Object o) {
                    int n = 0;
                    outer:
                    while (o instanceof Sub s) {
                        n += s.len();
                        o = new Base();
                        continue outer;
                    }
                    return n;
                }
                public static int test() {
                    String tag = "loop";//a String member access pulls its lib stubs in JRE mode
                    int base = whileLoop(new Sub()) * 1000 + doLoop(new Sub()) * 100
                            + continueLoop(new Sub()) * 10 + labeled(new Sub());
                    return tag.equals("loop") ? base : -1;
                }
            }
            """;

    private static final String RUNNER = """
            package w;
            public class Runner {
                public static void main(String[] a) {
                    System.out.println(W.test());
                }
            }
            """;

    private static final String MAIN = """
            #include "common.h"
            #include "w/W.h"
            #include <cstdio>
            int main(){
                printf("%d\\n", w::W::test());
                return 0;
            }
            """;

    @Test
    public void loopPatternsRetestPerIterationJreMode() throws Exception {
        assertMatchesJvm(CppTestSupport.convertNoMappers(PROGRAM, "w", "W", "looppjre"),
                "looppjre_test");
    }

    @Test
    public void loopPatternsRetestPerIterationMapperMode() throws Exception {
        assertMatchesJvm(CppTestSupport.convert(PROGRAM, "w", "W", "looppmap"),
                "loopp_test");
    }

    private static void assertMatchesJvm(Path out, String exe) throws Exception {
        String expected = CppTestSupport.jvmRun(PROGRAM, "W", RUNNER, "w");
        Path compiler = CppTestSupport.compiler();
        CppTestSupport.compile(out, compiler, "src/w/W.cpp", MAIN, exe).assertOk("loop pattern test");
        CppTestSupport.RunResult actual = CppTestSupport.runMerged(out.resolve(exe));
        actual.assertOk("loop pattern test");
        assertEquals("C++ output must match JVM:\n" + actual.output,
                expected.trim(), actual.output.trim());
    }
}
