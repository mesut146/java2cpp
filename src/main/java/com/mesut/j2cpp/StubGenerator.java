package com.mesut.j2cpp;

import com.mesut.j2cpp.ast.CClass;
import com.mesut.j2cpp.ast.CField;
import com.mesut.j2cpp.ast.CHeader;
import com.mesut.j2cpp.ast.CMethod;
import com.mesut.j2cpp.ast.CName;
import com.mesut.j2cpp.ast.CParameter;
import com.mesut.j2cpp.ast.CType;
import com.mesut.j2cpp.map.ClassMap;
import com.mesut.j2cpp.map.Mapper;
import com.mesut.j2cpp.util.ForwardDeclarator;
import com.mesut.j2cpp.util.TypeHelper;
import com.mesut.j2cpp.visitor.PreVisitor;
import com.mesut.j2cpp.visitor.TypeVisitor;
import org.eclipse.jdt.core.dom.IMethodBinding;
import org.eclipse.jdt.core.dom.Modifier;
import org.eclipse.jdt.core.dom.ITypeBinding;
import org.eclipse.jdt.core.dom.IVariableBinding;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class StubGenerator {
    public static StubGenerator instance = new StubGenerator();
    public static boolean allMethods = true;
    public CHeader forwardHeader;

    /** Start a fresh stub collector for a new conversion. */
    public static void reset() {
        instance = new StubGenerator();
    }

    public StubGenerator() {
        forwardHeader = new CHeader("lib_common.h");
    }

    public CClass getClazz(ITypeBinding binding) {
        CClass cc = ClassMap.sourceMap.get(binding);
        if (cc == null) return null;
        PreVisitor.initType(binding, cc, null);
        return cc;
    }

    public void addType(ITypeBinding binding) {
        if (binding == null) return;
        if (binding.isArray()) {
            addType(binding.getElementType());
            return;
        }
        //Class<? extends Annotation>: the bound is the type that must exist
        if (binding.isWildcardType()) {
            addType(binding.getBound());
            return;
        }
        if (binding.isCapture()) {
            addType(binding.getWildcard());
            return;
        }
        //nested generic arguments (e.g. Optional<DynamicConstantDesc<Boolean>>)
        //only need a forward declaration; initializing their full hierarchy here
        //would duplicate bases and recurse through self-referential bounds
        for (ITypeBinding arg : binding.getTypeArguments()) {
            registerTypeArg(arg);
        }
        binding = binding.getErasure();
        CClass cc = ClassMap.sourceMap.get(binding);
        if (cc != null) {
            PreVisitor.initType(binding, cc, null);
            if (!Config.useMappers) {
                ensureWrapperMembers(binding, cc);
                if (binding.isEnum() && !binding.isFromSource()) {
                    ensureEnumMembers(cc);
                }
            }
        }
    }

    //the implicit members of java.lang.Enum are not in the class file, so a
    //stub enum that javac source calls toString()/equals()/ordinal() on would
    //not compile without them
    private void ensureEnumMembers(CClass cc) {
        CType strPtr = TypeHelper.getStringType();
        strPtr = Mapper.instance.mapType(strPtr, cc);
        strPtr = strPtr.copy();
        strPtr.setPointer(Config.ptr_method);
        strPtr.scope = cc.scope;
        CType objPtr = TypeHelper.getObjectType();
        objPtr = Mapper.instance.mapType(objPtr, cc);
        objPtr = objPtr.copy();
        objPtr.setPointer(Config.ptr_method);
        objPtr.scope = cc.scope;
        addEnumMember(cc, "toString", strPtr, "{ return {}; }", true);
        addEnumMember(cc, "name", strPtr, "{ return {}; }", false);
        addEnumMember(cc, "ordinal", new CType("int"), "{ return 0; }", false);
        addEnumMember(cc, "hashCode", new CType("int"), "{ return 0; }", true);
        CMethod equals = addEnumMember(cc, "equals", new CType("bool"),
                "{ return this == o; }", true);
        if (equals != null) {
            equals.addParam(new CParameter(objPtr, new CName("o")));
        }
    }

    private CMethod addEnumMember(CClass cc, String name, CType type, String body, boolean virtual) {
        for (CMethod m : cc.methods) {
            if (m.name != null && m.name.is(name) && !m.isCons) {
                if (m.inlineBody == null && !m.isStatic()) m.inlineBody = body;
                return null;
            }
        }
        CMethod m = new CMethod();
        m.name = new CName(name);
        m.type = type;
        m.setPublic(true);
        m.inlineBody = body;
        if (virtual) m.setVirtual(true);
        cc.addMethod(m);
        return m;
    }

    private void registerTypeArg(ITypeBinding binding) {
        if (binding == null || binding.isPrimitive() || binding.isTypeVariable()) {
            return;
        }
        //a wildcard's upper bound is the class that must be declared
        if (binding.isWildcardType()) {
            registerTypeArg(binding.getBound());
            return;
        }
        if (binding.isCapture()) {
            registerTypeArg(binding.getWildcard());
            return;
        }
        if (binding.isArray()) {
            registerTypeArg(binding.getElementType());
            return;
        }
        ITypeBinding[] args = binding.getTypeArguments();
        ITypeBinding erasure = binding.getErasure();
        CClass cc = ClassMap.sourceMap.get(erasure);
        //a class used only as a type argument still needs a forward declaration
        //in lib_common.h; register it without pulling in its own method bodies
        if (cc != null && !cc.initialized && !binding.isFromSource()) {
            cc.fromSource = false;
            PreVisitor.initType(erasure, cc, null);
        }
        //a generic type used with arguments must be forward-declared as a
        //template; inner generic types may repeat the enclosing class's
        //parameter, so collapse duplicate names in an existing template too
        if (cc != null) {
            Set<String> names = new LinkedHashSet<>();
            List<CType> unique = new ArrayList<>();
            for (CType t : cc.template.getNames()) {
                if (names.add(t.getName())) unique.add(t);
            }
            cc.template.names.clear();
            cc.template.names.addAll(unique);
            if (cc.template.isEmpty()) {
                for (ITypeBinding tp : erasure.getTypeParameters()) {
                    if (names.add(tp.getName())) cc.template.add(new CType(tp.getName(), true));
                }
            }
        }
        for (ITypeBinding arg : args) {
            registerTypeArg(arg);
        }
    }

    //without a classpath JDT may see boxed primitives as empty stubs; add the
    //constructor and unboxing method the generated code needs
    private void ensureWrapperMembers(ITypeBinding binding, CClass cc) {
        String prim, valueMethod;
        switch (binding.getQualifiedName()) {
            case "java.lang.Boolean": prim = "bool"; valueMethod = "booleanValue"; break;
            case "java.lang.Byte": prim = "char"; valueMethod = "byteValue"; break;
            case "java.lang.Character": prim = "wchar_t"; valueMethod = "charValue"; break;
            case "java.lang.Short": prim = "char16_t"; valueMethod = "shortValue"; break;
            case "java.lang.Integer": prim = "int"; valueMethod = "intValue"; break;
            case "java.lang.Long": prim = "long"; valueMethod = "longValue"; break;
            case "java.lang.Float": prim = "float"; valueMethod = "floatValue"; break;
            case "java.lang.Double": prim = "double"; valueMethod = "doubleValue"; break;
            default: return;
        }
        //the JDK stubs only carry a value field for Integer; add one where needed
        boolean hasField = false;
        for (CField f : cc.fields) {
            if (f.name != null && f.name.is("value")) hasField = true;
        }
        if (!hasField) {
            cc.addField(new CField(new CType(prim), new CName("value")));
        }
        boolean hasCons = false, hasValue = false;
        for (CMethod m : cc.methods) {
            if (m.isCons && m.params.size() == 1 && primitiveParam(m, prim)) {
                hasCons = true;
                m.inlineBody = ": value(" + m.params.get(0).name.name + ") {}";
            }
            if (m.name != null && m.name.is(valueMethod)) {
                hasValue = true;
                m.inlineBody = "{ return value; }";
            }
            if (m.name != null && m.name.is("hashCode") && !m.isStatic()) {
                m.inlineBody = "{ return (int)value; }";
            }
            if (m.name != null && m.name.is("valueOf") && m.params.size() == 1
                    && primitiveParam(m, prim)) {
                m.inlineBody = "{ return new " + cc.name + "(" + m.params.get(0).name.name + "); }";
            }
        }
        if (!hasCons) {
            CMethod cons = new CMethod();
            cons.isCons = true;
            cons.name = new CName(cc.name);
            cons.setPublic(true);
            cons.addParam(new CParameter(new CType(prim), new CName("v")));
            cons.inlineBody = ": value(v) {}";
            cc.addMethod(cons);
        }
        if (!hasValue) {
            CMethod value = new CMethod();
            value.name = new CName(valueMethod);
            value.type = new CType(prim);
            value.setPublic(true);
            value.inlineBody = "{ return value; }";
            cc.addMethod(value);
        }
    }

    private static boolean primitiveParam(CMethod method, String prim) {
        CType type = method.params.get(0).type;
        return type != null && type.type.equals(prim);
    }

    public void addMethod(IMethodBinding binding) {
        ITypeBinding real = binding.getDeclaringClass().getErasure();//for generic types

        //get real method
        binding = binding.getMethodDeclaration();
        CClass cc = getClazz(real);
        if (cc == null) return;
        if (allMethods) {
            PreVisitor.visitType(real, cc);
        }
        else {
            PreVisitor.visitMethod(binding, cc);
        }
    }

    public void addField(IVariableBinding binding) {
        if (binding.getDeclaringClass() == null) {
            return;
        }
        if (!binding.isField() || binding.getDeclaringClass().isFromSource()) {
            return;
        }
        CClass cc = getClazz(binding.getDeclaringClass().getErasure());
        if (cc == null) return;//mapped type has no stub class
        for (CField field : cc.fields) {
            if (field.name.name.equals(binding.getName())) {
                return;
            }
        }
        CField field = new CField();
        //escape identifiers that would collide with C macros (NULL, EOF)
        field.setName(Mapper.instance.mapFieldName(binding.getName(), cc));
        //register the field's type so stubs and forward declarations are generated for it
        addType(binding.getType());
        field.setType(TypeVisitor.fromBinding(binding.getType(), cc));
        field.setStatic(Modifier.isStatic(binding.getModifiers()));

        cc.addField(field);
    }

    private void collectBaseIncludes(CClass cc, Set<String> out) {
        List<CType> bases = new ArrayList<>();
        if (cc.superClass != null) bases.add(cc.superClass);
        bases.addAll(cc.ifaces);
        for (CType base : bases) {
            if (base == null) continue;
            if (JreRuntime.isImplemented(base.realName)) {
                out.add(JreRuntime.headerPath(base.realName));
            }
            else {
                String path = IncludeList.getHeaderPath(base);
                if (path != null) out.add("lib/" + path);
            }
            //the base's own type arguments must be included too: hand-written
            //JRE types are never forward-declared (Callable<Boolean> in a stub
            //base list would not compile without Boolean.h)
            for (CType arg : base.typeNames) collectJreIncludes(arg, out);
        }
    }

    private void collectJreIncludes(CType type, Set<String> out) {
        if (type == null) return;
        if (JreRuntime.isImplemented(type.realName)) out.add(JreRuntime.headerPath(type.realName));
        for (CType arg : type.typeNames) collectJreIncludes(arg, out);
    }

    //true when a base class declares the same method with a different return
    //type, i.e. this declaration is a C++ covariant override. C++ requires the
    //returned class to be complete for covariance, so its header is included.
    private boolean hasCovariantBaseReturn(CClass cc, CMethod method) {
        if (method == null || method.isCons || method.isStatic() || method.type == null) return false;
        CType ret = method.type;
        if (ret.isPrim() || ret.isVoid() || ret.isTemplate) return false;
        List<CType> bases = new ArrayList<>();
        if (cc.superClass != null) bases.add(cc.superClass);
        bases.addAll(cc.ifaces);
        java.util.Set<String> seen = new java.util.HashSet<>();
        java.util.ArrayDeque<CType> todo = new java.util.ArrayDeque<>(bases);
        while (!todo.isEmpty()) {
            CType baseType = todo.removeFirst();
            if (baseType == null || baseType.realName == null || !seen.add(baseType.realName)) continue;
            CClass base = ClassMap.sourceMap.get(baseType);
            if (base == null) continue;
            for (CMethod bm : base.methods) {
                if (bm.isCons || bm.name == null || bm.name.name == null) continue;
                if (!bm.name.name.equals(method.name.name)) continue;
                if (bm.params.size() != method.params.size()) continue;
                if (bm.type == null || bm.type.realName == null) continue;
                if (!bm.type.realName.equals(ret.realName)) return true;
            }
            if (base.superClass != null) todo.add(base.superClass);
            todo.addAll(base.ifaces);
        }
        return false;
    }

    //include the generated header of another stub class named in a signature.
    //Only types that actually have a stub header (registered in the class map,
    //not from source, not JRE-implemented) are included; otherwise the include
    //would point at a file that is never written.
    private void collectStubInclude(CType type, Set<String> out, String selfHeaderPath) {
        if (type == null || type.isPrim() || type.isVoid() || type.isTemplate) return;
        if (type.mapped || JreRuntime.isImplemented(type.realName)) {
            for (CType arg : type.typeNames) collectStubInclude(arg, out, selfHeaderPath);
            return;
        }
        if (type.realName != null) {
            CClass target = ClassMap.sourceMap.get(type);
            if (target != null && !target.fromSource && target.getType() != null
                    && target.getType().realName != null) {
                String path = IncludeList.getHeaderPath(target.getType());
                if (path != null && !path.equals(selfHeaderPath)) {
                    out.add("lib/" + path);
                }
            }
        }
        for (CType arg : type.typeNames) collectStubInclude(arg, out, selfHeaderPath);
    }

    public void writeAll(Path dir) {
        forwardHeader.forwardDeclarator = new ForwardDeclarator(ClassMap.sourceMap);
        for (CClass cc : ClassMap.sourceMap.map.values()) {
            if (cc.fromSource) continue;
            if (cc.getType() == null || cc.getType().realName == null) continue;
            if (JreRuntime.isImplemented(cc.getType().realName)) continue;
            String headerPath = cc.getHeaderPath();
            if (headerPath == null) continue;
            //java.lang.Object's stub file is written once by
            //JreRuntime.ensureObjectHeader (single writer, so the monitor
            //member cannot drift); here it only contributes its forward
            if (cc.getType() != null && "java.lang.Object".equals(cc.getType().realName)) {
                forwardHeader.forwardDeclarator.add(cc);
                continue;
            }
            CHeader header = new CHeader(headerPath);
            //signature types are only forward-declared in lib_common.h; without
            //this include a stub mentioning e.g. IntStream does not compile
            header.includes.add("lib/lib_common.h");
            Set<String> jreHeaders = new LinkedHashSet<>();
            collectBaseIncludes(cc, jreHeaders);
            for (CField field : cc.fields) {
                collectJreIncludes(field.type, jreHeaders);
            }
            for (CMethod method : cc.methods) {
                collectJreIncludes(method.type, jreHeaders);
                //a covariant override needs the derived return class to be
                //complete at the point of declaration; parameters are pointers
                //and only need the forward declaration from lib_common.h
                if (hasCovariantBaseReturn(cc, method)) {
                    collectStubInclude(method.type, jreHeaders, headerPath);
                }
                for (CParameter param : method.params) {
                    collectJreIncludes(param.type, jreHeaders);
                }
            }
            for (String include : jreHeaders) header.includes.add(include);
            header.setNs(cc.getType().ns);
            header.setClass(cc);
            try {
                Util.writeHeader(header, dir);
            } catch (IOException e) {
                Logger.log("could not write stub " + headerPath + ": " + e.getMessage());
            }
            forwardHeader.forwardDeclarator.add(cc);
        }
        try {
            Util.writeHeader(forwardHeader, dir);
            System.out.println("wrote " + forwardHeader.getInclude());
        } catch (IOException e) {
            Logger.log("could not write " + forwardHeader.getInclude() + ": " + e.getMessage());
        }
    }
}
