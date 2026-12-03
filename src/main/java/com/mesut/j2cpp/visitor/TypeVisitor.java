package com.mesut.j2cpp.visitor;

import com.mesut.j2cpp.Config;
import com.mesut.j2cpp.JreRuntime;
import com.mesut.j2cpp.Logger;
import com.mesut.j2cpp.ast.CClass;
import com.mesut.j2cpp.ast.CType;
import com.mesut.j2cpp.ast.CUnionType;
import com.mesut.j2cpp.ast.Namespace;
import com.mesut.j2cpp.map.BindingMap;
import com.mesut.j2cpp.map.Mapper;
import com.mesut.j2cpp.util.ArrayHelper;
import com.mesut.j2cpp.util.TypeHelper;
import org.eclipse.jdt.core.dom.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

//visit types and ensures type is included
public class TypeVisitor {

    //set while emitting a templated method so its <T> is kept instead of erased
    public static boolean keepTypeVars = false;
    public static Set<String> activeTypeVars = new HashSet<>();
    //set while emitting a namespace-scope lambda/anonymous struct: such a struct
    //has neither the class nor the method template parameters in scope, so every
    //type variable must be erased to its leftmost bound
    public static boolean suppressTypeVars = false;

    //is a Java type parameter usable as a C++ template name at this point?
    //true for a class type parameter (inside the class) and for a method type
    //parameter of a method that is emitted as a member template
    public static boolean inScope(ITypeBinding binding) {
        if (binding == null || !binding.isTypeVariable()) return false;
        if (suppressTypeVars) return false;
        if (binding.getDeclaringMethod() == null) return true;
        if (keepTypeVars && activeTypeVars.contains(binding.getName())) return true;
        //a method type parameter may shadow the class's (static <A> List<A> nil()
        //inside class List<A>); C++ forbids shadowing a template parameter, so
        //that parameter is not emitted and the class's parameter of the same
        //name is used instead. Callers already qualify by the target type
        //(List<Symbol*>::nil()), which is exactly that class parameter.
        return shadowedByClassParam(binding) != null;
    }

    //the class (or enclosing class) type parameter a method type parameter
    //shadows, or null when the names do not collide
    public static ITypeBinding shadowedByClassParam(ITypeBinding var) {
        IMethodBinding method = var == null ? null : var.getDeclaringMethod();
        if (method == null) return null;
        ITypeBinding clazz = method.getDeclaringClass();
        while (clazz != null) {
            for (ITypeBinding p : clazz.getTypeParameters()) {
                if (p.getName().equals(var.getName())) return p;
            }
            clazz = clazz.getDeclaringClass();
        }
        return null;
    }

    //collects wildcard type arguments in method signatures and gives each a
    //generated template parameter name so C++ can deduce the actual element type
    public static class Wildcards {
        public final List<ITypeBinding> bindings = new ArrayList<>();
        public final List<String> names = new ArrayList<>();

        public String nameFor(ITypeBinding binding) {
            int idx = bindings.indexOf(binding);
            if (idx < 0) {
                idx = bindings.size();
                bindings.add(binding);
                names.add("W" + idx);
            }
            return names.get(idx);
        }

        public ITypeBinding bound(int i) {
            return bindings.get(i).getBound();
        }

        public boolean isUpper(int i) {
            return bindings.get(i).isUpperbound();
        }

        public boolean isEmpty() {
            return bindings.isEmpty();
        }

