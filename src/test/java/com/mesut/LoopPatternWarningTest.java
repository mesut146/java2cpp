package com.mesut;

import org.junit.Test;

import java.nio.file.Path;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * A pattern in a while/do condition is hoisted before the loop, so the test
 * runs once instead of per iteration (Java semantics). That must never be
 * silent: the generated C++ carries a /* j2cpp: ... *\/ comment and log.txt
 * records it at error level. Patterns in an if condition are unaffected.
 */
public class LoopPatternWarningTest {

    private static final String JAVA = """
            package w;
            public class W {
                public static int loop(Object o) {
                    int n = 0;
                    while (o instanceof String s) {
                        n += s.length();
                        break;
                    }
                    do {
                        n++;
                    } while (o instanceof String s);
                    if (o instanceof String s) {
                        n += s.length();
                    }
                    return n;
                }
            }
            """;

    @Test
    public void loopPatternHoistingIsLoggedAndCommented() throws Exception {
        Path out = CppTestSupport.convert(JAVA, "w", "W", "loopwarn");
        String cpp = CppTestSupport.generated(out, "src/w/W.cpp");
        String log = CppTestSupport.log(out);
        //two loops (while + do) each get a note; the if does not
        int notes = cpp.split("tested once before the loop", -1).length - 1;
        assertTrue("expected 2 j2cpp notes in:\n" + cpp, notes == 2);
        assertTrue("log.txt must mention the deviation:\n" + log,
                log.split("tested once before the loop", -1).length - 1 == 2);
    }

    @Test
    public void ifPatternHasNoLoopNote() throws Exception {
        Path out = CppTestSupport.convert("""
                package w;
                public class W {
                    public static int go(Object o) {
                        if (o instanceof String s) return s.length();
                        return 0;
                    }
                }
                """, "w", "W", "ifwarn");
        assertFalse(CppTestSupport.log(out).contains("tested once before the loop"));
        assertFalse(CppTestSupport.generated(out, "src/w/W.cpp").contains("tested once before the loop"));
    }
}
