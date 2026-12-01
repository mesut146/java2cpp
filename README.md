# java2cpp

A Java → C++ source-to-source transpiler.

It reads a directory of `.java` files, parses them with the Eclipse JDT parser (with binding resolution), and writes a compilable starting point: C++ headers, sources, forward declarations, library stubs and a `CMakeLists.txt`. The goal is output that needs as few manual fixes as possible — it is **not** a JVM or a complete Java runtime.

> Generated code is a scaffold, not a finished port. Expect to review `log.txt` and adjust the result by hand.

## How it works

Conversion runs in two passes over all discovered sources:

1. **Pre-pass** (`PreVisitor`) builds a global class model — types, methods, fields, inheritance, inner-class relationships — so forward references and library classes can be resolved before any code is emitted.
2. **Generation pass** writes declarations (`HeaderWriter`) and method bodies (`SourceVisitor`).

The C++ generator emits C++ text straight into a `Code` buffer.

## Features

- **Forward declarations** — a single `common.h` declares all source and library classes.
- **Library headers** — referenced classes on the classpath get stub headers under `lib/` so you can implement the missing parts yourself.
- **Inner, anonymous and local classes** — inner classes receive a reference to their enclosing instance; anonymous and local classes become generated structs in the `.cpp`. Effectively-final locals they capture are stored as fields and passed to the generated constructor; enclosing fields are reached via `_parent_ref`, including qualified `Outer.this`, `Outer.super.method()` and `Outer.super.field`.
- **Static blocks** — transformed into a static `si` / `si_init` method. Call it from your own entry point.
- **Records, sealed classes and patterns** — records become value structs with accessors plus auto-generated `toString`/`equals`/`hashCode`; sealed interfaces are plain interfaces; pattern switches become if/`dynamic_cast` chains; `instanceof` type patterns and record deconstruction patterns are hoisted before the condition into `dynamic_cast` checks plus per-component declarations.
- **synchronized** — every object carries a reentrant intrinsic monitor (`std::recursive_mutex j2cpp_monitor` on the `Object` root, also in the mapper-mode stub). `synchronized (expr)` evaluates the monitor once and locks it for the body; `synchronized` instance methods lock `this`; `synchronized` static methods lock a per-method static mutex (the JVM locks the `Class` object — per-method granularity is a small deviation). Locks on arrays or mapper-mapped values (which carry no monitor) fall back to a comment and are logged.

