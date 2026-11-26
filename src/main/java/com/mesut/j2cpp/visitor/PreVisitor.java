package com.mesut.j2cpp.visitor;

import com.mesut.j2cpp.Config;
import com.mesut.j2cpp.StubGenerator;
import com.mesut.j2cpp.ast.*;
import com.mesut.j2cpp.map.ClassMap;
import com.mesut.j2cpp.map.Mapper;
import com.mesut.j2cpp.util.DepVisitor;
import com.mesut.j2cpp.util.TypeHelper;
import org.eclipse.jdt.core.dom.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

//parses all sources and generates classMap
public class PreVisitor {

    //record component names by binary name, in declaration order; record
    //patterns are positional, so the binding alone cannot provide this
    public static final Map<String, List<String>> RECORD_COMPONENTS = new HashMap<>();

    public static CClass initType(ITypeBinding binding, CClass cc, CClass outer) {
        if (cc.initialized) return cc;
        cc.isInterface = binding.isInterface();
        cc.isStatic = Modifier.isStatic(binding.getModifiers());
        cc.isPublic = Modifier.isPublic(binding.getModifiers());
        cc.isInner = outer != null;
        cc.fromSource = binding.isFromSource();
        //inner generic types can report the enclosing class's parameter twice;
        //duplicate template parameter names are invalid C++
        Set<String> templateNames = new HashSet<>();
        for (CType existing : cc.template.getNames()) {
            templateNames.add(existing.getName());
        }
        for (ITypeBinding tp : binding.getTypeParameters()) {
            if (templateNames.add(tp.getName())) {
                cc.template.add(new CType(tp.getName(), true));
            }
        }
        if (binding.getSuperclass() != null) {
            if (!binding.isEnum()) {
                cc.setSuper(TypeVisitor.fromBinding(binding.getSuperclass()));
                StubGenerator.instance.addType(binding.getSuperclass());
            }
        }
        else if (binding.isInterface() && !Config.useMappers && !binding.isFromSource()
                && cc.superClass == null) {
            //a Java interface is an Object too (JLS 4.10.2): give interface stubs
            //the shared root so a class whose only supertype is a classpath
            //interface still has Object behaviour. printBase keeps this edge
            //virtual in JRE mode, and collectBaseIncludes then pulls Object.h in.
            cc.setSuper(TypeHelper.getObjectType());
        }
        List<ITypeBinding> seenBases = new ArrayList<>();
        if (binding.getSuperclass() != null) seenBases.add(binding.getSuperclass());
        for (ITypeBinding iface : binding.getInterfaces()) {
            //skip interfaces already reachable through the superclass or through
            //another listed interface: C++ has no Java-style interface
            //deduplication and repeating a base would make it ambiguous
            boolean implied = false;
            for (ITypeBinding b : seenBases) {
                if (TypeHelper.inHierarchy(b, iface)) { implied = true; break; }
            }
            if (implied) continue;
            cc.ifaces.add(TypeVisitor.fromBinding(iface));
            StubGenerator.instance.addType(iface);
            seenBases.add(iface);
        }
        if (outer != null && !Modifier.isStatic(binding.getModifiers()) && !cc.isInterface) {
            InnerHelper.handleRef(cc, outer);
        }
        cc.initialized = true;
        return cc;
    }

    public static CClass visitType(ITypeBinding binding, CClass outer) {
        return visitType(binding, ClassMap.sourceMap.get(binding), outer);
    }

    public static CClass visitType(ITypeBinding binding, CClass cc, CClass outer) {
        cc = initType(binding, cc, outer);
        if (cc.initMembers) return cc;
        cc.initMembers = true;
        //members
        for (IMethodBinding methodBinding : binding.getDeclaredMethods()) {
            visitMethod(methodBinding, cc);
        }
        for (ITypeBinding inner : binding.getDeclaredTypes()) {
            visitType(inner, cc);
        }
        for (IVariableBinding field : binding.getDeclaredFields()) {
            visitField(field, cc);
        }
        return cc;
    }

