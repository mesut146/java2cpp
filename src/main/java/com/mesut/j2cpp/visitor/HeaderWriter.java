package com.mesut.j2cpp.visitor;

import com.mesut.j2cpp.Config;
import com.mesut.j2cpp.IncludeStmt;
import com.mesut.j2cpp.JreRuntime;
import com.mesut.j2cpp.Logger;
import com.mesut.j2cpp.Util;
import com.mesut.j2cpp.ast.*;
import com.mesut.j2cpp.map.ClassMap;
import com.mesut.j2cpp.map.Mapper;
import com.mesut.j2cpp.util.TypeHelper;
import org.eclipse.jdt.core.dom.RecordDeclaration;
import org.eclipse.jdt.core.dom.SingleVariableDeclaration;
import org.eclipse.jdt.core.dom.MethodDeclaration;
import org.eclipse.jdt.core.dom.Modifier;
import org.eclipse.jdt.core.dom.*;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@SuppressWarnings("unchecked")
public class HeaderWriter {

    public Namespace ns;
    SourceVisitor sourceVisitor;
    Code code;
    CompilationUnit cu;
    Path dir;
    List<AbstractTypeDeclaration> types = new ArrayList<>();

    public HeaderWriter(Path dir) {
        this.dir = dir;
    }

    public void writeHeaders(CompilationUnit cu) {
        this.cu = cu;
        for (Object o : cu.types()) {
            AbstractTypeDeclaration decl = (AbstractTypeDeclaration) o;
            collect(decl);
        }
        for (AbstractTypeDeclaration decl : types) {
            visit(decl);
        }
    }

    void collect(AbstractTypeDeclaration decl) {
        types.add(decl);
        for (Object o : decl.bodyDeclarations()) {
            if (o instanceof AbstractTypeDeclaration) {//inner class
                collect((AbstractTypeDeclaration) o);
            }
        }
    }

    //true when the type's superclass chain already implements the interface
    private static boolean implementsType(ITypeBinding type, ITypeBinding iface) {
        if (type == null) return false;
        if (type.getErasure().isEqualTo(iface.getErasure())) return true;
        for (ITypeBinding i : type.getInterfaces()) {
            if (implementsType(i, iface)) return true;
        }
        return implementsType(type.getSuperclass(), iface);
    }

    //java.lang.Object is the single root of the Java type system. Generated
    //classes reach it both directly and through their superclass/interfaces,
    //so every edge into it is virtual and exactly one Object subobject exists.
    //Mapper mode keeps the plain edge because there the runtime Object is a
    //header-only stub which must not change shape.
    private static String virtualPrefix() {
        return Config.useMappers ? "" : "virtual ";
    }

    String cname(ITypeBinding binding) {        String name = binding.getBinaryName()
                .replace("$", "_");
        int i = name.lastIndexOf(".");
        //if(i==-1) i=0;
        return name.substring(i + 1);
    }

    Path headerPath(ITypeBinding binding) {
        String name = binding.getBinaryName()
                .replace("$", "_")
                .replace(".", "/") +
                ".h";
        return Paths.get(dir.toString(), name);
    }

    //single writer for the generated header/source bodies; an I/O failure is
    //logged as an error (hasErrors) instead of being swallowed by printStackTrace
    private void writeGenerated(Path file) {
        try {
            Util.writeText(file, code.toString());
        }
        catch (IOException e) {
            Logger.log("could not write " + file + ": " + e.getMessage());
        }
        code = null;
    }

    public void visit(AbstractTypeDeclaration decl) {
        //includes
        if (decl instanceof EnumDeclaration) {
            visit((EnumDeclaration) decl);
        }
        else if (decl instanceof AnnotationTypeDeclaration) {
            //visit((AnnotationTypeDeclaration) decl, null);
        }
        else if (decl instanceof RecordDeclaration) {
            visit((RecordDeclaration) decl);
        }
        else {
            visit((TypeDeclaration) decl);
        }
    }

    void nsBegin() {
        PackageDeclaration pd = cu.getPackage();
        if (pd == null) return;
        String s = pd.getName().toString();
        //types in the current namespace should be printed without their prefix
        code.usings.add(s.replace(".", "::"));
        if (Config.ns_type_nested) {
            for (String cur : s.split("\\.")) {
                if (Config.ns_nested_indent) {
                    code.line("namespace %s{\n", cur);
                    code.up();
                }
                else {
                    code.write("namespace %s{\n", cur);
                }
            }
            code.write("\n");
        }
        else {
            code.line("namespace %s{\n", s.replace(".", "::"));
            if (Config.ns_indent) {
                code.up();
            }
        }
    }

    void nsEnd() {
        PackageDeclaration pd = cu.getPackage();
        if (pd == null) return;
        String s = pd.getName().toString();
        if (Config.ns_type_nested) {
            for (String cur : s.split("\\.")) {
                if (Config.ns_nested_indent) {
                    code.down();
                    code.line("\n}\n");
                }
                else {
                    code.write("\n}\n");
                }
            }
        }
        else {
            code.down();
            code.line("\n\n}");
        }
    }

    private void collectMappedIncludes(ITypeBinding binding, Set<String> includes) {
        if (binding == null || binding.isPrimitive() || binding.isTypeVariable()
                || binding.isWildcardType()) return;
        if (binding.isArray()) {
            collectMappedIncludes(binding.getElementType(), includes);
            return;
        }
        if (binding.isParameterizedType()) {
            for (ITypeBinding arg : binding.getTypeArguments()) collectMappedIncludes(arg, includes);
        }
        if (binding.getBinaryName() != null) {
            Mapper.instance.collectIncludes(binding.getBinaryName(), includes);
        }
    }

    private void addSourceInclude(ITypeBinding binding, Set<String> headers) {
        if (binding == null) return;
        //annotations produce no header; local/anonymous classes are inline
        if (binding.isAnnotation() || binding.isLocal() || binding.isAnonymous()) return;
        if (binding.isArray()) {
            addSourceInclude(binding.getElementType(), headers);
            return;
        }
        if (binding.isPrimitive() || binding.isTypeVariable() || binding.isWildcardType()) return;
        if (binding.isParameterizedType()) {
            for (ITypeBinding arg : binding.getTypeArguments()) addSourceInclude(arg, headers);
        }
        String name = binding.getBinaryName();
        if (name == null) return;
        if (binding.isFromSource()) {
            headers.add(name.replace("$", "_").replace(".", "/") + ".h");
        }
        else if (Config.writeLibHeader) {
            //a classpath type that is not mapped gets a generated stub header
            Mapper.ClassInfo mapped = Mapper.instance.findClass(binding);
            if (mapped == null || mapped.target == null) {
                headers.add(JreRuntime.isImplemented(name)
                        ? JreRuntime.headerPath(name)
                        : "lib/" + name.replace("$", "_").replace(".", "/") + ".h");
            }
        }
    }

