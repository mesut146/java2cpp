package com.mesut;

import org.junit.Test;

import java.nio.file.Path;


/** Source subclasses of a compiled classpath base must link against the stub. */
public class ClasspathBaseTest {

    private static final String BASE = """
            package base;
            public class Base { public int value() { return 1; } }
            """;

    private static final String JAVA = """
            package ov;
            public class Ov extends base.Base {
                @Override public int value() { return 2; }
                public static int main(String[] a) { return new Ov().value() == 2 ? 1 : 0; }
            }
            """;

    private static final String MAIN = """
            #include "common.h"
            #include "ov/Ov.h"
            #include <cstdio>
            int main(){
                int r = ov::Ov::main(nullptr);
                printf("r=%d\\n", r);
                return r == 1 ? 0 : 1;
            }
            """;

    @Test
    public void classpathBaseStubIsIncludedAndLinks() throws Exception {
        Path classes = CppTestSupport.javac(CppTestSupport.writeSource("base", "Base", BASE));

        Path compiler = CppTestSupport.compiler();
        Path out = CppTestSupport.convertWithClasspath(JAVA, "ov", "Ov", "cp-base", classes);

        String header = CppTestSupport.generated(out, "ov/Ov.h");
        CppTestSupport.assertContains(header, "#include \"lib/base/Base.h\"");

        CppTestSupport.compile(out, compiler, "src/ov/Ov.cpp", MAIN, "cp_base_test")
                .assertOk("classpath base test");
        CppTestSupport.runMerged(out.resolve("cp_base_test")).assertOk("classpath base test");
    }
}
