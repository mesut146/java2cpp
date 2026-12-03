package com.mesut.j2cpp.visitor;

import com.mesut.j2cpp.Config;
import com.mesut.j2cpp.Logger;
import com.mesut.j2cpp.StubGenerator;
import org.eclipse.jdt.core.dom.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Emits 'new T(...)': plain source classes, local classes (with captured
 * values and the enclosing instance), inner-class enclosing arguments,
 * mapper-mapped creations, and anonymous classes (rendered as a generated
 * named subclass appended to the translation unit's anonymous-declaration
 * block). Extracted from SourceVisitor; output must stay byte-identical.
 */
final class InstanceCreationEmitter {

    private final SourceVisitor sv;

    InstanceCreationEmitter(SourceVisitor sv) {
        this.sv = sv;
    }

    void emit(ClassInstanceCreation node) {

        boolean direct = sv.emitThrowTemporary;
        sv.emitThrowTemporary = false;//nested new expressions are unaffected
        ITypeBinding binding = node.getType().resolveBinding();
        ITypeBinding[] ctorParams = sv.ctorParamTypes(node);
        if (binding == null) {
            Logger.logBinding(sv.binding, node.toString());
            sv.write(direct ? "%s(" : "new %s(", node.getType());
            sv.args(node.arguments(), ctorParams);
            sv.write(")");
            return;
        }
        sv.addLibInclude(binding);
        if (binding.isFromSource() && binding.getBinaryName() != null) {
            String header = binding.getBinaryName().replace("$", "_").replace(".", "/") + ".h";
            if (!sv.selfHeaders.contains(header)) sv.includes.add(header);
        }
        //a header-inline container instantiation stores its elements by value, so
        //its element types must be complete before the template is instantiated.
        //This applies to JRE containers and to classpath stubs that inherit their
        //virtual members (WeakHashMap<Entry*,..> instantiates Map's defaults)
        if (sv.completeTypeArgs && !binding.isFromSource()) {
            for (ITypeBinding arg : binding.getTypeArguments()) {
                sv.addCompleteInclude(arg);
            }
        }
        if (!binding.isFromSource() && Config.writeLibHeader && node.resolveConstructorBinding() != null) {
            StubGenerator.instance.addMethod(node.resolveConstructorBinding());
        }
        List<String> mapped = sv.mapped(node);
        if (mapped != null) {
            if (direct) {
                //mapper targets may start with new; a throw needs a temporary
                mapped = new ArrayList<>(mapped);
                int last = mapped.size() - 1;
                String line = mapped.get(last);
                if (line.startsWith("new ")) {
                    mapped.set(last, line.substring(4));
                }
            }
            sv.emit(node, mapped);
            return;
        }
        boolean inner = node.getAnonymousClassDeclaration() != null || !Modifier.isStatic(binding.getModifiers()) && binding.isNested();
        if (node.getAnonymousClassDeclaration() == null) {
            SourceVisitor.LocalClass lc = binding.getBinaryName() == null ? null : sv.localClasses.get(binding.getBinaryName());
            if (lc != null) {
                //local class: pass captured values (and enclosing instance) to the generated struct
                sv.includes.remove(binding.getBinaryName().replace("$", "_").replace(".", "/") + ".h");
                sv.write(direct ? "%s(" : "new %s(", lc.name);
                for (int i = 0; i < lc.captures.size(); i++) {
                    if (i > 0) sv.write(", ");
                    sv.write(sv.captureRef(lc.captures.get(i)));
                }
                if (lc.needsParent) {
                    if (!lc.captures.isEmpty()) sv.write(", ");
                    sv.writeEnclosingInstance(node);
                }
                if ((!lc.captures.isEmpty() || lc.needsParent) && !node.arguments().isEmpty()) sv.write(", ");
                sv.args(node.arguments(), ctorParams);
                sv.write(")");
                return;
            }
            sv.write(direct ? "%s(" : "new %s(", node.getType().resolveBinding());
            sv.args(node.arguments(), ctorParams);
            if (inner) {
                if (!node.arguments().isEmpty()) sv.write(", ");
                sv.writeEnclosingInstance(node);
            }
            sv.write(")");
        }
        else {
            //anonymous bodies are dropped: emit a named subclass of the base type
            String name = "Anon" + sv.anonyCnt++;
            if (binding.isFromSource() && binding.getBinaryName() != null) {
                sv.includes.add(binding.getBinaryName().replace("$", "_").replace(".", "/") + ".h");
            }
            else {
                sv.addLibInclude(binding);
            }
            //cu is null in HeaderWriter's include-scanning visitors; the generated
            //decls are discarded there, so just use the global namespace
            String ns = sv.cu == null || sv.cu.getPackage() == null ? ""
                    : sv.cu.getPackage().getName().toString().replace(".", "::");
            String baseType = sv.code.str(binding);
            sv.includes.add("<utility>");
            //the struct lives at namespace scope, so the enclosing class's
            //template parameters must be repeated on it; otherwise a member such
            //as "List<A>* elems" names an undeclared type
            List<ITypeBinding> anonParams = new ArrayList<>();
            if (!Config.useMappers && sv.binding != null) {
                java.util.Set<String> paramNames = new java.util.HashSet<>();
                for (ITypeBinding c = sv.binding; c != null; c = c.getDeclaringClass()) {
                    for (ITypeBinding tp : c.getTypeParameters()) {
                        if (paramNames.add(tp.getName())) anonParams.add(tp);
                    }
                }
            }
            String anonTemplate = "";
            String anonArgs = "";
            if (!anonParams.isEmpty()) {
                StringBuilder decl = new StringBuilder("template <");
                StringBuilder args = new StringBuilder("<");
                for (int i = 0; i < anonParams.size(); i++) {
                    if (i > 0) {
                        decl.append(", ");
                        args.append(", ");
                    }
                    decl.append("class ").append(anonParams.get(i).getName());
                    args.append(anonParams.get(i).getName());
                }
                anonTemplate = decl.append(">\n").toString();
                anonArgs = args.append(">").toString();
            }
            //collect effectively-final locals captured by the anonymous body
            List<IVariableBinding> captures = sv.collectCaptures(node.getAnonymousClassDeclaration());
            java.util.Map<IVariableBinding, String> savedCaptures = new java.util.HashMap<>(sv.anonCaptures);
            sv.anonCaptures.clear();
            for (int i = 0; i < captures.size(); i++) {
                sv.anonCaptures.put(sv.captureKey(captures.get(i)), "_cap" + i);
            }
            //render the anonymous class body's methods into the generated subclass
            boolean savedKeep = TypeVisitor.keepTypeVars;
            //the struct is emitted at namespace scope: an enclosing *method* type
            //parameter is not in scope there, so it is erased like the JRE does
            TypeVisitor.keepTypeVars = false;
            String body = sv.renderAnonyBody(node.getAnonymousClassDeclaration(), binding);
            TypeVisitor.keepTypeVars = savedKeep;
            sv.anonCaptures.clear();
            sv.anonCaptures.putAll(savedCaptures);

            //anon bodies may reference fields of the enclosing class via _parent_ref
            //the body may name the enclosing instance bare (Outer.this used as a
            //value), not only through a field access
            boolean needsParent = body.contains(Config.parentName);
            String enclosing = sv.binding == null ? null : sv.cnameOf(sv.binding);
            //a generic enclosing class is a C++ template: the parent pointer and
            //its forward declaration must carry the parameter list
            String parentType = enclosing;
            String parentFwd = enclosing == null ? "" : "class " + enclosing + ";\n";
            if (enclosing != null && !Config.useMappers
                    && sv.binding.getTypeParameters().length > 0) {
                StringBuilder decl = new StringBuilder("template <");
                StringBuilder argsB = new StringBuilder("<");
                ITypeBinding[] tps = sv.binding.getTypeParameters();
                for (int i = 0; i < tps.length; i++) {
                    if (i > 0) {
                        decl.append(", ");
                        argsB.append(", ");
                    }
                    decl.append("class ").append(tps[i].getName());
                    argsB.append(tps[i].getName());
                }
                decl.append(">\n");
                argsB.append(">");
                parentType = enclosing + argsB;
                parentFwd = decl + "class " + enclosing + ";\n";
            }
            if (!ns.isEmpty()) sv.anonyDecls.append("namespace ").append(ns).append(" {\n");
            if (needsParent && enclosing != null) {
                sv.anonyDecls.append(parentFwd);
            }
            sv.anonyDecls.append(anonTemplate).append("struct ").append(name).append(" : public ").append(baseType).append(" {\n");
            for (int i = 0; i < captures.size(); i++) {
                IVariableBinding cap = captures.get(i);
                sv.anonyDecls.append("    ").append(sv.code.ptr(cap.getType())).append(" _cap").append(i).append(";\n");
            }
            if (needsParent && enclosing != null) {
                sv.anonyDecls.append("    ").append(parentType).append("* ").append(Config.parentName).append(";\n");
            }
            sv.anonyDecls.append("    template <typename... Args> ").append(name).append("(");
            for (int i = 0; i < captures.size(); i++) {
                if (i > 0) sv.anonyDecls.append(", ");
                sv.anonyDecls.append(sv.code.ptr(captures.get(i).getType())).append(" _cap").append(i);
            }
            if (needsParent && enclosing != null) {
                if (!captures.isEmpty()) sv.anonyDecls.append(", ");
                sv.anonyDecls.append(parentType).append("* ").append(Config.parentName);
            }
            if (!captures.isEmpty() || needsParent) sv.anonyDecls.append(", ");
            sv.anonyDecls.append("Args&&... args) : ").append(baseType)
                    .append("(std::forward<Args>(args)...)");
            for (int i = 0; i < captures.size(); i++) {
                sv.anonyDecls.append(", _cap").append(i).append("(_cap").append(i).append(")");
            }
            if (needsParent && enclosing != null) {
                sv.anonyDecls.append(", ").append(Config.parentName).append("(").append(Config.parentName).append(")");
            }
            sv.anonyDecls.append(" {}\n").append(body).append("};\n");
            if (!ns.isEmpty()) sv.anonyDecls.append("}\n\n");
            Logger.warn(sv.binding, "anonymous class body generated as " + name);
            sv.write(direct ? "%s(" : "new %s(", name + anonArgs);
            //pass captured values first, followed by base constructor arguments
            for (int i = 0; i < captures.size(); i++) {
                if (i > 0) sv.write(", ");
                sv.write(sv.captureRef(captures.get(i)));
            }
            if (needsParent && enclosing != null) {
                if (!captures.isEmpty()) sv.write(", ");
                sv.writeEnclosingInstance(node);
            }
            if ((!captures.isEmpty() || needsParent) && !node.arguments().isEmpty()) sv.write(", ");
            sv.args(node.arguments(), ctorParams);
            sv.write(")");
        }
    }
}
