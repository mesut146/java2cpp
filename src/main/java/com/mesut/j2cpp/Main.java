package com.mesut.j2cpp;

/**
 * Entry point for build configurations that reference com.mesut.j2cpp.Main.
 * All argument handling lives in {@link Cmd}; this wrapper turns its result into
 * a process exit status.
 */
public class Main {

    public static void main(String[] args) {
        int status = Cmd.execute(args);
        if (status != Cmd.OK) {
            System.exit(status);
        }
    }
}