    //base classes need a complete type; other source types used in fields and
    //signatures are always pointers, so a forward declaration is enough (and
    //including them back creates circular headers)
    //bindings can be null when a signature mentions an unresolvable type
    //(e.g. build-generated resource classes); the collectors below accept null
    private static ITypeBinding fragType(VariableDeclarationFragment frag) {
        IVariableBinding b = frag.resolveBinding();
        return b == null ? null : b.getType();
    }

    private static ITypeBinding methodReturn(MethodDeclaration method) {
        IMethodBinding b = method.resolveBinding();
        return b == null ? null : b.getReturnType();
    }

    private void addSignatureInclude(ITypeBinding binding, Set<String> headers) {
        if (binding == null || binding.isPrimitive() || binding.isTypeVariable()
                || binding.isWildcardType()) return;
        if (binding.isAnnotation() || binding.isLocal() || binding.isAnonymous()) return;
        if (binding.isArray()) {
            addSignatureInclude(binding.getElementType(), headers);
            return;
        }
        if (binding.isParameterizedType()) {
            for (ITypeBinding arg : binding.getTypeArguments()) addSignatureInclude(arg, headers);
        }
        if (binding.isFromSource() || !Config.writeLibHeader) return;
        String name = binding.getBinaryName();
        if (name == null) return;
        Mapper.ClassInfo mapped = Mapper.instance.findClass(binding);
        if (mapped != null && mapped.target != null) return;
        headers.add(JreRuntime.isImplemented(name)
                ? JreRuntime.headerPath(name)
                : "lib/" + name.replace("$", "_").replace(".", "/") + ".h");
    }

    //a name declared both by the superclass chain and by an interface has no
    //unique lookup in C++ (e.g. Symbol.getTypeParameters and
    //Parameterizable.getTypeParameters differ only in return type). Importing
    //the superclass member makes the reference unambiguous.
    private void emitAmbiguousBaseUsings(ITypeBinding binding) {
        ITypeBinding superType = binding.getSuperclass();
        if (superType == null || "java.lang.Object".equals(superType.getQualifiedName())) return;
        if (binding.getInterfaces().length == 0) return;
        Set<String> superNames = new LinkedHashSet<>();
        collectSuperClassMethodNames(superType, superNames);
        if (superNames.isEmpty()) return;
        Set<String> ifaceNames = new LinkedHashSet<>();
        for (ITypeBinding iface : binding.getInterfaces()) collectDeclaredMethodNames(iface, ifaceNames);
        if (ifaceNames.isEmpty()) return;
        java.util.Set<String> declared = new java.util.HashSet<>();
        for (IMethodBinding m : binding.getDeclaredMethods()) {
            if (!m.isConstructor()) declared.add(m.getName());
        }
        for (String name : superNames) {
            if (ifaceNames.contains(name) && !declared.contains(name)
                    && !isObjectMethod(name)) {
                code.line("using %s::%s;\n", superType, Mapper.instance.mapMethodName(name));
            }
        }
    }

    private boolean isObjectMethod(String name) {
        switch (name) {
            case "toString": case "equals": case "hashCode": case "getClass":
            case "clone": case "finalize": case "notify": case "notifyAll": case "wait":
                return true;
            default:
                return false;
        }
    }

    //names the superclass chain itself declares; hand-written JRE bases are
    //skipped (their C++ surface may omit a JDK method name), and interfaces are
    //not followed so every emitted using names a real member
    private void collectSuperClassMethodNames(ITypeBinding type, Set<String> out) {
        java.util.Set<String> seen = new java.util.HashSet<>();
        ITypeBinding t = type;
        while (t != null && seen.add(t.getQualifiedName())) {
            if (JreRuntime.isImplemented(t.getQualifiedName())) return;
            for (IMethodBinding m : t.getDeclaredMethods()) {
                if (!m.isConstructor()) out.add(m.getName());
            }
            t = t.getSuperclass();
        }
    }

    private void collectDeclaredMethodNames(ITypeBinding type, Set<String> out) {
        if (type == null) return;
        java.util.Set<String> seen = new java.util.HashSet<>();
        java.util.ArrayDeque<ITypeBinding> todo = new java.util.ArrayDeque<>();
        todo.add(type);
        while (!todo.isEmpty()) {
            ITypeBinding t = todo.removeFirst();
            if (t == null || !seen.add(t.getQualifiedName())) continue;
            for (IMethodBinding m : t.getDeclaredMethods()) {
                if (!m.isConstructor()) out.add(m.getName());
            }
            if (t.getSuperclass() != null) todo.add(t.getSuperclass());
            for (ITypeBinding i : t.getInterfaces()) todo.add(i);
        }
    }

    //signature types of a type's own members, without its bases; used for enums
    //whose synthetic superclass (java.lang.Enum) has no generated header
    private Set<String> memberIncludes(ITypeBinding binding, List<BodyDeclaration> bodies) {
        Set<String> headers = new LinkedHashSet<>();
        for (BodyDeclaration body : bodies) {
            if (body instanceof FieldDeclaration) {
                for (VariableDeclarationFragment frag : (List<VariableDeclarationFragment>) ((FieldDeclaration) body).fragments()) {
                    addSignatureInclude(fragType(frag), headers);
                }
            }
            else if (body instanceof MethodDeclaration) {
                MethodDeclaration method = (MethodDeclaration) body;
                addSignatureInclude(methodReturn(method), headers);
                for (Object param : method.parameters()) {
                    addSignatureInclude(((SingleVariableDeclaration) param).getType().resolveBinding(), headers);
                }
                IMethodBinding mb = method.resolveBinding();
                if (needsCompleteReturn(mb)) addSourceInclude(mb.getReturnType(), headers);
            }
        }
        headers.remove(headerPath(binding).getFileName().toString());
        headers.remove(cname(binding) + ".h");
        return headers;
    }

    //value of a Java compile-time constant, ready for a constexpr initializer;
    //null when it cannot be expressed as a C++ literal
    public static String constLiteral(Object v) {
        if (v == null) return null;
        if (v instanceof Integer || v instanceof Short || v instanceof Byte) return v.toString();
        if (v instanceof Boolean) return v.toString();
        if (v instanceof Long l) {
            //the literal -9223372036854775808 does not exist; it overflows
            return l == Long.MIN_VALUE ? "(-9223372036854775807L - 1)" : l + "L";
        }
        if (v instanceof Float f) return Float.isFinite(f) ? f + "f" : null;
        if (v instanceof Double d) return Double.isFinite(d) ? d.toString() : null;
        if (v instanceof Character c) {
            int cp = c;
            String esc = cp >= 0x20 && cp < 0x7f && c != '\\' && c != '\''
                    ? String.valueOf(c) : String.format("\\u%04x", cp);
            //a wide character literal has the type Config.type_char maps to
            return ("char16_t".equals(Config.type_char) ? "u" : "L") + "'" + esc + "'";
        }
        return null;
    }

