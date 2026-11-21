package com.mesut.j2cpp.util;

//represents single package name like java/lang or java.io
public class PackageName {
    String name;

    public PackageName(String name) {
        this.name = name;
    }

    public String getString() {
        return name;
    }
}
