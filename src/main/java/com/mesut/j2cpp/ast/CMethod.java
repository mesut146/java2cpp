package com.mesut.j2cpp.ast;

import com.mesut.j2cpp.Config;
import com.mesut.j2cpp.cppast.stmt.CBlockStatement;
import com.mesut.j2cpp.JreRuntime;
import com.mesut.j2cpp.map.ClassMap;
import com.mesut.j2cpp.util.PrintHelper;
import org.eclipse.jdt.core.dom.ITypeBinding;

import java.util.ArrayList;
import java.util.List;

public class CMethod extends ModifierNode {

    public CType type;//return type
    public CName name;
    public Template template = new Template();
    public List<CParameter> params = new ArrayList<>();
    public boolean isCons = false;//is constructor
    public boolean isPureVirtual = false;
    public boolean isOverride = false;
    //C++ cannot express this override: the return type is not covariant in C++
    //(template instantiations, arrays). The declaration hides the base method
    //instead of overriding it, so no 'virtual', no pure specifier.
    public boolean hidesBase = false;
    //name of the extra defaulted parameter that turns an incompatible override
    //into a plain overload (a same-signature function is always an override in
    //C++, even without 'virtual')
    public static final String HIDE_PARAM = "_j2cpp_hide";
    //this declaration has an incompatible override somewhere below it; it must
    //stay callable and must not be pure, or subclasses would be abstract
    public boolean forceConcrete = false;
    public CClass parent;
    public CBlockStatement body;
    //explicit inline body for generated stubs (full text after the signature)
    public String inlineBody = null;

    private String baseInitializer() {
        if (parent == null || parent.superClass == null) return "";
        CClass base = ClassMap.sourceMap.get(parent.superClass);
        //a hand-written JRE base (Exception, RuntimeException, ...) is not in
        //the class map, so its real constructors are unknown here. The exception
        //bases expose exactly (), (String), (String, Throwable) and (Throwable),
        //so only forward an argument list of that shape; anything else (e.g.
        //AssertionError(Object)) falls back to the default base constructor.
        //Object itself has no such overload, so keep the default construction.
        if (base == null || JreRuntime.isImplemented(parent.superClass.realName)) {
            boolean jreBase = JreRuntime.isImplemented(parent.superClass.realName);
            if (params.isEmpty() || (jreBase
                    && "java.lang.Object".equals(parent.superClass.realName))) {
                return "";
            }
            if (jreBase) {
                if (params.size() == 1
                        && (isStringParam(params.get(0)) || isThrowableParam(params.get(0)))) {
                    return " : " + parent.superClass + "(" + params.get(0).name.name + ")";
                }
                if (params.size() == 2 && isStringParam(params.get(0))
                        && isThrowableParam(params.get(1))) {
                    return " : " + parent.superClass + "(" + params.get(0).name.name
                            + ", " + params.get(1).name.name + ")";
                }
                return "";
            }
            StringBuilder forwarded = new StringBuilder(" : ").append(parent.superClass).append("(");
            for (int i = 0; i < params.size(); i++) {
                if (i > 0) forwarded.append(", ");
                forwarded.append(params.get(i).name.name);
            }
            return forwarded.append(")").toString();
        }
        //prefer a base constructor whose arity matches ours and that accepts the
        //most of our own argument types; the Java super(...) call is not replayed,
        //so only forward arguments whose types line up and pad the rest (stub
        //bodies are empty anyway)
        CMethod baseCons = pickBaseConstructor(base);
        if (baseCons == null) return "";
        StringBuilder sb = new StringBuilder(" : ").append(parent.superClass).append("(");
        for (int i = 0; i < baseCons.params.size(); i++) {
            if (i > 0) sb.append(", ");
            if (i < params.size() && sameType(baseCons.params.get(i), params.get(i))) {
                sb.append(params.get(i).name.name);
            }
            else {
                sb.append(padValue(baseCons.params.get(i)));
            }
        }
        return sb.append(")").toString();
    }