    //C++ verifies a covariant return type against the complete derived class, so
    //an overriding method whose return type differs from the overridden one needs
    //that type's definition, not just the forward declaration the header emits
    private static boolean needsCompleteReturn(IMethodBinding m) {
        if (m == null || m.isConstructor()) return false;
        ITypeBinding own = m.getReturnType();
        if (own == null || own.isPrimitive() || !own.isFromSource()) return false;
        ITypeBinding dc = m.getDeclaringClass();
        if (dc == null) return false;
        List<ITypeBinding> todo = new ArrayList<>();
        if (dc.getSuperclass() != null) todo.add(dc.getSuperclass());
        for (ITypeBinding i : dc.getInterfaces()) todo.add(i);
        Set<String> seen = new java.util.HashSet<>();
        String ownErased = own.getErasure().getQualifiedName();
        while (!todo.isEmpty()) {
            ITypeBinding b = todo.remove(0);
            if (b == null || !seen.add(b.getQualifiedName())) continue;
            for (IMethodBinding sm : b.getDeclaredMethods()) {
                if (!sm.getName().equals(m.getName())) continue;
                if (sm.getParameterTypes().length != m.getParameterTypes().length) continue;
                ITypeBinding base = sm.getReturnType();
                if (base == null) continue;
                if (!base.getErasure().getQualifiedName().equals(ownErased)) return true;
            }
            if (b.getSuperclass() != null) todo.add(b.getSuperclass());
            for (ITypeBinding i : b.getInterfaces()) todo.add(i);
        }
        return false;
    }

    private Set<String> sourceIncludes(ITypeBinding binding, List<BodyDeclaration> bodies) {
        Set<String> headers = new LinkedHashSet<>();
        addSourceInclude(binding.getSuperclass(), headers);
        for (ITypeBinding iface : binding.getInterfaces()) addSourceInclude(iface, headers);
        for (BodyDeclaration body : bodies) {
            if (body instanceof FieldDeclaration) {
                for (VariableDeclarationFragment frag : (List<VariableDeclarationFragment>) ((FieldDeclaration) body).fragments()) {
                    addSignatureInclude(fragType(frag), headers);
                }
            }
            else if (body instanceof MethodDeclaration) {
                MethodDeclaration method = (MethodDeclaration) body;
                addSignatureInclude(methodReturn(method), headers);
                for (Object param : method.parameters()) {
                    addSignatureInclude(((SingleVariableDeclaration) param).getType().resolveBinding(), headers);
                }
                IMethodBinding mb = method.resolveBinding();
                if (needsCompleteReturn(mb)) addSourceInclude(mb.getReturnType(), headers);
            }
        }
        headers.remove(headerPath(binding).getFileName().toString());
        headers.remove(cname(binding) + ".h");
        return headers;
    }

    private void addSourceForward(ITypeBinding binding, Set<ITypeBinding> names) {
        if (binding == null || binding.isPrimitive() || binding.isTypeVariable()
                || binding.isWildcardType()) return;
        if (binding.isAnnotation() || binding.isLocal() || binding.isAnonymous()) return;
        if (binding.isArray()) {
            addSourceForward(binding.getElementType(), names);
            return;
        }
        if (binding.isParameterizedType()) {
            for (ITypeBinding arg : binding.getTypeArguments()) addSourceForward(arg, names);
        }
        if (binding.isFromSource() && binding.getBinaryName() != null) {
            names.add(binding.getErasure());
        }
    }

    private Set<ITypeBinding> sourceForwards(ITypeBinding binding, List<BodyDeclaration> bodies) {
        Set<ITypeBinding> names = new LinkedHashSet<>();
        for (BodyDeclaration body : bodies) {
            if (body instanceof FieldDeclaration) {
                for (VariableDeclarationFragment frag : (List<VariableDeclarationFragment>) ((FieldDeclaration) body).fragments()) {
                    addSourceForward(fragType(frag), names);
                }
            }
            else if (body instanceof MethodDeclaration) {
                MethodDeclaration method = (MethodDeclaration) body;
                addSourceForward(methodReturn(method), names);
                for (Object param : method.parameters()) {
                    addSourceForward(((SingleVariableDeclaration) param).getType().resolveBinding(), names);
                }
            }
        }
        names.remove(binding.getErasure());
        return names;
    }

