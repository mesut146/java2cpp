package com.mesut.j2cpp;

import com.mesut.j2cpp.ast.CClass;
import org.eclipse.jdt.core.dom.*;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;

public class Logger {
    public static boolean hasErrors = false;
    static PrintWriter writer;

    /** Reset error tracking before a new conversion. */
    public static void reset() {
        hasErrors = false;
    }

    public static void init(Path file) throws IOException {
        //do not leak the previous run's handle if this JVM converts more than once
        if (writer != null) {
            writer.close();
        }
        if (!Files.exists(file)) {
            Files.createDirectories(file.getParent());
            Files.createFile(file);
        }
        writer = new PrintWriter(file.toFile());
    }

    public static void log(CClass cc, String msg) {
        log(String.format("'%s' %s", cc.getType(), msg));
        hasErrors = true;
    }

    public static void log(ITypeBinding cc, String msg) {
        log(String.format("'%s' %s", cc.getBinaryName(), msg));
        hasErrors = true;
    }


    public static void log(String msg) {
        if (writer != null) {
            writer.println(msg);
            writer.flush();
        }
    }

    //a warning is logged but does not fail the conversion (hasErrors stays
    //false): used for informational notes and mapper hints, while log(...)
    //marks constructs the converter could not lower faithfully
    public static void warn(CClass cc, String msg) {
        warn(String.format("'%s' %s", cc.getType(), msg));
    }

    public static void warn(ITypeBinding cc, String msg) {
        warn(String.format("'%s' %s", cc.getBinaryName(), msg));
    }

    public static void warn(String msg) {
        log("warning: " + msg);
    }

    public static void logBinding(CClass cc, String name) {
        hasErrors = true;
        log(cc, String.format("binding is null for expr '%s'", name));
    }
    public static void logBinding(ITypeBinding cc, String name) {
        hasErrors = true;
        log(cc, String.format("binding is null for expr '%s'", name));
    }
}
