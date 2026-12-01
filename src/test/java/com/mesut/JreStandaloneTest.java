package com.mesut;

import org.junit.Assume;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Builds the hand-written C++ runtime on its own and runs its C++-only test
 * suite (jre/tests). No Java sources and no converter are involved, so a broken
 * runtime header is reported here in seconds instead of only through the
 * end-to-end runtime tests.
 */
@Category(SlowTest.class)
public class JreStandaloneTest {

    @Test
    public void runtimeBuildsAndPassesItsOwnTests() throws Exception {
        Path cmake = tool("cmake");
        Path ctest = tool("ctest");
        Path gxx = tool("g++");
        Assume.assumeTrue("cmake not available", cmake != null);
        Assume.assumeTrue("ctest not available", ctest != null);
        Assume.assumeTrue("g++ is not available", gxx != null);
        Path ccache = tool("ccache");

        Path build = Path.of("target", "jre-standalone");
        Files.createDirectories(build);

        List<String> configure = new ArrayList<>(Arrays.asList(
                cmake.toString(), "-S", "jre", "-B", build.toString(),
                "-DCMAKE_BUILD_TYPE=",
                "-DCMAKE_CXX_COMPILER=" + gxx,
                //also compile every runtime header in isolation
                "-DJ2CPP_JRE_HEADER_CHECK=ON"));
        if (ccache != null) {
            configure.add("-DCMAKE_CXX_COMPILER_LAUNCHER=" + ccache);
        }
        run(configure, "cmake configure", 120);

        run(Arrays.asList(cmake.toString(), "--build", build.toString(),
                "-j" + Runtime.getRuntime().availableProcessors()), "cmake build", 300);

        run(Arrays.asList(ctest.toString(), "--test-dir", build.toString(),
                "--output-on-failure"), "ctest", 120);
    }

    private static Path tool(String name) {
        return Arrays.stream(System.getenv("PATH").split(":"))
                .map(Path::of).map(dir -> dir.resolve(name))
                .filter(Files::isExecutable)
                .findFirst().orElse(null);
    }

    private static void run(List<String> command, String what, int timeoutSeconds) throws Exception {
        ProcessBuilder builder = new ProcessBuilder(command).redirectErrorStream(true);
        Process process = builder.start();
        String log = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        boolean done = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
        if (!done) process.destroyForcibly();
        assertEquals(what + " failed:\n" + log, 0, done ? process.exitValue() : -1);
        if (what.equals("ctest")) {
            assertTrue(what + " did not report success:\n" + log, log.contains("100% tests passed"));
        }
    }
}