    public void visit(TypeDeclaration node) {
        code = new Code();
        code.write("#pragma once\n\n#include <string>\n#include <vector>\n");

        ITypeBinding binding = node.resolveBinding();
        //field initializers are emitted inline below, so their expressions may
        //need runtime headers that signature-based collection cannot see
        Set<String> initIncludes = new LinkedHashSet<>();
        for (BodyDeclaration body : (List<BodyDeclaration>) (List<?>) node.bodyDeclarations()) {
            if (!(body instanceof FieldDeclaration)) continue;
            FieldDeclaration fd = (FieldDeclaration) body;
            //a static field's initializer is emitted in the .cpp (construct-on-
            //first-use accessor or plain definition), never inline here, so its
            //types must not pull headers into this one (that can close a cycle:
            //Type.h vs its nested Type.JCNoType)
            boolean staticField = Modifier.isStatic(fd.getModifiers()) || binding.isInterface();
            boolean ifaceField2 = staticField && binding.isInterface();
            if (staticField && !ifaceField2) continue;
            for (Object o : fd.fragments()) {
                VariableDeclarationFragment frag = (VariableDeclarationFragment) o;
                if (frag.getInitializer() == null) continue;
                SourceVisitor scanner = new SourceVisitor(null, null);
                scanner.binding = binding;
                //the initializer stays inline in this header, so a container's
                //element types must be complete here, not just in the .cpp
                scanner.completeTypeArgs = true;
                frag.getInitializer().accept(scanner);
                initIncludes.addAll(scanner.includes);
            }
        }
        for (String header : sourceIncludes(binding, (List<BodyDeclaration>) (List<?>) node.bodyDeclarations())) {
            code.write("#include \"%s\"\n", header);
        }
        //mapped types used in the header need their runtime headers too
        Set<String> mappedIncludes = new LinkedHashSet<>(initIncludes);
        collectMappedIncludes(binding.getSuperclass(), mappedIncludes);
        for (ITypeBinding iface : binding.getInterfaces()) collectMappedIncludes(iface, mappedIncludes);
        for (BodyDeclaration body : (List<BodyDeclaration>) (List<?>) node.bodyDeclarations()) {
            if (body instanceof FieldDeclaration) {
                for (VariableDeclarationFragment frag : (List<VariableDeclarationFragment>) ((FieldDeclaration) body).fragments()) {
                    collectMappedIncludes(fragType(frag), mappedIncludes);
                }
            }
            else if (body instanceof MethodDeclaration) {
                MethodDeclaration method = (MethodDeclaration) body;
                collectMappedIncludes(methodReturn(method), mappedIncludes);
                for (Object param : method.parameters()) {
                    collectMappedIncludes(((SingleVariableDeclaration) param).getType().resolveBinding(), mappedIncludes);
                }
            }
        }
        for (String inc : mappedIncludes) {
            code.write("%s\n", new IncludeStmt(inc));
        }
        code.write("\n");

        //forward declarations go at global scope so cross-package types are
        //declared in their own namespace, not the namespace of this header
        for (ITypeBinding forward : sourceForwards(binding,
                (List<BodyDeclaration>) (List<?>) node.bodyDeclarations())) {
            CType ct = TypeVisitor.fromBinding(forward);
            String ns = ct.ns == null ? null : ct.ns.getAll();
            if (ns != null && !ns.isEmpty()) code.write("namespace %s {\n", ns);
            //a generic type must be forward-declared with its template header,
            //otherwise its definition is a non-template redeclaration
            ITypeBinding decl = forward.getTypeDeclaration();
            ITypeBinding[] fwdParams = decl == null ? new ITypeBinding[0] : decl.getTypeParameters();
            if (fwdParams.length > 0) {
                StringBuilder tpl = new StringBuilder("template <");
                for (int i = 0; i < fwdParams.length; i++) {
                    if (i > 0) tpl.append(", ");
                    tpl.append("class ").append(fwdParams[i].getName());
                }
                code.write("%s>\n", tpl);
            }
            code.write("class %s;\n", cname(forward));
            if (ns != null && !ns.isEmpty()) code.write("}\n");
        }
        code.write("\n");

        nsBegin();

        ITypeBinding declaring = binding.getDeclaringClass();
        if (declaring != null && declaring.isFromSource()
                && !Modifier.isStatic(binding.getModifiers())) {
            //forward declaration for the enclosing instance pointer
            code.line("class %s;\n", cname(declaring));
        }

        ITypeBinding[] params = binding.getTypeParameters();
        if (params.length > 0) {
            StringBuilder template = new StringBuilder("template <");
            for (int i = 0; i < params.length; i++) {
                if (i > 0) template.append(", ");
                template.append("class ").append(params[i].getName());
            }
            code.line("%s>\n", template);
        }
        code.line("class %s: ", cname(binding));
        //interfaces already inherit Object, and a superclass may already implement
        //some of the declared interfaces; repeating them makes the base ambiguous
        ITypeBinding superType = binding.getSuperclass();
        boolean hasRealSuper = superType != null
                && !"java.lang.Object".equals(superType.getQualifiedName());
        List<ITypeBinding> bases = new ArrayList<>();
        if (hasRealSuper) {
            bases.add(superType);
        }
        for (ITypeBinding iface : binding.getInterfaces()) {
            //skip interfaces already reachable through the superclass or through
            //another listed interface; repeating a base would make it ambiguous
            boolean implied = false;
            for (ITypeBinding b : bases) {
                if (implementsType(b, iface)) { implied = true; break; }
            }
            if (implied) continue;
            bases.add(iface);
        }
        //every Java class is an Object, even when it only implements interfaces;
        //a hand-written JRE functional interface does not derive Object, so the
        //edge must be added explicitly. It is virtual so a path through an
        //interface that already adds Object shares one subobject.
        if (!hasRealSuper && !Config.useMappers) {
            code.write("public %s%s", virtualPrefix(), TypeHelper.getObjectType());
            for (int i = 0; i < bases.size(); i++) {
                code.write(", public %s%s", bases.get(i).isInterface() ? virtualPrefix() : "",
                        bases.get(i));
            }
        }
        else if (bases.isEmpty()) {
            //a Java class has exactly one Object subobject; every edge that
            //introduces it is virtual so a base reached by several paths (e.g.
            //a superclass and an interface) does not duplicate it
            code.write("public %s%s", virtualPrefix(), TypeHelper.getObjectType());
        }
        else {
            for (int i = 0; i < bases.size(); i++) {
                if (i > 0) code.write(", ");
                //an interface edge must be virtual: the same interface is often
                //reachable twice (through a superclass and directly), and a
                //non-virtual edge would create a duplicate subobject, which makes
                //the class an ambiguous base and breaks final overriders
                code.write("public %s%s", bases.get(i).isInterface() ? virtualPrefix() : "",
                        bases.get(i));
            }
        }
        code.write("{\n");
        code.line("public:\n");
        //a polymorphic base is required for dynamic_cast on converted casts
        code.line("virtual ~%s() = default;\n", cname(binding));
        //let Object.getClass() report the dynamic Java binary name
        if (!Config.useMappers && binding.getBinaryName() != null && !binding.isAnonymous()) {
            code.line("const char* j2cppClassName() const override { return \"%s\"; }\n",
                    binding.getBinaryName());
        }
        emitAmbiguousBaseUsings(binding);
        //non-static inner classes need a reference to the enclosing instance
        ITypeBinding outer = binding.getDeclaringClass();
        boolean inner = outer != null && outer.isFromSource() && !Modifier.isStatic(binding.getModifiers());
        boolean hasCtor = false;
        for (Object body : node.bodyDeclarations()) {
            if (body instanceof MethodDeclaration && ((MethodDeclaration) body).isConstructor()) {
                hasCtor = true;
                break;
            }
        }
        if (inner) {
            code.line("%s* %s;\n", cname(outer), Config.parentName);
            //explicit constructors receive the enclosing instance as their first
            //parameter; only add a synthetic one when Java declares none
            if (!hasCtor) {
                code.line("%s(%s* %s) : %s(%s) {}\n",
                        cname(binding), cname(outer), Config.parentName,
                        Config.parentName, Config.parentName);
            }
        }
        //one declaration shared by all static initializer blocks
        for (Object body : node.bodyDeclarations()) {
            if (body instanceof Initializer && Modifier.isStatic(((Initializer) body).getModifiers())) {
                code.line("static void si();\n");
                break;
            }
        }
        code.up();
        node.bodyDeclarations().forEach(body -> emitBodyDeclaration((BodyDeclaration) body, binding));
        //new DepVisitor(cc, node).handle();
        code.down();
        code.line("};");

        nsEnd();

        writeGenerated(headerPath(binding));
    }

