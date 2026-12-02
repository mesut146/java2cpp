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

    //signatures whose Java override cannot be expressed as a C++ override
    //(unrelated template instantiations); consulted by both header and source
    //emission so both sides agree on the extra hidden overload parameter
    private static final Set<String> HIDDEN_OVERRIDES = new HashSet<>();

    public static void clearStatics() {
        RECORD_COMPONENTS.clear();
        HIDDEN_OVERRIDES.clear();
    }

    private static String signatureKey(IMethodBinding binding) {
        IMethodBinding d = binding.getMethodDeclaration();
        StringBuilder sb = new StringBuilder();
        ITypeBinding decl = d.getDeclaringClass();
        sb.append(decl == null ? "" : decl.getBinaryName()).append('#').append(d.getName()).append('(');
        for (ITypeBinding p : d.getParameterTypes()) {
            sb.append(p.getErasure().getQualifiedName()).append(',');
        }
        return sb.append(')').toString();
    }

    public static boolean hidesBase(IMethodBinding binding) {
        return binding != null && HIDDEN_OVERRIDES.contains(signatureKey(binding));
    }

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
        cc.initialized = true;
        if (binding.getSuperclass() != null) {
            if (!binding.isEnum()) {
                cc.setSuper(TypeVisitor.fromBinding(binding.getSuperclass()));
                StubGenerator.instance.addType(binding.getSuperclass());
            }
            else if (!Config.useMappers && !binding.isFromSource()) {
                //stub enums cannot carry the JRE Enum<Object*> base (their
                //constants are plain statics), but they still need an Object
                //base so equals(Object*) call sites convert; source enums get
                //the same edge in HeaderWriter
                cc.setSuper(TypeHelper.getObjectType());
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
            CType ifaceType = TypeVisitor.fromBinding(iface);
            boolean dup = false;
            for (CType existing : cc.ifaces) { if (existing.equals(ifaceType)) { dup = true; break; } }
            if (!dup) cc.ifaces.add(ifaceType);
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

    //simple (unqualified) C++ name of a type, same rule as HeaderWriter.cname
    static String cname(ITypeBinding binding) {
        String name = binding.getBinaryName()
                .replace("$", "_");
        int i = name.lastIndexOf(".");
        return name.substring(i + 1);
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
        //constructors must be named after their class (HeaderWriter does the same);
        //mapMethodName on a Java constructor yields e.g. "Kind" with no type
        String mappedName;
        if (binding.isConstructor()) {
            mappedName = cname(binding.getDeclaringClass());
        }
        else {
            //rename C++ keywords in generated declarations (call sites use mapMethodName too)
            mappedName = Mapper.instance.mapMethodName(binding.getName());
        }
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
            method.isPureVirtual = pure;
            method.setPublic(true);
            method.setVirtual(pure || !Modifier.isPrivate(binding.getModifiers()));
        }
        if (!binding.isConstructor() && !Modifier.isStatic(binding.getModifiers())
                && !Modifier.isPrivate(binding.getModifiers())) {
            //Java methods are virtual by default. A method first introduced in a
            //concrete class must still be virtual there, otherwise a deeper
            //override (e.g. DeferredTypeMap.typeOf) has no virtual base method.
            method.setVirtual(true);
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
            //a parameter type that erases the variable away (StreamSupport
            //.stream's Spliterator<T> renders as Spliterator<Object*>) would
            //leave the template parameter undeducible at every call site
            if (!shadow && mentionsTypeVar(binding, tp.getName())) {
                method.template.add(new CType(tp.getName(), true));
            }
        }
        if (!binding.isConstructor()){
            //stubs need this too: a classpath subclass can override a base method
            //with a return type C++ cannot express covariantly (e.g. ByteBuffer.array())
            handleVirtual(binding, method, cc);
        }

        //a Java interface may redeclare a superinterface method with an
        //identical signature (RecordComponentElement.getEnclosingElement). In
        //C++ that is a second, non-dominating declaration, and a class
        //implementing both that interface and a class providing the method has
        //no unique final overrider; the inherited declaration is enough.
        if (!cc.fromSource && cc.isInterface && redundantInterfaceMethod(binding)) {
            return method;
        }
        cc.addMethod(method);
        return method;
    }

    private static boolean redundantInterfaceMethod(IMethodBinding binding) {
        ITypeBinding decl = binding.getDeclaringClass();
        if (decl == null) return false;
        java.util.ArrayDeque<ITypeBinding> todo = new java.util.ArrayDeque<>();
        for (ITypeBinding i : decl.getInterfaces()) todo.add(i);
        Set<String> seen = new HashSet<>();
        while (!todo.isEmpty()) {
            ITypeBinding sup = todo.removeFirst();
            if (sup == null || !seen.add(sup.getQualifiedName())) continue;
            for (IMethodBinding m : sup.getDeclaredMethods()) {
                if (!binding.isSubsignature(m)) continue;
                //both directions: the C++ declaration must be the same shape
                if (TypeHelper.compatibleReturn(binding.getReturnType(), m.getReturnType())
                        && TypeHelper.compatibleReturn(m.getReturnType(), binding.getReturnType())) {
                    return true;
                }
            }
            for (ITypeBinding i : sup.getInterfaces()) todo.add(i);
        }
        return false;
    }

    //the rendered C++ signature must mention the method's own type parameter
    //for it to be usable in a template header: an erased parameter type
    //(StreamSupport.stream's Spliterator<T> renders as Spliterator<Object*>)
    //would leave the parameter undeducible at every call site
    private static boolean mentionsTypeVar(IMethodBinding binding, String name) {
        StringBuilder sb = new StringBuilder(binding.getName());
        sb.append('(');
        ITypeBinding[] params = binding.getParameterTypes();
        for (int i = 0; i < params.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(TypeVisitor.fromBinding(params[i]).toString());
        }
        sb.append(')');
        return sb.toString().contains(name);
    }

    private static void handleVirtual(IMethodBinding binding, CMethod method, CClass cc) {
        //walk superclasses and interfaces: a Java override may target a
        //declaration in any supertype, and javac's model types implement
        //javax.lang.model interfaces
        if (Modifier.isStatic(binding.getModifiers())) return;
        ITypeBinding declaring = binding.getDeclaringClass();
        if (declaring == null) return;
        Set<String> seen = new HashSet<>();
        java.util.ArrayDeque<ITypeBinding> todo = new java.util.ArrayDeque<>();
        if (declaring.getSuperclass() != null) todo.add(declaring.getSuperclass());
        for (ITypeBinding i : declaring.getInterfaces()) todo.add(i);
        boolean sawOverride = false;
        //a classpath base only has a generated stub header, and the stub may not
        //declare every inherited method (varargs/default methods are skipped);
        //'override' there is unsafe, so it is only emitted for source bases
        boolean stubBase = false;
        while (!todo.isEmpty()) {
            ITypeBinding superBinding = todo.removeFirst();
            if (superBinding == null || !seen.add(superBinding.getQualifiedName())) continue;
            //a mapped supertype (e.g. ArrayList -> std::vector) is not part of the
            //generated C++ hierarchy, so its methods have no CMethod to mark
            Mapper.ClassInfo info = Mapper.instance.findClass(superBinding);
            if (info != null && info.target != null) continue;
            for (IMethodBinding superMethod : superBinding.getDeclaredMethods()) {
                if (!binding.isSubsignature(superMethod)) continue;
                boolean ok = TypeHelper.compatibleReturn(binding.getReturnType(), superMethod.getReturnType());
                CMethod superCm = ClassMap.sourceMap.getMethod(superMethod);
                if (superCm != null) {
                    if (ok) {
                        superCm.setVirtual(true);
                        sawOverride = true;
                        if (superMethod.getDeclaringClass() != null
                                && !superMethod.getDeclaringClass().isFromSource()) {
                            stubBase = true;
                        }
                    }
                    else {
                        //C++ cannot express this covariant return (template
                        //instantiations and arrays never convert). The base stays
                        //virtual but must not be pure, and the derived declaration
                        //hides it instead of overriding it.
                        superCm.forceConcrete = true;
                        superCm.isPureVirtual = false;
                    }
                }
                if (!ok) {
                    //a stub's body is empty, so adopting the base return type is free
                    //of consequences and keeps the override well formed. The base
                    //declaration must be reachable: a hidden (HIDE_PARAM) overload
                    //is a different C++ signature and adoption would create an
                    //exact duplicate of it in the derived class.
                    if (!cc.fromSource && !hidesBase(superMethod)) {
                        CType baseType = TypeVisitor.fromBinding(superMethod.getReturnType(), cc);
                        if (baseType != null) method.type = baseType;
                    }
                    else {
                        HIDDEN_OVERRIDES.add(signatureKey(binding));
                        method.hidesBase = true;
                    }
                }
            }
            if (superBinding.getSuperclass() != null) todo.add(superBinding.getSuperclass());
            for (ITypeBinding i : superBinding.getInterfaces()) todo.add(i);
        }
        method.isOverride = sawOverride && !stubBase;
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
