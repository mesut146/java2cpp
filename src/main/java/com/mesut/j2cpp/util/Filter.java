package com.mesut.j2cpp.util;

import com.mesut.j2cpp.Util;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class Filter {
    boolean includeAll = true;
    List<PackageName> includeDirs = new ArrayList<>();
    List<String> excludeDirs = new ArrayList<>();
    List<String> includeClasses = new ArrayList<>();
    List<String> excludeClasses = new ArrayList<>();
    Path srcDir;


    public Filter(Path srcDir) {
        this.srcDir = srcDir;
    }

    public void addIncludeDir(String prefix) {
        includeAll = false;
        prefix = prefix.replace('.', '/');
        includeDirs.add(new PackageName(prefix));
    }

    public void addExcludeDir(String prefix) {
        excludeDirs.add(prefix);
    }

    public void addIncludeClass(String name) {
        includeAll = false;
        name = Util.trimSuffix(name, ".java");
        includeClasses.add(name);
    }

    public void addExcludeClass(String name) {
        excludeClasses.add(name);
    }

    public void setIncludeAll(boolean flag) {
        this.includeAll = flag;
    }

    public boolean checkPath(Path file) {
        Path parent = file.getParent();
        String clsName = Util.trimSuffix(srcDir.relativize(file).toString(), ".java");
        //exclusions win regardless of includes
        for (String ex : excludeDirs) {
            if (parent != null && parent.endsWith(ex)) {
                return false;
            }
        }
        for (String cls : excludeClasses) {
            if (clsName.endsWith(cls.replace(".", "/"))) {
                return false;
            }
        }
        if (includeDirs.isEmpty() && includeClasses.isEmpty()) {
            return includeAll;
        }
        for (PackageName name : includeDirs) {
            if (parent != null && parent.endsWith(name.getString())) {
                return true;
            }
        }
        for (String cls : includeClasses) {
            if (clsName.endsWith(cls.replace(".", "/"))) {
                return true;
            }
        }
        return false;
    }
}