    //records are simple value types: emit fields for the components, a
    //canonical constructor and accessor methods
    public void visit(RecordDeclaration node) {
        code = new Code();
        code.write("#pragma once\n\n#include <string>\n#include <vector>\n#include \"j2cpp_obj.h\"\n");
        if (!Config.useMappers) code.write("#include \"jre/java/lang/StringBuilder.h\"\n");
        ITypeBinding binding = node.resolveBinding();
        ITypeBinding[] typeParams = binding.getTypeParameters();
        Set<String> baseHeaders = new LinkedHashSet<>();
        for (ITypeBinding iface : binding.getInterfaces()) addSourceInclude(iface, baseHeaders);
        //a compact constructor body is inlined in the header, so its includes
        //must be emitted here as well
        for (Object o : node.bodyDeclarations()) {
            if (o instanceof MethodDeclaration && ((MethodDeclaration) o).isCompactConstructor()
                    && ((MethodDeclaration) o).getBody() != null) {
                SourceVisitor scanner = new SourceVisitor(null, null);
                scanner.binding = binding;
                ((MethodDeclaration) o).getBody().accept(scanner);
                baseHeaders.addAll(scanner.includes);
            }
        }
        for (String header : baseHeaders) code.write("%s\n", new IncludeStmt(header));
        nsBegin();
        if (typeParams.length > 0) {
            StringBuilder template = new StringBuilder("template <");
            for (int i = 0; i < typeParams.length; i++) {
                if (i > 0) template.append(", ");
                template.append("class ").append(typeParams[i].getName());
            }
            code.line("%s>\n", template);
        }
        //interfaces already derive from Object; adding it again is ambiguous
        List<ITypeBinding> recBases = new ArrayList<>();
        for (ITypeBinding iface : binding.getInterfaces()) {
            //a record has no superclass, but a listed interface may already pull
            //in another listed one; repeating it would make the base ambiguous
            boolean implied = false;
            for (ITypeBinding b : recBases) {
                if (implementsType(b, iface)) { implied = true; break; }
            }
            if (!implied) recBases.add(iface);
        }
        if (recBases.isEmpty()) {
            code.line("class %s: public %s%s", cname(binding), virtualPrefix(),
                    TypeHelper.getObjectType());
        }
        else {
            code.line("class %s: ", cname(binding));
            for (int i = 0; i < recBases.size(); i++) {
                if (i > 0) code.write(", ");
                code.write("public %s", recBases.get(i));
            }
            code.write("\n");
        }
        code.write("{\n");
        code.line("public:\n");
        code.line("virtual ~%s() = default;\n", cname(binding));
        if (!Config.useMappers && binding.getBinaryName() != null && !binding.isAnonymous()) {
            code.line("const char* j2cppClassName() const override { return \"%s\"; }\n",
                    binding.getBinaryName());
        }
        //components become fields (prefixed to avoid colliding with accessors)
        for (Object o : node.recordComponents()) {
            SingleVariableDeclaration comp = (SingleVariableDeclaration) o;
            code.line("%s _%s;\n", code.ptr(comp.getType().resolveBinding()), comp.getName());
        }
        //methods the record explicitly declares replace the synthesized ones
        Set<String> declared = new LinkedHashSet<>();
        MethodDeclaration compactCtor = null;
        boolean hasCtor = false;
        for (Object o : node.bodyDeclarations()) {
            if (!(o instanceof MethodDeclaration)) continue;
            MethodDeclaration md = (MethodDeclaration) o;
            declared.add(md.getName().getIdentifier());
            if (md.isConstructor()) {
                hasCtor = true;
                if (md.isCompactConstructor()) compactCtor = md;
            }
        }
        if (compactCtor != null) {
            //a compact constructor still receives the canonical parameters: emit
            //the canonical signature and inline the body with components renamed
            code.write("%s(", cname(binding));
            for (int i = 0; i < node.recordComponents().size(); i++) {
                if (i > 0) code.write(", ");
                SingleVariableDeclaration comp = (SingleVariableDeclaration) node.recordComponents().get(i);
                code.write("%s p%s", code.ptr(comp.getType().resolveBinding()), i);
            }
            code.write(")");
            if (!node.recordComponents().isEmpty()) {
                code.write(" : ");
                for (int i = 0; i < node.recordComponents().size(); i++) {
                    if (i > 0) code.write(", ");
                    SingleVariableDeclaration comp = (SingleVariableDeclaration) node.recordComponents().get(i);
                    code.write("_%s(p%d)", comp.getName(), i);
                }
            }
            code.write(" ");
            sourceVisitor = new SourceVisitor(null, null);
            sourceVisitor.binding = binding;
            for (Object o : node.recordComponents()) {
                sourceVisitor.compactComponents.add(
                        ((SingleVariableDeclaration) o).getName().getIdentifier());
            }
            ((MethodDeclaration) compactCtor).getBody().accept(sourceVisitor);
            code.write("%s\n", sourceVisitor.code.toString());
            sourceVisitor = null;
        }
        else if (!hasCtor) {
            //synthesized canonical constructor
            code.write("%s(", cname(binding));
            for (int i = 0; i < node.recordComponents().size(); i++) {
                if (i > 0) code.write(", ");
                SingleVariableDeclaration comp = (SingleVariableDeclaration) node.recordComponents().get(i);
                code.write("%s p%s", code.ptr(comp.getType().resolveBinding()), i);
            }
            code.write(")");
            if (!node.recordComponents().isEmpty()) {
                code.write(" : ");
                for (int i = 0; i < node.recordComponents().size(); i++) {
                    if (i > 0) code.write(", ");
                    SingleVariableDeclaration comp = (SingleVariableDeclaration) node.recordComponents().get(i);
                    code.write("_%s(p%d)", comp.getName(), i);
                }
            }
            code.write(" {}\n");
        }
        //accessors: componentName()
        for (Object o : node.recordComponents()) {
            SingleVariableDeclaration comp = (SingleVariableDeclaration) o;
            String name = comp.getName().getIdentifier();
            if (declared.contains(name)) continue;
            code.write("%s %s() { return _%s; }\n", code.ptr(comp.getType().resolveBinding()),
                    name, name);
        }
        //synthesized Object methods (toString/equals/hashCode)
        emitRecordObjectMethods(node, binding, declared);
        //explicit methods declared in the record body
        for (Object o : node.bodyDeclarations()) {
            if (o instanceof MethodDeclaration && !((MethodDeclaration) o).isCompactConstructor()) {
                emitBodyDeclaration((BodyDeclaration) o, binding);
            }
        }
        code.line("};");
        nsEnd();
        writeGenerated(headerPath(binding));
    }