- **Boxing** — primitives assigned to `Object` are wrapped in a generated polymorphic `j2cpp::Box<T>` (defined in `common.h`), and casts back to wrapper types unbox with `j2cpp::unbox<T>`. Mapped `Number` targets use `CppHelper::Number`. Both rewrites are annotated and logged.
- **Interfaces** — become abstract C++ classes with public virtual bases and `= 0` for abstract declarations; default methods stay concrete (and overridable), static/private methods are never virtual, and interface constants become `constexpr`. `implements` and interface casts use ordinary C++ inheritance and `dynamic_cast`.
- **Constants** — `static final` primitives with a constant value become `constexpr`.
- **try/catch/finally** — translated to C++ `try`/`catch` with `finally` modeled by `j2cpp::try_finally_value` / `try_finally_void`: `finally` runs on normal completion, early return and exceptions, and a `return`/`throw` in `finally` overrides the try result or pending exception. With try-with-resources, resources close before `finally` runs, including on exceptions.
- **Mappers** — replace Java runtime types with native equivalents (`List<T>` → `std::vector`, `String` → `std::string`, etc.) and rewrite method calls accordingly. See [Mappers](#mappers).
- **CMake integration** — a `CMakeLists.txt` is generated next to the output.

## Build

Requires **JDK 17** to build (the project targets Java 16 source level) and Maven 3.8+:

```sh
mvn clean package
```

The runnable jar is `target/java2cpp-1.0-jar-with-dependencies.jar`. CI runs the same command.

By default the compile-everything smoke tests are excluded for faster iteration:

```sh
mvn test                  # fast profile (behavior tests)
mvn clean package -Pfull  # all tests, before committing
```

Install `ccache` to speed up repeated C++ compilation; the test harness uses it automatically when present (disable with `J2CPP_NO_CCACHE=1`). Compilation is capped at two parallel jobs.

## Command line

```
java -jar target/java2cpp-1.0-jar-with-dependencies.jar \
    -src <java-dir> -out <output-dir> [options]
```

| Option | Description |
| --- | --- |
| `-src`, `-source` | Source directory containing `.java` files (required) |
| `-out`, `-output` | Directory for generated files (required) |
| `-cp`, `-classpath` | Classpath jar or source directory; may be repeated |
| `-mapper <path>` | Additional mapper JSON; resolved relative to the working directory or `-src`; may be repeated |
| `-include-class <fqn>` | Only convert the named class; may be repeated |
| `-exclude-class <fqn>` | Skip the named class; may be repeated |
| `-include-dir <pkg>` | Only convert sources under the package/directory; may be repeated |
| `-exclude-dir <pkg>` | Skip sources under the package/directory; may be repeated |
| `-stats` | Collect call statistics into `stats.txt` instead of converting |
| `-no-mappers` | Keep Java types and use the `jre/` runtime (default; accepted for compatibility) |
| `-mappers` | Opt into native C++ types (`std::string`, `std::vector`, ...) |
| `-mappers=a,b` | Opt in, but load only the named bundled mappers (e.g. `string,list`) |
| `-help`, `--help` | Print usage |

Examples:

```sh
# basic C++ conversion
java -jar java2cpp.jar -src ./java -out ./cpp

# with classpath jars and a custom mapper
java -jar java2cpp.jar -src ./java -out ./cpp \
    -cp ./rt.jar -cp ./libs/foo.jar -mapper ./my-mapper.json

# only regenerate two classes
java -jar java2cpp.jar -src ./java -out ./cpp \
    -include-class com.example.Foo -include-class com.example.Bar
```

The source path must be an existing directory; missing required arguments print usage and exit with status `2`. Conversion failures exit with status `1` (setup/exception errors also print a stack trace), so the tool is safe to use from build scripts.

### Resolving JDK-internal types (stress runs against the JDK's own sources)

JDT's standalone bootclasspath is the *running VM's* jimage: it exposes `java.base` fully and the exported packages of other modules, but non-exported packages (`com.sun.tools.javac.resources.*`, `jdk.internal.opt`, ...) are hidden **and shadow any classpath copy of the same package**. To convert sources that use them (e.g. `jdk.compiler` from `openjdk/jdk`, tag `jdk-21-ga`):

```sh
JH=/usr/lib/jvm/java-21-openjdk-amd64
jimage extract --dir tmp/host-jimage $JH/lib/modules
find tmp/host-jimage -name module-info.class -delete   # plain classpath entries
# jars: javax/** of java.compiler (JDT also needs it at runtime), the generated
# javac resource classes, and modules absent from the runtime image
(cd tmp/host-jimage/jdk.compiler && jar cf tmp/javac-resources.jar com/sun/tools/javac/resources)
# ... plus javax-compiler.jar, jdk.unsupported.jar, jdk.zipfs.jar, jdk.internal.opt.jar
$JH/bin/jlink --add-modules java.base,java.xml,java.logging --output tmp/jre-base
# run on the minimal runtime; do NOT jar java.compiler wholesale — its com.sun.source.*
# packages live in the converted sources, and a binary copy makes JDT drop those units
tmp/jre-base/bin/java -Xmx10g \
    -cp target/java2cpp-1.0-jar-with-dependencies.jar:tmp/mod-jars/javax-compiler.jar \
    com.mesut.j2cpp.Main -src tmp/jdk21/src/jdk.compiler/share/classes -out out \
    -cp tmp/javac-resources.jar -cp tmp/mod-jars/jdk.unsupported.jar ...
```

With this setup the `jdk-21-ga` javac module (336 files) converts fully and unresolved-binding notes drop from 3,558 to ~200 (the rest are generic type-variable recovery artifacts, not missing classpath entries).

## Output layout

```
<out>/
├── CMakeLists.txt
├── common.h                  # forward declarations
├── include/                  # headers (only when Config.separateInclude = true)
├── lib/                      # generated stubs for classpath classes
├── src/                      # generated .cpp files, mirroring packages
└── log.txt                   # unresolved bindings, mapper warnings, errors
```

## Mappers

A mapper is a small JSON file describing a Java class, its C++ target, and method rewrites. Bundled mappers live in `src/main/resources/cpp/` and are only used in `-mappers` mode.

`-mappers` enables them all: `list`, `map`, `set`, `stack`, `string`, `arrays`, `Boolean`, `Integer`, `sys`, `math`, `primitives`, `double`, `float`, `long`, `short`, `stringbuilder`, `objects`, `optional`, `random`, `uuid`, `class`.

Example mapper:

```json
{
  "name": "java.util.List<T>,java.util.ArrayList<T>",
  "target": "std::vector",
  "include": "j2cpp_arr.h",
  "methods": [
    { "name": "add(<T>)", "target": "push_back($1)" },
    { "name": "get(int)", "target": "at($1)" },
    { "name": "contains(java.lang.Object)",
      "target": "(${varName}->find($1) != ${varName}->end())",
      "external": true,
      "include": "<algorithm>" }
  ]
}
```

Placeholder rules:

- `$0` / `${varName}` — the receiver expression (both spellings are accepted in C++ mappers).
- `$1`, `$2`, … — call arguments, rendered in the target language.
- `external: true` — the target is a complete expression; no receiver prefix is added.
- `expr` — the resulting expression when `target` is a list of statements; the last line is used otherwise. Multi-line targets are emitted before the statement containing the call.
- `warning` — written to `log.txt`.
- `include` — class-level or method-level include, written into the generated source.

Mappers only cover part of a Java API; anything unmapped falls back to generated classes and library stubs.

## Using it as a library

```java
com.mesut.j2cpp.Config.useMappers = true;   // opt into native C++ types
Converter converter = new Converter("path/to/java", "path/to/cpp");
converter.addClasspath("path/to/rt.jar");
Mapper.instance.initMappers();               // or initMappers(Set.of("string", "list"))
converter.convert();
```

`Cmd.main(String[])` is the CLI entry point; `Main` is a thin facade kept for the build configurations.

## Configuration

`com.mesut.j2cpp.Config` holds static switches; set them before calling `convert()` when using the API. Notable ones:

| Setting | Default | Effect |
| --- | --- | --- |
| `useMappers` | `false` | Keep Java types and use the `jre/` runtime; `true` maps them to native C++ equivalents |
| `writeLibHeader` | `true` | Generate header stubs for classpath classes |
| `common_forwards` / `include_common_forwards` | `true` | Generate and include `common.h` |
| `separateInclude` | `false` | Put headers in an `include/` subdirectory |
| `fields_in_constructors` | `true` | Move field initializers into constructors |
| `static_field_cofui` | `true` | Initialize static fields with construct-on-first-use |
| `ptr_parameter`, `ptr_method`, `ptr_field`, `ptr_typeArg` | `true` | Represent Java references as C++ pointers |
| `mainClass` | `null` | Class whose static initializer becomes `si_init` |
| `type_int`, `type_char`, … | C++ primitives | Mapping for Java primitive types |

## Project layout

```
src/main/java/com/mesut/j2cpp/
├── Converter.java        # orchestration and output writing
├── Cmd.java / Main.java  # command line entry points
├── Config.java           # generation switches
├── ast/                  # C++ declaration model
├── cppast/               # C++ expression and statement model
├── visitor/              # JDT visitors (headers, sources, helpers)
├── map/                  # class map and JSON mappers
└── util/                 # dependency, type and naming helpers
cppRt/                    # small hand-written helper files
```

## Tests

```sh
mvn test
```

Tests under `src/test/java` exercise the CLI, helpers and sample conversions. `CppCompileTest` runs `g++ -fsyntax-only` over generated C++ — including every bundled sample source — and several behavior tests compile and **run** generated code to verify try/finally, switch, anonymous classes, inner-class parent references, String mapper operations, boxing/List/array behavior, static initializers (call `si()`), multi-catch/rethrow, anonymous/local classes capturing locals, `assert`, and switch expressions. All skip if `g++` is unavailable. Hand-written Java snippets live in `src/test/resources/samples/base/` and `samples/mapper/`; they are data files, not compiled tests, and are used by `ConversionTest` through the classpath.

### Runtime-only C++ tests

`jre/tests/` is a C++-only test suite for the hand-written runtime: it links `j2cppjre` directly and never invokes the converter, so a broken runtime header is caught in seconds. Configure this directory standalone (it generates an empty `common.h` stub) and run CTest:

```sh
cmake -S jre -B build/jre -DCMAKE_BUILD_TYPE=
cmake --build build/jre -j
ctest --test-dir build/jre --output-on-failure
```

Add `-DJ2CPP_JRE_HEADER_CHECK=ON` to compile every runtime header in isolation as well (catches a header that forgets its own includes). The same build runs from `mvn -o -Pfull test` via `JreStandaloneTest`; the normal `mvn test` suite skips it.

## Runtime support

JRE/runtime mode is the default: Java runtime types are kept and the hand-written runtime under `jre/` implements them, while `StubGenerator` generates stub headers under `lib/` for classpath types that are not implemented (including `lib/lib_common.h`, referenced by the generated `common.h`). Use `-mappers` (or `Config.useMappers = true`) to map Java runtime types to native C++ equivalents instead; generated sources compile with `g++` in either mode. Stub methods are emitted header-only with default bodies. A growing hand-written runtime under `jre/` replaces generated stubs in `-no-mappers` mode: currently `Object` (including JVM-style `toString()` — `Class@hexhash` — and `getClass()`), `Class`, `String`, `StringBuilder`/`StringBuffer`, `Comparable`, `Iterable`, boxed primitives (`Integer`, `Long`, `Double`, `Float`, `Short`, `Byte`, `Character`, `Boolean`), `Math`, `System`/`PrintStream`, `List`/`ArrayList` (including Java 9 `List.of`/`copyOf`), `Set`/`HashSet`, `Map`/`HashMap` (with `Map.Entry`, `keySet`, `values`, `entrySet`, `computeIfAbsent`, `merge`, `forEach`, `Map.of`/`copyOf`), `Queue`/`Deque`/`ArrayDeque`/`LinkedList`, `LinkedHashMap`, `LinkedHashSet`, `TreeMap`, `TreeSet`, `Collection` (`sort`, `removeIf`, `forEach`), `Iterator`, `Comparator`, `Collections`, the common `java.util.function` interfaces, `Arrays`, `Objects`, `Optional`, `Random`, `UUID`, `File`, `Path`/`Paths`/`Files`, the common exception hierarchy, and `java.time` (`LocalDate`, `LocalTime`, `LocalDateTime`, `Instant`, `Duration`, `Period`, `DayOfWeek`, `Month`, `ZoneId`, `ZoneOffset`, `ZonedDateTime` and `format/DateTimeFormatter` with the ISO constants and an `ofPattern` subset; only fixed-offset zones are resolved, named zones behave as UTC) have real C++ implementations. Multi-catch (`catch (A | B e)`) is lowered to one clause per alternative, and `String.stripLeading/stripTrailing/indent/formatted/lines`, `System.currentTimeMillis/nanoTime/arraycopy/exit/getProperty/getenv` and `Collections.disjoint/shuffle/swap/rotate/fill/copy` are provided. In JRE mode every base edge into `java.lang.Object` is virtual (`public virtual java::lang::Object`), so a Java object has exactly one `Object` subobject even when it reaches it through both a superclass and an interface — `instanceof`, casts, `toString`/`getClass` dispatch and `catch` matching then behave as on the JVM. Mapper mode keeps plain inheritance, so its output is unchanged. Classes listed in `jre/implemented.txt` skip stub generation and are included from `<out>/jre`; the rest remain compile-only stubs. The runtime is split into `.h` declarations and `.cpp` definitions (template classes such as the collections stay header-only, as C++ requires): `jre/CMakeLists.txt` builds them into a `j2cppjre` static library, and the generated `CMakeLists.txt` adds it via `add_subdirectory(jre)` + `target_link_libraries(mylib j2cppjre)`, so `cmake .. && cmake --build .` produces both `libj2cppjre.a` and `libmylib.a`. `JreRuntimeTest` verifies that a converted program's output matches the real JVM.

- `cppRt/j2cpp_*.h` — domain-specific runtime helpers; add `cppRt/` to your include path:

  | Header | Provides |
  | --- | --- |
  | `j2cpp_str.h` | `format`, `concat`, `StringBuilder`, `split`/`replace`/`join`, string conversions |
  | `j2cpp_num.h` | boxed primitive helpers, `Number`, `boxNumber` |
  | `j2cpp_obj.h` | `Objects` helpers, record `equals`/`hashCode`/`toString` helpers |
  | `j2cpp_rand.h` | `Random`, `Math.random`, `UUID` |
  | `j2cpp_arr.h` | `make1`–`make4`/`from`, `toArray`, `arraycopy`, bit/integer helpers, `arrays::` alias |
  | `j2cpp_fs.h` | `File`/`Path`/`Files` via `<filesystem>` |
  | `j2cpp_io.h` | `System.out`/`err`, readers, scanner, writers |
  | `j2cpp_ex.h` | `Throwable`, stack traces, `ScopeGuard` |
  | `j2cpp_ctrl.h` | `try_finally_value` / `try_finally_void` |
  | `CppHelper.h` | compatibility umbrella including all of the above |
- Generated `.cpp` files include `common.h`, the mapper-required headers, and their own header, so they compile standalone against the generated `lib/` stubs. The converter copies the `cppRt/` headers into the output directory and adds that directory to the generated `CMakeLists.txt`, so `cmake .. && cmake --build .` works without extra include flags.

## Limitations

- This is a syntactic transpiler: no garbage collection, reflection, threads, or full Java standard library is provided. Generated `lib/` stubs and `cppRt/` helpers cover only part of what real Java code needs.
- Java generic type arguments are preserved in generated signatures and class templates, but method-level type variables become C++ method templates (`template <class T>`) so `T` is deduced at call sites; types that cannot be templated fall back to erasure at the leftmost bound. Every such rewrite is marked with a `/* j2cpp: ... */` comment in the generated C++ and recorded in `log.txt`. Wildcard type arguments in parameters become template parameters (`W0`, `W1`, …), so `List<Integer>` is accepted where `List<? extends Number>` is expected; each rewrite is annotated and logged. Upper bounds are enforced with `j2cpp::wildcard_ok` / `static_assert`, including mapped primitives (which Java boxes to `Number`); unbounded and `? super` wildcards are left unchecked.
- Some Java constructs are only partially supported and are logged to `log.txt` with a comment fallback in the generated C++ (for example qualified `Outer.this` whose qualifier is not an enclosing class, record deconstruction outside an `if`/`while` condition, `synchronized` on arrays or mapped values). Check `log.txt` after conversion for warnings.
