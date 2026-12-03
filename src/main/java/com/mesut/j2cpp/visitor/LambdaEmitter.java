package com.mesut.j2cpp.visitor;

import com.mesut.j2cpp.Config;
import com.mesut.j2cpp.Logger;
import com.mesut.j2cpp.map.Mapper;
import org.eclipse.jdt.core.dom.*;

import java.util.List;

/**
 * Emits a lambda as a generated struct deriving the functional interface: the
 * body is rendered against the enclosing instance (field and implicit method
 * references go through _parent_ref), effectivel-final locals are captured as
 * _capN fields, and the struct is appended to the translation unit's
 * anonymous-declaration block. Owns the LambdaN name counter shared with the
 * method/creation-reference paths. Extracted from SourceVisitor; output must
 * stay byte-identical.
 */
final class LambdaEmitter {

    private final SourceVisitor sv;
    private int cnt;

    LambdaEmitter(SourceVisitor sv) {
        this.sv = sv;
    }

    String nextName() {
        return "Lambda" + (cnt++);
    }

    void emit(LambdaExpression node) {

        ITypeBinding iface = node.resolveTypeBinding();
        IMethodBinding sam = iface == null ? null : iface.getFunctionalInterfaceMethod();
        if (sam == null) {
            Logger.log(sv.binding, "lambda has no functional interface: " + node);
            sv.write("nullptr");
            return;
        }
        sv.addTypeInclude(iface);
        //the struct is emitted at namespace scope: enclosing method type
        //parameters are not in scope there, so the SAM signature must be
        //rendered with them erased (Function<S,R> -> Function<Object*,X*>)
        boolean savedSup = TypeVisitor.suppressTypeVars;
        if (!Config.useMappers) TypeVisitor.suppressTypeVars = true;
        String name = nextName();
        List<IVariableBinding> captures = sv.collectLambdaCaptures(node);
        //a lambda nested in another lambda body must not lose the outer
        //capture mapping while it renders its own body
        java.util.Map<IVariableBinding, String> savedCaptures = new java.util.HashMap<>(sv.anonCaptures);
        sv.anonCaptures.clear();
        for (int i = 0; i < captures.size(); i++) {
            sv.anonCaptures.put(sv.captureKey(captures.get(i)), "_cap" + i);
        }

        //render the body against the enclosing instance so field and implicit
        //method references go through _parent_ref
        Code savedCode = sv.code;
        boolean savedInLambda = sv.inLambdaBody;
        ITypeBinding savedParent = sv.lambdaParent;
        IMethodBinding savedMethod = sv.currentMethod;
        boolean savedFallback = sv.needsFallbackReturn;
        sv.code = new Code();
        sv.inLambdaBody = true;
        sv.lambdaParent = sv.binding;
        sv.currentMethod = sam;
        boolean voidBody = sam.getReturnType().getName().equals("void");
        sv.needsFallbackReturn = false;
        if (node.getBody() instanceof Expression) {
            if (voidBody) {
                ((Expression) node.getBody()).accept(sv);
            }
            else {
                sv.write("return ");
                sv.writeValue((Expression) node.getBody(), sam.getReturnType());
            }
            sv.write(";");
        }
        else {
            node.getBody().accept(sv);
        }
        String body = sv.code.toString();
        //a bare _parent_ref (lambda-captured this / Outer.this) also needs the field
        boolean needsParent = body.contains(Config.parentName);
        sv.code = savedCode;
        sv.inLambdaBody = savedInLambda;
        sv.lambdaParent = savedParent;
        sv.currentMethod = savedMethod;
        sv.needsFallbackReturn = savedFallback;
        sv.anonCaptures.clear();
        sv.anonCaptures.putAll(savedCaptures);

        //cu is null in HeaderWriter's include-scanning visitors; the generated
            //decls are discarded there, so just use the global namespace
            String ns = sv.cu == null || sv.cu.getPackage() == null ? ""
                    : sv.cu.getPackage().getName().toString().replace(".", "::");
        String ifaceType = sv.functionalInterfaceType(iface);
        String parentType = sv.code.str(sv.binding);
        StringBuilder decl = new StringBuilder();
        if (!ns.isEmpty()) decl.append("namespace ").append(ns).append(" {\n");
        decl.append("struct ").append(name).append(" : public ").append(ifaceType).append(" {\n");
        for (int i = 0; i < captures.size(); i++) {
            decl.append("    ").append(sv.code.ptr(captures.get(i).getType()))
                    .append(" _cap").append(i).append(";\n");
        }
        if (needsParent) {
            decl.append("    ").append(parentType).append("* ").append(Config.parentName).append(";\n");
        }
        decl.append("    ").append(name).append("(");
        boolean firstParam = true;
        for (int i = 0; i < captures.size(); i++) {
            if (!firstParam) decl.append(", ");
            decl.append(sv.code.ptr(captures.get(i).getType())).append(" _cap").append(i);
            firstParam = false;
        }
        if (needsParent) {
            if (!firstParam) decl.append(", ");
            decl.append(parentType).append("* ").append(Config.parentName);
            firstParam = false;
        }
        decl.append(")");
        boolean firstInit = true;
        for (int i = 0; i < captures.size(); i++) {
            decl.append(firstInit ? " : " : ", ").append("_cap").append(i).append("(_cap").append(i).append(")");
            firstInit = false;
        }
        if (needsParent) {
            decl.append(firstInit ? " : " : ", ")
                    .append(Config.parentName).append("(").append(Config.parentName).append(")");
        }
        decl.append(" {}\n");
        String ret = voidBody ? "void" : sv.code.ptr(sam.getReturnType());
        decl.append("    ").append(ret).append(" ")
                .append(Mapper.instance.mapMethodName(sam.getName())).append("(");
        //the interface's own method binding carries the substituted parameter
        //types; the generic method binding would name foreign type parameters.
        //Only substitute when the SAM still carries unresolvable parameters
        //(a method type variable like 'S'); the plain binding is exact otherwise
        IMethodBinding subst = sam;
        boolean needSubst = false;
        for (ITypeBinding pt : sam.getParameterTypes()) {
            if (pt.isWildcardType() || pt.isCapture() || pt.isTypeVariable()) needSubst = true;
        }
        if (needSubst) {
            for (IMethodBinding m : iface.getDeclaredMethods()) {
                if (m.isSubsignature(sam)
                        && m.getParameterTypes().length == sam.getParameterTypes().length) {
                    subst = m;
                    break;
                }
            }
        }
        ITypeBinding[] samParams = subst.getParameterTypes();
        StringBuilder prelude = new StringBuilder();
        for (int i = 0; i < node.parameters().size(); i++) {
            VariableDeclaration p = (VariableDeclaration) node.parameters().get(i);
            if (i > 0) decl.append(", ");
            ITypeBinding ptype = i < samParams.length ? samParams[i] : null;
            //the base list renders a wildcard argument by its bound
            //(Consumer<? super Symbol> -> Consumer<Symbol*>), so the override
            //must use the same type or it would not override the pure method
            if (ptype != null && ptype.isWildcardType() && ptype.getBound() != null
                    && !ptype.getBound().isTypeVariable()) {
                ptype = ptype.getBound();
            }
            String rendered = ptype == null ? "auto" : sv.code.ptr(ptype);
            String pname = Mapper.instance.mapParamName(p.getName().getIdentifier());
            //the body was rendered against the type Java inferred for the
            //parameter; when the C++ signature must erase it (wildcard/capture),
            //declare the Java type inside the body from the erased argument
            IBinding pb = p.getName().resolveBinding();
            ITypeBinding nat = pb instanceof IVariableBinding
                    ? ((IVariableBinding) pb).getType() : ptype;
            String natural = null;
            if (ptype != null && nat != null) {
                if (nat.isTypeVariable() || nat.isCapture() || nat.isWildcardType()) {
                    //capture/wildcard params have no nameable C++ type; use the
                    //erased bound so the body can still use the parameter
                    natural = sv.code.ptr(TypeVisitor.erasedType(nat));
                }
                else {
                    natural = sv.code.ptr(nat);
                }
            }
            if (natural != null && !natural.equals(rendered) && !"auto".equals(rendered)) {
                decl.append(rendered).append(" p").append(i);
                //Object is a virtual base, so a static downcast would not compile
                prelude.append("    ").append(natural).append(" ").append(pname)
                        .append(" = dynamic_cast<").append(natural).append(">(p")
                        .append(i).append(");\n");
            }
            else {
                decl.append(rendered).append(" ").append(pname);
            }
        }
        decl.append(") {\n").append(prelude).append(body).append("\n    }\n};\n");
        if (!ns.isEmpty()) decl.append("}\n");
        decl.append("\n");
        sv.anonyDecls.append(decl);

        sv.write("new %s(", name);
        for (int i = 0; i < captures.size(); i++) {
            if (i > 0) sv.write(", ");
            sv.write(sv.captureRef(captures.get(i)));
        }
        if (needsParent) {
            if (!captures.isEmpty()) sv.write(", ");
            sv.write("this");
        }
        sv.write(")");
        TypeVisitor.suppressTypeVars = savedSup;
    }
}