    //emit the three methods Java auto-generates for a record
    private void emitRecordObjectMethods(RecordDeclaration node, ITypeBinding binding,
                                        Set<String> declared) {
        List<SingleVariableDeclaration> comps = new ArrayList<>();
        for (Object o : node.recordComponents()) comps.add((SingleVariableDeclaration) o);
        String cls = cname(binding);
        //Java prints a record's simple name, not the generated nested C++ name
        String displayName = Config.useMappers ? cls : binding.getName();

        //toString: Class[field=value, ...]
        if (!declared.contains("toString")) {
            if (Config.useMappers) {
                code.write("std::string* toString() {\n");
                StringBuilder fmt = new StringBuilder(cls).append("[");
                for (int i = 0; i < comps.size(); i++) {
                    if (i > 0) fmt.append(", ");
                    fmt.append(comps.get(i).getName()).append("=%s");
                }
                fmt.append("]");
                code.write("return CppHelper::format(new std::string(\"%s\")", fmt);
                for (SingleVariableDeclaration c : comps) {
                    code.write(", CppHelper::valueToString(_%s)", c.getName());
                }
                code.write(");\n}\n");
            }
            else {
                //JRE records return java.lang.String; StringBuilder.append has
                //overloads for both primitives and runtime objects
                code.write("java::lang::String* toString() {\n");
                code.write("java::lang::StringBuilder sb;\n");
                code.write("sb.append(\"%s[\");\n", displayName);
                for (int i = 0; i < comps.size(); i++) {
                    if (i > 0) code.write("sb.append(\", \");\n");
                    code.write("sb.append(\"%s=\");\n", comps.get(i).getName());
                    code.write("sb.append(_%s);\n", comps.get(i).getName());
                }
                code.write("sb.append(\"]\");\n");
                code.write("return sb.toString();\n}\n");
            }
        }

        //equals: same type and all components equal
        if (!declared.contains("equals")) {
            code.write("bool equals(java::lang::Object* o) {\n");
            if (comps.isEmpty()) {
                code.write("return dynamic_cast<%s*>(o) != nullptr;\n}\n", cls);
            }
            else {
                code.write("auto other = dynamic_cast<%s*>(o);\n", cls);
                code.write("if (!other) return false;\n");
                code.write("return ");
                for (int i = 0; i < comps.size(); i++) {
                    if (i > 0) code.write(" && ");
                    code.write("CppHelper::eq(_%s, other->_%s)", comps.get(i).getName(), comps.get(i).getName());
                }
                code.write(";\n}\n");
            }
        }

        //hashCode: Java-style 31*h + component hash
        if (!declared.contains("hashCode")) {
            code.write("int hashCode() {\n");
            if (comps.isEmpty()) {
                code.write("return 1;\n}\n");
            }
            else {
                code.write("return CppHelper::hashCombine(");
                for (int i = 0; i < comps.size(); i++) {
                    if (i > 0) code.write(", ");
                    code.write("_%s", comps.get(i).getName());
                }
                code.write(");\n}\n");
            }
        }
    }

    private void emitBodyDeclaration(BodyDeclaration body, ITypeBinding cc) {
        if (body instanceof FieldDeclaration) {
            visit((FieldDeclaration) body, cc);
        }
        else if (body instanceof MethodDeclaration) {
            visit((MethodDeclaration) body);
        }
        //static initializers are declared once by visit(TypeDeclaration)
    }

    public void visit(EnumDeclaration n) {
        code = new Code();
        code.write("#pragma once\n\n#include <string>\n#include <vector>\n");

        ITypeBinding binding = n.resolveBinding();
        //interfaces already derive from Object, so use them as bases instead of
        //adding Object again (which would be ambiguous)
        List<ITypeBinding> enumBases = new ArrayList<>();
        for (ITypeBinding iface : binding.getInterfaces()) {
            //same deduplication as classes: an interface implied by another
            //listed interface must not become a second direct base
            boolean implied = false;
            for (ITypeBinding b : enumBases) {
                if (implementsType(b, iface)) { implied = true; break; }
            }
            if (!implied) enumBases.add(iface);
        }
        Set<String> enumHeaders = new LinkedHashSet<>();
        for (ITypeBinding iface : enumBases) addSourceInclude(iface, enumHeaders);
        List<BodyDeclaration> enumBodies = (List<BodyDeclaration>) (List<?>) n.bodyDeclarations();
        //an enum declares real members, so its header needs the same signature
        //includes a class header gets; only the synthetic java.lang.Enum
        //superclass is left out because it has no generated header
        enumHeaders.addAll(memberIncludes(binding, enumBodies));
        //field initializers are emitted inline below, so their expressions may
        //need runtime headers that signature-based collection cannot see
        Set<String> mappedIncludes = new LinkedHashSet<>();
        for (BodyDeclaration body : enumBodies) {
            if (!(body instanceof FieldDeclaration)) continue;
            for (Object o : ((FieldDeclaration) body).fragments()) {
                VariableDeclarationFragment frag = (VariableDeclarationFragment) o;
                if (frag.getInitializer() == null) continue;
                SourceVisitor scanner = new SourceVisitor(null, null);
                scanner.binding = binding;
                scanner.completeTypeArgs = true;
                frag.getInitializer().accept(scanner);
                mappedIncludes.addAll(scanner.includes);
            }
        }
        for (ITypeBinding iface : enumBases) collectMappedIncludes(iface, mappedIncludes);
        for (BodyDeclaration body : enumBodies) {
            if (body instanceof FieldDeclaration) {
                for (VariableDeclarationFragment frag : (List<VariableDeclarationFragment>) ((FieldDeclaration) body).fragments()) {
                    collectMappedIncludes(fragType(frag), mappedIncludes);
                }
            }
            else if (body instanceof MethodDeclaration) {
                MethodDeclaration method = (MethodDeclaration) body;
                collectMappedIncludes(methodReturn(method), mappedIncludes);
                for (Object param : method.parameters()) {
                    collectMappedIncludes(((SingleVariableDeclaration) param).getType().resolveBinding(), mappedIncludes);
                }
            }
        }
        //includes must be outside the namespace
        for (String header : enumHeaders) code.write("#include \"%s\"\n", header);
        for (String inc : mappedIncludes) code.write("%s\n", new IncludeStmt(inc));
        nsBegin();
        if (enumBases.isEmpty()) {
            //Object has a generated stub; java::lang::Enum does not
            code.line("class %s: public %s%s{\n", cname(binding), virtualPrefix(),
                    TypeHelper.getObjectType());
        }
        else {
            code.line("class %s: ", cname(binding));
            for (int i = 0; i < enumBases.size(); i++) {
                if (i > 0) code.write(", ");
                code.write("public %s%s", virtualPrefix(), enumBases.get(i));
            }
            code.write("{\n");
        }
        code.line("public:\n");
        if (!Config.useMappers && binding.getBinaryName() != null && !binding.isAnonymous()) {
            code.line("const char* j2cppClassName() const override { return \"%s\"; }\n",
                    binding.getBinaryName());
        }
        code.up();
        int ordinal = 0;

        for (EnumConstantDeclaration cons : (List<EnumConstantDeclaration>) n.enumConstants()) {
            //an enum constant is a static field: run it through the same mapper
            //so names that collide with C macros (NULL, EOF) are escaped
            code.line("static %s %s;\n", code.ptr(binding),
                    Mapper.instance.mapFieldName(cons.getName().getIdentifier(), binding));
            ordinal++;
        }

        //per-constant data and the standard Enum accessors, unless the source declares them
        Set<String> declared = new java.util.HashSet<>();
        for (Object o : n.bodyDeclarations()) {
            if (o instanceof MethodDeclaration) {
                declared.add(((MethodDeclaration) o).getName().getIdentifier());
            }
            else if (o instanceof FieldDeclaration) {
                for (Object frag : ((FieldDeclaration) o).fragments()) {
                    declared.add(((VariableDeclarationFragment) frag).getName().getIdentifier());
                }
            }
            else if (o instanceof EnumConstantDeclaration) {
                declared.add(((EnumConstantDeclaration) o).getName().getIdentifier());
            }
        }
        String cls = cname(binding);
        CType str = Mapper.instance.mapType(TypeHelper.getStringType(), null);
        CType strPtr = str.copy();
        strPtr.setPointer(Config.ptr_method);
        code.line("int _ordinal;\n");
        code.line("%s _name;\n", strPtr);
        if (!declared.contains("ordinal")) {
            code.line("int ordinal() { return _ordinal; }\n");
        }
        if (!declared.contains("name")) {
            code.line("%s name() { return _name; }\n", strPtr);
        }
        if (!declared.contains("toString")) {
            code.line("%s toString() { return _name; }\n", strPtr);
        }
        if (!declared.contains("compareTo")) {
            code.line("int compareTo(%s* other) { return _ordinal - other->_ordinal; }\n", cls);
        }
        //standard generated Enum support: values() and valueOf(String)
        if (!declared.contains("values")) {
            code.line("static std::vector<%s*>* values() {\n"
                    + "    std::vector<%s*>* result = new std::vector<%s*>();\n",
                    cls, cls, cls);
            for (EnumConstantDeclaration cons : (List<EnumConstantDeclaration>) n.enumConstants()) {
                code.line("    result->push_back(%s);\n",
                        Mapper.instance.mapFieldName(cons.getName().getIdentifier(), binding));
            }
            code.line("    return result;\n}\n");
        }
        if (!declared.contains("valueOf")) {
            code.line("static %s* valueOf(%s name) {\n", cls, strPtr);
            for (EnumConstantDeclaration cons : (List<EnumConstantDeclaration>) n.enumConstants()) {
                code.line("    if (name && %s == \"%s\") return %s;\n",
                        Config.useMappers ? "*name" : "*name->utf8()",
                        cons.getName(),
                        Mapper.instance.mapFieldName(cons.getName().getIdentifier(), binding));
            }
            code.line("    return nullptr;\n}\n");
        }

        if (!n.bodyDeclarations().isEmpty()) {
            n.bodyDeclarations().forEach(p -> emitBodyDeclaration((BodyDeclaration) p, binding));
        }
        code.down();
        code.line("};");
        nsEnd();
        writeGenerated(headerPath(binding));
    }