        public String describe() {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < bindings.size(); i++) {
                if (i > 0) sb.append(", ");
                ITypeBinding bound = bindings.get(i).getBound();
                sb.append(names.get(i)).append(" extends ")
                        .append(bound == null ? "java.lang.Object" : bound.getQualifiedName());
            }
            return sb.toString();
        }
    }

    public static void collectWildcards(ITypeBinding type, Wildcards wildcards) {
        if (type == null) return;
        if (type.isArray()) {
            collectWildcards(type.getElementType(), wildcards);
            return;
        }
        if (type.isParameterizedType()) {
            for (ITypeBinding arg : type.getTypeArguments()) {
                if (arg.isWildcardType()) {
                    wildcards.nameFor(arg);
                }
                else {
                    collectWildcards(arg, wildcards);
                }
            }
        }
    }

    //like fromBinding but renders wildcard arguments as generated template names
    public static CType fromBinding(ITypeBinding binding, CClass cc, Wildcards wildcards) {
        if (wildcards == null || wildcards.isEmpty()) {
            return fromBinding(binding, cc);
        }
        if (binding.isArray()) {
            return ArrayHelper.makeArrayType(fromBinding(binding.getElementType(), cc, wildcards),
                    binding.getDimensions());
        }
        if (binding.isWildcardType()) {
            String name = wildcards.nameFor(binding);
            CType t = new CType(name);
            t.isTemplate = true;
            t.isPointer = false;
            return t;
        }
        if (binding.isParameterizedType()) {
            CType raw = fromBinding(binding.getErasure(), cc);
            raw.typeNames.clear();
            for (ITypeBinding arg : binding.getTypeArguments()) {
                CType argType = fromBinding(arg, cc, wildcards);
                //a type argument is a Java reference (pointer in C++) unless it
                //is a generated wildcard template parameter
                if (!argType.isTemplate) argType.isTypeArg = true;
                raw.typeNames.add(argType);
            }
            stripNonTemplateJreArgs(raw);
            return raw;
        }
        return fromBinding(binding, cc);
    }

    //a jre-implemented class that is not a C++ template (e.g. java.util.Iterator)
    //is referenced without type arguments in JRE mode
    private static void stripNonTemplateJreArgs(CType type) {
        if (type.realName != null && JreRuntime.isImplemented(type.realName)
                && !JreRuntime.isTemplateClass(type.realName)) {
            type.typeNames.clear();
        }
    }

    //Java allows the array brackets on the variable name (byte cs[]); JDT then
    //reports the type as the element type and the dimensions on the declarator
    public static CType declaratorType(int dimensions, ITypeBinding resolved) {
        if (dimensions == 0) return null;
        CType elem = resolved == null ? TypeHelper.getObjectType() : fromBinding(resolved);
        return ArrayHelper.makeArrayType(elem.copy(), dimensions);
    }

    //raw erasure of a type variable / wildcard: leftmost bound without type args
    public static CType erasedType(ITypeBinding binding) {
        ITypeBinding erasure = binding == null ? null : binding.getErasure();
        if (erasure == null || erasure.isTypeVariable() || erasure.isWildcardType()
                || erasure.isCapture()) {
            return TypeHelper.getObjectType();
        }
        //go through the normal conversion: it flattens a nested class to
        //Outer_Inner (a raw CType would print the invalid Outer::Inner) and the
        //erased flag then drops the bound's own type arguments for Object
        return fromBinding0(erasure, null, true);
    }

    public static CType fromBinding(ITypeBinding binding) {
        return fromBinding(binding, null);
    }

    public static CType fromBinding(ITypeBinding binding, CClass cc) {
        return fromBinding0(binding, cc);
    }

    public static CType fromBinding0(ITypeBinding binding, CClass cc) {
        return fromBinding0(binding, cc, false);
    }

    //'erased' marks a use where Java dropped the type arguments (a wildcard
    //bound, a capture or a method type variable); the C++ type is still a
    //template, so its arguments are filled with Object instead
    private static CType fromBinding0(ITypeBinding binding, CClass cc, boolean erased) {
        if (binding.isArray()) {
            return ArrayHelper.makeArrayType(fromBinding0(binding.getElementType(), cc, erased),
                    binding.getDimensions());
        }
        if (binding.isWildcardType()) {
            //a wildcard bounded by a class type parameter keeps that parameter:
            //erasing it to the bound's erased form (AbstractNode<Object*,Object*>)
            //would make every derived override, which names its own type
            //(Collection<Derived*>), a distinct C++ template instantiation and
            //therefore an invalid covariant return
            ITypeBinding bound = binding.getBound();
            if (bound != null && bound.isTypeVariable() && inScope(bound)) {
                return fromBinding0(bound, cc, erased);
            }
            //the erased bound is what appears in the C++ signature, so its
            //class must be declared in lib_common.h even when no method
            //parameter or field names it directly (Class<? extends Annotation>)
            if (bound != null && !bound.isTypeVariable() && !bound.isWildcardType()
                    && !bound.isCapture() && !bound.isPrimitive()) {
                com.mesut.j2cpp.StubGenerator.instance.addType(bound);
            }
            return Mapper.instance.mapType(erasedType(binding), cc);
        }
        if (binding.isPrimitive()) {
            return new CType(TypeHelper.toCType(binding.getName()));
        }
        if (binding.isCapture()) {
            return Mapper.instance.mapType(erasedType(binding), cc);
        }

        CType type;
        if (binding.isTypeVariable()) {//<T>
            //a type parameter is kept as the C++ template name only where that
            //parameter is really in scope (see inScope); everywhere else Java's
            //erasure applies: the leftmost bound as a raw type
            if (inScope(binding)) {
                CType t = new CType(binding.getName());
                t.isTemplate = true;
                t.isPointer = false;
                return t;
            }
            //method type parameter: Java erases it to its leftmost bound. Use a
            //raw type; expanding the bound's own type arguments would recurse
            //forever for self-referential bounds such as <T extends Comparable<T>>
            return Mapper.instance.mapType(erasedType(binding), cc);
        }
        else {
            String name = getBinaryName(binding);
            String pkg = binding.getPackage() != null ? binding.getPackage().getName() : "";
            String rest = pkg.isEmpty() ? name : (name.length() > pkg.length() + 1 ? name.substring(pkg.length() + 1) : name);
            if (binding.isNested() || rest.contains(".")) {
                if (pkg.isEmpty()) {
                    type = new CType(rest.replace('.', '_'));
                }
                else {
                    type = new CType(pkg + "::" + rest.replace('.', '_'));
                }
            }
            else {
                type = new CType(name);
            }
            type.realName = name;
            type.binding = binding;
            if (binding.isGenericType()) {
                if (erased || !binding.isFromSource()) {
                    //binary APIs often use raw generic types (e.g. JDT's
                    //List-returning methods). Java erasure makes their element
                    //type Object; use that so the C++ template is well-formed
                    for (int i = 0; i < binding.getTypeParameters().length; i++) {
                        CType object = TypeHelper.getObjectType();
                        object.isTypeArg = true;
                        type.typeNames.add(object);
                    }
                }
                else {
                    for (ITypeBinding prm : binding.getTypeParameters()) {
                        type.typeNames.add(fromBinding(prm));
                    }
                }
            }
            else if (binding.isParameterizedType()) {
                for (ITypeBinding tp : binding.getTypeArguments()) {
                    CType tpp = fromBinding0(tp, cc);
                    tpp.isTypeArg = true;
                    type.typeNames.add(tpp);
                }
            }
            if (type.typeNames.isEmpty() && (erased || !binding.isFromSource())) {
                //some JDT bindings expose a raw mapped type without reporting
                //it as generic (e.g. legacy List-returning APIs)
                Mapper.ClassInfo info = Mapper.instance.findClass(binding);
                int arity = Math.max(binding.getTypeParameters().length,
                        Math.max(Mapper.typeVarCount(info), TypeHelper.genericArity(binding)));
                if (arity > 0) {
                    for (int i = 0; i < arity; i++) {
                        CType object = TypeHelper.getObjectType();
                        object.isTypeArg = true;
                        type.typeNames.add(object);
                    }
                }
            }
            stripNonTemplateJreArgs(type);
            type.fromSource = binding.isFromSource();
        }
        type.isInner = binding.isNested();
        if (type.ns == null) {
            type.ns = new Namespace();
        }
        BindingMap.add(type, binding);
        type = Mapper.instance.mapType(type, cc);
        return type;
    }

    private static String getBinaryName(ITypeBinding binding) {
        String binaryName = binding.getBinaryName();
        String name;
        if (binaryName == null) {
            name = binding.getQualifiedName();
        }
        else {
            if (binaryName.contains("$")) {
                //inner
                name = binaryName.replace("$", ".");
            }
            else {
                name = binaryName;
            }
        }
        return name;
    }

    public static CType visit(PrimitiveType n) {
        return new CType(TypeHelper.toCType(n.toString()));
    }

    public static CType visit(SimpleType node) {
        ITypeBinding binding = node.resolveBinding();
        if (binding == null) {
            return new CType(node.getName().getFullyQualifiedName());
        }
        return fromBinding(binding);
    }

    public static CType visit(ArrayType n) {
        return ArrayHelper.makeArrayType(visit(n.getElementType()), n.getDimensions());
    }

    //<?>
    public static CType visit(WildcardType n) {
        if (n.getBound() != null) {
            return visit(n.getBound());//migrate?
        }
        return TypeHelper.getObjectType();
    }

    public static CType visit(ParameterizedType n) {
        CType type = visit(n.getType());
        if (n.typeArguments().isEmpty()) {

        }
        else {
            type.typeNames.clear();//override type names
            for (Type param : (List<Type>) n.typeArguments()) {
                CType arg = visit(param);
                if (Config.ptr_typeArg) {
                    arg.setPointer(true);
                }
                arg.typeNames.clear();//c++ doesn't allow nested type args?
                type.typeNames.add(arg);
            }
        }
        return type;
    }

    public static CType visit(UnionType n) {
        CUnionType unionType = new CUnionType();
        for (Type type : (List<Type>) n.types()) {
            unionType.types.add(visit(type));
        }
        return unionType;
    }

    public static CType visit(Type node) {
        CType type = null;
        if (node.isArrayType()) {
            type = visit((ArrayType) node);
        }
        else if (node.isSimpleType()) {
            type = visit((SimpleType) node);
        }
        else if (node.isParameterizedType()) {
            type = visit((ParameterizedType) node);
        }
        else if (node.isWildcardType()) {
            type = visit((WildcardType) node);
        }
        else if (node.isPrimitiveType()) {
            type = visit((PrimitiveType) node);
        }
        else if (node.isUnionType()) {
            type = visit((UnionType) node);
        }
        return type;
    }

    public static CType visitType(Type type, CClass cc) {
        ITypeBinding binding = type.resolveBinding();
        if (binding == null) {
            Logger.logBinding(cc, type.toString());
            return visit(type);
        }
        return fromBinding(binding, cc);
    }

    public interface Listener {
        void foundType(CType type);
    }
}
