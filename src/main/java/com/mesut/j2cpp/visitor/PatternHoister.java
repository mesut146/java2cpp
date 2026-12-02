package com.mesut.j2cpp.visitor;

import com.mesut.j2cpp.Config;
import com.mesut.j2cpp.map.Mapper;
import org.eclipse.jdt.core.dom.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Hoists instanceof pattern variables out of conditions: C++ cannot declare a
 * variable in the middle of a && chain, so pattern variables are declared
 * before the statement and the test compares the declared pointer to null.
 * This also handles multiple patterns in one test. The declarations are
 * wrapped in a block because Java scopes pattern variables to the enclosing
 * statement. Extracted from SourceVisitor; output must stay byte-identical.
 */
final class PatternHoister {

    private final SourceVisitor sv;

    final Map<String, String> casts = new HashMap<>();
    final Map<PatternInstanceofExpression, String> decls = new IdentityHashMap<>();
    final Map<PatternInstanceofExpression, String> conds = new IdentityHashMap<>();
    int cnt;

    PatternHoister(SourceVisitor sv) {
        this.sv = sv;
    }

    //returns the hoisted pattern count; the declarations are wrapped in a
    //block because Java scopes pattern variables to the enclosing statement
    int hoist(Expression condition) {
        List<PatternInstanceofExpression> pats = collect(condition);
        if (pats.isEmpty()) return 0;
        sv.code.line("{");
        for (PatternInstanceofExpression n : pats) hoistPattern(n);
        return pats.size();
    }

    //loop conditions: emit the declarations without the wrapping block so the
    //caller can place them inside the loop and re-test the condition per
    //iteration, like Java does
    int hoistDecls(Expression condition) {
        List<PatternInstanceofExpression> pats = collect(condition);
        for (PatternInstanceofExpression n : pats) hoistPattern(n);
        return pats.size();
    }

    boolean hasPatterns(Expression condition) {
        return !collect(condition).isEmpty();
    }

    //if (!(x instanceof T t)) throw/return; -- the variable is still in scope
    //after the statement (Java flow scoping), so its declaration must not be
    //wrapped in a block that ends with the if
    static boolean escapesScope(Expression condition, Statement then) {
        Expression e = condition;
        while (e instanceof ParenthesizedExpression) {
            e = ((ParenthesizedExpression) e).getExpression();
        }
        if (!(e instanceof PrefixExpression)) return false;
        PrefixExpression un = (PrefixExpression) e;
        if (un.getOperator() != PrefixExpression.Operator.NOT) return false;
        Expression operand = un.getOperand();
        while (operand instanceof ParenthesizedExpression) {
            operand = ((ParenthesizedExpression) operand).getExpression();
        }
        if (!(operand instanceof PatternInstanceofExpression)) return false;
        Statement body = then;
        while (body instanceof Block) {
            List<?> stmts = ((Block) body).statements();
            if (stmts.isEmpty()) return false;
            body = (Statement) stmts.get(stmts.size() - 1);
        }
        return body instanceof ThrowStatement || body instanceof ReturnStatement
                || body instanceof BreakStatement || body instanceof ContinueStatement;
    }

    private List<PatternInstanceofExpression> collect(Expression condition) {
        List<PatternInstanceofExpression> pats = new ArrayList<>();
        if (condition == null) return pats;
        condition.accept(new ASTVisitor() {
            @Override
            public boolean preVisit2(ASTNode n) {
                return !(n instanceof Statement) && !(n instanceof AbstractTypeDeclaration)
                        && !(n instanceof LambdaExpression);
            }

            @Override
            public boolean visit(PatternInstanceofExpression n) {
                pats.add(n);
                return false;
            }
        });
        return pats;
    }

    private void hoistPattern(PatternInstanceofExpression n) {
        if (n.getPattern() instanceof RecordPattern) {
            hoistRecordPattern(n, (RecordPattern) n.getPattern());
            return;
        }
        SingleVariableDeclaration var = patternVariable(n);
        if (var == null) return;
        ITypeBinding type = var.getType().resolveBinding();
        if (type == null) type = n.getRightOperand().getType().resolveBinding();
        if (type == null) return;
        String name = Mapper.instance.mapParamName(var.getName().getIdentifier());
        decls.put(n, name);
        if (Config.useMappers && Mapper.instance.mapType(type).mapped
                && !"java.lang.Object".equals(type.getQualifiedName())) {
            //mapped types (String -> std::string) are unrelated to
            //java::lang::Object, so dynamic_cast cannot test them
            sv.unsupported("instanceof on a mapped type", n);
            sv.code.line("%s %s = nullptr;", sv.code.ptr(type), name);
            return;
        }
        String tag = Config.useMappers ? null : familyTag(type);
        if (tag != null) {
            //List<?> etc: test/declare the non-template family tag so
            //Java's wildcard parameterization can match any element type
            sv.code.line("%s %s = dynamic_cast<%s>(", tag, name, tag);
        }
        else {
            sv.code.line("%s %s = dynamic_cast<%s>(", sv.code.ptr(type), name,
                    sv.code.ptr(type));
        }
        n.getLeftOperand().accept(sv);
        sv.code.write(");");
        if (tag != null) sv.includes.add("jre/java/util/Collection.h");
    }