    //an anonymous class or lambda body is emitted as a local struct in the .cpp
    //of the enclosing source file, so a header cannot name it in a field
    //initializer (Anon0/Lambda0 would be undefined there)
    private static boolean hasInlineLocalType(Expression init) {
        if (init == null) return false;
        final boolean[] found = {false};
        init.accept(new ASTVisitor() {
            @Override
            public boolean visit(ClassInstanceCreation node) {
                if (node.getAnonymousClassDeclaration() != null) found[0] = true;
                return !found[0];
            }

            @Override
            public boolean visit(LambdaExpression node) {
                found[0] = true;
                return false;
            }

            @Override
            public boolean visit(ExpressionMethodReference node) {
                found[0] = true;
                return false;
            }

            @Override
            public boolean visit(TypeMethodReference node) {
                found[0] = true;
                return false;
            }

            @Override
            public boolean visit(SuperMethodReference node) {
                found[0] = true;
                return false;
            }
        });
        return found[0];
    }

    public void visit(FieldDeclaration node, ITypeBinding clazz) {
        boolean isStatic = Modifier.isStatic(node.getModifiers()) || clazz.isInterface();
        for (VariableDeclarationFragment frag : (List<VariableDeclarationFragment>) node.fragments()) {
            IVariableBinding field = frag.resolveBinding();
            ITypeBinding type = field != null ? field.getType() : node.getType().resolveBinding();
            if (type == null) continue;
            //interface fields are implicitly final; a compile-time constant can
            //be constexpr so uses in other translation units need no definition
            boolean isFinal = Modifier.isFinal(node.getModifiers()) || clazz.isInterface();
            boolean coe = isStatic && frag.getInitializer() != null && type.isPrimitive()
                    && isFinal && field != null && field.getConstantValue() != null;
            //interface fields are defined inline here; classes use an out-of-line
            //construct-on-first-use accessor instead
            boolean ifaceField = isStatic && clazz.isInterface()
                    && !coe && frag.getInitializer() != null;
            boolean cof = isStatic && Config.static_field_cofui
                    && Modifier.isFinal(node.getModifiers())
                    && !type.isPrimitive() && frag.getInitializer() != null
                    && !ifaceField;
            CName name = Mapper.instance.mapFieldName(frag.getName().getIdentifier(), clazz);

            code.line("");
            if (isStatic) {
                code.write(ifaceField ? "inline static " : "static ");
                if (coe) {
                    code.write("constexpr ");
                }
            }
            //a declarator with its own brackets (byte cs[]) is an array type;
            //the variable binding already reports it, only the AST type node is
            //the element type
            CType arrayType = field == null
                    ? TypeVisitor.declaratorType(frag.getExtraDimensions(), type) : null;
            code.write("%s %s", arrayType != null ? code.ptrSmart(arrayType) : code.ptr(type), name);
            if (cof) {
                code.write("();\n");
                continue;
            }
            if (coe) {
                //a Java compile-time constant is inlined by javac; emit its value
                //so the initializer is never evaluated in a constexpr context
                //(e.g. (int) Diagnostic::NOPOS names a class template member)
                String lit = constLiteral(field.getConstantValue());
                if (lit != null) {
                    code.write(" = %s;\n", lit);
                    continue;
                }
            }
            if ((coe || ifaceField || (!isStatic && frag.getInitializer() != null))
                    && !hasInlineLocalType(frag.getInitializer())) {
                sourceVisitor = new SourceVisitor(null, null);
                sourceVisitor.binding = clazz;
                frag.getInitializer().accept(sourceVisitor);
                code.write(" = %s;\n", sourceVisitor.code.toString());
                sourceVisitor = null;
            }
            else {
                code.write(";\n");
            }
        }
    }

    private static boolean hasVarargs(MethodDeclaration node) {
        if (node.parameters().isEmpty()) return false;
        Object last = node.parameters().get(node.parameters().size() - 1);
        return last instanceof SingleVariableDeclaration
                && ((SingleVariableDeclaration) last).isVarargs();
    }

