package com.mesut.j2cpp.util;

import com.mesut.j2cpp.Util;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Selects which source files are converted. Directories are matched as package
 * prefixes relative to the source root, classes by fully-qualified or simple name.
 */
public class Filter {
    boolean includeAll = true;
    List<String> includeDirs = new ArrayList<>();
    List<String> excludeDirs = new ArrayList<>();
    List<String> includeClasses = new ArrayList<>();
    List<String> excludeClasses = new ArrayList<>();
    Path srcDir;

    public Filter(Path srcDir) {
        this.srcDir = srcDir;
    }

    public void addIncludeDir(String prefix) {
        includeAll = false;
        if (!prefix.isEmpty()) includeDirs.add(normalize(prefix));
    }

    public void addExcludeDir(String prefix) {
        if (!prefix.isEmpty()) excludeDirs.add(normalize(prefix));
    }

    public void addIncludeClass(String name) {
        includeAll = false;
        includeClasses.add(Util.trimSuffix(name, ".java"));
    }

    public void addExcludeClass(String name) {
        excludeClasses.add(Util.trimSuffix(name, ".java"));
    }

    public void setIncludeAll(boolean flag) {
        this.includeAll = flag;
    }

    public boolean checkPath(Path file) {
        String rel = srcDir.relativize(file).toString().replace('\\', '/');
        String cls = Util.trimSuffix(rel, ".java");
        //exclusions win regardless of includes
        for (String ex : excludeDirs) {
            if (inDir(rel, ex)) return false;
        }
        for (String ex : excludeClasses) {
            if (matchesClass(cls, ex)) return false;
        }
        if (includeDirs.isEmpty() && includeClasses.isEmpty()) {
            return includeAll;
        }
        for (String dir : includeDirs) {
            if (inDir(rel, dir)) return true;
        }
        for (String clazz : includeClasses) {
            if (matchesClass(cls, clazz)) return true;
        }
        return false;
    }

    /** true when the file lives in the package directory or one below it. */
    private static boolean inDir(String rel, String dir) {
        return rel.equals(dir) || rel.startsWith(dir + "/");
    }

    /** match on the full relative path, or on a trailing fully-qualified name. */
    private static boolean matchesClass(String cls, String name) {
        String normalized = name.replace('.', '/');
        return cls.equals(normalized) || cls.endsWith("/" + normalized);
    }

    private static String normalize(String prefix) {
        return prefix.replace('.', '/').replace('\\', '/');
    }
}
