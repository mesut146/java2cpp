package com.mesut;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertTrue;

/** A Number loop variable over List<Integer> must box the mapped primitive element. */
public class NumberBoxingTest {

    private static final String JAVA = """
            package n;
            import java.util.*;
            public class N {
                public static int sum(List<? extends Number> xs) {
                    int r = 0;
                    for (Number x : xs) r += x.intValue();
                    return r;
                }
                public static int main(String[] a) {
                    List<Integer> l = new ArrayList<Integer>();
                    l.add(1); l.add(2); l.add(3);
                    return sum(l);
                }
            }
            """;

    private static final String MAIN = """
            #include "common.h"
            #include "n/N.h"
            #include <cstdio>
            int main(){
                int r = n::N::main(nullptr);
                printf("r=%d\\n", r);
                return r == 6 ? 0 : 1;
            }
            """;

    @Test
    public void numberLoopVariableBoxesElements() throws Exception {
        Path compiler = CppTestSupport.compiler();

        Path out = CppTestSupport.convert(JAVA, "n", "N", "num");

        String gen = new String(Files.readAllBytes(out.resolve("src/n/N.cpp")), StandardCharsets.UTF_8);
        assertTrue("Number not mapped:\n" + gen, gen.contains("CppHelper::Number* x"));
        assertTrue("element not boxed:\n" + gen, gen.contains("CppHelper::boxNumber(*it)"));

        CppTestSupport.compile(out, compiler, "src/n/N.cpp", MAIN, "num_test")
                .assertOk("num");
        CppTestSupport.runMerged(out.resolve("num_test")).assertOk("num");
    }

    //unboxing calls on a wrapper mapped to a primitive must not emit "->"
    //(Integer -> int, Boolean -> bool, ...): intValue() is the identity there
    private static final String UNBOX_JAVA = """
            package u;
            public class U {
                public static int main(String[] a) {
                    Integer i = 7;
                    Boolean b = true;
                    Character c = 'x';
                    Long l = 9L;
                    Double d = 2.5;
                    int r = i.intValue() + (int) i.longValue() + (int) i.doubleValue();
                    r += b.booleanValue() ? 1 : 0;
                    r += c.charValue();
                    r += i.hashCode();
                    r += (int) l.longValue() + (int) d.doubleValue();
                    return r;
                }
            }
            """;

    private static final String UNBOX_MAIN = """
            #include "common.h"
            #include "u/U.h"
            #include <cstdio>
            int main(){
                int r = u::U::main(nullptr);
                printf("r=%d\\n", r);
                return r == 160 ? 0 : 1;
            }
            """;

    @Test
    public void unboxMethodsOnMappedPrimitives() throws Exception {
        Path compiler = CppTestSupport.compiler();
        Path out = CppTestSupport.convert(UNBOX_JAVA, "u", "U", "unbox");
        String gen = new String(Files.readAllBytes(out.resolve("src/u/U.cpp")), StandardCharsets.UTF_8);
        assertTrue("unboxing must not use -> on a primitive:\n" + gen, !gen.contains("->intValue()"));
        CppTestSupport.compile(out, compiler, "src/u/U.cpp", UNBOX_MAIN, "unbox_test")
                .assertOk("mapper unbox test");
        CppTestSupport.runMerged(out.resolve("unbox_test")).assertOk("mapper unbox test");
    }
}