    //JDT keeps the real pattern variable in getPatternVariable2(); the legacy
    //getPatternVariable() can hold a recovery node, so prefer the new accessor
    static SingleVariableDeclaration patternVariable(PatternInstanceofExpression n) {
        if (n.getPattern() instanceof TypePattern) {
            TypePattern tp = (TypePattern) n.getPattern();
            VariableDeclaration v2 = tp.getPatternVariable2();
            if (v2 instanceof SingleVariableDeclaration) return (SingleVariableDeclaration) v2;
            SingleVariableDeclaration v = tp.getPatternVariable();
            if (v != null && v.getType().resolveBinding() != null) return v;
        }
        return n.getRightOperand();
    }

    //o instanceof R(c0, c1, ...) -- hoist the cast plus one declaration per
    //pattern component; the condition tests that every cast succeeded
    private void hoistRecordPattern(PatternInstanceofExpression n, RecordPattern rp) {
        ITypeBinding type = rp.getPatternType() == null ? null : rp.getPatternType().resolveBinding();
        if (type == null) return; //the visit() fallback logs and writes false
        String ptr = "_pat" + (cnt++);
        sv.code.line("%s %s = dynamic_cast<%s>(", sv.code.ptr(type), ptr, sv.code.ptr(type));
        n.getLeftOperand().accept(sv);
        sv.code.write(");");
        StringBuilder cond = new StringBuilder(ptr).append(" != nullptr");
        hoistRecordComponents(rp, type, ptr, cond);
        conds.put(n, cond.toString());
    }

    private void hoistRecordComponents(RecordPattern rp, ITypeBinding recType, String parentPtr,
                                       StringBuilder cond) {
        List<String> comps = recType == null ? null
                : PreVisitor.RECORD_COMPONENTS.get(recType.getBinaryName());
        List<Pattern> subs = rp.patterns();
        for (int i = 0; i < subs.size(); i++) {
            Pattern sub = subs.get(i);
            //record pattern components are positional: component i of the record
            String comp = comps != null && i < comps.size() ? comps.get(i) : null;
            if (comp == null && sub instanceof TypePattern) {
                //record declared outside the converted sources: fall back to the
                //pattern variable name, which usually matches the component name
                VariableDeclaration v2 = ((TypePattern) sub).getPatternVariable2();
                SingleVariableDeclaration var = v2 instanceof SingleVariableDeclaration
                        ? (SingleVariableDeclaration) v2 : ((TypePattern) sub).getPatternVariable();
                if (var != null) comp = var.getName().getIdentifier();
            }
            if (comp == null) continue;
            String accessor = Mapper.instance.mapMethodName(comp);
            if (sub instanceof TypePattern) {
                TypePattern tp = (TypePattern) sub;
                VariableDeclaration v2 = tp.getPatternVariable2();
                SingleVariableDeclaration var = v2 instanceof SingleVariableDeclaration
                        ? (SingleVariableDeclaration) v2 : tp.getPatternVariable();
                if (var == null) continue;
                String name = Mapper.instance.mapParamName(var.getName().getIdentifier());
                ITypeBinding vt = var.getType().resolveBinding();
                sv.code.line("%s %s = %s ? %s->%s() : %s;", sv.code.ptr(vt), name, parentPtr,
                        parentPtr, accessor, zeroOf(vt));
                casts.put(name, name);
            }
            else if (sub instanceof RecordPattern) {
                RecordPattern nrp = (RecordPattern) sub;
                ITypeBinding nt = nrp.getPatternType() == null ? null
                        : nrp.getPatternType().resolveBinding();
                if (nt == null) continue;
                String cptr = "_pat" + (cnt++);
                sv.code.line("%s %s = %s ? dynamic_cast<%s>(%s->%s()) : nullptr;",
                        sv.code.ptr(nt), cptr, parentPtr, sv.code.ptr(nt), parentPtr, accessor);
                cond.append(" && ").append(cptr).append(" != nullptr");
                hoistRecordComponents(nrp, nt, cptr, cond);
            }
        }
    }

    //default value for a hoisted pattern component when the cast failed; the
    //value is never read because the pattern test short-circuits first
    private static String zeroOf(ITypeBinding t) {
        if (t == null || !t.isPrimitive()) return "nullptr";
        switch (t.getName()) {
            case "boolean": return "false";
            case "char": return "0";
            case "float":
            case "double": return "0.0";
            default: return "0";
        }
    }

    //the non-template family tag used to dynamic_cast wildcard-parameterized
    //collections (List<?> etc), or null when the target has no such tag
    static String familyTag(ITypeBinding target) {
        if (target == null) return null;
        String name = target.getErasure().getQualifiedName();
        String tag;
        switch (name) {
            case "java.util.List": tag = "ListTag"; break;
            case "java.util.Set": tag = "SetTag"; break;
            case "java.util.Collection": tag = "CollectionTag"; break;
            case "java.util.Queue":
            case "java.util.Deque":
            case "java.util.ArrayDeque":
            case "java.util.LinkedList": tag = "QueueTag"; break;
            case "java.util.Map": tag = "MapTag"; break;
            default: return null;
        }
        ITypeBinding[] args = target.getTypeArguments();
        if (args.length > 0) {
            //a concrete parameterization (List<String>) is not invariant in C++;
            //only tolerate wildcard/type-variable element types
            for (ITypeBinding arg : args) {
                if (!arg.isWildcardType() && !arg.isTypeVariable() && !arg.isCapture()) return null;
            }
        }
        //a raw / wildcard parameterization: List<?>, List, Collection<?>...
        return "java::util::" + tag + "*";
    }
}