    public static CMethod visitMethod(IMethodBinding binding, CClass cc) {
        if (cc == null) return null;
        if (!cc.fromSource) {
            binding = binding.getMethodDeclaration();
        }
        List<CType> params = new ArrayList<>();
        for (ITypeBinding prm : binding.getParameterTypes()) {
            params.add(TypeVisitor.fromBinding(prm, cc));
            StubGenerator.instance.addType(prm);
        }
        CType type = TypeVisitor.fromBinding(binding.getReturnType());
        StubGenerator.instance.addType(binding.getReturnType());
        CMethod method = ClassMap.getAddedMethod(cc, binding, params, type);
        if (method != null) {
            return method;
        }
        method = new CMethod();
        //rename C++ keywords in generated declarations (call sites use mapMethodName too)
        String mappedName = Mapper.instance.mapMethodName(binding.getName());
        CName methodName = new CName(mappedName);
        methodName.originalName = binding.getName();//keep lookup by the original Java name
        method.name = methodName;
        method.type = type;
        method.isCons = binding.isConstructor();

        method.setStatic(Modifier.isStatic(binding.getModifiers()));
        method.setPublic(Modifier.isPublic(binding.getModifiers()));
        method.setNative(Modifier.isNative(binding.getModifiers()));
        if (!cc.fromSource && Modifier.isAbstract(binding.getModifiers())) {
            //library stubs use concrete methods so generated subclasses can be instantiated
            method.setPublic(true);
            method.setVirtual(true);
        }
        else if (cc.isInterface || Modifier.isAbstract(binding.getModifiers())) {
            //in stub mode every method needs a definition, so interfaces become
            //virtual methods with default bodies instead of pure virtual ones.
            //default/private interface methods have a Java body and must stay
            //concrete so implementers can inherit or call them
            boolean pure = Modifier.isAbstract(binding.getModifiers());
            method.isPureVirtual = Config.useMappers && pure;
            method.setPublic(true);
            method.setVirtual(pure || !Modifier.isPrivate(binding.getModifiers()));
        }

        for (int i = 0; i < params.size(); i++) {
            method.addParam(new CParameter(params.get(i), new CName("p" + i)));
        }
        for (ITypeBinding tp : binding.getTypeParameters()) {
            boolean shadow = false;
            for (CType classTp : cc.template.getNames()) {
                if (classTp.getName().equals(tp.getName())) {
                    shadow = true;
                    break;
                }
            }
            if (!shadow) {
                method.template.add(new CType(tp.getName(), true));
            }
        }
        if (!binding.isConstructor() && cc.fromSource){
            handleVirtual(binding, method);
        }

        cc.addMethod(method);
        return method;
    }

    private static void handleVirtual(IMethodBinding binding, CMethod method) {
        //walk the whole superclass chain: an override may target a method declared
        //several levels up, with intermediate classes not redeclaring it.
        if (Modifier.isStatic(binding.getModifiers())) return;
        ITypeBinding superBinding = binding.getDeclaringClass().getSuperclass();
        boolean found = false;
        while (superBinding != null) {
            //a mapped supertype (e.g. ArrayList -> std::vector) is not part of the
            //generated C++ hierarchy, so its methods have no CMethod to mark
            Mapper.ClassInfo info = Mapper.instance.findClass(superBinding);
            if (info != null && info.target != null) {
                break;
            }
            for (IMethodBinding superMethod : superBinding.getDeclaredMethods()) {
                if (binding.isSubsignature(superMethod)) {
                    found = true;
                    CMethod superCm = ClassMap.sourceMap.getMethod(superMethod);
                    if (superCm != null) {
                        superCm.setVirtual(true);
                    }
                }
            }
            superBinding = superBinding.getSuperclass();
        }
        if (found) {
            method.isOverride = true;
        }
    }

    //var binding to field
    public static CField visitField(IVariableBinding binding, CClass cc) {
        if (cc == null) return null;
        CType type = TypeVisitor.fromBinding(binding.getType(), cc);
        StubGenerator.instance.addType(binding.getType());
        CField field = ClassMap.getAddedField(cc, binding, type);
        if (field != null) {
            return field;
        }
        field = new CField();
        cc.addField(field);
        boolean fromSource = binding.getDeclaringClass() != null && binding.getDeclaringClass().isFromSource();
        if (fromSource && Modifier.isStatic(binding.getModifiers()) && Modifier.isFinal(binding.getModifiers())
                && binding.getType().isPrimitive() && binding.getConstantValue() != null) {
            //constexpr
            field.set(ModifierNode.CONSTEXPR_NAME);
        }
        field.name = Mapper.instance.mapFieldName(binding.getName(), cc);
        field.type = type;
        field.setPublic(Modifier.isPublic(binding.getModifiers()));
        field.setStatic(Modifier.isStatic(binding.getModifiers()));
        field.setProtected(Modifier.isProtected(binding.getModifiers()));
        if (cc.isInterface) {
            field.setPublic(true);
        }
        return field;
    }

    public void handle(CompilationUnit unit) {
        unit.accept(new ASTVisitor(true) {
            @Override
            public boolean visit(RecordDeclaration rd) {
                ITypeBinding b = rd.resolveBinding();
                if (b != null) {
                    List<String> names = new ArrayList<>();
                    for (Object o : rd.recordComponents()) {
                        names.add(((SingleVariableDeclaration) o).getName().getIdentifier());
                    }
                    RECORD_COMPONENTS.put(b.getBinaryName(), names);
                }
                return true;
            }
        });
        for (Object o : unit.types()) {
            AbstractTypeDeclaration decl = (AbstractTypeDeclaration) o;
            CClass cc = visitType(decl.resolveBinding(), null);
            new DepVisitor(cc, decl).handle();
        }
    }

    public Namespace visit(PackageDeclaration n) {
        if (n == null) return new Namespace();
        return new Namespace(n.getName().getFullyQualifiedName());
    }
}
