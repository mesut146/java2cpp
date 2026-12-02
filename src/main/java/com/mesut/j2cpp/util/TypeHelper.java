package com.mesut.j2cpp.util;

import com.mesut.j2cpp.Config;
import com.mesut.j2cpp.ast.CType;
import com.mesut.j2cpp.ast.Namespace;
import org.eclipse.jdt.core.dom.Expression;
import org.eclipse.jdt.core.dom.IMethodBinding;
import org.eclipse.jdt.core.dom.ITypeBinding;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class TypeHelper {

    //JDT often exposes legacy JDK APIs as raw generic types; the generated
    //stubs are templates, so a raw use still needs Object type arguments
    private static final Map<String, Integer> GENERIC_ARITIES = new HashMap<>();

    static {
        String[] one = {
                "java.lang.Class", "java.lang.Comparable", "java.lang.Iterable",
                "java.lang.constant.DynamicConstantDesc",
                "java.util.Iterator", "java.util.Collection", "java.util.List",
                "java.util.ListIterator",
                "java.util.Set", "java.util.Queue", "java.util.Deque", "java.util.Optional",
                "java.util.function.Supplier", "java.util.function.Consumer",
                "java.util.function.Predicate", "java.util.function.Function",
                "java.util.function.UnaryOperator", "java.util.stream.Stream"
        };
        for (String name : one) {
            GENERIC_ARITIES.put(name, 1);
        }
        GENERIC_ARITIES.put("java.util.Map", 2);
        GENERIC_ARITIES.put("java.util.Map.Entry", 2);
        GENERIC_ARITIES.put("java.util.function.BiFunction", 3);
        GENERIC_ARITIES.put("java.util.function.BiConsumer", 2);
        GENERIC_ARITIES.put("java.util.function.BiPredicate", 2);
        GENERIC_ARITIES.put("java.util.stream.Collector", 3);
    }

    public static int genericArity(ITypeBinding binding) {
        if (binding == null) return 0;
        ITypeBinding erasure = binding.getErasure();
        String name = erasure.getQualifiedName();
        if (name == null) return 0;
        Integer arity = GENERIC_ARITIES.get(name);
        return arity == null ? 0 : arity;
    }

    static HashMap<String, String> prims = new HashMap<>();

    static {
        prims.put("byte", Config.type_byte);
        prims.put("char", Config.type_char);
        prims.put("short", Config.type_short);
        prims.put("float", Config.type_float);
        prims.put("int", Config.type_int);
        prims.put("double", Config.type_double);
        prims.put("long", Config.type_long);
        prims.put("boolean", Config.type_boolean);
    }

    //method type parameters that do not shadow the enclosing class's parameters
    public static List<ITypeBinding> methodTypeParams(IMethodBinding method, ITypeBinding declaringClass) {
        List<String> classNames = new ArrayList<>();
        if (declaringClass != null) {
            for (ITypeBinding p : declaringClass.getTypeParameters()) {
                classNames.add(p.getName());
            }
        }
        List<ITypeBinding> result = new ArrayList<>();
        for (ITypeBinding p : method.getTypeParameters()) {
            if (!classNames.contains(p.getName())) {
                result.add(p);
            }
        }
        return result;
    }

    //C++ only accepts a covariant return type when the overriding type is a
    //pointer to a complete class derived from the overridden one. Template
    //instantiations and arrays never convert, so anything but an identical shape
    //would make the generated virtual override ill-formed.
    public static boolean compatibleReturn(ITypeBinding a, ITypeBinding b) {
        return compatibleReturn(a, b, true);
    }

    //allowCovariant: top-level C++ pointer returns can be covariant, but type
    //arguments inside parameterized types are invariant
    private static boolean compatibleReturn(ITypeBinding a, ITypeBinding b, boolean allowCovariant) {
        if (a == null || b == null) return true;

        if (a.isTypeVariable() || b.isTypeVariable() || a.isCapture() || b.isCapture()) {
            return a.isTypeVariable() && b.isTypeVariable()
                    && a.getName().equals(b.getName());
        }
        if (a.isPrimitive() || b.isPrimitive()) {
            return a.isPrimitive() && b.isPrimitive() && a.getName().equals(b.getName());
        }
        if (a.isArray() || b.isArray()) {
            return a.isArray() && b.isArray()
                    && compatibleReturn(a.getElementType(), b.getElementType(), allowCovariant);
        }
        if (a.isParameterizedType() || b.isParameterizedType()) {
            if (!a.getErasure().getQualifiedName().equals(b.getErasure().getQualifiedName())) {
                return false;
            }
            ITypeBinding[] aa = a.getTypeArguments();
            ITypeBinding[] ba = b.getTypeArguments();
            if (aa.length != ba.length) return false;
            for (int i = 0; i < aa.length; i++) {
                if (!compatibleReturn(aa[i], ba[i], false)) return false;
            }
            return true;
        }
        if (a.getErasure().getQualifiedName().equals(b.getErasure().getQualifiedName())) return true;
        return allowCovariant && isRealSubtype(a.getErasure(), b.getErasure());
    }

    private static boolean isRealSubtype(ITypeBinding a, ITypeBinding b) {
        if (a == null || b == null) return false;
        String bq = b.getErasure().getQualifiedName();
        if (bq == null) return false;
        //walk real Java supertypes; JDT isSubTypeCompatible can be too permissive
        java.util.ArrayDeque<ITypeBinding> q = new java.util.ArrayDeque<>();
        if (a.getSuperclass() != null) q.add(a.getSuperclass());
        for (ITypeBinding i : a.getInterfaces()) q.add(i);
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        while (!q.isEmpty()) {
            ITypeBinding t = q.removeFirst();
            if (t == null) continue;
            String qn = t.getErasure().getQualifiedName();
            if (qn == null || !seen.add(qn)) continue;
            if (qn.equals(bq)) return true;
            if (t.getSuperclass() != null) q.add(t.getSuperclass());
            for (ITypeBinding i : t.getInterfaces()) q.add(i);
        }
        return false;
    }

    public static String templateLineForNames(List<String> names) {        if (names.isEmpty()) return null;
        StringBuilder sb = new StringBuilder("template <");
        for (int i = 0; i < names.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append("class ").append(names.get(i));
        }
        return sb.append(">").toString();
    }

    public static String templateLine(List<ITypeBinding> params) {
        if (params.isEmpty()) return null;
        StringBuilder sb = new StringBuilder("template <");
        for (int i = 0; i < params.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append("class ").append(params.get(i).getName());
        }
        return sb.append(">").toString();
    }

    //describe how Java type parameters were erased in the generated signature
    public static String erasureNote(IMethodBinding method) {
        ITypeBinding[] vars = method.getTypeParameters();
        if (vars.length == 0) return null;
        StringBuilder sb = new StringBuilder("method type parameters erased: ");
        for (int i = 0; i < vars.length; i++) {
            if (i > 0) sb.append(", ");
            ITypeBinding erased = vars[i].getErasure();
            sb.append("<").append(vars[i].getName()).append("> -> ")
                    .append(erased == null ? "java.lang.Object" : erased.getQualifiedName());
        }
        return sb.toString();
    }

    public static boolean isPrim(String ty) {
        return prims.containsValue(ty);
    }

    public static String toCType(String ty) {
        if (prims.containsKey(ty)) {
            return prims.get(ty);
        }
        return ty;
    }

    public static CType getStringType() {
        return new CType("java.lang.String");
    }

    public static CType getObjectType() {
        return new CType("java.lang.Object");
    }

    public static CType getClassType() {
        return new CType("java.lang.Class");
    }

    //true if target is type itself or appears anywhere in type's supertype
    //graph (superclasses and interfaces, transitively); compared by erasure
    //so different parameterizations of the same type still match
    public static boolean inHierarchy(ITypeBinding type, ITypeBinding target) {
        if (type == null || target == null) return false;
        if (type.getErasure().isEqualTo(target.getErasure())) return true;
        for (ITypeBinding iface : type.getInterfaces()) {
            if (inHierarchy(iface, target)) return true;
        }
        return inHierarchy(type.getSuperclass(), target);
    }

    //JLS 9.4.1: an interface may redeclare a public java.lang.Object method
    //(equals/hashCode/toString) as abstract, but the redeclaration is a no-op:
    //implementers inherit Object's implementation. Emitting it as a pure
    //virtual would instead leave every implementer abstract, because no unique
    //final overrider exists. getClass/wait/notify are final and clone/finalize
    //protected in Object, so an interface can never redeclare them.
    public static boolean isObjectMethodRedeclaration(IMethodBinding m) {
        if (m == null || m.isConstructor()) return false;
        String name = m.getName();
        ITypeBinding[] ps = m.getParameterTypes();
        switch (name) {
            case "equals":
                return ps.length == 1
                        && "java.lang.Object".equals(ps[0].getErasure().getQualifiedName());
            case "hashCode":
            case "toString":
                return ps.length == 0;
            default:
                return false;
        }
    }

    public static CType getVectorType() {
        return new CType("std::vector");
    }

    public static CType getEnumType() {
        return new CType("java.lang.Enum");
    }

    public static CType getAnnotationType() {
        return new CType("java.lang.Annotation");
    }

    public static CType getVoidType() {
        return new CType("void");
    }

    public static CType getAutoType() {
        return new CType("auto");
    }


    //trim type's namespace by usings
    //java::lang::String   using java::lang -> String
    public static CType normalizeType(CType type, Set<Namespace> usings) {
        if (type.ns == null) {
            return type;
        }
        CType copied = type.copy();
        Namespace typeNs = copied.ns;
        //trim matching using's ns
        for (Namespace ns : usings) {
            if (ns.getAll().equals(typeNs.getAll())) {
                copied.ns = null;
                break;
            }
        }
        return copied;
    }

    public static boolean canCast(Expression e, ITypeBinding expr, ITypeBinding type) {
        if (expr == null) return true;
        if (expr.equals(type)) return true;
        if (type.isPrimitive()) {
            return expr.isPrimitive() || e.resolveBoxing() || e.resolveUnboxing();
        }
        HashSet<ITypeBinding> set = new HashSet<>();
        collectBases(expr, set);
        return set.contains(type);
    }

    public static void collectBases(ITypeBinding type, Set<ITypeBinding> set) {
        if (set.contains(type)) return;
        set.add(type);
        if (type.getSuperclass() != null) {
            if (!type.getSuperclass().getQualifiedName().equals("java.lang.Object") || Config.baseClassObject) {
                collectBases(type.getSuperclass(), set);
            }
        }
        for (ITypeBinding iface : type.getInterfaces()) {
            collectBases(iface, set);
        }

    }

}
