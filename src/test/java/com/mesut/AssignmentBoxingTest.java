package com.mesut;

import org.junit.Test;

import java.nio.file.Path;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

/**
 * Java autoboxes on plain assignment to an Object-typed target (o = 42);
 * declarations and call arguments already boxed, the assignment operator did
 * not (it emitted a raw int, which fails to compile). Both modes must match
 * the JVM. JRE mode checks via equals (Integer::equals), mapper mode via an
 * unboxing cast, because a mapped String is not an Object* there.
 */
public class AssignmentBoxingTest {

    private static final String JRE_PROGRAM = """
            package b;
            public class B {
                public static int test() {
                    String tag = "b";//a String member access pulls its lib stubs in JRE mode
                    Object o = tag;
                    o = 42;                       //plain assignment: must box
                    Object p = tag;
                    p = 7;                        //int boxes too
                    int a = (Integer) o;          //unboxing cast from Object: was unbox<int>(o)->intValue()
                    int b = (Integer) p;
                    int c = (Integer) o + 1;      //cast in arithmetic
                    Integer w = (Integer) o;      //wrapper-typed cast, unboxed later
                    int d = w;
                    return (a == 42 && b == 7 && c == 43 && d == 42 && tag.equals("b")) ? 42 : -1;
                }
            }
            """;

    private static final String MAPPER_PROGRAM = """
            package b;
            public class B {
                public static int test() {
                    Object o = Integer.valueOf(1);
                    o = 42;                       //plain assignment: must box
                    Object p = Integer.valueOf(2);
                    p = 7;
                    int a = (Integer) o;          //unboxing cast works in mapper mode
                    int b = (Integer) p;
                    return (a == 42 && b == 7) ? 42 : -1;
                }
            }
            """;

    private static final String RUNNER = """
            package b;
            public class Runner {
                public static void main(String[] a) {
                    System.out.println(B.test());
                }
            }
            """;

    private static final String MAIN = """
            #include "common.h"
            #include "b/B.h"
            #include <cstdio>
            int main(){
                printf("%d\\n", b::B::test());
                return 0;
            }
            """;

    @Test
    public void assignmentToObjectBoxesJreMode() throws Exception {
        Path out = CppTestSupport.convertNoMappers(JRE_PROGRAM, "b", "B", "boxassjre");
        String cpp = CppTestSupport.generated(out, "src/b/B.cpp");
        CppTestSupport.assertContains(cpp, "new java::lang::Integer(42)");
        CppTestSupport.assertContains(cpp, "new java::lang::Integer(7)");
        //the unboxing cast must cast to the real wrapper and unbox once (JRE mode
        //boxes to java::lang::Integer, which ::j2cpp::unbox cannot see)
        CppTestSupport.assertContains(cpp, "dynamic_cast<java::lang::Integer*>(o)->intValue()");
        assertFalse("double unbox in:\n" + cpp, cpp.contains("->intValue()->intValue()"));
        CppTestSupport.assertContains(CppTestSupport.log(out), "primitive boxed to its Java wrapper");
        assertMatchesJvm(out, JRE_PROGRAM, "boxassjre_test");
    }

    @Test
    public void assignmentToObjectBoxesMapperMode() throws Exception {
        Path out = CppTestSupport.convert(MAPPER_PROGRAM, "b", "B", "boxassmap");
        String cpp = CppTestSupport.generated(out, "src/b/B.cpp");
        CppTestSupport.assertContains(cpp, "new ::j2cpp::Box<int>(42)");
        CppTestSupport.assertContains(cpp, "new ::j2cpp::Box<int>(7)");
        CppTestSupport.assertContains(CppTestSupport.log(out), "primitive boxed for Object-typed target");
        assertMatchesJvm(out, MAPPER_PROGRAM, "boxass_test");
    }

    private static void assertMatchesJvm(Path out, String program, String exe) throws Exception {
        String expected = CppTestSupport.jvmRun(program, "B", RUNNER, "b");
        Path compiler = CppTestSupport.compiler();
        CppTestSupport.compile(out, compiler, "src/b/B.cpp", MAIN, exe).assertOk("assignment boxing test");
        CppTestSupport.RunResult actual = CppTestSupport.runMerged(out.resolve(exe));
        actual.assertOk("assignment boxing test");
        assertEquals("C++ output must match JVM:\n" + actual.output,
                expected.trim(), actual.output.trim());
    }
}