    private CMethod pickBaseConstructor(CClass base) {
        CMethod arityBest = null;
        int arityScore = -1;
        CMethod noArg = null;
        for (CMethod candidate : base.methods) {
            if (!candidate.isCons) continue;
            if (candidate.params.isEmpty() && noArg == null) noArg = candidate;
            if (candidate.params.size() != params.size()) continue;
            int score = 0;
            for (int i = 0; i < params.size(); i++) {
                if (sameType(candidate.params.get(i), params.get(i))) score++;
            }
            if (score > arityScore) {
                arityScore = score;
                arityBest = candidate;
            }
        }
        if (arityBest != null) return arityBest;
        if (noArg != null) return noArg;
        return base.firstConstructor();
    }

    //a padded argument has to name the base parameter's own type: a bare {} is
    //ambiguous as soon as the base declares more than one constructor
    private static String padValue(CParameter p) {
        if (p == null || p.type == null) return "{}";
        //a stored parameter type keeps isPointer=false: CParameter.toString()
        //applies Config.ptr_parameter on a copy at print time, so do the same
        //here or a reference-typed base parameter pads with a value instead of
        //a null pointer (IOException(String, Throwable) -> Throwable())
        CType t2 = p.type.copy();
        t2.setPointer(Config.ptr_parameter);
        String t;
        try {
            t = t2.toString();
        }
        catch (RuntimeException e) {
            return "{}";
        }
        if (t == null || t.isEmpty()) return "{}";
        //T* cannot be spelled T*() in an expression, and {} alone does not
        //select an overload, so cast a null pointer to the exact parameter type
        if (t2.isPointer()) return "static_cast<" + t + ">(nullptr)";
        return t + "()";
    }

    private static boolean sameType(CParameter a, CParameter b) {
        return a.type != null && b.type != null
                && a.type.realName != null && a.type.realName.equals(b.type.realName);
    }

    private static boolean isStringParam(CParameter p) {
        return p != null && p.type != null
                && "java.lang.String".equals(p.type.realName);
    }

    //true when the parameter is java.lang.Throwable or one of its subclasses
    private static boolean isThrowableParam(CParameter p) {
        if (p == null || p.type == null) return false;
        ITypeBinding binding = p.type.binding;
        while (binding != null) {
            if ("java.lang.Throwable".equals(binding.getQualifiedName())) return true;
            binding = binding.getSuperclass();
        }
        return false;
    }

    public void addParam(CParameter param) {
        params.add(param);
    }

    public void setType(CType type) {
        this.type = type;
    }


    public String toString() {
        getScope(template, body);
        getScope(params);
        StringBuilder sb = new StringBuilder();
        if (!template.isEmpty()) {
            getScope(template);
            sb.append(template.toString()).append("\n");
        }
        if (!isCons) {
            type = type.copy();
            type.setPointer(Config.ptr_method);
            getScope(type);
            if (isStatic()) {
                sb.append("static ");
            }
            if (isVirtual() && !isStatic() && template.isEmpty()) {
                sb.append("virtual ");
            }
            sb.append(type);
            sb.append(" ");
        }
        sb.append(name.name);

        //params
        sb.append("(").append(PrintHelper.joinStr(params, ", ")).append(")");

        if (isPureVirtual && !isStatic()) {
            if (template.isEmpty()) {
                sb.append(" = 0;");
            }
            else {
                //no template virtual functions: give the member template a body
                sb.append(" {");
                if (type != null && !type.isVoid()) sb.append(" return {};");
                sb.append(" }");
            }
        }
        else if (parent != null && !parent.fromSource && body == null) {
            //library stubs are header-only: give every declaration a definition
            //so generated code can link without hand-written implementations
            if (inlineBody != null) {
                sb.append(" ").append(inlineBody);
            }
            else if (isCons) {
                sb.append(baseInitializer()).append(" {}");
            }
            else {
                sb.append(" { ");
                if (type != null && !type.isVoid()) sb.append("return {}; ");
                sb.append("}");
            }
        }
        else {
            sb.append(";");
        }
        return sb.toString();
    }


}