    public void visit(MethodDeclaration node) {
        IMethodBinding binding = node.resolveBinding();
        if (binding == null) {
            //signature mentions an unresolvable type (e.g. build-generated
            //resource classes): no faithful declaration can be emitted
            Logger.warn("method '" + node.getName().getIdentifier()
                    + "' has an unresolved binding; declaration skipped");
            return;
        }
        if (binding.getDeclaringClass() != null
                && binding.getDeclaringClass().isInterface()
                && !binding.isConstructor()
                && !Modifier.isStatic(binding.getModifiers())
                && Modifier.isAbstract(binding.getModifiers())
                && TypeHelper.isObjectMethodRedeclaration(binding)) {
            //an interface's abstract redeclaration of a public Object method is
            //a no-op (JLS 9.4.1): Object's implementation is inherited through
            //the Object base. Emitting it pure here would leave every
            //implementer abstract, since no unique final overrider exists.
            return;
        }
        List<ITypeBinding> methodParams = TypeHelper.methodTypeParams(binding, binding.getDeclaringClass());
        TypeVisitor.Wildcards wildcards = new TypeVisitor.Wildcards();
        for (Object o : node.parameters()) {
            TypeVisitor.collectWildcards(((SingleVariableDeclaration) o).getType().resolveBinding(), wildcards);
        }
        boolean oldKeep = TypeVisitor.keepTypeVars;
        Set<String> oldVars = TypeVisitor.activeTypeVars;
        TypeVisitor.activeTypeVars = new java.util.HashSet<>();
        TypeVisitor.keepTypeVars = !methodParams.isEmpty();
        for (ITypeBinding p : methodParams) {
            TypeVisitor.activeTypeVars.add(p.getName());
        }
        List<String> templateNames = new ArrayList<>();
        for (ITypeBinding p : methodParams) templateNames.add(p.getName());
        templateNames.addAll(wildcards.names);
        String methodTemplate = TypeHelper.templateLineForNames(templateNames);
        if (methodTemplate != null) {
            String note = wildcards.isEmpty()
                    ? "method type parameters kept as C++ template: " + methodTemplate
                    : "wildcard type arguments templated: " + wildcards.describe();
            code.noteLine(note);
            code.write("%s\n", methodTemplate);
        }
        else {
            String erasure = TypeHelper.erasureNote(binding);
            if (erasure != null) {
                code.noteLine(erasure);
            }
        }
        if (binding.isConstructor()) {
            code.line("");
        }
        else if (Modifier.isStatic(node.getModifiers())) {
            code.line("static ");
        }
        else {
            code.line("");
        }
        boolean staticMethod = Modifier.isStatic(binding.getModifiers());
        boolean privateMethod = Modifier.isPrivate(binding.getModifiers());
        //only a declaration without a body is a pure virtual; Java interface
        //default/static methods carry their implementation and stay callable
        boolean abstractMethod = node.getBody() == null && !binding.isConstructor()
                && !staticMethod && !privateMethod
                && (binding.getDeclaringClass().isInterface()
                || Modifier.isAbstract(binding.getModifiers()));
        CMethod cm = ClassMap.sourceMap.getMethod(binding);
        boolean hidesBase = cm != null && cm.hidesBase;
        boolean forceConcrete = cm != null && cm.forceConcrete;
        //a declaration that hides an incompatible base override is a plain
        //member: C++ would reject it as a virtual override
        if (hidesBase) abstractMethod = false;
        boolean virtualMethod = !staticMethod && !privateMethod
                && cm != null && cm.isVirtual();
        boolean pureVirtual = abstractMethod && !forceConcrete
                && (cm == null || cm.isPureVirtual);
        //a member template cannot be virtual in C++ (no template virtual
        //functions), and javac's visitor APIs are generic methods such as
        //<R,P> R accept(TreeVisitor<R,P> v, P p) declared abstract. Such a
        //method becomes a plain (non-virtual, non-pure) member template with
        //an empty body: calls through the concrete class still resolve, and
        //the erased base no longer makes the whole header ill-formed.
        boolean ownTemplate = methodTemplate != null;
        //forceConcrete only means "cannot be pure" (a more specific covariant
        //override hides it somewhere below); it must stay virtual, otherwise a
        //legal intermediate override (TreeScanner.visitExports) loses its base
        if (!hidesBase && (abstractMethod || virtualMethod) && !ownTemplate) {
            code.write("virtual ");
        }
        if (!binding.isConstructor()) {
            code.write("%s ", code.ptr(binding.getReturnType()));
        }
        String methodName = binding.isConstructor()
                ? cname(binding.getDeclaringClass())
                : Mapper.instance.mapMethodName(node.getName().getIdentifier());
        code.write("%s(", methodName);
        for (int i = 0; i < node.parameters().size(); i++) {
            SingleVariableDeclaration param = (SingleVariableDeclaration) node.parameters().get(i);

            //JDT's AST type for a varargs parameter is the element type; the
            //method binding carries the real array type used by the signature
            ITypeBinding ptype = param.isVarargs() ? binding.getParameterTypes()[i]
                    : param.getType().resolveBinding();
            //a declarator with its own brackets (byte cs[]) is an array type
            CType declared = TypeVisitor.declaratorType(param.getExtraDimensions(), ptype);
            String rendered = declared != null ? code.ptrSmart(declared)
                    : wildcards.isEmpty() ? code.ptr(ptype)
                    : code.ptrSmart(TypeVisitor.fromBinding(ptype, null, wildcards));
            code.write("%s %s", rendered, Mapper.instance.mapParamName(param.getName().getIdentifier()));
            if (i < node.parameters().size() - 1) code.write(", ");
        }
        //the enclosing instance is appended to inner class constructors; the
        //synthetic constructor emitted at the top of the class already has it
        ITypeBinding declaring = binding.getDeclaringClass();
        ITypeBinding outer = declaring == null ? null : declaring.getDeclaringClass();
        boolean innerCtor = binding.isConstructor() && outer != null && outer.isFromSource()
                && !Modifier.isStatic(declaring.getModifiers());
        if (innerCtor) {
            if (!node.parameters().isEmpty()) code.write(", ");
            code.write("%s* %s", cname(outer), Config.parentName);
        }
        //C++ has no covariant return for unrelated template instantiations; an
        //extra defaulted parameter makes this declaration a distinct overload
        //instead of an ill-formed override (call sites stay unchanged)
        if (PreVisitor.hidesBase(binding) && !hasVarargs(node)) {
            if (!node.parameters().isEmpty()) code.write(", ");
            code.write("int %s = 0", CMethod.HIDE_PARAM);
        }
        code.write(")");
        //a hidden overload (see hidesBase) is not an override; a member template
        //cannot be virtual; everything else may carry the specifier
        if (cm != null && cm.isOverride && !staticMethod && !privateMethod && !ownTemplate
                && !PreVisitor.hidesBase(binding) && !forceConcrete) {
            code.write(" override");
        }
        if (pureVirtual) {
            if (ownTemplate) {
                //cannot be pure: a pure virtual would require 'virtual'
                if (binding.getReturnType().getName().equals("void")) code.write(" {}\n");
                else code.write(" { return {}; }\n");
            }
            else {
                code.write(" = 0;\n");
            }
        }
        else if (forceConcrete && abstractMethod) {
            //the Java method is abstract but a subclass override is not
            //expressible covariantly in C++; give the base an empty body so the
            //subclass is not forced to (and cannot) override it. A method with a
            //real Java body is defined in the .cpp instead, so it must stay a
            //plain declaration here.
            if (binding.getReturnType().getName().equals("void")) code.write(" {}\n");
            else code.write(" { return {}; }\n");
        }
        else {
            code.write(";\n");
        }
        TypeVisitor.keepTypeVars = oldKeep;
        TypeVisitor.activeTypeVars = oldVars;
    }

}
