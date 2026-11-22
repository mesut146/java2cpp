package com.mesut.j2cpp;

import com.mesut.j2cpp.Config;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;

/** Hand-written Java runtime classes that replace generated stubs in -no-mappers mode. */
public final class JreRuntime {

    private static final String[] FILES = {
            "implemented.txt",
            "java/lang/Class.h",
            "java/lang/Object.h", "java/lang/Number.h", "java/lang/Integer.h",
            "java/lang/Boolean.h", "java/lang/Long.h", "java/lang/Double.h",
            "java/lang/Float.h", "java/lang/Short.h", "java/lang/Byte.h",
            "java/lang/Character.h", "java/lang/String.h", "java/lang/StringBuilder.h",
            "java/lang/StringBuffer.h", "java/lang/Math.h", "java/lang/System.h",
            "java/lang/Comparable.h", "java/lang/Iterable.h",
            "java/lang/Throwable.h", "java/lang/Exception.h",
            "java/lang/RuntimeException.h", "java/lang/IllegalArgumentException.h",
            "java/lang/IllegalStateException.h", "java/lang/Error.h",
            "java/io/PrintStream.h", "java/io/File.h",
            "java/nio/file/Path.h", "java/nio/file/Paths.h", "java/nio/file/Files.h",
            "java/util/Collection.h", "java/util/List.h", "java/util/ArrayList.h", "java/util/Iterator.h", "java/util/Set.h",
            "java/util/HashSet.h", "java/util/Map.h", "java/util/HashMap.h",
            "java/util/Arrays.h", "java/util/Objects.h", "java/util/Optional.h",
            "java/util/StringJoiner.h",
            "java/util/regex/Pattern.h", "java/util/regex/Matcher.h",
            "java/util/stream/Stream.h",
            "java/util/Comparator.h", "java/util/ReverseComparator.h",
            "java/util/Queue.h", "java/util/Deque.h", "java/util/ArrayDeque.h",
            "java/util/LinkedList.h", "java/util/LinkedHashMap.h",
            "java/util/LinkedHashSet.h", "java/util/TreeMap.h", "java/util/TreeSet.h",
            "java/util/Collections.h",
            "java/util/function/Consumer.h", "java/util/function/BiConsumer.h",
            "java/util/function/Function.h", "java/util/function/BiFunction.h",
            "java/util/function/Predicate.h", "java/util/function/BiPredicate.h",
            "java/util/function/Supplier.h", "java/util/function/UnaryOperator.h",
            "java/util/function/BinaryOperator.h",
            "java/util/function/IntConsumer.h", "java/util/function/IntSupplier.h",
            "java/util/function/IntPredicate.h", "java/util/function/IntFunction.h",
            "java/util/function/IntUnaryOperator.h", "java/util/function/IntBinaryOperator.h",
            "java/util/function/ToIntFunction.h", "java/util/function/ToLongFunction.h",
            "java/util/function/ToDoubleFunction.h", "java/util/function/LongUnaryOperator.h",
            "java/util/function/DoubleUnaryOperator.h",
            "java/util/Random.h", "java/util/UUID.h"
    };

    private static final Set<String> IMPLEMENTED = new LinkedHashSet<>();

    static {
        try (InputStream in = JreRuntime.class.getClassLoader().getResourceAsStream("jre/implemented.txt")) {
            if (in != null) {
                for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                    if (!line.trim().isEmpty()) IMPLEMENTED.add(line.trim());
                }
            }
        }
        catch (IOException ignored) {
        }
    }

    private JreRuntime() {
    }

    public static boolean isImplemented(String binaryName) {
        if (Config.useMappers || binaryName == null) return false;
        //JDT reports nested binaries with '$', while CType.realName uses '.'
        return IMPLEMENTED.contains(binaryName.replace('$', '.'));
    }

    public static String headerPath(String binaryName) {
        String key = binaryName.replace('$', '.');
        if (key.equals("java.util.Map.Entry")) return "jre/java/util/Map.h";
        return "jre/" + key.replace('.', '/') + ".h";
    }

    //in mapper mode generated headers still inherit from java::lang::Object, and
    //common.h includes it to define the boxing helpers; make sure the stub exists
    //even when no converted source mentions Object explicitly
    public static void ensureObjectHeader(Path destDir) throws IOException {
        if (!Config.useMappers) return;
        Path target = destDir.resolve("lib/java/lang/Object.h");
        if (Files.exists(target)) return;
        Files.createDirectories(target.getParent());
        try (InputStream in = JreRuntime.class.getClassLoader()
                .getResourceAsStream("jre/java/lang/Object.h")) {
            if (in != null) {
                Files.copy(in, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                return;
            }
        }
        Path local = Path.of("jre", "java/lang/Object.h");
        if (Files.isRegularFile(local)) {
            Files.copy(local, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public static void copyTo(Path destDir) throws IOException {
        if (Config.useMappers) return;
        Path target = destDir.resolve("jre");
        Files.createDirectories(target);
        for (String file : FILES) {
            Path copy = target.resolve(file);
            try (InputStream in = JreRuntime.class.getClassLoader()
                    .getResourceAsStream("jre/" + file)) {
                if (in != null) {
                    Files.createDirectories(copy.getParent());
                    Files.copy(in, copy, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    continue;
                }
            }
            Path local = Path.of("jre", file);
            if (Files.isRegularFile(local)) {
                Files.createDirectories(copy.getParent());
                Files.copy(local, copy, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            else {
                Logger.log("JRE runtime file not found: " + file);
            }
        }
    }

}
