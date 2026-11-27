package com.mesut;

import org.junit.Test;

import java.nio.file.Path;

import static org.junit.Assert.assertEquals;

/**
 * A Java class has exactly one java.lang.Object; C++ must model that with
 * virtual inheritance of the runtime Object root. The classic break is a
 * "diamond" (class extends Base implements Shape) where Object is reached
 * through both the superclass and the interface: without virtual bases the
 * two Object subobjects diverge and a dispatch through the interface view
 * lands on the empty one.
 */
public class SharedObjectRootTest {

    private static final String JAVA = """
            package r;
            interface Shape { int area(); }
            class Base implements Shape {
                public int area() { return 3; }
                public String toString() { return "Base"; }
            }
            class Square extends Base implements Shape {
                public int area() { return 57; }
            }
            public class R {
                static int test() {
                    Square sq = new Square();
                    Shape shape = sq;
                    Object viaShape = shape;
                    Object viaBase = (Base) sq;
                    return sq.area() + shape.area()
                            + viaShape.toString().length()
                            + viaBase.getClass().getName().length();
                }
            }
            """;

    private static final String RUNNER = """
            package r;
            public class Runner {
                public static void main(String[] a) {
                    System.out.println(R.test());
                }
            }
            """;

    private static final String MAIN = """
            #include "common.h"
            #include "r/R.h"
            #include <cstdio>
            int main(){
                printf("%d\\n", r::R::test());
                return 0;
            }
            """;

    @Test
    public void oneObjectSubobjectAcrossClassAndInterfacePaths() throws Exception {
        Path compiler = CppTestSupport.compiler();

        // ground truth from a real JVM
        String expected = CppTestSupport.jvmRun(JAVA, "R", RUNNER, "r");

        Path out = CppTestSupport.convertNoMappers(JAVA, "r", "R", "sor");

        // the shared root must be a virtual base on the interface edge too
        String iface = CppTestSupport.generated(out, "r/Shape.h");
        CppTestSupport.assertContains(iface, "public virtual java::lang::Object");

        CppTestSupport.compile(out, compiler, "src/r/R.cpp", MAIN, "sor_test")
                .assertOk("shared Object root");
        CppTestSupport.RunResult actual =
                CppTestSupport.runMerged(out.resolve("sor_test"));
        actual.assertOk("shared Object root");
        assertEquals("C++ output must match Java:\n" + actual.output,
                expected, actual.output.trim());
    }
}
