package com.mesut.j2cpp;

import com.mesut.j2cpp.Config;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Hand-written Java runtime classes that replace generated stubs in -no-mappers mode. */
public final class JreRuntime {

    private static final String[] FILES = {
            "implemented.txt",
            "CMakeLists.txt",
            "java/lang/Class.h",
            "java/lang/Object.h", "java/lang/Number.h", "java/lang/Integer.h",
            "java/lang/Boolean.h", "java/lang/Long.h", "java/lang/Double.h",
            "java/lang/Float.h", "java/lang/Short.h", "java/lang/Byte.h",
            "java/lang/Character.h", "java/lang/String.h", "java/lang/StringBuilder.h",
            "java/lang/StringBuffer.h", "java/lang/Math.h", "java/lang/System.h",
            "java/lang/Comparable.h", "java/lang/Iterable.h",
            "java/lang/CharSequence.h", "java/io/Serializable.h",
            "java/lang/constant/Constable.h", "java/lang/constant/ConstantDesc.h",
            "java/lang/Throwable.h", "java/lang/Exception.h",
            "java/lang/RuntimeException.h", "java/lang/IllegalArgumentException.h",
            "java/lang/IllegalStateException.h", "java/lang/Error.h",
            "java/io/PrintStream.h", "java/io/File.h",
            "java/nio/file/Path.h", "java/nio/file/Paths.h", "java/nio/file/Files.h",
            "java/time/CivilDate.h",
            "java/time/DayOfWeek.h", "java/time/Month.h",
            "java/time/LocalDate.h", "java/time/LocalTime.h", "java/time/LocalDateTime.h",
            "java/time/Instant.h", "java/time/Duration.h", "java/time/Period.h",
            "java/time/ZoneId.h", "java/time/ZoneOffset.h", "java/time/ZonedDateTime.h",
            "java/time/format/DateTimeFormatter.h",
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
            "java/util/Random.h", "java/util/UUID.h",
            "javax/annotation/processing/Completion.h"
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
        if (key.equals("java.util.stream.Collectors")) return "jre/java/util/stream/Stream.h";
        //ListIterator is declared alongside List, so the stub in
        //lib/java/util/ListIterator.h would redefine it
        if (key.equals("java.util.ListIterator")) return "jre/java/util/List.h";
        return "jre/" + key.replace('.', '/') + ".h";
    }

    private static final Map<String, Boolean> TEMPLATE_CACHE = new HashMap<>();

    //true when the jre header declares the class as a C++ template; implemented
    //classes that are not templates (e.g. java.util.Iterator) must be referenced
    //without type arguments, otherwise stubs emit Iterator<E> against a
    //non-template jre Iterator
    public static boolean isTemplateClass(String binaryName) {
        String key = binaryName == null ? "" : binaryName.replace('$', '.');
        return TEMPLATE_CACHE.computeIfAbsent(key, k -> {
            //class simple name from the header file name (nested classes live in
            //the outer class's header, e.g. Map.Entry in Map.h)
            String path = headerPath(k);
            String base = path.substring(path.lastIndexOf('/') + 1);
            String simple = base.substring(0, base.length() - 2);//strip ".h"
            return isTemplateHeader(path, simple, new HashSet<>());
        });
    }

    private static boolean isTemplateHeader(String path, String simpleName, Set<String> visited) {
        if (path == null || !visited.add(path)) return false;
        try (InputStream in = JreRuntime.class.getClassLoader().getResourceAsStream(path)) {
            if (in == null) return false;
            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            //a template *class definition* of this class (a bare "template <"
            //also matches forward declarations such as Class in Object.h)
            if (java.util.regex.Pattern
                    .compile("template\\s*<[^>]*>\\s*class\\s+" + java.util.regex.Pattern.quote(simpleName) + "\\b")
                    .matcher(text).find()) return true;
            //thin headers (e.g. HashMap.h) only include the header that declares
            //the class; follow jre-internal includes
            java.util.regex.Matcher inc = java.util.regex.Pattern
                    .compile("#include \"(jre/[^\"]+)\"").matcher(text);
            while (inc.find()) {
                if (isTemplateHeader(inc.group(1), simpleName, visited)) return true;
            }
            return false;
        }
        catch (IOException e) {
            return false;
        }
    }

    //in mapper mode generated headers still inherit from java::lang::Object, and
    //common.h includes it to define the boxing helpers; make sure the stub exists
    //even when no converted source mentions Object explicitly. This is the SINGLE
    //writer of lib/java/lang/Object.h (StubGenerator skips Object): the stub needs
    //inline bodies because mapper mode does not link the jre/ .cpp definitions, so
    //it must not be a copy of the (now declaration-only) jre/java/lang/Object.h.
    //The j2cpp_monitor member backs synchronized blocks/methods (reentrant, like
    //the JVM's intrinsic monitor); Java never copies objects, so the copy/move ops
    //give copies (e.g. throw *exc) a fresh monitor.
    public static void ensureObjectHeader(Path destDir) throws IOException {
        if (!Config.useMappers) return;
        Path target = destDir.resolve("lib/java/lang/Object.h");
        if (Files.exists(target)) return;
        Files.createDirectories(target.getParent());
        String stub = "#pragma once\n"
                + "\n"
                + "#include <string>\n"
                + "#include <vector>\n"
                + "#include <unordered_set>\n"
                + "#include <unordered_map>\n"
                + "#include <mutex>\n"
                + "\n"
                + "namespace java{\n"
                + "namespace lang{\n"
                + "\n"
                + "class Object\n"
                + "{\n"
                + "    public:\n"
                + "    virtual ~Object() = default;\n"
                + "    virtual std::string* toString() { return new std::string(\"java.lang.Object\"); }\n"
                + "    virtual bool equals(Object* o) { return this == o; }\n"
                + "    virtual int hashCode() { return 0; }\n"
                + "    std::recursive_mutex j2cpp_monitor;\n"
                + "    Object() = default;\n"
                + "    Object(const Object&) : j2cpp_monitor() {}\n"
                + "    Object(Object&&) : j2cpp_monitor() {}\n"
                + "    Object& operator=(const Object&) { return *this; }\n"
                + "    Object& operator=(Object&&) { return *this; }\n"
                + "};//class Object\n"
                + "\n"
                + "}//namespace java\n"
                + "}//namespace lang\n";
        Files.write(target, stub.getBytes(StandardCharsets.UTF_8));
    }

    public static void copyTo(Path destDir) throws IOException {
        if (Config.useMappers) return;
        Path target = destDir.resolve("jre");
        Files.createDirectories(target);
        List<String> all = new ArrayList<>(FILES.length * 2);
        for (String file : FILES) {
            all.add(file);
            //split classes also ship their definitions as a sibling .cpp
            if (file.endsWith(".h")) all.add(file.substring(0, file.length() - 2) + ".cpp");
        }
        for (String file : all) {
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
            else if (!file.endsWith(".cpp")) {
                //a missing .cpp is fine: template-only headers have no definitions
                Logger.log("JRE runtime file not found: " + file);
            }
        }
    }

    /** True when the JRE runtime tree (with its CMake module) was shipped. */
    public static boolean isShipped(Path destDir) {
        return !Config.useMappers && Files.isDirectory(destDir.resolve("jre"));
    }

}
