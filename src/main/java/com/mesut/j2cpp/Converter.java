package com.mesut.j2cpp;


import com.mesut.j2cpp.ast.*;
import com.mesut.j2cpp.cppast.stmt.CBlockStatement;
import com.mesut.j2cpp.map.BindingMap;
import com.mesut.j2cpp.map.ClassMap;
import com.mesut.j2cpp.util.*;
import com.mesut.j2cpp.visitor.*;
import org.eclipse.jdt.core.JavaCore;
import org.eclipse.jdt.core.dom.AST;
import org.eclipse.jdt.core.dom.ASTParser;
import org.eclipse.jdt.core.dom.CompilationUnit;
import org.eclipse.jdt.core.dom.FileASTRequestor;

import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;

public class Converter {

    public List<String> classpath = new ArrayList<>();
    public CMakeWriter cMakeWriter;
    public CMakeWriter.Target target;
    Path srcDir;//source folder
    Path destDir;//destination folder for c++ files
    Path destSrc;
    Path headerDir;
    Filter filter;
    ASTParser parser;
    List<String> sourceList;
    int count = 0;
    CHeader forwardHeader;

    public Converter(String srcDir, String destDir) {
        this.srcDir = Paths.get(srcDir);
        this.destDir = Paths.get(destDir);
        this.destSrc = this.destDir.resolve("src");
        filter = new Filter(this.srcDir);
        forwardHeader = new CHeader("common.h");
        forwardHeader.forwardDeclarator = new ForwardDeclarator(ClassMap.sourceMap);
        try {
            Logger.init(this.destDir.resolve("log.txt"));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public Filter getFilter() {
        return filter;
    }

    //jar or dir
    public void addClasspath(String path) {
        classpath.add(path);
    }

    @SuppressWarnings("rawtypes,unchecked")
    public void initParser() {
        parser = ASTParser.newParser(AST.getJLSLatest());
        List<String> cpDirs = new ArrayList<>();
        List<String> cpJars = new ArrayList<>();

        for (String path : classpath) {
            if (path.endsWith(".jar")) {
                cpJars.add(path);
            }
            else {
                cpDirs.add(path);
            }
        }
        cpDirs.add(srcDir.toString());
        parser.setEnvironment(cpJars.toArray(new String[0]), cpDirs.toArray(new String[0]), null, true);

        parser.setResolveBindings(true);
        parser.setBindingsRecovery(true);
        parser.setStatementsRecovery(true);

        Map options = JavaCore.getOptions();
        String ver = JavaCore.VERSION_21;
        options.put(JavaCore.COMPILER_COMPLIANCE, ver);
        options.put(JavaCore.COMPILER_SOURCE, ver);
        options.put(JavaCore.COMPILER_CODEGEN_TARGET_PLATFORM, ver);
        //options.put(JavaCore.COMPILER_PB_ENABLE_PREVIEW_FEATURES,"true");
        parser.setCompilerOptions(options);
        parser.setKind(ASTParser.K_COMPILATION_UNIT);
    }

    void initCmake() {
        cMakeWriter = new CMakeWriter("myproject");
        cMakeWriter.sourceDir = destDir.toString();
        target = cMakeWriter.addTarget("mylib", false);
        target.addInclude(destDir.toString());
        target.addInclude(headerDir.toString());
        target.addInclude("lib");
        //runtime headers are copied next to the generated sources
        target.addInclude("cppRt");
        target.addInclude("jre");
    }

    //the generated project should build without external include paths
    private static final String[] RUNTIME_HEADERS = {
            "CppHelper.h", "j2cpp_class.h", "j2cpp_str.h", "j2cpp_num.h", "j2cpp_obj.h", "j2cpp_rand.h",
            "j2cpp_arr.h", "j2cpp_fs.h", "j2cpp_io.h", "j2cpp_ex.h", "j2cpp_ctrl.h",
            "j2cpp_traits.h"
    };

    private void copyRuntimeHeaders() throws IOException {
        Path runtimeDir = destDir.resolve("cppRt");
        Files.createDirectories(runtimeDir);
        for (String name : RUNTIME_HEADERS) {
            Path copy = runtimeDir.resolve(name);
            try (InputStream in = Converter.class.getClassLoader()
                    .getResourceAsStream("cppRt/" + name)) {
                if (in != null) {
                    Files.copy(in, copy, StandardCopyOption.REPLACE_EXISTING);
                    continue;
                }
            }
            Path local = Path.of("cppRt", name);
            if (Files.isRegularFile(local)) {
                Files.copy(local, copy, StandardCopyOption.REPLACE_EXISTING);
            }
            else {
                Logger.log("runtime header not found: " + name);
            }
        }
    }

    public void stats() {
        ClassMap.reset();
        BindingMap.reset();
        StubGenerator.reset();
        Logger.reset();
        try {
            Files.createDirectories(destDir);
            sourceList = new ArrayList<>();
            collect();
            System.out.println("total of " + sourceList.size() + " files");
            initParser();

            String[] b = new String[sourceList.size()];
            Arrays.fill(b, "");
            Stats stats = new Stats();
            parser.createASTs(sourceList.toArray(new String[0]), null, b, new FileASTRequestor() {
                @Override
                public void acceptAST(String sourceFilePath, CompilationUnit ast) {
                    ast.accept(stats);
                }
            }, null);
            stats.write(destDir);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    /** true when conversion aborted because of an I/O or internal error */
    public boolean failed = false;

    public void convert() {
        //statics keep per-run state; clear it so repeated conversions in one JVM
        //(tests, build daemons) do not leak classes or stubs between runs
        ClassMap.reset();
        BindingMap.reset();
        StubGenerator.reset();
        Logger.reset();
        PreVisitor.clearStatics();
        try {
            Files.createDirectories(destDir);
            Files.createDirectories(destSrc);
            headerDir = Config.separateInclude ? destDir.resolve("include") : destDir;
            Files.createDirectories(headerDir);
            copyRuntimeHeaders();
            JreRuntime.copyTo(destDir);
            JreRuntime.ensureObjectHeader(destDir);
            initCmake();
            //the hand-written runtime is its own CMake module: jre/CMakeLists.txt
            //builds the j2cppjre library from the shipped .cpp files, and mylib
            //links it (JRE mode only; mapper mode ships no jre/ tree)
            if (JreRuntime.isShipped(destDir)) {
                target.subdirs.add(destDir.resolve("jre").toString());
                target.linkLibs.add("j2cppjre");
            }
            initMain();
            preVisitDir();
            convertDir();
            writeCmake();
            writeForwards();
            if (Logger.hasErrors) {
                System.err.println("conversion has errors check logs");
            }
        } catch (IOException | RuntimeException e) {
            //a single broken source should not end the run silently or leave a
            //partially generated project looking successful
            e.printStackTrace();
            failed = true;
        }
        System.out.println("conversion done for " + count + " files");
    }

    void initMain() {
        CClass cc;
        if (Config.mainClass != null) {
            CType type = new CType(Config.mainClass);
            type.fromSource = true;
            cc = new CClass(type);
        }
        else {
            cc = new CClass();
            cc.name = "main";
        }
        //si_init
        CMethod method = new CMethod();
        cc.addMethod(method);
        method.body = new CBlockStatement();
        method.name = new CName("si_init");
        method.type = TypeHelper.getVoidType();
        method.setStatic(true);
        method.setPublic(true);
        ClassMap.sourceMap.mainClass = cc;
    }

    //common.h needs a polymorphic box for values placed in Object-typed slots.
    //In mapper mode values are already C++ primitives/strings, so the minimal
    //holder is enough; in JRE mode the box must print and compare like Java.
    private static String boxingSupport() {
        String base = "//implicit Java boxing for Object-typed positions\n"
                + "namespace j2cpp {\n";
        String unbox = "template <typename T> T unbox(java::lang::Object *o) {\n"
                + "    Box<T> *b = dynamic_cast<Box<T> *>(o);\n"
                + "    return b ? b->value : T();\n"
                + "}\n"
                + "template <typename T> java::lang::Object *boxArg(T value) {\n"
                + "    return new Box<T>(value);\n"
                + "}\n"
                + "inline java::lang::Object *boxArg(java::lang::Object *o) { return o; }\n"
                + "inline java::lang::Object *boxArg(decltype(nullptr)) { return nullptr; }\n"
                + "}\n";
        if (Config.useMappers) {
            return base
                    + "template <typename T> class Box : public java::lang::Object {\n"
                    + "public:\n"
                    + "    T value;\n"
                    + "    explicit Box(T v) : value(v) {}\n"
                    + "};\n"
                    + unbox;
        }
        return base
                + "inline std::string boxText(java::lang::String *s) { return s ? *s->utf8() : std::string(\"null\"); }\n"
                + "inline std::string boxText(std::string *s) { return s ? *s : std::string(\"null\"); }\n"
                + "inline std::string boxText(const char *s) { return s ? std::string(s) : std::string(\"null\"); }\n"
                + "inline std::string boxText(bool b) { return b ? \"true\" : \"false\"; }\n"
                + "inline std::string boxText(char c) { return std::string(1, c); }\n"
                + "inline std::string boxText(wchar_t c) { return std::string(1, static_cast<char>(c)); }\n"
                + "inline std::string boxText(float v) { return *java::lang::String::valueOf(v)->utf8(); }\n"
                + "inline std::string boxText(double v) { return *java::lang::String::valueOf(v)->utf8(); }\n"
                + "inline std::string boxText(java::lang::Object *o) { return o ? *o->toString()->utf8() : std::string(\"null\"); }\n"
                + "template <typename T> std::string boxText(T *p) { return p ? *p->toString()->utf8() : std::string(\"null\"); }\n"
                + "template <typename T> std::string boxText(T v) { return std::to_string(v); }\n"
                + "inline bool boxEquals(java::lang::Object *a, java::lang::Object *b) { return a == b || (a && b && a->equals(b)); }\n"
                + "inline bool boxEquals(java::lang::String *a, java::lang::String *b) { return a == b || (a && b && a->equals(b)); }\n"
                + "template <typename T> bool boxEquals(T a, T b) { return a == b; }\n"
                + "template <typename T> bool boxEquals(T *a, T *b) { return a == b || (a && b && a->equals(b)); }\n"
                + "template <typename T> class Box : public java::lang::Object {\n"
                + "public:\n"
                + "    T value;\n"
                + "    explicit Box(T v) : value(v) {}\n"
                + "    java::lang::String *toString() override {\n"
                + "        return new java::lang::String(new std::string(boxText(value)));\n"
                + "    }\n"
                + "    bool equals(java::lang::Object *o) override {\n"
                + "        Box<T> *b = dynamic_cast<Box<T> *>(o);\n"
                + "        return b && boxEquals(value, b->value);\n"
                + "    }\n"
                + "    int hashCode() override { return static_cast<int>(reinterpret_cast<unsigned long>(this) & 0x7fffffff); }\n"
                + "};\n"
                + unbox;
    }

    void writeForwards() throws IOException {
        if (Config.common_forwards) {
            //every converted source class gets a forward declaration, grouped by
            //its namespace, so headers and bodies can refer to each other freely
            ForwardDeclarator declarator = new ForwardDeclarator(ClassMap.sourceMap);
            List<CClass> sources = new ArrayList<>();
            for (CClass cc : ClassMap.sourceMap.map.values()) {
                if (cc.fromSource && cc.getType() != null) sources.add(cc);
            }
            sources.sort(Comparator.comparing(cc -> cc.getType().basicForm()));
            for (CClass cc : sources) {
                Namespace ns = cc.ns;
                if (ns == null) ns = cc.getType().ns == null ? new Namespace() : cc.getType().ns;
                String simple = cc.getType().getName();
                //a class named like its own namespace (class base in namespace
                //base) shadows the namespace and breaks qualified names such as
                //base::Other, so leave it out of the forward list
                if (!ns.parts.isEmpty() && simple.equals(ns.parts.get(ns.parts.size() - 1))) {
                    continue;
                }
                declarator.add(cc, ns);
            }
            forwardHeader.forwardDeclarator = declarator;
            //generated fields are named after C library macros (TokenKind.EOF,
            //TokenKind.NULL); <string> pulls <cstdio> in, so drop the macros
            //before any generated declaration sees them
            StringBuilder extra = new StringBuilder();
            extra.append("//collides with a C library macro\n");
            extra.append("#undef EOF\n");
            extra.append("#undef NULL\n");
            if (Config.include_common_forwards) {
                forwardHeader.includes.add("lib/lib_common.h");
                //source classes inherit from Object, which needs a complete type
                if (Config.writeLibHeader) {
                    forwardHeader.includes.add(JreRuntime.isImplemented("java.lang.Object")
                            ? JreRuntime.headerPath("java.lang.Object")
                            : "lib/java/lang/Object.h");
                    if (!Config.useMappers) {
                        //the JRE String has real toString()/utf8() support for boxed values
                        forwardHeader.includes.add(JreRuntime.headerPath("java.lang.String"));
                    }
                    //mapped boxed types are primitives in C++, so Object-typed
                    //positions need a real polymorphic holder for the value
                    extra.append(boxingSupport());
                }
            }
            forwardHeader.extra = extra.toString();
            System.out.println("wrote " + forwardHeader.getInclude());
            Util.writeHeader(forwardHeader, headerDir);
        }
        if (Config.writeLibHeader) {
            StubGenerator.instance.writeAll(Paths.get(headerDir.toString(), "lib"));
        }
    }

    private void convertDir() throws IOException {
        initParser();
        String[] b = new String[sourceList.size()];
        Arrays.fill(b, "");
        parser.createASTs(sourceList.toArray(new String[0]), null, b, new FileASTRequestor() {
            @Override
            public void acceptAST(String sourceFilePath, CompilationUnit ast) {
                Path path = Path.of(sourceFilePath);
                convertSingle(path, ast);
            }
        }, null);
    }

    private void preVisitDir() throws IOException {
        sourceList = new ArrayList<>();
        collect();
        System.out.println("total of " + sourceList.size() + " files");
        initParser();

        String[] b = new String[sourceList.size()];
        Arrays.fill(b, "");
        parser.createASTs(sourceList.toArray(new String[0]), null, b, new FileASTRequestor() {
            @Override
            public void acceptAST(String sourceFilePath, CompilationUnit ast) {
                preVisit(ast);
            }
        }, null);
        System.out.println("pre visit done");
    }

    void collect() throws IOException {
        Files.walkFileTree(srcDir, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                if (file.toString().endsWith(".java") && filter.checkPath(file)) {
                    sourceList.add(file.toString());
                }
                return super.visitFile(file, attrs);
            }
        });
    }

    //create class-member model
    void preVisit(CompilationUnit cu) {
        PreVisitor visitor = new PreVisitor();
        visitor.handle(cu);
    }

    void convertFile(Path path, CompilationUnit cu) {
        try {
            Path relativePath = srcDir.relativize(path);
            System.out.println("converting " + relativePath);

            HeaderWriter hw = new HeaderWriter(headerDir);
            hw.writeHeaders(cu);

            SourceVisitor sv = new SourceVisitor(destSrc, cu);
            sv.writeSourceFile(relativePath);
            String cppName = "src/" + relativePath.toString().replaceAll("\\.java$", ".cpp");
            target.sourceFiles.add(cppName);

            count++;
        } catch (Exception e) {
            System.err.println("cant convert " + path);
            Logger.log(path + ":" + e.getMessage());
            e.printStackTrace();
        }
    }

    //convert bodies
    public void convertSingle(Path path, CompilationUnit cu) {
        convertFile(path, cu);
    }

    public void writeCmake() throws IOException {
        target.addInclude("lib");
        String src = cMakeWriter.generate();
        Path file = destDir.resolve("CMakeLists.txt");
        FileWriter writer = new FileWriter(file.toString());
        writer.write(src);
        writer.close();
        System.out.println("cmake generation done");
    }

}


