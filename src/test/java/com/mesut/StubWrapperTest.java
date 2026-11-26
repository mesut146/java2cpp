package com.mesut;

import org.junit.Test;

import java.nio.file.Path;

import static org.junit.Assert.assertTrue;

/** Generated boxed-primitive stubs must be usable and linkable without mappers. */
public class StubWrapperTest {

    private static final String JAVA = """
            package i;
            public class I {
                public static int main(String[] a) {
                    Integer i = 7;
                    Boolean b = true;
                    int x = i.intValue();
                    Integer j = Integer.valueOf(5);
                    return x + j.intValue() + i.hashCode() + (b.booleanValue() ? 1 : 0);
                }
            }
            """;

    private static final String MAIN = """
            #include "common.h"
            #include "i/I.h"
            #include <cstdio>
            int main(){
                int r = i::I::main(nullptr);
                printf("r=%d\\n", r);
                return r == 20 ? 0 : 1;
            }
            """;

    @Test
    public void integerStubStoresAndReturnsItsValue() throws Exception {
        Path compiler = CppTestSupport.compiler();
        Path out = CppTestSupport.convertNoMappers(JAVA, "i", "I", "stub-wrapper");

        //the runtime is split .h/.cpp now: the header declares, the shipped
        //.cpp (built into the j2cppjre CMake module) defines
        String header = CppTestSupport.generated(out, "jre/java/lang/Integer.h");
        assertTrue("constructor declaration missing:\n" + header,
                header.contains("explicit Integer(int v);"));
        assertTrue("unboxing declaration missing:\n" + header,
                header.contains("int intValue() override;"));
        assertTrue("valueOf declaration missing:\n" + header,
                header.contains("static Integer* valueOf(int v);"));

        String cpp = CppTestSupport.generated(out, "jre/java/lang/Integer.cpp");
        assertTrue("constructor does not store the value:\n" + cpp,
                cpp.contains("Integer::Integer(int v) : value_(v) {}"));
        assertTrue("unboxing definition missing:\n" + cpp,
                cpp.contains("int java::lang::Integer::intValue()"));
        assertTrue("valueOf does not use the constructor:\n" + cpp,
                cpp.contains("Integer* java::lang::Integer::valueOf(int v) { return new Integer(v); }"));

        String boolHeader = CppTestSupport.generated(out, "jre/java/lang/Boolean.h");
        assertTrue("Boolean constructor declaration missing:\n" + boolHeader,
                boolHeader.contains("explicit Boolean(bool v);"));
        String boolCpp = CppTestSupport.generated(out, "jre/java/lang/Boolean.cpp");
        assertTrue("Boolean constructor does not store the value:\n" + boolCpp,
                boolCpp.contains("Boolean::Boolean(bool v) : value_(v) {}"));
        assertTrue("Boolean unboxing definition missing:\n" + boolCpp,
                boolCpp.contains("bool java::lang::Boolean::booleanValue() { return value_; }"));

        String forwards = CppTestSupport.generated(out, "lib/lib_common.h");
        assertTrue("nested generic type not forward declared:\n" + forwards,
                forwards.contains("template <typename T>") && forwards.contains("class DynamicConstantDesc;"));

        CppTestSupport.compile(out, compiler, "src/i/I.cpp", MAIN, "stub_wrapper_test")
                .assertOk("stub wrapper test");
        CppTestSupport.runMerged(out.resolve("stub_wrapper_test")).assertOk("stub wrapper test");
    }
}
