package com.mesut;

import org.junit.Test;

import java.nio.file.Path;

import static org.junit.Assert.assertEquals;

/** Exceptions in -no-mappers mode must carry message, cause and suppressed data. */
public class JreExceptionRuntimeTest {

    private static final String PROGRAM = """
            package e;
            public class E {
                static int test() {
                    int r = 0;
                    try {
                        throw new RuntimeException("boom");
                    } catch (RuntimeException ex) {
                        if ("boom".equals(ex.getMessage())) r += 1;
                        ex.initCause(new IllegalStateException("cause"));
                        if ("cause".equals(ex.getCause().getMessage())) r += 2;
                        ex.addSuppressed(new IllegalArgumentException("supp"));
                        if (ex.getSuppressed().length == 1) r += 4;
                        if (ex.toString().contains("boom")) r += 8;
                    }
                    try {
                        throw new IllegalArgumentException("bad");
                    } catch (Exception ex) {
                        if ("bad".equals(ex.getMessage())) r += 16;
                    }
                    return r;
                }
            }
            """;

    private static final String RUNNER = """
            package e;
            public class Runner {
                public static void main(String[] a) {
                    System.out.println(E.test());
                }
            }
            """;

    private static final String MAIN = """
            #include "common.h"
            #include "e/E.h"
            #include <cstdio>
            int main(){
                printf("%d\\n", e::E::test());
                return 0;
            }
            """;

    @Test
    public void exceptionsMatchJvm() throws Exception {
        String expected = CppTestSupport.jvmRun(PROGRAM, "E", RUNNER, "e");

        Path compiler = CppTestSupport.compiler();
        Path out = CppTestSupport.convertNoMappers(PROGRAM, "e", "E", "jreex");
        CppTestSupport.compile(out, compiler, "src/e/E.cpp", MAIN, "jreex_test")
                .assertOk("JRE exception test");
        CppTestSupport.RunResult actual = CppTestSupport.runMerged(out.resolve("jreex_test"));
        actual.assertOk("JRE exception test");
        assertEquals("C++ exception output must match JVM:\n" + actual.output,
                expected, actual.output.trim());
    }
}
