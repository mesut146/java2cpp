package com.mesut.j2cpp.visitor;

import com.mesut.j2cpp.Config;
import com.mesut.j2cpp.IncludeStmt;
import com.mesut.j2cpp.JreRuntime;
import com.mesut.j2cpp.StubGenerator;
import com.mesut.j2cpp.Logger;
import com.mesut.j2cpp.Util;
import com.mesut.j2cpp.ast.CClass;
import com.mesut.j2cpp.ast.CMethod;
import com.mesut.j2cpp.ast.CName;
import com.mesut.j2cpp.ast.CType;
import com.mesut.j2cpp.cppast.CExpression;
import com.mesut.j2cpp.cppast.expr.CFieldAccess;
import com.mesut.j2cpp.map.ClassMap;
import com.mesut.j2cpp.map.Mapper;
import com.mesut.j2cpp.util.TypeHelper;
import org.eclipse.jdt.core.dom.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@SuppressWarnings("unchecked")
public class SourceVisitor extends ASTVisitor {

    Path dir;
    CompilationUnit cu;
    ITypeBinding binding;
    IMethodBinding currentMethod;
    boolean tryLambdaVoidMethod;
    boolean needsFallbackReturn;
    //when writeValue already emits an erased-generic cast, skip the cast in
    //visit(MethodInvocation) to avoid double-casting
    boolean suppressErasedCast;
    Block currentMethodBody;
    String catchName;
    Code code = new Code();
    int forVarCnt = 0;
    int anonyCnt = 0;
    int resGuardCnt = 0;
    SwitchStatement switchNode;
    String switchEndLabel;
    boolean emitThrowTemporary;
    //set while scanning a header's inline field initializers: a JRE container
    //instantiated there stores its elements by value, so the element types must
    //be complete in the header too (a forward declaration is not enough)
    boolean completeTypeArgs;
    //new-expression lowering, extracted for readability
    final InstanceCreationEmitter creations = new InstanceCreationEmitter(this);
    StringBuilder anonyDecls = new StringBuilder();
    //label handling: C++ has no labeled break/continue, so labeled loops are
    //emitted with an end label and a continue label inside the loop body
    static class LoopControl {
        final ASTNode loop;
        final String breakLabel;
        final String continueLabel;
        LoopControl(ASTNode loop, String breakLabel, String continueLabel) {
            this.loop = loop;
            this.breakLabel = breakLabel;
            this.continueLabel = continueLabel;
        }
    }
    Map<ASTNode, LoopControl> loopControls = new IdentityHashMap<>();
    Map<String, String> labelBreaks = new HashMap<>();
    Map<String, ASTNode> labelLoops = new HashMap<>();
    LoopControl pendingLoopControl;
    int labelCnt = 0;
    //captured locals for the anonymous class currently being rendered
    Map<IVariableBinding, String> anonCaptures = new HashMap<>();
    //local classes generated in this source, keyed by binary name
    Map<String, LocalClass> localClasses = new HashMap<>();
    //captures and enclosing-instance state for the local class being rendered
    List<IVariableBinding> localCaptures = new ArrayList<>();
    boolean localParent;
    String localEnclosing;
    //record component names currently being generated (emitted as _name fields)
    Set<String> recordComponents = new HashSet<>();
    //component names in a compact record constructor body (always _name fields)
    Set<String> compactComponents = new HashSet<>();
    //pattern variable names to leave as-is
    //pattern instanceof declarations hoisted before an if/while condition
    //record pattern instanceof: full hoisted condition (all casts non-null)
    //pattern variable hoisting (instanceof/record patterns), extracted for readability
    final PatternHoister patterns = new PatternHoister(this);
    int hoistCnt;
    //synchronized lowering: unique names for monitor temps and lock guards
    //set around a synchronized method body so visit(Block) emits the entry
    //lock: -1 none, 0 instance method (lock this), 1 static method (lock a
    //function-local static mutex, since C++ has no Class object to lock)
    //synchronized lowering (monitor locks), extracted for readability
    final SyncEmitter sync = new SyncEmitter(this);
    //lambda bodies render with the enclosing instance behind _parent_ref
    //lambda/method-reference struct emission, extracted for readability
    final LambdaEmitter lambdas = new LambdaEmitter(this);
    boolean inLambdaBody;
    ITypeBinding lambdaParent;

    static class LocalClass {
        final String name;
        final List<IVariableBinding> captures;
        final boolean needsParent;
        LocalClass(String name, List<IVariableBinding> captures, boolean needsParent) {
            this.name = name;
            this.captures = captures;
            this.needsParent = needsParent;
        }
    }
    //includes required by mapped methods, emitted before the generated body
    Set<String> includes = new LinkedHashSet<>();
    Set<String> selfHeaders = new LinkedHashSet<>();
    Set<ASTNode> preambleEmitted = new LinkedHashSet<>();
    Map<ASTNode, List<String>> mappedCalls = new HashMap<>();
    //wildcards of the method currently being emitted, for bound checks in its body
    private TypeVisitor.Wildcards currentWildcards;

    public SourceVisitor(Path dir, CompilationUnit cu) {
        this.dir = dir;
        this.cu = cu;
        Mapper.instance.renderer = this;
    }

    static String cnameOf(ITypeBinding type) {
        String binary = type.getBinaryName();
        if (binary == null) return type.getName();
        String name = binary.replace("$", "_");
        return name.substring(name.lastIndexOf('.') + 1);
    }

    //render a single expression as c++ without a surrounding compilation unit
    public static String render(Expression expr, ITypeBinding binding) {
        return render(expr, binding, null);
    }

    public static String render(Expression expr, ITypeBinding binding, Set<String> includes) {
        SourceVisitor visitor = new SourceVisitor(null, null);
        visitor.binding = binding;
        expr.accept(visitor);
        if (includes != null) includes.addAll(visitor.includes);
        return visitor.code.toString();
    }

    //instance render: reuses this visitor's state (e.g. anonCaptures) so mapped
    //method scopes/args resolve captured locals correctly
    public String renderExpr(Expression expr, ITypeBinding binding, Set<String> includes) {
        ITypeBinding savedBinding = this.binding;
        Code savedCode = this.code;
        this.binding = binding;
        this.code = new Code();
        expr.accept(this);
        if (includes != null) includes.addAll(this.includes);
        String result = this.code.toString();
        this.code = savedCode;
        this.binding = savedBinding;
        return result;
    }

    private List<String> mapped(MethodInvocation node) {
        if (!Config.useMappers) return null;
        IMethodBinding b = node.resolveMethodBinding();
        if (b == null) return null;
        if (mappedCalls.containsKey(node)) return mappedCalls.get(node);
        Expression scope = node.getExpression();
        ITypeBinding receiver = scope == null ? null : scope.resolveTypeBinding();
        //a type-qualified static call has no runtime receiver
        Expression mappedScope = isTypeExpression(scope) && Modifier.isStatic(b.getModifiers()) ? null : scope;
        List<String> res = Mapper.instance.mapMethod(b, node.arguments(), mappedScope, this.binding, receiver, includes);
        //a catch variable is a C++ reference (not a pointer); mapper prefixes use ->
        if (res != null && scope != null && catchName != null && catchName.equals(scope.toString())) {
            String recv = scope.toString();
            res = new ArrayList<>(res);
            for (int i = 0; i < res.size(); i++) {
                res.set(i, res.get(i).replace(recv + "->", recv + "."));
            }
        }
        mappedCalls.put(node, res);
        return res;
    }

    void addLibInclude(ITypeBinding type) {
        if (type == null || !Config.writeLibHeader) return;
        //a JVM descriptor ("I", "[Ljava/lang/String;") or a template parameter
        //names no class, so it must never turn into an include path
        if (type.isPrimitive() || type.isTypeVariable() || type.isCapture()
                || type.isWildcardType()) return;
        if (type.isArray()) {
            addLibInclude(type.getElementType());
            return;
        }
        if (type.isFromSource()) return;
        String name = type.getBinaryName();
        if (name == null) name = type.getErasure().getBinaryName();
        if (name == null) return;
        //a mapper without a target (e.g. System) still needs its stub header
        Mapper.ClassInfo mapped = Mapper.instance.findClass(type);
        if (mapped != null && mapped.target != null) return;
        String header = JreRuntime.isImplemented(name)
                ? JreRuntime.headerPath(name)
                : "lib/" + name.replace("$", "_").replace(".", "/") + ".h";
        if (includes.contains(header)) return;
        //make sure the stub and its bases are generated, and include bases first
        ITypeBinding parent = type.getSuperclass();
        if (parent != null) addLibInclude(parent);
        for (ITypeBinding iface : type.getInterfaces()) addLibInclude(iface);
        StubGenerator.instance.addType(type);
        includes.add(header);
    }

    //collect locals referenced in the anonymous class body that are declared
    //outside it (Java effectively-final captures), in stable order
    List<IVariableBinding> collectCaptures(AnonymousClassDeclaration anon) {
        Set<IVariableBinding> local = new HashSet<>();
        for (Object o : anon.bodyDeclarations()) {
            if (o instanceof MethodDeclaration) {
                for (Object p : ((MethodDeclaration) o).parameters()) {
                    IBinding b = ((SingleVariableDeclaration) p).resolveBinding();
                    if (b instanceof IVariableBinding) local.add((IVariableBinding) b);
                }
            }
        }
        anon.accept(new ASTVisitor() {
            @Override
            public boolean visit(VariableDeclarationFragment n) {
                if (n.resolveBinding() instanceof IVariableBinding) local.add((IVariableBinding) n.resolveBinding());
                return true;
            }

            //a catch parameter, an enhanced-for variable or a lambda parameter
            //is declared inside the body, so it is not an outer capture
            @Override
            public boolean visit(SingleVariableDeclaration n) {
                if (n.resolveBinding() instanceof IVariableBinding) local.add((IVariableBinding) n.resolveBinding());
                return true;
            }
        });
        List<IVariableBinding> captures = new ArrayList<>();
        Set<IVariableBinding> seen = new HashSet<>();
        anon.accept(new ASTVisitor() {
            @Override
            public boolean visit(SimpleName n) {
                IBinding b = n.resolveBinding();
                if (b instanceof IVariableBinding && !((IVariableBinding) b).isField()
                        && !local.contains(b) && seen.add((IVariableBinding) b)) {
                    captures.add((IVariableBinding) b);
                }
                return true;
            }
        });
        return captures;
    }

    //capture detection and body rendering for a named local class (TypeDeclaration)
    private List<IVariableBinding> collectTypeCaptures(TypeDeclaration td) {
        Set<IVariableBinding> local = new HashSet<>();
        for (Object o : td.bodyDeclarations()) {
            if (o instanceof MethodDeclaration) {
                for (Object p : ((MethodDeclaration) o).parameters()) {
                    IBinding b = ((SingleVariableDeclaration) p).resolveBinding();
                    if (b instanceof IVariableBinding) local.add((IVariableBinding) b);
                }
            }
        }
        td.accept(new ASTVisitor() {
            @Override
            public boolean visit(VariableDeclarationFragment n) {
                if (n.resolveBinding() instanceof IVariableBinding) local.add((IVariableBinding) n.resolveBinding());
                return true;
            }

            @Override
            public boolean visit(SingleVariableDeclaration n) {
                if (n.resolveBinding() instanceof IVariableBinding) local.add((IVariableBinding) n.resolveBinding());
                return true;
            }
        });
        List<IVariableBinding> captures = new ArrayList<>();
        Set<IVariableBinding> seen = new HashSet<>();
        td.accept(new ASTVisitor() {
            @Override
            public boolean visit(SimpleName n) {
                IBinding b = n.resolveBinding();
                if (b instanceof IVariableBinding && !((IVariableBinding) b).isField()
                        && !local.contains(b) && seen.add((IVariableBinding) b)) {
                    captures.add((IVariableBinding) b);
                }
                return true;
            }
        });
        return captures;
    }

    private String renderTypeBody(TypeDeclaration td) {
        StringBuilder out = new StringBuilder();
        ITypeBinding savedBinding = binding;
        IMethodBinding savedMethod = currentMethod;
        Code savedCode = code;
        binding = td.resolveBinding();
        for (Object o : td.bodyDeclarations()) {
            if (o instanceof FieldDeclaration) {
                out.append(renderField((FieldDeclaration) o, binding));
            }
        }
        for (Object o : td.bodyDeclarations()) {
            if (!(o instanceof MethodDeclaration)) continue;
            MethodDeclaration md = (MethodDeclaration) o;
            IMethodBinding mb = md.resolveBinding();
            if (mb == null) continue;
            boolean isVoid = mb.getReturnType().getName().equals("void");
            code = new Code();
            currentMethod = mb;
            if (!mb.isConstructor()) {
                write("%s %s(", isVoid ? "void" : code.ptr(mb.getReturnType()),
                        Mapper.instance.mapMethodName(mb.getName()));
                writeParams(md);
                write(")");
            }
            else {
                writeLocalCtorSignature(md, mb);
            }
            if (md.getBody() != null) md.getBody().accept(this);
            else write("{}");
            write("\n");
            out.append(code.toString());
        }
        code = savedCode;
        binding = savedBinding;
        currentMethod = savedMethod;
        return out.toString();
    }

    //field declarations for generated local/anonymous structs; instance
    //initializers stay inline so they run before the constructor body
    private String renderField(FieldDeclaration fd, ITypeBinding cls) {
        StringBuilder out = new StringBuilder();
        boolean isStatic = Modifier.isStatic(fd.getModifiers());
        for (VariableDeclarationFragment frag : (List<VariableDeclarationFragment>) fd.fragments()) {
            IVariableBinding field = frag.resolveBinding();
            ITypeBinding type = field != null ? field.getType() : fd.getType().resolveBinding();
            if (type == null) continue;
            Code saved = code;
            code = new Code();
            String init = null;
            if (frag.getInitializer() != null) {
                frag.getInitializer().accept(this);
                init = code.toString();
            }
            code = saved;
            //the variable binding already includes brackets on the name
            //(byte cs[]); only an AST type node needs the extra dimensions
            CType arrayType = field == null
                    ? TypeVisitor.declaratorType(frag.getExtraDimensions(), type) : null;
            out.append("    ");
            if (isStatic) out.append("static ");
            out.append(arrayType != null ? code.ptrSmart(arrayType) : code.ptr(type)).append(" ")
                    .append(Mapper.instance.mapFieldName(frag.getName().getIdentifier(), cls));
            if (init != null) out.append(" = ").append(init);
            out.append(";\n");
        }
        return out.toString();
    }

    private void writeParams(MethodDeclaration md) {
        IMethodBinding method = md.resolveBinding();
        for (int i = 0; i < md.parameters().size(); i++) {
            SingleVariableDeclaration param = (SingleVariableDeclaration) md.parameters().get(i);
            if (i > 0) write(", ");
            //a varargs parameter's AST type is the element type, and a
            //declarator may carry its own array brackets (byte cs[])
            ITypeBinding ptype = param.isVarargs() && method != null
                    ? method.getParameterTypes()[i] : param.getType().resolveBinding();
            CType arrayType = TypeVisitor.declaratorType(param.getExtraDimensions(), ptype);
            write("%s %s", arrayType != null ? code.ptrSmart(arrayType) : code.ptr(ptype),
                    Mapper.instance.mapParamName(param.getName().getIdentifier()));
        }
    }

    //local class constructors also receive the captured locals and, when used,
    //the enclosing instance, matching the arguments emitted at creation sites
    private void writeLocalCtorSignature(MethodDeclaration md, IMethodBinding mb) {
        write("%s(", cnameOf(binding));
        boolean first = true;
        for (int i = 0; i < localCaptures.size(); i++) {
            if (!first) write(", ");
            write("%s _cap%d", code.ptr(localCaptures.get(i).getType()), i);
            first = false;
        }
        if (localParent) {
            if (!first) write(", ");
            write("%s* %s", localEnclosing, Config.parentName);
            first = false;
        }
        for (int i = 0; i < md.parameters().size(); i++) {
            SingleVariableDeclaration param = (SingleVariableDeclaration) md.parameters().get(i);
            if (!first) write(", ");
            write("%s %s", code.ptr(param.getType().resolveBinding()),
                    Mapper.instance.mapParamName(param.getName().getIdentifier()));
            first = false;
        }
        write(")");
        Statement firstStmt = md.getBody() == null || md.getBody().statements().isEmpty()
                ? null : (Statement) md.getBody().statements().get(0);
        if (firstStmt instanceof ConstructorInvocation) {
            ConstructorInvocation del = (ConstructorInvocation) firstStmt;
            write(" : %s(", cnameOf(binding));
            boolean argFirst = true;
            for (int i = 0; i < localCaptures.size(); i++) {
                if (!argFirst) write(", ");
                write("_cap%d", i);
                argFirst = false;
            }
            if (localParent) {
                if (!argFirst) write(", ");
                write(Config.parentName);
                argFirst = false;
            }
            for (Object arg : del.arguments()) {
                if (!argFirst) write(", ");
                ((Expression) arg).accept(this);
                argFirst = false;
            }
            write(")");
            return;
        }
        boolean any = false;
        for (int i = 0; i < localCaptures.size(); i++) {
            write("%s_cap%d(_cap%d)", any ? ", " : " : ", i, i);
            any = true;
        }
        if (localParent) {
            write("%s%s(%s)", any ? ", " : " : ", Config.parentName, Config.parentName);
        }
    }

    //render the method bodies declared inside an anonymous class as C++ method
    //definitions on the generated subclass. Captured locals are rewritten to the
    //corresponding generated fields (see anonCaptures).
    //a namespace-scope struct has no enclosing template parameters, so type
    //variables in its members must be erased to their leftmost bound
    private String renderWithoutTypeVars(java.util.function.Supplier<String> render) {
        boolean saved = TypeVisitor.suppressTypeVars;
        if (!Config.useMappers) TypeVisitor.suppressTypeVars = true;
        try {
            return render.get();
        }
        finally {
            TypeVisitor.suppressTypeVars = saved;
        }
    }

    String renderAnonyBody(AnonymousClassDeclaration anon, ITypeBinding base) {
        StringBuilder out = new StringBuilder();
        ITypeBinding savedBinding = binding;
        IMethodBinding savedMethod = currentMethod;
        Code savedCode = code;
        binding = anon.resolveBinding();
        if (binding == null) binding = savedBinding;
        for (Object o : anon.bodyDeclarations()) {
            if (o instanceof FieldDeclaration) {
                out.append(renderField((FieldDeclaration) o, binding));
            }
        }
        for (Object o : anon.bodyDeclarations()) {
            if (!(o instanceof MethodDeclaration)) continue;
            MethodDeclaration md = (MethodDeclaration) o;
            IMethodBinding mb = md.resolveBinding();
            if (mb == null) continue;
            boolean isVoid = mb.getReturnType().getName().equals("void");
            //a body written here overrides a base method, so the declaration
            //must render exactly like the base's (see adoptedReturnType)
            String retType = isVoid ? "void" : adoptedReturnType(mb, base);
            code = new Code();
            currentMethod = mb;
            write("%s %s(", retType,
                    Mapper.instance.mapMethodName(mb.getName()));
            writeParams(md);
            write(")");
            if (md.getBody() != null) md.getBody().accept(this);
            else write("{}");
            write("\n");
            out.append(code.toString());
        }
        code = savedCode;
        binding = savedBinding;
        currentMethod = savedMethod;
        return out.toString();
    }

    //the return type of a method declared in an anonymous class body must
    //render exactly like the base method it overrides. JDT resolves the override
    //to the instantiated type (Class<DocLint>) while the base template declares
    //the parameter form (Class<S>); both render the same once the instantiation
    //is applied, so look the base method up in the substituted hierarchy. Types
    //are rendered with type variables erased: the anonymous struct sits at
    //namespace scope and cannot name the base's template parameters
    private String adoptedReturnType(IMethodBinding mb, ITypeBinding base) {
        Code scratch = new Code();
        boolean saved = TypeVisitor.suppressTypeVars;
        TypeVisitor.suppressTypeVars = true;
        try {
            ITypeBinding chosen = mb.getReturnType();
            String mine = scratch.ptr(chosen);
            if (base == null) return mine;
            java.util.ArrayDeque<ITypeBinding> todo = new java.util.ArrayDeque<>();
            Set<String> seen = new HashSet<>();
            //'base' is the type named in the creation (the superclass/interface),
            //so its own methods are part of the hierarchy to search
            todo.add(base);
            while (!todo.isEmpty()) {
                ITypeBinding sup = todo.removeFirst();
                if (sup == null || !seen.add(sup.getErasure().getQualifiedName())) continue;
                for (IMethodBinding m : sup.getDeclaredMethods()) {
                    if (!m.isSubsignature(mb)) continue;
                    ITypeBinding ret = m.getReturnType();
                    //a namespace-scope struct cannot name a base template parameter
                    if (mentionsTypeVar(ret)) continue;
                    String theirs = scratch.ptr(ret);
                    if (theirs.equals(mine)) continue;
                    //pick the most specific return compatible with all bases:
                    //Type* overrides TypeMirror*, not the reverse. When neither is
                    //covariantly compatible (invariant template args, e.g.
                    //Class<DocLint> vs Class<Object>), the base declaration wins:
                    //the C++ override must match the base header
                    if (ret.isSubTypeCompatible(chosen) || chosen.isPrimitive() || chosen.getName().equals("void")) {
                        chosen = ret;
                        mine = theirs;
                    }
                    else if (!chosen.isSubTypeCompatible(ret)) {
                        chosen = ret;
                        mine = theirs;
                    }
                }
                if (sup.getSuperclass() != null) todo.add(sup.getSuperclass());
                for (ITypeBinding i : sup.getInterfaces()) todo.add(i);
            }
            return mine;
        }
        finally {
            TypeVisitor.suppressTypeVars = saved;
        }
    }

    private CMethod findStubMethod(CClass cc, IMethodBinding binding) {
        String name = binding.getName();
        ITypeBinding[] params = binding.getParameterTypes();
        CClass cur = cc;
        for (int depth = 0; cur != null && depth < 20; depth++) {
            for (CMethod m : cur.methods) {
                if (m.isCons || m.name == null) continue;
                String mn = m.name.originalName != null ? m.name.originalName : m.name.name;
                if (!name.equals(mn)) continue;
                if (m.params.size() != params.length) continue;
                return m;
            }
            cur = cur.superClass != null ? ClassMap.sourceMap.get(cur.superClass) : null;
        }
        return null;
    }

    //the C++ expression for a captured local at a creation site: an enclosing
    //generated struct refers to it through its own _capN field
    String captureRef(IVariableBinding b) {
        if (b == null) return "nullptr";
        String cap = anonCaptures.get(captureKey(b));
        return cap != null ? cap : b.getName();
    }

    //JDT can hand out distinct binding objects for the same local (a pattern
    //variable declared in an if-condition and used inside a lambda), so capture
    //lookups go through the canonical declaration binding
    IVariableBinding captureKey(IVariableBinding b) {
        IVariableBinding decl = b == null ? null : b.getVariableDeclaration();
        return decl != null ? decl : b;
    }

    //true when this type variable is a C++ template parameter at the call site:
    //its declaring class must actually be emitted as a template (a JRE class
    //such as java.util.Iterator is not, so its E erases to Object)
    private boolean isCppTemplateParam(ITypeBinding tv) {
        if (tv == null || !tv.isTypeVariable()) return false;
        ITypeBinding decl = tv.getDeclaringClass();
        if (decl == null) return TypeVisitor.inScope(tv);
        String name = decl.getErasure().getQualifiedName();
        if (JreRuntime.isImplemented(name)) return JreRuntime.isTemplateClass(name);
        return decl.getTypeParameters().length > 0;
    }

    //true when the rendered form of this type names a template parameter; a
    //wildcard never does (it renders as its erasure: Object or the bound)
    private boolean mentionsTypeVar(ITypeBinding t) {
        if (t == null || t.isWildcardType() || t.isCapture()) return false;
        if (t.isArray()) return mentionsTypeVar(t.getElementType());
        if (t.isTypeVariable()) return true;
        if (t.isParameterizedType()) {
            for (ITypeBinding a : t.getTypeArguments()) {
                if (mentionsTypeVar(a)) return true;
            }
        }
        return false;
    }

    private boolean isTypeExpression(Expression e) {
        if (!(e instanceof Name)) return false;
        IBinding b = ((Name) e).resolveBinding();
        return b != null && b.getKind() == IBinding.TYPE;
    }

    List<String> mapped(ClassInstanceCreation node) {
        if (!Config.useMappers) return null;
        IMethodBinding b = node.resolveConstructorBinding();
        if (b == null || b.getDeclaringClass().isFromSource()) return null;
        if (mappedCalls.containsKey(node)) return mappedCalls.get(node);
        List<String> res = Mapper.instance.mapMethod(b, node.arguments(), null, this.binding, null, includes);
        mappedCalls.put(node, res);
        return res;
    }

    private void emitLines(List<String> lines) {
        if (lines == null) return;
        for (int i = 0; i < lines.size() - 1; i++) {
            code.line("%s\n", lines.get(i));
        }
    }

    void emit(ASTNode node, List<String> lines) {
        if (!preambleEmitted.contains(node)) {
            emitLines(lines);
        }
        code.write(lines.get(lines.size() - 1));
    }

    //multi-line mappings have to be emitted before the statement containing the call
    private void emitPreamble(Statement stmt) {
        stmt.accept(new ASTVisitor() {
            @Override
            public boolean preVisit2(ASTNode node) {
                return !(node instanceof Statement) || node == stmt;
            }

            @Override
            public boolean visit(MethodInvocation node) {
                emitLines(mapped(node));
                preambleEmitted.add(node);
                return true;
            }

            @Override
            public boolean visit(ClassInstanceCreation node) {
                emitLines(mapped(node));
                preambleEmitted.add(node);
                return true;
            }
        });
    }

    //source classes used only inside method bodies still need their headers
    private void collectSourceTypeIncludes() {
        cu.accept(new ASTVisitor() {
            private void add(IBinding binding) {
                if (!(binding instanceof ITypeBinding)) return;
                ITypeBinding type = (ITypeBinding) binding;
                if (type.isTypeVariable() || type.isCapture() || type.isWildcardType()) return;
                //annotations produce no header, and local/anonymous classes are
                //emitted inline in the translation unit that declares them
                if (type.isAnnotation() || type.isLocal() || type.isAnonymous()) return;
                //primitives and arrays have no header of their own; a JVM
                //descriptor such as "I" or "[Ljava/lang/String;" must never
                //become an include path
                if (type.isPrimitive()) return;
                if (type.isArray()) {
                    add(type.getElementType());
                    return;
                }
                String name = type.getErasure().getBinaryName();
                if (name == null || name.contains("(")) return;
                if (!type.isFromSource()) {
                    //add both the header and the stub itself: a JRE type that is
                    //not implemented still gets a generated stub header
                    addLibInclude(type);
                    return;
                }
                String header = name.replace("$", "_").replace(".", "/") + ".h";
                if (!selfHeaders.contains(header)) includes.add(header);
            }

            //a field's type is never spelled out in the file that reads it, but
            //dereferencing the field (name->table) needs the complete type
            private void addField(IBinding binding) {
                if (binding instanceof IVariableBinding var) add(var.getType());
            }

            //a class literal only needs the Class type; in stub mode its value is
            //null and pulling in the JRE header would drag in ungenerated stubs
            private boolean inTypeLiteral(ASTNode node) {
                ASTNode p = node.getParent();
                return p instanceof TypeLiteral
                        || (p != null && p.getParent() instanceof TypeLiteral);
            }

            @Override
            public boolean visit(SimpleName node) {
                if (!inTypeLiteral(node)) {
                    add(node.resolveBinding());
                    addField(node.resolveBinding());
                }
                return true;
            }

            @Override
            public boolean visit(QualifiedName node) {
                if (!inTypeLiteral(node)) {
                    add(node.resolveBinding());
                    addField(node.resolveBinding());
                }
                return true;
            }

            @Override
            public boolean visit(SimpleType node) {
                if (!inTypeLiteral(node)) add(node.resolveBinding());
                return true;
            }

            //a call result is dereferenced (x->f), so its return type has to be
            //a complete type here even though the type is never named in source
            @Override
            public boolean visit(MethodInvocation node) {
                IMethodBinding mb = node.resolveMethodBinding();
                if (mb != null) add(mb.getReturnType());
                return true;
            }
        });
    }

    public void writeSourceFile(Path rel) {
        //each source needs its own declarations to compile standalone; collect
        //self headers first so they are never added as a dependency as well
        for (Object o : cu.types()) {
            ITypeBinding type = ((AbstractTypeDeclaration) o).resolveBinding();
            if (type == null) continue;
            //an annotation type produces no header, so it must not become a
            //self include of the translation unit that declares it
            if (type.isAnnotation()) continue;
            selfHeaders.add(type.getBinaryName().replace("$", "_").replace(".", "/") + ".h");
        }
        collectSourceTypeIncludes();
        if (cu.getPackage() != null) {
            String ns = cu.getPackage().getName().toString().replace(".", "::");
            code.usings.add(ns);
            code.write("using namespace %s;\n", ns);
        }
        code.write("\n");
        for (Object o : cu.types()) {
            AbstractTypeDeclaration decl = (AbstractTypeDeclaration) o;
            visit(decl);
        }
        String name = rel.toString();
        name = name.substring(0, name.length() - 5) + ".cpp";
        Path file = Paths.get(dir.toString(), name);
        try {
            Files.createDirectories(file.getParent());
            StringBuilder out = new StringBuilder();
            if (Config.common_forwards && Config.include_common_forwards) {
                out.append("#include \"common.h\"\n");
            }
            for (String inc : includes) {
                out.append(new IncludeStmt(inc)).append("\n");
            }
            //the source's own header goes last so its dependencies are already declared
            for (String inc : selfHeaders) {
                out.append(new IncludeStmt(inc)).append("\n");
            }
            out.append(anonyDecls);
            out.append(code.toString());
            Util.writeText(file, out.toString());
        } catch (IOException e) {
            Logger.log("could not write " + file + ": " + e.getMessage());
        }
    }

    //define enum constants and initialize them before main via a namespace-scope initializer
    private void emitEnumStaticInit(EnumDeclaration node) {
        ITypeBinding binding = node.resolveBinding();
        if (binding == null || node.enumConstants().isEmpty()) return;
        String cls = code.str(binding);
        if (binding.getBinaryName() != null) {
            includes.add(binding.getBinaryName().replace("$", "_").replace(".", "/") + ".h");
        }
        ITypeBinding saved = this.binding;
        this.binding = binding;
        code.line("//enum %s\n", cls);
        for (Object o : node.enumConstants()) {
            EnumConstantDeclaration c = (EnumConstantDeclaration) o;
            code.line("%s* %s::%s = nullptr;\n", cls, cls,
                    Mapper.instance.mapFieldName(c.getName().getIdentifier(), binding));
        }
        String init = cls + "_init_enum";
        //enum constants with a class body form an anonymous subclass; emit a
        //named struct so their overrides are not lost and the base is concrete
        boolean hasBodies = false;
        for (Object o : node.enumConstants()) {
            EnumConstantDeclaration c = (EnumConstantDeclaration) o;
            if (c.getAnonymousClassDeclaration() == null) continue;
            hasBodies = true;
            String sub = cls + "_" + c.getName();
            String body = renderWithoutTypeVars(
                    () -> renderAnonyBody(c.getAnonymousClassDeclaration(), binding));
            code.line("struct %s : public %s {\n", sub, cls);
            code.line("    template <typename... Args> %s(Args&&... args) : %s(std::forward<Args>(args)...) {}\n",
                    sub, cls);
            code.write("%s", body);
            code.line("};\n");
        }
        if (hasBodies) includes.add("<utility>");
        code.line("static bool %s() {\n", init);
        code.up();
        int ordinal = 0;
        for (Object o : node.enumConstants()) {
            EnumConstantDeclaration c = (EnumConstantDeclaration) o;
            String mname = Mapper.instance.mapFieldName(c.getName().getIdentifier(), binding).toString();
            String created = c.getAnonymousClassDeclaration() != null
                    ? cls + "_" + c.getName()
                    : cls;
            code.write("%s::%s = new %s(", cls, mname, created);
            IMethodBinding enumCtor = c.resolveConstructorBinding();
            args((List<Expression>) c.arguments(),
                    enumCtor == null ? null : enumCtor.getParameterTypes());
            code.write(");\n");
            code.line("%s::%s->_ordinal = %d;\n", cls, mname, ordinal++);
            String nameInit = Config.useMappers
                    ? "new std::string(\"" + c.getName() + "\")"
                    : "new java::lang::String(" + wcharVector("\"" + c.getName() + "\"") + ")";
            code.line("%s::%s->_name = %s;\n", cls, mname, nameInit);
        }
        code.line("    return true;\n}\n");
        code.line("static bool %s_done = %s();\n", init, init);
        this.binding = saved;
    }

    //constructors and methods declared in an enum body need out-of-line definitions too
    private void emitEnumMembers(EnumDeclaration node) {
        ITypeBinding saved = this.binding;
        this.binding = node.resolveBinding();
        for (Object o : node.bodyDeclarations()) {
            if (o instanceof MethodDeclaration) {
                visit((MethodDeclaration) o);
            }
        }
        this.binding = saved;
    }

    public void visit(AbstractTypeDeclaration decl) {
        //includes
        if (decl instanceof EnumDeclaration) {
            emitEnumStaticInit((EnumDeclaration) decl);
            emitEnumMembers((EnumDeclaration) decl);
        }
        else if (decl instanceof AnnotationTypeDeclaration) {
            //visit((AnnotationTypeDeclaration) decl, null);
        }
        else if (decl instanceof RecordDeclaration) {
            visit((RecordDeclaration) decl);
        }
        else {
            visit((TypeDeclaration) decl, null);
        }
    }

    //record constructors/accessors are emitted inline in the header; only
    //explicitly declared methods need their bodies emitted here
    public boolean visit(RecordDeclaration rec) {
        ITypeBinding savedBinding = binding;
        binding = rec.resolveBinding();
        recordComponents.clear();
        for (Object o : rec.recordComponents()) {
            recordComponents.add(((SingleVariableDeclaration) o).getName().getIdentifier());
        }
        for (Object o : rec.bodyDeclarations()) {
            if (o instanceof MethodDeclaration && ((MethodDeclaration) o).getBody() != null
                    && !((MethodDeclaration) o).isCompactConstructor()) {
                visit((MethodDeclaration) o);
            }
        }
        recordComponents.clear();
        binding = savedBinding;
        return false;
    }

    public void visit(TypeDeclaration node, ITypeBinding outer) {
        this.binding = node.resolveBinding();
        code.write("//class %s\n", node.getName());
        //static fields
        for (Object o : node.bodyDeclarations()) {
            if (o instanceof FieldDeclaration) {
                FieldDeclaration fd = (FieldDeclaration) o;
                //interface fields are emitted inline in the header
                if (this.binding.isInterface()) continue;
                boolean isStatic = Modifier.isStatic(fd.getModifiers());
                if (!isStatic) continue;
                boolean isFinal = Modifier.isFinal(fd.getModifiers());
                for (VariableDeclarationFragment frag : (List<VariableDeclarationFragment>) fd.fragments()) {
                    IVariableBinding field = frag.resolveBinding();
                    ITypeBinding type = field != null ? field.getType() : fd.getType().resolveBinding();
                    if (type == null) continue;
                    CName name = Mapper.instance.mapFieldName(frag.getName().getIdentifier(), this.binding);
                    boolean constant = isFinal && type.isPrimitive()
                            && field != null && field.getConstantValue() != null;
                    boolean cof = isFinal && !type.isPrimitive()
                            && Config.static_field_cofui && frag.getInitializer() != null;
                    if (cof) {
                        //header declares a cofui accessor; define it here with a lazy value
                        code.write("%s %s::%s() { static %s v = ", code.ptr(type), this.binding,
                                name, code.ptr(type));
                        emitInitializer(frag.getInitializer(), type);
                        code.write("; return v; }\n");
                    }
                    else if (!constant) {
                        //constexpr fields are fully defined in the header
                        code.write("%s %s::%s", code.ptr(type), this.binding, name);
                        if (frag.getInitializer() != null) {
                            code.write(" = ");
                            emitInitializer(frag.getInitializer(), type);
                        }
                        code.write(";\n");
                    }
                }
            }
        }
        //all static initializer blocks share one si() definition
        boolean hasStaticInit = false;
        for (Object o : node.bodyDeclarations()) {
            if (o instanceof Initializer && Modifier.isStatic(((Initializer) o).getModifiers())) {
                hasStaticInit = true;
                break;
            }
        }
        if (hasStaticInit) {
            code.write("void %s::si()", this.binding);
            code.line("{\n");
            code.up();
            for (Object o : node.bodyDeclarations()) {
                if (o instanceof Initializer && Modifier.isStatic(((Initializer) o).getModifiers())) {
                    for (Statement s : (List<Statement>) ((Initializer) o).getBody().statements()) {
                        emitPreamble(s);
                        s.accept(this);
                        code.write("\n");
                    }
                }
            }
            code.down();
            code.line("}\n");
            //C++ has no class-load hook, so run the static initializer once via a
            //translation-unit scope guard. Static fields use construct-on-first-use
            //accessors, so this ordering is safe across translation units.
            String guard = this.binding.getBinaryName().replace("$", "_").replace(".", "_") + "_si_done";
            code.line("[[maybe_unused]] static bool %s = (%s::si(), true);\n", guard, this.binding);
        }
        for (Object o : node.bodyDeclarations()) {
            if (o instanceof MethodDeclaration) {
                visit((MethodDeclaration) o);
            }
            else if (o instanceof TypeDeclaration) {
                //emit inner class method definitions in this source too
                ITypeBinding nested = ((TypeDeclaration) o).resolveBinding();
                if (nested != null && nested.getBinaryName() != null) {
                    includes.add(nested.getBinaryName().replace("$", "_").replace(".", "/") + ".h");
                }
                ITypeBinding savedOuter = this.binding;
                visit((TypeDeclaration) o, savedOuter);
                this.binding = savedOuter;
            }
            else if (o instanceof RecordDeclaration) {
                ITypeBinding recType = ((RecordDeclaration) o).resolveBinding();
                if (recType != null && recType.getBinaryName() != null) {
                    includes.add(recType.getBinaryName().replace("$", "_").replace(".", "/") + ".h");
                }
                ITypeBinding savedOuter = this.binding;
                visit((RecordDeclaration) o);
                this.binding = savedOuter;
            }
            else if (o instanceof EnumDeclaration) {
                emitEnumStaticInit((EnumDeclaration) o);
                emitEnumMembers((EnumDeclaration) o);
            }
        }
    }

    private static boolean hasVarargs(MethodDeclaration node) {
        if (node.parameters().isEmpty()) return false;
        Object last = node.parameters().get(node.parameters().size() - 1);
        return last instanceof SingleVariableDeclaration
                && ((SingleVariableDeclaration) last).isVarargs();
    }

    public boolean visit(MethodDeclaration node) {
        if (node.getBody() == null) return false;
        IMethodBinding b = node.resolveBinding();
        if (b == null) {
            //matches the HeaderWriter skip: unresolvable signature, no faithful body
            Logger.warn("method '" + node.getName().getIdentifier()
                    + "' has an unresolved binding; body skipped");
            return false;
        }
        currentMethod = b;
        List<ITypeBinding> methodParams = TypeHelper.methodTypeParams(b, this.binding);
        TypeVisitor.Wildcards wildcards = new TypeVisitor.Wildcards();
        for (Object o : node.parameters()) {
            TypeVisitor.collectWildcards(((SingleVariableDeclaration) o).getType().resolveBinding(), wildcards);
        }
        boolean oldKeep = TypeVisitor.keepTypeVars;
        Set<String> oldVars = TypeVisitor.activeTypeVars;
        TypeVisitor.activeTypeVars = new HashSet<>();
        TypeVisitor.keepTypeVars = !methodParams.isEmpty();
        for (ITypeBinding p : methodParams) {
            TypeVisitor.activeTypeVars.add(p.getName());
        }
        if (!wildcards.isEmpty()) {
            code.noteLine("wildcard type arguments templated: " + wildcards.describe());
        }
        else if (!methodParams.isEmpty()) {
            code.noteLine("method type parameters kept as C++ template: " + TypeHelper.templateLine(methodParams));
        }
        else {
            String erasure = TypeHelper.erasureNote(b);
            if (erasure != null) {
                code.noteLine(erasure);
            }
        }
        //class template parameters first, then the method's own parameters
        ITypeBinding[] classParams = this.binding == null ? new ITypeBinding[0] : this.binding.getTypeParameters();
        if (classParams.length > 0) {
            StringBuilder template = new StringBuilder("template <");
            for (int i = 0; i < classParams.length; i++) {
                if (i > 0) template.append(", ");
                template.append("class ").append(classParams[i].getName());
            }
            code.write("%s>\n", template);
        }
        List<String> allNames = new ArrayList<>();
        for (ITypeBinding p : methodParams) allNames.add(p.getName());
        allNames.addAll(wildcards.names);
        String methodTemplate = TypeHelper.templateLineForNames(allNames);
        if (methodTemplate != null) {
            code.write("%s\n", methodTemplate);
        }
        if (b.isConstructor()) {
            code.write("%s::%s(", this.binding, cnameOf(this.binding));
        }
        else {
            code.write("%s %s::%s(", code.ptr(b.getReturnType()), this.binding, Mapper.instance.mapMethodName(b.getName()));
        }
        for (int i = 0; i < node.parameters().size(); i++) {
            SingleVariableDeclaration param = (SingleVariableDeclaration) node.parameters().get(i);
            ITypeBinding ptype = param.isVarargs() ? b.getParameterTypes()[i]
                    : param.getType().resolveBinding();
            //a declarator with its own brackets (byte cs[]) is an array type
            CType declared = TypeVisitor.declaratorType(param.getExtraDimensions(), ptype);
            String rendered = declared != null ? code.ptrSmart(declared)
                    : wildcards.isEmpty() ? code.ptr(ptype)
                    : code.ptrSmart(TypeVisitor.fromBinding(ptype, null, wildcards));
            code.write("%s %s", rendered, Mapper.instance.mapParamName(param.getName().getIdentifier()));
            if (i < node.parameters().size() - 1) code.write(", ");
        }
        //a non-static inner class constructor takes the enclosing instance last,
        //matching the extra argument emitted at ClassInstanceCreation sites
        ITypeBinding declaring = b.getDeclaringClass();
        ITypeBinding outer = declaring == null ? null : declaring.getDeclaringClass();
        boolean innerCtor = b.isConstructor() && outer != null && outer.isFromSource()
                && !Modifier.isStatic(declaring.getModifiers());
        if (innerCtor) {
            if (!node.parameters().isEmpty()) code.write(", ");
            code.write("%s* %s", cnameOf(outer), Config.parentName);
        }
        //matches the header declaration's extra parameter (incompatible
        //covariant return hidden as an overload)
        if (PreVisitor.hidesBase(b) && !hasVarargs(node)) {
            if (!node.parameters().isEmpty()) code.write(", ");
            code.write("int %s", CMethod.HIDE_PARAM);
        }
        code.write(")");
        boolean hasDelegation = false;
        Statement first = node.getBody() == null || node.getBody().statements().isEmpty()
                ? null : (Statement) node.getBody().statements().get(0);
        if (b.isConstructor() && first instanceof SuperConstructorInvocation) {
            SuperConstructorInvocation sup = (SuperConstructorInvocation) first;
            IMethodBinding supCtor = sup.resolveConstructorBinding();
            //a classpath base constructor is only declared in its stub when some
            //call site registered it; delegate calls must do so too
            if (supCtor != null && Config.writeLibHeader) {
                ITypeBinding supDecl = supCtor.getDeclaringClass();
                if (supDecl != null && !supDecl.isFromSource()) {
                    StubGenerator.instance.addMethod(supCtor);
                }
            }
            code.write(" : %s(", this.binding.getSuperclass());
            args((List<Expression>) sup.arguments(),
                    supCtor == null ? null : supCtor.getParameterTypes());
            code.write(")");
            hasDelegation = true;
        }
        else if (b.isConstructor() && first instanceof ConstructorInvocation) {
            //this(...) delegation maps directly to a C++ delegating constructor
            ConstructorInvocation del = (ConstructorInvocation) first;
            code.write(" : %s(", cnameOf(this.binding));
            args((List<Expression>) del.arguments());
            if (innerCtor) {
                if (!del.arguments().isEmpty()) code.write(", ");
                code.write(Config.parentName);
            }
            code.write(")");
            hasDelegation = true;
        }
        if (innerCtor) {
            if (hasDelegation) {
                code.write(", %s(%s)", Config.parentName, Config.parentName);
            }
            else {
                code.write(" : %s(%s)", Config.parentName, Config.parentName);
            }
        }
        needsFallbackReturn = !b.isConstructor() && !b.getReturnType().getName().equals("void");
        currentMethodBody = node.getBody();
        currentWildcards = wildcards;
        if (Modifier.isSynchronized(b.getModifiers())) {
            sync.beginMethod(b);
        }
        node.getBody().accept(this);
        sync.endMethod();
        currentWildcards = null;
        needsFallbackReturn = false;
        currentMethodBody = null;
        code.write("\n");
        TypeVisitor.keepTypeVars = oldKeep;
        TypeVisitor.activeTypeVars = oldVars;
        return false;
    }


    public void write(String s, Object... args) {
        code.write(s, args);
    }

    @Override
    public boolean visit(Block n) {
        //block = n;
        code.line("{\n");
        code.up();
        sync.emitBodyLock();
        if (n == currentMethodBody && currentWildcards != null) {
            for (int i = 0; i < currentWildcards.names.size(); i++) {
                ITypeBinding bound = currentWildcards.bound(i);
                if (bound == null || !currentWildcards.isUpper(i)
                        || "java.lang.Object".equals(bound.getQualifiedName())) {
                    continue;
                }
                includes.add("j2cpp_traits.h");
                code.line("static_assert(::j2cpp::wildcard_ok<%s, %s>::value, \"%s extends %s\");",
                        currentWildcards.names.get(i), code.ptr(bound),
                        currentWildcards.names.get(i), bound.getQualifiedName());
            }
        }
        for (Statement s : (List<Statement>) n.statements()) {
            emitPreamble(s);
            s.accept(this);
            code.write("\n");
        }
        if (needsFallbackReturn && n == currentMethodBody) {
            //Java requires a return on all paths; C++ still warns when control can
            //reach the end after a try/finally translation
            code.line("return {};");
            needsFallbackReturn = false;
        }
        code.down();
        code.line("}");
        return false;
    }

    @Override
    public boolean visit(TypeDeclarationStatement node) {
        AbstractTypeDeclaration decl = node.getDeclaration();
        if (!(decl instanceof TypeDeclaration)) {
            Logger.log(this.binding, "local declaration is not supported: " + decl.getName());
            return false;
        }
        TypeDeclaration td = (TypeDeclaration) decl;
        ITypeBinding type = td.resolveBinding();
        if (type == null) {
            Logger.log(this.binding, "local class has no binding: " + td.getName());
            return false;
        }
        //generate a named struct in the .cpp, the same way anonymous classes are
        //generated, with captured locals as constructor arguments
        String name = cnameOf(type);
        List<IVariableBinding> captures = collectTypeCaptures(td);
        String enclosing = cnameOf(this.binding);
        Map<IVariableBinding, String> savedCaptures = new HashMap<>(anonCaptures);
        anonCaptures.clear();
        for (int i = 0; i < captures.size(); i++) {
            anonCaptures.put(captureKey(captures.get(i)), "_cap" + i);
        }
        boolean hasCtor = false;
        for (Object o : td.bodyDeclarations()) {
            if (o instanceof MethodDeclaration && ((MethodDeclaration) o).isConstructor()) {
                hasCtor = true;
                break;
            }
        }
        localCaptures = captures;
        localParent = false;
        localEnclosing = enclosing;
        String body = renderWithoutTypeVars(() -> renderTypeBody(td));
        boolean needsParent = body.contains(Config.parentName + "->");
        if (needsParent) {
            //re-render so explicit constructors also take the enclosing instance
            localParent = true;
            body = renderWithoutTypeVars(() -> renderTypeBody(td));
        }
        localCaptures = new ArrayList<>();
        localParent = false;
        anonCaptures.clear();
        anonCaptures.putAll(savedCaptures);

        //a local class may extend a class and implement interfaces
        ITypeBinding superType = type.getSuperclass();
        List<ITypeBinding> ifaces = new ArrayList<>();
        for (ITypeBinding iface : type.getInterfaces()) {
            //mapped containers are not polymorphic C++ bases
            if (Config.useMappers && Mapper.instance.mapType(iface).mapped) continue;
            //skip interfaces already reachable through the superclass or another
            //listed interface; repeating a base would make it ambiguous in C++
            if (TypeHelper.inHierarchy(superType, iface)) continue;
            boolean implied = false;
            for (ITypeBinding b : ifaces) {
                if (TypeHelper.inHierarchy(b, iface)) { implied = true; break; }
            }
            if (implied) continue;
            ifaces.add(iface);
        }
        StringBuilder bases = new StringBuilder();
        if (superType == null || "java.lang.Object".equals(superType.getQualifiedName())) {
            //generated interfaces already derive from Object; adding it again
            //would make it an ambiguous base. In JRE mode the root edge is
            //virtual like every other, so mixing paths keeps one Object subobject
            if (ifaces.isEmpty()) {
                bases.append(Config.useMappers
                        ? "java::lang::Object" : "virtual java::lang::Object");
            }
        }
        else {
            bases.append(code.str(superType));
            addTypeInclude(superType);
        }
        for (ITypeBinding iface : ifaces) {
            if (bases.length() > 0) bases.append(", ");
            bases.append(code.str(iface));
            addTypeInclude(iface);
        }

        String ns = cu.getPackage() == null ? "" : cu.getPackage().getName().toString().replace(".", "::");
        anonyDecls.append("namespace ").append(ns).append(" {\n");
        if (needsParent) anonyDecls.append("class ").append(enclosing).append(";\n");
        anonyDecls.append("struct ").append(name).append(" : public ").append(bases).append(" {\n");
        for (int i = 0; i < captures.size(); i++) {
            anonyDecls.append("    ").append(code.ptr(captures.get(i).getType())).append(" _cap").append(i).append(";\n");
        }
        if (needsParent) anonyDecls.append("    ").append(enclosing).append("* ").append(Config.parentName).append(";\n");
        if (!hasCtor) {
            anonyDecls.append("    ").append(name).append("(");
            for (int i = 0; i < captures.size(); i++) {
                if (i > 0) anonyDecls.append(", ");
                anonyDecls.append(code.ptr(captures.get(i).getType())).append(" _cap").append(i);
            }
            if (needsParent) {
                if (!captures.isEmpty()) anonyDecls.append(", ");
                anonyDecls.append(enclosing).append("* ").append(Config.parentName);
            }
            anonyDecls.append(")");
            if (needsParent) anonyDecls.append(" : ").append(Config.parentName).append("(").append(Config.parentName).append(")");
            anonyDecls.append(" {\n");
            for (int i = 0; i < captures.size(); i++) {
                anonyDecls.append("        this->_cap").append(i).append(" = _cap").append(i).append(";\n");
            }
            anonyDecls.append("    }\n");
        }
        anonyDecls.append(body).append("};\n");
        anonyDecls.append("}\n\n");

        localClasses.put(type.getBinaryName(), new LocalClass(name, captures, needsParent));
        Logger.warn(this.binding, "local class generated as " + name);
        return false;
    }

    //naming a static member (constant, enum constant) requires the declaring
    //class to be complete, so its header must be included; a source class is
    //otherwise only forward declared
    void addStaticOwnerInclude(ITypeBinding owner) {
        if (Config.useMappers) return;//mapper output keeps its include set
        if (owner == null || owner.isTypeVariable()) return;
        if (binding != null && owner.getQualifiedName() != null
                && owner.getQualifiedName().equals(binding.getQualifiedName())) return;
        addTypeInclude(owner);
    }

    //include the *definition* of a type, source or stub alike; used where a
    //forward declaration is not enough (template element stored by value)
    void addCompleteInclude(ITypeBinding type) {
        if (type == null || type.isPrimitive()) return;
        if (type.isArray()) {
            addCompleteInclude(type.getElementType());
            return;
        }
        if (type.isParameterizedType()) {
            addCompleteInclude(type.getErasure());
            return;
        }
        if (type.isTypeVariable() || type.isCapture() || type.isWildcardType()) return;
        if (type.isAnnotation() || type.isLocal() || type.isAnonymous()) return;
        if (type.isFromSource() && type.getBinaryName() != null) {
            String header = type.getBinaryName().replace("$", "_").replace(".", "/") + ".h";
            if (!selfHeaders.contains(header)) includes.add(header);
        }
        else {
            addLibInclude(type);
        }
    }

    void addTypeInclude(ITypeBinding type) {
        if (type == null || type.isPrimitive() || type.isArray()) return;
        if (type.isAnnotation() || type.isLocal() || type.isAnonymous()) return;
        //a template parameter names no class of its own
        if (type.isTypeVariable() || type.isCapture() || type.isWildcardType()) return;
        if (type.isFromSource() && type.getBinaryName() != null) {
            String header = type.getBinaryName().replace("$", "_").replace(".", "/") + ".h";
            if (!selfHeaders.contains(header)) includes.add(header);
        }
        else {
            addLibInclude(type);
        }
    }

    @Override
    public boolean visit(AssertStatement node) {
        includes.add("<cassert>");
        code.line("assert(");
        node.getExpression().accept(this);
        code.write(");");
        return false;
    }

    //turn a Java string literal into new std::vector<wchar_t>{L'x', ...}
    private String wcharVector(String literal) {
        StringBuilder sb = new StringBuilder("new std::vector<wchar_t>{");
        int end = literal.length() - 1;
        for (int i = 1; i < end; ) {
            char c = literal.charAt(i);
            String part;
            if (c == '\\') {
                int len = (i + 1 < end && literal.charAt(i + 1) == 'u') ? 6 : 2;
                part = literal.substring(i, Math.min(i + len, end));
                i += len;
                //a supplementary character is written as a UTF-16 surrogate pair;
                //C++ rejects lone surrogates in universal-character names
                if (part.length() == 6 && part.charAt(1) == 'u') {
                    int cp = Integer.parseInt(part.substring(2), 16);
                    if (Character.isHighSurrogate((char) cp) && i + 6 <= end
                            && literal.charAt(i) == '\\' && literal.charAt(i + 1) == 'u') {
                        int low = Integer.parseInt(literal.substring(i + 2, i + 6), 16);
                        if (Character.isLowSurrogate((char) low)) {
                            part = String.format("\\U%08X",
                                    Character.toCodePoint((char) cp, (char) low));
                            i += 6;
                        }
                    }
                    else if (Character.isSurrogate((char) cp)) {
                        //a lone surrogate is rejected as a universal-character
                        //name; a hex escape carries the same value
                        part = String.format("\\x%04X", cp);
                    }
                }
            }
            else {
                part = String.valueOf(c);
                i++;
            }
            if (part.equals("'")) part = "\\'";
            sb.append("L'").append(part).append("', ");
        }
        sb.append("}");
        return sb.toString();
    }

    @Override
    public boolean visit(StringLiteral node) {
        CType type = Mapper.instance.mapType(TypeHelper.getStringType(), null);
        if (type.mapped) {
            Mapper.instance.collectIncludes("java.lang.String", includes);
        }
        else {
            addLibInclude(node.resolveTypeBinding());
            //stub String has a char[] constructor, not one taking const char*
            write("new %s(%s)", type, wcharVector(node.getEscapedValue()));
            return false;
        }
        write("new %s(%s)", type, node.getEscapedValue());
        return false;
    }

    //escape a raw Java literal value into a C++ string literal body
    private static String escapeCppLiteral(String value) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\': sb.append("\\\\"); break;
                case '"': sb.append("\\\""); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20 || c == 0x7f) {
                        sb.append(String.format("\\%03o", (int) c));
                    }
                    else {
                        sb.append(c);
                    }
            }
        }
        return sb.toString();
    }

    //text blocks are just string literals whose content may contain newlines
    @Override
    public boolean visit(TextBlock node) {
        String escaped = "\"" + escapeCppLiteral(node.getLiteralValue()) + "\"";
        CType type = Mapper.instance.mapType(TypeHelper.getStringType(), null);
        if (type.mapped) {
            Mapper.instance.collectIncludes("java.lang.String", includes);
            write("new %s(%s)", type, escaped);
        }
        else {
            addLibInclude(node.resolveTypeBinding());
            write("new %s(%s)", type, wcharVector(escaped));
        }
        return false;
    }

    @Override
    public boolean visit(BooleanLiteral node) {
        write(node.toString());
        return true;
    }

    @Override
    public boolean visit(CharacterLiteral node) {
        //Java chars become wchar_t in stub mode; C++'L' prefix keeps that type
        if (!Config.useMappers && !Config.type_char.equals("char")) {
            write("L");
        }
        //a lone surrogate code unit (e.g. one half of a supplementary character
        //written as two char literals) is rejected as a universal-character name
        String lit = node.getEscapedValue();
        if (lit.length() == 8 && lit.startsWith("'\\u") && lit.endsWith("'")) {
            int cp = Integer.parseInt(lit.substring(3, 7), 16);
            if (Character.isSurrogate((char) cp)) {
                lit = String.format("'\\x%04X'", cp);
            }
        }
        write(lit);
        //literal.charValue = node.charValue();
        return false;
    }

    @Override
    public boolean visit(NullLiteral node) {
        write("nullptr");
        return true;
    }

    //type.class
    @Override
    public boolean visit(TypeLiteral node) {
        ITypeBinding type = node.getType().resolveBinding();
        addClassLiteralInclude();
        emitClassLiteral(type, type);
        return false;
    }

    private void addClassLiteralInclude() {
        CType cls = Mapper.instance.mapType(TypeHelper.getClassType(), null);
        if (cls.mapped) {
            //mapper mode: the runtime Class lives in its helper header
            Mapper.instance.collectIncludes("java.lang.Class", includes);
        }
        else {
            //JRE mode: the hand-written java.lang.Class template
            includes.add(JreRuntime.headerPath("java.lang.Class"));
        }
    }

    //render a class literal; the template argument is taken from the context
    //(target/parameter type) when available, because java.lang.Class<T> only
    //stores the name and unrelated instantiations cannot convert in C++
    private void emitClassLiteral(ITypeBinding literalType, ITypeBinding argument) {
        CType cls = Mapper.instance.mapType(TypeHelper.getClassType(), null);
        String rendered;
        ITypeBinding arg = argument;
        if (arg != null && arg.isWildcardType()) arg = arg.getBound();
        if (!Config.useMappers && arg != null && !arg.isWildcardType()
                && !arg.isCapture() && !arg.isTypeVariable()
                && !"void".equals(arg.getName())) {
            rendered = code.ptr(arg);
        }
        else {
            //mapper mode, wildcard or void.class: the erased argument
            rendered = "java::lang::Object*";
        }
        //reflect on the binary name so nested classes match getClass().getName()
        String name = literalType == null ? "java.lang.Object"
                : (literalType.getBinaryName() != null ? literalType.getBinaryName()
                : literalType.getQualifiedName());
        write("%s<%s>::forName(\"%s\")", cls, rendered, name);
    }

    @Override
    public boolean visit(EmptyStatement node) {
        return false;
    }

    //the C++ type used for a Java unsigned right shift: sign bits are cleared
    //in a type at least as wide as the operand
    private static String unsignedShiftType(CType type) {
        String name = type == null ? null : type.type;
        if ("long".equals(name) || "long long".equals(name)) return "unsigned long";
        return "unsigned int";
    }

    @Override
    public boolean visit(Assignment node) {
        if (node.getOperator().toString().equals(">>>=")) {
            CType type = TypeVisitor.fromBinding(node.getLeftHandSide().resolveTypeBinding());
            node.getLeftHandSide().accept(this);
            write(" = ");
            write("(%s)", unsignedShiftType(type));
            write("(");
            node.getLeftHandSide().accept(this);
            write(") >> ");
            node.getRightHandSide().accept(this);
        }
        else if (node.getOperator().toString().equals("+=") && isStr(node.getLeftHandSide())) {
            //String += is concatenation, but += on std::string* pointers is not valid C++
            includes.add("j2cpp_str.h");
            node.getLeftHandSide().accept(this);
            write(" = ");
            if (Config.useMappers) {
                write("CppHelper::concat(");
                node.getLeftHandSide().accept(this);
                write(", ");
                node.getRightHandSide().accept(this);
                write(")");
            }
            else {
                node.getLeftHandSide().accept(this);
                concatPart(node.getRightHandSide());
            }
        }
        else {
            node.getLeftHandSide().accept(this);
            write(node.getOperator().toString());
            ITypeBinding lhsType = node.getLeftHandSide().resolveTypeBinding();
            Expression rhs = node.getRightHandSide();
            if (node.getOperator().toString().equals("=") && lhsType != null
                    && "java.lang.Object".equals(lhsType.getQualifiedName())) {
                //plain assignment to an Object-typed target: autobox a primitive
                //RHS, like Java does (declarations and call args already box)
                writeValue(rhs, lhsType);
            }
            else {
                acceptOperand(rhs);
            }
        }
        return false;
    }

    //when emitting a non-primitive switch, a break targeting it exits the dispatch
    private boolean breakTargetsSwitch(BreakStatement node) {
        if (switchNode == null) return false;
        ASTNode cur = node.getParent();
        while (cur != null) {
            if (cur == switchNode) return true;
            if (cur instanceof ForStatement || cur instanceof WhileStatement || cur instanceof DoStatement
                    || cur instanceof EnhancedForStatement || cur instanceof SwitchStatement) {
                return false;
            }
            cur = cur.getParent();
        }
        return false;
    }

    private static boolean isLoop(ASTNode node) {
        return node instanceof ForStatement || node instanceof WhileStatement
                || node instanceof DoStatement || node instanceof EnhancedForStatement;
    }

    private ASTNode nearestLoop(ASTNode node) {
        ASTNode cur = node.getParent();
        while (cur != null) {
            if (isLoop(cur)) return cur;
            cur = cur.getParent();
        }
        return null;
    }

    private ASTNode nearestBreakable(ASTNode node) {
        ASTNode cur = node.getParent();
        while (cur != null) {
            if (isLoop(cur) || cur instanceof SwitchStatement) return cur;
            cur = cur.getParent();
        }
        return null;
    }

    private LoopControl takeLoopControl(ASTNode loop) {
        if (pendingLoopControl != null && pendingLoopControl.loop == loop) {
            LoopControl result = pendingLoopControl;
            pendingLoopControl = null;
            return result;
        }
        return null;
    }

    //emit a loop body, adding a label at its end when a labeled continue can
    //target this loop. The extra block keeps the label out of the scope of
    //locals declared in the body, so goto never crosses an initialization.
    private void emitLoopBody(Statement body, LoopControl lc) {
        if (lc == null) {
            body.accept(this);
            return;
        }
        code.line("{\n");
        code.up();
        emitBodyStatements(body);
        code.line("%s: ;", lc.continueLabel);
        code.down();
        code.line("}");
    }

    private void emitBodyStatements(Statement body) {
        if (body instanceof Block) {
            for (Statement s : (List<Statement>) ((Block) body).statements()) {
                emitPreamble(s);
                s.accept(this);
                code.write("\n");
            }
        }
        else {
            emitPreamble(body);
            body.accept(this);
        }
    }

    @Override
    public boolean visit(BreakStatement node) {
        if (node.getLabel() != null) {
            String end = labelBreaks.get(node.getLabel().getIdentifier());
            if (end == null) {
                Logger.log(this.binding, "break target is not a labeled statement: " + node);
                code.line("goto %s;", node.getLabel().getIdentifier());
            }
            else {
                code.line("goto %s;", end);
            }
            return false;
        }
        if (breakTargetsSwitch(node)) {
            code.line("goto %s;", switchEndLabel);
            return false;
        }
        LoopControl lc = loopControls.get(nearestBreakable(node));
        if (lc != null) {
            //a labeled loop body is wrapped in a block; leave the whole loop
            code.line("goto %s;", lc.breakLabel);
        }
        else {
            code.line("break;");
        }
        return false;
    }

    @Override
    public boolean visit(ContinueStatement node) {
        if (node.getLabel() != null) {
            ASTNode loop = labelLoops.get(node.getLabel().getIdentifier());
            LoopControl lc = loop == null ? null : loopControls.get(loop);
            if (lc == null) {
                Logger.log(this.binding, "continue target is not a labeled loop: " + node);
                code.line("continue;");
            }
            else {
                //jump out of the body block to the label before the loop update
                code.line("goto %s;", lc.continueLabel);
            }
            return false;
        }
        LoopControl lc = loopControls.get(nearestLoop(node));
        if (lc != null) {
            code.line("goto %s;", lc.continueLabel);
        }
        else {
            code.line("continue;");
        }
        return false;
    }

    @Override
    public boolean visit(ReturnStatement node) {
        if (tryLambdaVoidMethod && node.getExpression() == null) {
            code.line("return true;");
            return false;
        }
        //C++ cannot bind an instanceof pattern variable inside an expression,
        //so declare it in a block around the return like the if/while path does
        int hoisted = patterns.hoist(node.getExpression());
        code.line("return ");
        if (node.getExpression() != null) {
            writeValue(node.getExpression(), currentMethod == null ? null : currentMethod.getReturnType());
        }
        code.write(";");
        if (hoisted > 0) code.line("}");
        return false;
    }

    @Override
    public boolean visit(ThrowStatement node) {
        code.line("throw ");
        Expression e = node.getExpression();
        //throw a temporary directly; the old *(new X(...)) leaked the allocation
        if (e instanceof ClassInstanceCreation) {
            emitThrowTemporary = true;
            e.accept(this);
            emitThrowTemporary = false;
        }
        else
            //if throwing custom exception
            if (e instanceof Name && !e.toString().equals(catchName)) {
                write("*");
                e.accept(this);
            }
            else {
                unsupported("throw of a non-reference expression", node);
                e.accept(this);
            }
        write(";");
        return false;
    }

    //declare try-with-resources values and close them on scope exit (also on exceptions)
    private void emitResources(TryStatement node) {
        if (node.resources().isEmpty()) return;
        includes.add("j2cpp_ex.h");
        for (Object o : node.resources()) {
            VariableDeclarationExpression res = (VariableDeclarationExpression) o;
            res.accept(this);
            for (Object f : res.fragments()) {
                VariableDeclarationFragment frag = (VariableDeclarationFragment) f;
                code.line("CppHelper::ScopeGuard _sg%d([&](){ %s->close(); });\n",
                        resGuardCnt++, frag.getName());
            }
        }
    }

    @Override
    public boolean visit(TryStatement node) {
        boolean hasResources = !node.resources().isEmpty();
        Block finallyBody = node.getFinally();
        if (finallyBody == null) {
            if (hasResources) {
                code.line("{\n");
                emitResources(node);
            }
            emitTryCatch(node);
            if (hasResources) {
                code.line("}\n");
            }
            return false;
        }

        //Java finally runs on every exit and a return/throw in finally overrides the
        //try result. The try/catch and finally parts are passed as lambdas that
        //return std::optional<R> (or bool for void); an empty optional means the
        //try completed normally without returning.
        includes.add("j2cpp_ctrl.h");
        ITypeBinding ret = currentMethod == null ? null : currentMethod.getReturnType();
        boolean isVoid = ret == null || ret.getName().equals("void");
        if (isVoid) {
            write("if (::j2cpp::try_finally_void(\n");
            write("[&]() -> bool {\n");
            //resources belong to the try part so their guards close before finally
            if (hasResources) {
                emitResources(node);
            }
            tryLambdaVoidMethod = true;
            emitTryCatch(node);
            tryLambdaVoidMethod = false;
            write("\nreturn false;\n},\n");
            write("[&]() {\n");
            finallyBody.accept(this);
            write("\n})) return;\n");
        }
        else {
            String ortype = "std::optional<" + code.ptr(ret) + ">";
            write("{\nauto _tf = ::j2cpp::try_finally_value(\n");
            write("[&]() -> %s {\n", ortype);
            //resources belong to the try part so their guards close before finally
            if (hasResources) {
                emitResources(node);
            }
            emitTryCatch(node);
            write("\nreturn std::nullopt;\n},\n");
            write("[&]() -> %s {\n", ortype);
            finallyBody.accept(this);
            write("\nreturn std::nullopt;\n});\n");
            write("if (_tf.has_value()) return *_tf;\n}\n");
        }
        return false;
    }

    private void emitTryCatch(TryStatement node) {
        if (node.catchClauses().isEmpty()) {
            //no catch clause: emit a plain block so exceptions propagate to the
            //helper, which runs finally and rethrows (Java try-finally semantics)
            node.getBody().accept(this);
            return;
        }
        write("try ");
        node.getBody().accept(this);
        for (Object o : node.catchClauses()) {
            CatchClause clause = (CatchClause) o;
            String savedCatch = catchName;
            String catchVar = Mapper.instance.mapParamName(clause.getException().getName().getIdentifier());
            catchName = catchVar;
            //a multi-catch union must become one clause per alternative type:
            //resolving the union to its common supertype would catch far too much
            if (clause.getException().getType() instanceof UnionType union) {
                for (Object alternative : union.types()) {
                    ITypeBinding altType = ((org.eclipse.jdt.core.dom.Type) alternative).resolveBinding();
                    addLibInclude(altType);
                    write(" catch(");
                    write("%s& %s) ", altType == null ? alternative.toString() : altType, catchVar);
                    clause.getBody().accept(this);
                }
            }
            else {
                write(" catch(");
                ITypeBinding type = clause.getException().getType().resolveBinding();
                addLibInclude(type);
                write("%s& %s) ", type == null ? clause.getException().getType() : type, catchVar);
                clause.getBody().accept(this);
            }
            catchName = savedCatch;
        }
    }

    @Override
    public boolean visit(IfStatement node) {
        //a negated pattern whose then-branch always exits keeps the variable
        //in scope after the if, so it cannot live in the hoisted block
        boolean escapes = PatternHoister.escapesScope(node.getExpression(),
                node.getThenStatement());
        int hoisted = escapes ? patterns.hoistDecls(node.getExpression())
                : patterns.hoist(node.getExpression());
        code.line("if(");
        node.getExpression().accept(this);
        code.write(")");
        node.getThenStatement().accept(this);
        code.line("");
        if (node.getElseStatement() != null) {
            code.write("else ");
            node.getElseStatement().accept(this);
        }
        if (hoisted > 0 && !escapes) code.line("}");
        return false;
    }

    @Override
    public boolean visit(ForStatement node) {
        LoopControl lc = takeLoopControl(node);
        code.write("for(");
        emitForInitializers((List<Expression>) node.initializers());
        code.write(";");
        if (node.getExpression() != null) {
            node.getExpression().accept(this);
        }
        code.write(";");
        int i = 0;
        for (Expression updater : (List<Expression>) node.updaters()) {
            if (i > 0) code.write(", ");
            updater.accept(this);
            i++;
        }
        code.write(")");
        emitLoopBody(node.getBody(), lc);
        return false;
    }

    //for-init is a declaration or a comma separated expression list; each part
    //must be joined with a comma and a multi-fragment declaration gets its type
    //written only once (with * repeated for pointer declarators)
    private void emitForInitializers(List<Expression> inits) {
        for (int i = 0; i < inits.size(); i++) {
            if (i > 0) write(", ");
            Expression init = inits.get(i);
            if (!(init instanceof VariableDeclarationExpression)) {
                init.accept(this);
                continue;
            }
            VariableDeclarationExpression decl = (VariableDeclarationExpression) init;
            ITypeBinding type = decl.getType().resolveBinding();
            List<VariableDeclarationFragment> frags =
                    (List<VariableDeclarationFragment>) decl.fragments();
            boolean auto = Config.use_auto && !frags.isEmpty();
            for (VariableDeclarationFragment frag : frags) {
                if (frag.getInitializer() == null
                        || !type.equals(frag.getInitializer().resolveTypeBinding())
                        || erasedTypeVariableCall(frag.getInitializer())) {
                    auto = false;
                }
            }
            String typeStr = currentWildcards != null && !currentWildcards.isEmpty()
                    ? code.ptrSmart(TypeVisitor.fromBinding(type, null, currentWildcards))
                    : code.ptr(type);
            boolean pointer = typeStr.endsWith("*");
            for (int j = 0; j < frags.size(); j++) {
                VariableDeclarationFragment frag = frags.get(j);
                String name = Mapper.instance.mapParamName(frag.getName().getIdentifier());
                if (j > 0) write(", ");
                if (j == 0) {
                    write("%s %s", auto ? "auto" : typeStr, name);
                }
                else {
                    write("%s%s", auto ? "" : (pointer ? "*" : ""), name);
                }
                if (frag.getInitializer() != null) {
                    write(" = ");
                    emitInitializer(frag.getInitializer(), type);
                }
            }
        }
    }

    //box a primitive element when the loop variable needs a reference type
    private String boxedElement(String raw, ITypeBinding target, boolean elemPrimitive) {
        if (target == null || target.isPrimitive()) return raw;
        if (Config.useMappers) {
            if ("java.lang.Number".equals(target.getQualifiedName())) {
                //the element type may be a wildcard/template parameter, so box generically
                includes.add("j2cpp_num.h");
                return "CppHelper::boxNumber(" + raw + ")";
            }
            return raw;
        }
        if (!elemPrimitive) return raw;
        String wrapper = wrapperName(target.getName());
        if (wrapper != null) {
            includes.add(wrapperHeader(wrapper));
            return "new java::lang::" + wrapper + "(" + raw + ")";
        }
        return raw;
    }

    @Override
    public boolean visit(EnhancedForStatement node) {
        LoopControl lc = takeLoopControl(node);
        code.line("{");
        code.up();
        ITypeBinding bind = node.getExpression().resolveTypeBinding();
        String ve = "var" + (forVarCnt++);
        //evaluate the array/iterable expression exactly once; auto keeps
        //template/wildcard element types intact
        write("auto %s = ", ve);
        node.getExpression().accept(this);
        code.write(";\n");

        SingleVariableDeclaration v = node.getParameter();
        ITypeBinding type = v.getType().resolveBinding();
        if (bind == null || type == null) {
            //without a classpath JDT cannot resolve some iterable types
            Logger.log(this.binding, "enhanced-for type is unresolved: " + node);
            code.noteLine("enhanced-for type unresolved; loop omitted");
            code.down();
            code.line("}");
            return false;
        }
        ITypeBinding elem = bind.isArray() ? bind.getElementType()
                : (bind.getTypeArguments().length > 0 ? bind.getTypeArguments()[0] : null);
        boolean elemPrimitive = elem != null && (elem.isPrimitive()
                || (Config.useMappers && Mapper.instance.mapType(elem).isPrim()));
        if (bind.isArray()) {
            String i = "i_" + forVarCnt++;
            code.line("for(int %s = 0; %s < %s->size(); %s++){", i, i, ve, i);
            code.up();
            code.line("%s %s = %s;", code.ptr(type), v.getName().toString(),
                    boxedElement(ve + "->at(" + i + ")", type, elemPrimitive));
            emitLoopBody(node.getBody(), lc);
            code.down();
            code.line("}");
        }
        else {
            CType mapped = Mapper.instance.mapType(bind);
            String container = mapped.type;
            if (Config.useMappers && mapped.mapped
                    && (container.equals("vector") || container.equals("unordered_set")
                    || container.equals("set") || container.equals("list")
                    || container.equals("deque"))) {
                //mapped Java collections become C++ containers: iterate with begin()/end()
                code.line("for(auto it = %s->begin(); it != %s->end(); ++it){", ve, ve);
                code.up();
                code.line("%s %s = %s;", code.ptr(type), v.getName().toString(),
                        boxedElement("*it", type, elemPrimitive));
                emitLoopBody(node.getBody(), lc);
                code.down();
                code.line("}");
            }
            else {
                //no mapper: use java.util.Iterator, still over the single-evaluation temp
                code.line("for(");
                CType it = new CType("java::util::Iterator");
                write("%s it = %s->iterator();\n", code.ptr(it), ve);
                code.write("it->hasNext();){\n");
                code.up();
                code.line("%s %s = dynamic_cast<%s>(it->next());\n",
                        code.ptr(type), v.getName().toString(), code.ptr(type));
                emitLoopBody(node.getBody(), lc);
                code.down();
                code.line("}\n");
            }
        }
        code.down();
        code.line("}");
        return false;
    }

    /** Emit a statement body while dropping the outer braces {{{ }}}. */
    void emitStatementsWithoutBraces(Statement st) {
        if (st instanceof Block) {
            Block b = (Block) st;
            for (Statement s : (List<Statement>) b.statements()) {
                s.accept(this);
            }
        }
        else {
            st.accept(this);
        }
    }

    @Override
    public boolean visit(SingleVariableDeclaration node) {
        if (Config.use_auto && !(node.getParent() instanceof CatchClause)) {
            code.line("auto %s", node.getName().getIdentifier());
        }
        else {
            ITypeBinding type = node.getType().resolveBinding();
            code.line("%s %s", code.ptr(type), node.getName().getIdentifier());
        }
        return false;
    }

    @Override
    public boolean visit(WhileStatement node) {
        LoopControl lc = takeLoopControl(node);
        if (patterns.hasPatterns(node.getExpression())) {
            //Java re-tests the condition (and re-binds the pattern variable) on
            //every iteration, so hoist the declarations INSIDE a while(true)
            //and break when the test fails; the continue label goes to the top
            //so a continue re-tests the condition as well
            boolean synth = lc == null;
            if (synth) {
                lc = new LoopControl(node, "loop_end_" + (labelCnt++), "loop_cont_" + (labelCnt++));
                loopControls.put(node, lc);
            }
            code.line("while (true) {");
            code.up();
            code.line("%s: ;", lc.continueLabel);
            patterns.hoistDecls(node.getExpression());
            code.write("if (!(");
            node.getExpression().accept(this);
            code.line(")) break;");
            node.getBody().accept(this);
            code.down();
            code.line("}");
            if (synth) {
                code.line("%s: ;", lc.breakLabel);
                loopControls.remove(node);
            }
            return false;
        }
        int hoisted = patterns.hoist(node.getExpression());
        code.line("while(");
        node.getExpression().accept(this);
        write(")");
        emitLoopBody(node.getBody(), lc);
        if (hoisted > 0) code.line("}");
        return false;
    }

    @Override
    public boolean visit(DoStatement node) {
        LoopControl lc = takeLoopControl(node);
        if (patterns.hasPatterns(node.getExpression())) {
            //do-while tests the condition after the body; restructure to
            //while(true) with the test (and re-made declarations) at the end,
            //so a continue jumps to the test, matching Java semantics
            boolean synth = lc == null;
            if (synth) {
                lc = new LoopControl(node, "loop_end_" + (labelCnt++), "loop_cont_" + (labelCnt++));
                loopControls.put(node, lc);
            }
            code.line("while (true) {");
            code.up();
            node.getBody().accept(this);
            code.line("%s: ;", lc.continueLabel);
            patterns.hoistDecls(node.getExpression());
            code.write("if (!(");
            node.getExpression().accept(this);
            code.line(")) break;");
            code.down();
            code.line("}");
            if (synth) {
                code.line("%s: ;", lc.breakLabel);
                loopControls.remove(node);
            }
            return false;
        }
        int hoisted = patterns.hoist(node.getExpression());
        code.line("do");
        emitLoopBody(node.getBody(), lc);
        code.line("while(");
        node.getExpression().accept(this);
        write(");");
        if (hoisted > 0) code.line("}");
        return false;
    }

    String switchExprType;

    @Override
    public boolean visit(SwitchExpression node) {
        ITypeBinding type = node.resolveTypeBinding();
        switchExprType = type == null ? "int" : code.ptr(type);
        //detect type-pattern cases
        List<TypePattern> typePats = new ArrayList<>();
        for (Object o : node.statements()) {
            if (o instanceof SwitchCase) {
                for (Object ex : ((SwitchCase) o).expressions()) {
                    if (ex instanceof TypePattern) typePats.add((TypePattern) ex);
                }
            }
        }
        write("[&]() -> %s {\n", switchExprType);
        if (typePats.isEmpty()) {
            ITypeBinding selector = node.getExpression().resolveTypeBinding();
            //a C++ switch needs an integer; enum and String selectors compare
            //the case constants instead
            boolean intLike = selector == null || selector.isPrimitive()
                    || (Config.useMappers && TypeVisitor.fromBinding(selector).isPrim());
            if (intLike) {
                //plain switch expression
                write("switch(");
                node.getExpression().accept(this);
                write(") {\n");
                for (Object o : node.statements()) {
                    Statement s = (Statement) o;
                    if (s instanceof SwitchCase) {
                        SwitchCase c = (SwitchCase) s;
                        if (c.isDefault()) code.line("default:");
                        else code.line("case %s:", caseExpr(c, selector));
                    }
                    else s.accept(this);
                }
                code.line("}");
            }
            else {
                //non-integer selector: if/else over the case constants, merging
                //consecutive labels so colon-style fall-through still works
                String sel = "sw" + forVarCnt++;
                write("auto %s = ", sel);
                node.getExpression().accept(this);
                write(";\n");
                boolean first = true;
                List<Expression> pending = new ArrayList<>();
                SwitchCase defaultCase = null;
                for (Object o : node.statements()) {
                    if (!(o instanceof SwitchCase)) continue;
                    SwitchCase c = (SwitchCase) o;
                    List<Statement> arm = switchArmStatements(node, c);
                    if (c.isDefault()) {
                        if (!arm.isEmpty()) defaultCase = c;
                        continue;
                    }
                    if (arm.isEmpty()) {
                        pending.addAll(c.expressions());
                        continue;
                    }
                    List<Expression> labels = new ArrayList<>(pending);
                    labels.addAll(c.expressions());
                    pending.clear();
                    write("%s (", first ? "if" : "else if");
                    writeSwitchCondition(sel, selector, labels);
                    write(") { ");
                    for (Statement st : arm) emitSwitchArmStatement(st);
                    write(" }\n");
                    first = false;
                }
                if (defaultCase != null) {
                    write("%s { ", first ? "if (true)" : "else");
                    for (Statement st : switchArmStatements(node, defaultCase)) {
                        emitSwitchArmStatement(st);
                    }
                    write(" }\n");
                }
            }
        }
        else {
            //type-pattern switch: emit if/else chain with dynamic_cast bindings
            String sel = "sw" + forVarCnt++;
            write("%s ", code.ptr(node.getExpression().resolveTypeBinding()));
            write("%s = ", sel);
            node.getExpression().accept(this);
            write(";\n");
            boolean first = true;
            Map<String, String> savedCasts = new HashMap<>(patterns.casts);
            for (Object o : node.statements()) {
                Statement st = (Statement) o;
                if (!(st instanceof SwitchCase)) continue;
                SwitchCase c = (SwitchCase) st;
                if (c.isDefault()) {
                    write("else { ");
                    emitSwitchArms(node, c);
                    write(" }\n");
                    continue;
                }
                for (Object ex : c.expressions()) {
                    if (ex instanceof TypePattern) {
                        TypePattern tp = (TypePattern) ex;
                        SingleVariableDeclaration var = tp.getPatternVariable();
                        //JDT recovery leaves the pattern variable's binding unresolved;
                        //the pattern's toString() is "Type varName"
                        String patText = tp.toString().trim();
                        int sp = patText.lastIndexOf(' ');
                        String patType = sp > 0 ? patText.substring(0, sp) : patText;
                        String varName = sp > 0 ? patText.substring(sp + 1) : "p";
                        String ns = cu.getPackage() == null ? "" : cu.getPackage().getName().toString().replace(".", "::") + "::";
                        String outer = this.binding == null ? "" : cnameOf(this.binding) + "_";
                        String header = this.binding.getPackage() == null ? "" : this.binding.getPackage().getName().replace('.', '/') + "/";
                        includes.add(header + outer + patType + ".h");
                        write("%s (auto %s = dynamic_cast<%s%s%s*>(%s)) { ",
                                first ? "if" : "else if", varName, ns, outer, patType, sel);
                        patterns.casts.put(varName, varName);
                        first = false;
                    }
                }
                emitSwitchArms(node, c);
                write("}\n");
            }
            patterns.casts.clear();
            patterns.casts.putAll(savedCasts);
            write("return {}; ");
        }
        code.line("}()");
        return false;
    }

    //emit the statements belonging to a switch case arm (skip the case label)
    private void emitSwitchArms(SwitchExpression sw, SwitchCase target) {
        List<Statement> stmts = (List<Statement>) sw.statements();
        int idx = stmts.indexOf(target);
        for (int i = idx + 1; i < stmts.size() && !(stmts.get(i) instanceof SwitchCase); i++) {
            emitSwitchArmStatement(stmts.get(i));
        }
    }

    private void emitSwitchArmStatement(Statement s) {
        if (s instanceof YieldStatement) {
            write("return ");
            Expression e = ((YieldStatement) s).getExpression();
            if (e != null) e.accept(this);
            write("; ");
        }
        else s.accept(this);
    }

    //statements of one case arm; empty when the label falls through
    private List<Statement> switchArmStatements(SwitchExpression sw, SwitchCase target) {
        List<Statement> stmts = (List<Statement>) sw.statements();
        List<Statement> arm = new ArrayList<>();
        int idx = stmts.indexOf(target);
        for (int i = idx + 1; i < stmts.size() && !(stmts.get(i) instanceof SwitchCase); i++) {
            arm.add(stmts.get(i));
        }
        return arm;
    }

    //comparison that selects a case of a non-integer switch
    private void writeSwitchCondition(String sel, ITypeBinding selector,
            List<Expression> labels) {
        for (int i = 0; i < labels.size(); i++) {
            Expression ex = labels.get(i);
            if (i > 0) write(" || ");
            if (selector != null && selector.isEnum()) {
                write("%s == %s", sel, caseExpr(ex, selector));
            }
            else if (selector != null
                    && "java.lang.String".equals(selector.getQualifiedName())) {
                write("%s->equals(", sel);
                ex.accept(this);
                write(")");
            }
            else {
                //a boxed numeric selector compares its unboxed value
                write("*%s == %s", sel, caseExpr(ex, selector));
            }
        }
    }

    @Override
    public boolean visit(YieldStatement node) {
        write("return ");
        if (node.getExpression() != null) node.getExpression().accept(this);
        write("; ");
        return false;
    }

    //JDT recovery nodes stringify as MISSING; fall back to the case label's own
    //toString (e.g. "case 1:") and strip the keyword/colon
    private String caseExpr(SwitchCase c, ITypeBinding selector) {
        Expression ex = c.getExpression();
        if (ex != null && (selector == null || !selector.isEnum())) {
            return caseExpr(ex, selector);
        }
        String ct = ex == null ? "" : ex.toString();
        if ("MISSING".equals(ct) || ct.isEmpty()) {
            ct = c.toString();
            if (ct.startsWith("case ")) ct = ct.substring(5);
            if (ct.endsWith(":")) ct = ct.substring(0, ct.length() - 1);
        }
        return caseExpr(ct, selector);
    }

    //render a case label through the visitor so static imports (Flags.PUBLIC)
    //and other name bindings get the same qualification as normal expressions
    private String caseExpr(Expression ex, ITypeBinding selector) {
        String rendered = renderExpr(ex, this.binding, includes);
        if (rendered.isEmpty() || "MISSING".equals(rendered)) return caseExpr(ex.toString(), selector);
        return rendered;
    }

    private String caseExpr(String ct, ITypeBinding selector) {
        int arrow = ct.indexOf("->");
        if (arrow >= 0) ct = ct.substring(0, arrow).trim();
        if (selector != null && selector.isEnum() && !ct.contains("::")) {
            ct = code.str(selector) + "::" + ct;
        }
        return ct;
    }

    @Override
    public boolean visit(SwitchStatement node) {
        ITypeBinding selector = node.getExpression().resolveTypeBinding();
        //boxed selectors that map to a C++ primitive (e.g. Integer -> int) can
        //use a native switch too; in stub mode they stay object dispatches
        boolean primitive = selector != null && (selector.isPrimitive()
                || (Config.useMappers && TypeVisitor.fromBinding(selector).isPrim()));
        if (primitive) {
            write("switch(");
            node.getExpression().accept(this);
            write("){\n");
            for (Object o : node.statements()) {
                if (o instanceof SwitchCase) {
                    SwitchCase c = (SwitchCase) o;
                    if (c.isDefault()) {
                        code.line("default:");
                    }
                    else {
                        //Java allows a comma separated label list; C++ needs
                        //one case label per value
                        for (Object ex : c.expressions()) {
                            code.line("case %s: ", ex instanceof Expression ? caseExpr((Expression) ex, selector) : caseExpr(ex.toString(), selector));
                        }
                        if (c.expressions().isEmpty()) {
                            code.line("case %s: ", caseExpr(c, selector));
                        }
                    }
                }
                else {
                    ((Statement) o).accept(this);
                    code.write("\n");
                }
            }
            code.line("}");
            return false;
        }
        //non-primitive selectors (String, enum) need value comparison. Emit a
        //goto-based dispatch so break and fall-through match Java semantics.
        String var = "sw" + forVarCnt++;
        String end = var + "_end";
        String labelBase = var + "_case_";
        String lhs = (selector != null && selector.isEnum()) ? var : "*" + var;
        List<Statement> stmts = (List<Statement>) node.statements();
        String defaultLabel = null;
        int labelCnt = 0;
        for (Statement s : stmts) {
            if (s instanceof SwitchCase) {
                if (((SwitchCase) s).isDefault()) {
                    defaultLabel = labelBase + labelCnt;
                }
                labelCnt++;
            }
        }
        write("{ auto %s = ", var);
        node.getExpression().accept(this);
        write(";\n");
        int dispatchIdx = 0;
        for (Statement s : stmts) {
            if (!(s instanceof SwitchCase)) continue;
            SwitchCase c = (SwitchCase) s;
            String label = labelBase + dispatchIdx++;
            if (c.isDefault()) continue;
            for (Object ex : c.expressions()) {
                write("if (%s == %s) goto %s;\n", lhs,
                        ex instanceof Expression ? caseExpr((Expression) ex, selector) : caseExpr(ex.toString(), selector), label);
            }
        }
        write("goto %s;\n", defaultLabel != null ? defaultLabel : end);
        SwitchStatement savedSwitch = switchNode;
        String savedEnd = switchEndLabel;
        switchNode = node;
        switchEndLabel = end;
        int caseIdx = 0;
        for (int i = 0; i < stmts.size(); i++) {
            Statement s = stmts.get(i);
            if (!(s instanceof SwitchCase)) continue;
            code.line("%s%d: {", labelBase, caseIdx++);
            code.up();
            while (i + 1 < stmts.size() && !(stmts.get(i + 1) instanceof SwitchCase)) {
                stmts.get(++i).accept(this);
            }
            code.down();
            code.line("}");
        }
        switchNode = savedSwitch;
        switchEndLabel = savedEnd;
        code.line("%s: ;\n}", end);
        return false;
    }

    @Override
    public boolean visit(LabeledStatement node) {
        //collect stacked labels (a: b: stmt) so every name resolves to the same
        //generated break/continue labels
        List<String> names = new ArrayList<>();
        ASTNode target = node;
        while (target instanceof LabeledStatement) {
            names.add(((LabeledStatement) target).getLabel().getIdentifier());
            target = ((LabeledStatement) target).getBody();
        }
        String breakLabel = "label_end_" + (labelCnt++);
        boolean loop = isLoop(target);
        String continueLabel = loop ? "label_cont_" + (labelCnt++) : null;
        Map<String, String> savedBreaks = new HashMap<>();
        Map<String, ASTNode> savedLoops = new HashMap<>();
        for (String name : names) {
            savedBreaks.put(name, labelBreaks.put(name, breakLabel));
            savedLoops.put(name, labelLoops.put(name, loop ? target : null));
        }
        LoopControl lc = null;
        if (loop) {
            lc = new LoopControl(target, breakLabel, continueLabel);
            loopControls.put(target, lc);
            pendingLoopControl = lc;
        }
        target.accept(this);
        pendingLoopControl = null;
        if (lc != null) {
            loopControls.remove(target);
        }
        code.line("%s: ;", breakLabel);
        for (String name : names) {
            String oldBreak = savedBreaks.get(name);
            if (oldBreak == null) labelBreaks.remove(name);
            else labelBreaks.put(name, oldBreak);
            ASTNode oldLoop = savedLoops.get(name);
            if (oldLoop == null) labelLoops.remove(name);
            else labelLoops.put(name, oldLoop);
        }
        return false;
    }

    @Override
    public boolean visit(ExpressionStatement node) {
        code.line("");
        node.getExpression().accept(this);
        code.write(";");
        return false;
    }

    @Override
    public boolean visit(ConstructorInvocation node) {
        return false;
    }

    @Override
    public boolean visit(SuperConstructorInvocation node) {
        return false;
    }

    //a construct that cannot be lowered faithfully: logged as an error (sets
    //hasErrors, so the run is reported as having errors) with the node for context
    void unsupported(String what, ASTNode node) {
        Logger.log(this.binding, what + " is not supported: " + node);
    }

    @Override
    public boolean visit(SynchronizedStatement node) {
        sync.emitStatement(node);
        return false;
    }

    @Override
    public boolean visit(VariableDeclarationStatement node) {
        ITypeBinding type = node.getType().resolveBinding();
        for (VariableDeclarationFragment frag : (List<VariableDeclarationFragment>) node.fragments()) {
            String name = Mapper.instance.mapParamName(frag.getName().getIdentifier());
            //a declarator with its own brackets (byte cs[]) is an array type
            CType arrayType = TypeVisitor.declaratorType(frag.getExtraDimensions(), type);
            String rendered = arrayType != null ? code.ptrSmart(arrayType)
                    : currentWildcards != null && !currentWildcards.isEmpty()
                    ? code.ptrSmart(TypeVisitor.fromBinding(type, null, currentWildcards))
                    : code.ptr(type);
            if (frag.getInitializer() == null) {
                code.line("%s %s;", rendered, name);
            }
            else {
                if (arrayType == null && Config.use_auto && type.equals(frag.getInitializer().resolveTypeBinding())) {
                    code.line("auto %s = ", name);
                }
                else {
                    code.line("%s %s = ", rendered, name);
                }
                emitInitializer(frag.getInitializer(), type);
                write(";");
            }
        }
        return false;
    }

    //a bare {..} initializer would be a std::initializer_list, not a vector,
    //so ArrayInitializer itself wraps the braced list; this just forwards
    private void emitInitializer(Expression init, ITypeBinding target) {
        //'char dst[] = new char[len]' declares an array: the declared type is the
        //element type, and the array initializer must not be unboxed
        if (init != null && target != null && target.isPrimitive()) {
            ITypeBinding it = init.resolveTypeBinding();
            if (it != null && it.isArray()) target = null;
        }
        writeValue(init, target);
    }

    @Override
    public boolean visit(VariableDeclarationExpression node) {
        ITypeBinding type = node.getType().resolveBinding();
        List<VariableDeclarationFragment> frags = (List<VariableDeclarationFragment>) node.fragments();
        boolean auto = Config.use_auto && !frags.isEmpty();
        for (VariableDeclarationFragment frag : frags) {
            if (frag.getInitializer() == null
                    || !type.equals(frag.getInitializer().resolveTypeBinding())
                    || erasedTypeVariableCall(frag.getInitializer())) {
                auto = false;
            }
        }
        //a declarator with its own brackets (byte cs[]) is an array type
        CType arrayType = null;
        for (VariableDeclarationFragment frag : frags) {
            CType declared = TypeVisitor.declaratorType(frag.getExtraDimensions(), type);
            if (declared != null) arrayType = declared;
        }
        if (arrayType != null) auto = false;
        String typeStr = arrayType != null ? code.ptrSmart(arrayType) : code.ptr(type);
        boolean pointer = typeStr.endsWith("*");
        for (int idx = 0; idx < frags.size(); idx++) {
            VariableDeclarationFragment frag = frags.get(idx);
            String name = Mapper.instance.mapParamName(frag.getName().getIdentifier());
            if (idx > 0) write(", ");
            if (idx == 0) {
                write("%s %s", auto ? "auto" : typeStr, name);
            }
            else {
                write("%s%s", auto ? "" : (pointer ? "*" : ""), name);
            }
            if (frag.getInitializer() != null) {
                write(" = ");
                emitInitializer(frag.getInitializer(), type);
            }
        }
        write(";");
        return false;
    }

    //a field is renamed when its name collides with a method of its declaring
    //class; the access has to resolve the name with that same class, not with
    //the class the access happens to appear in
    CName mapAccessedField(IVariableBinding field, String name) {
        ITypeBinding owner = field == null ? null : field.getDeclaringClass();
        return Mapper.instance.mapFieldName(name, owner == null ? this.binding : owner);
    }

    @Override
    public boolean visit(FieldAccess node) {
        IVariableBinding binding = node.resolveFieldBinding();
        if (binding != null && Config.writeLibHeader && binding.isField()) {
            StubGenerator.instance.addField(binding);
        }
        Expression scope = node.getExpression();
        ITypeBinding typeBinding = scope.resolveTypeBinding();
        if (typeBinding == null) {
            Logger.logBinding(this.binding, node.toString());
            scope.accept(this);
            write("->%s", mapAccessedField(binding, node.getName().getIdentifier()));
            return false;
        }
        else if (typeBinding.isArray() && node.getName().getIdentifier().equals("length")) {
            scope.accept(this);
            write("->size()");
            return false;
        }

        if (binding.isEnumConstant() || Modifier.isStatic(binding.getModifiers())) {
            if (writeMappedField(binding)) return false;
            scope.accept(this);
            write("::%s", mapAccessedField(binding, node.getName().getIdentifier()));
            return false;
        }

        scope.accept(this);
        //a catch parameter is bound as a C++ reference, so member access is '.'
        boolean catchRef = catchName != null && scope instanceof Name
                && catchName.equals(scope.toString());
        write(catchRef ? ".%s" : "->%s", mapAccessedField(binding, node.getName().getIdentifier()));
        return false;
    }

    //q.new Inner() passes q as the enclosing instance; a bare new Inner() uses this
    void writeEnclosingInstance(ClassInstanceCreation node) {
        if (node.getExpression() != null) {
            node.getExpression().accept(this);
        }
        else if (inLambdaBody || (binding != null
                && (binding.isAnonymous() || binding.isLocal()))) {
            //a generated lambda/anon struct keeps its enclosing instance here
            write(Config.parentName);
        }
        else {
            write("this");
        }
    }

    //Java lambdas have no C++ equivalent that can be stored in an interface
    //pointer, so generate a small named struct implementing the functional
    //interface, capturing the referenced locals and the enclosing instance.
    @Override
    public boolean visit(LambdaExpression node) {
        lambdas.emit(node);
        return false;
    }

    //a lambda's target type can be a wildcard parameterization such as
    //Comparator<? super String>; the generated struct must name the concrete
    //type (Comparator<String*>) or its method will not override the pure virtual
    //the functional interface's base list renders a wildcard argument by its
    //bound (Consumer<? super Symbol> -> Consumer<Symbol*>); the generated
    //override must use the same type or it would not override the pure method
    private String samParamType(ITypeBinding t) {
        if (t != null && t.isWildcardType() && t.getBound() != null
                && !t.getBound().isTypeVariable()) {
            t = t.getBound();
        }
        return code.ptr(t);
    }

    String functionalInterfaceType(ITypeBinding iface) {
        if (iface == null) return "auto";
        CType raw = TypeVisitor.fromBinding(iface.getErasure());
        String base = raw.toString();
        int genericStart = base.indexOf('<');
        if (genericStart >= 0) base = base.substring(0, genericStart);
        ITypeBinding[] args = iface.getTypeArguments();
        if (args.length == 0) return base;
        StringBuilder out = new StringBuilder(base).append('<');
        for (int i = 0; i < args.length; i++) {
            if (i > 0) out.append(", ");
            ITypeBinding arg = args[i];
            if (arg.isWildcardType() && arg.getBound() != null && !arg.getBound().isTypeVariable()) {
                arg = arg.getBound();
            }
            out.append(code.ptr(arg));
        }
        out.append('>');
        return out.toString();
    }

    //method references have no C++ equivalent storable in an interface
    //pointer, so generate a named functor forwarding to the target, like a
    //lambda. Bound receivers (instance::method) are captured by the functor.
    @Override
    public boolean visit(ExpressionMethodReference node) {
        IMethodBinding target = node.resolveMethodBinding();
        if (target == null) {
            Logger.log(this.binding, "method reference is unresolved: " + node);
            write("nullptr");
            return false;
        }
        ITypeBinding owner = target.getDeclaringClass();
        String ownerText = owner == null ? node.getExpression().toString() : code.str(owner);
        if (Modifier.isStatic(target.getModifiers()) || isTypeExpression(node.getExpression())) {
            emitMethodReference(node, target, ownerText, null, null);
        }
        else {
            ITypeBinding receiver = node.getExpression().resolveTypeBinding();
            Code saved = code;
            code = new Code();
            node.getExpression().accept(this);
            String receiverText = code.toString();
            code = saved;
            emitMethodReference(node, target, ownerText, receiverText,
                    receiver == null ? "java::lang::Object*" : code.ptr(receiver));
        }
        return false;
    }

    @Override
    public boolean visit(TypeMethodReference node) {
        IMethodBinding target = node.resolveMethodBinding();
        if (target == null) {
            Logger.log(this.binding, "method reference is unresolved: " + node);
            write("nullptr");
            return false;
        }
        ITypeBinding owner = target.getDeclaringClass();
        emitMethodReference(node, target,
                owner == null ? node.getType().toString() : code.str(owner), null, null);
        return false;
    }

    @Override
    public boolean visit(SuperMethodReference node) {
        unsupported("super method reference", node);
        write("nullptr");
        return false;
    }

    @Override
    public boolean visit(CreationReference node) {
        ITypeBinding created = node.getType().resolveBinding();
        ITypeBinding iface = node.resolveTypeBinding();
        IMethodBinding sam = iface == null ? null : iface.getFunctionalInterfaceMethod();
        if (created == null || sam == null) {
            write("nullptr");
            return false;
        }
        addTypeInclude(created);
        addTypeInclude(iface);
        String name = lambdas.nextName();
        ITypeBinding[] samParams = sam.getParameterTypes();
        boolean samVoid = "void".equals(sam.getReturnType().getName());
        String ns = packageNamespace();
        String createdType = constructionType(created, iface, sam.getReturnType());

        //the struct is emitted at namespace scope: no enclosing template
        boolean savedSuppress = TypeVisitor.suppressTypeVars;
        if (!Config.useMappers) TypeVisitor.suppressTypeVars = true;
        StringBuilder decl = new StringBuilder();
        if (!ns.isEmpty()) decl.append("namespace ").append(ns).append(" {\n");
        decl.append("struct ").append(name).append(" : public ")
                .append(functionalInterfaceType(iface)).append(" {\n");
        decl.append("    ").append(name).append("() {}\n");
        decl.append("    ").append(samVoid ? "void" : code.ptr(sam.getReturnType()))
                .append(" ").append(Mapper.instance.mapMethodName(sam.getName())).append("(");
        for (int i = 0; i < samParams.length; i++) {
            if (i > 0) decl.append(", ");
            decl.append(samParamType(samParams[i])).append(" p").append(i);
        }
        decl.append(") {\n        ");
        if (!samVoid) decl.append("return ");
        decl.append("new ").append(createdType).append("(");
        for (int i = 0; i < samParams.length; i++) {
            if (i > 0) decl.append(", ");
            decl.append("p").append(i);
        }
        decl.append(");\n    }\n};\n");
        if (!ns.isEmpty()) decl.append("}\n");
        decl.append("\n");
        TypeVisitor.suppressTypeVars = savedSuppress;
        anonyDecls.append(decl);
        write("new %s()", name);
        return false;
    }

    //ArrayList::new targeting Supplier<List<String>> creates an ArrayList<String>;
    //a raw created type takes the SAM return type's arguments
    private String constructionType(ITypeBinding created, ITypeBinding iface,
            ITypeBinding samReturn) {
        //array constructor ref (T[]::new) returns std::vector<T*>*; emit
        //new std::vector<T*>(size) so the caller gets a sized vector
        if (created.isArray()) {
            return TypeVisitor.fromBinding(created).toString();
        }
        String text = code.ptr(created);
        if (!text.endsWith("*")) return text;
        if (text.substring(0, text.length() - 1).indexOf('<') >= 0) return text;
        ITypeBinding declaration = created.getTypeDeclaration();
        ITypeBinding[] params = declaration == null ? new ITypeBinding[0]
                : declaration.getTypeParameters();
        //the target's SAM return type is the constructed value; fall back to the
        //functional interface's own arguments for shapes like Function<T,T>
        ITypeBinding[] args = samReturn == null ? new ITypeBinding[0]
                : samReturn.getTypeArguments();
        if (args.length != params.length) {
            args = iface == null ? new ITypeBinding[0] : iface.getTypeArguments();
        }
        if (args.length != params.length) return text;
        String base = text.substring(0, text.length() - 1);
        StringBuilder out = new StringBuilder(base).append('<');
        for (int i = 0; i < args.length; i++) {
            if (i > 0) out.append(", ");
            out.append(code.ptr(args[i]));
        }
        return out.append(">").toString();
    }

    private String packageNamespace() {
        if (cu == null || cu.getPackage() == null) return "";
        return cu.getPackage().getName().toString().replace(".", "::");
    }

    //bindText/bindType are non-null for a captured receiver (instance::method)
    private void emitMethodReference(MethodReference node, IMethodBinding target,
            String ownerText, String bindText, String bindType) {
        ITypeBinding iface = node.resolveTypeBinding();
        IMethodBinding sam = iface == null ? null : iface.getFunctionalInterfaceMethod();
        if (sam == null) {
            write("nullptr");
            return;
        }
        addTypeInclude(iface);
        ITypeBinding[] samParams = sam.getParameterTypes();
        ITypeBinding[] targetParams = target.getParameterTypes();
        boolean targetStatic = Modifier.isStatic(target.getModifiers());
        boolean bound = bindText != null;
        int offset = targetStatic || bound ? 0 : 1;
        if (samParams.length != targetParams.length + offset) {
            unsupported("method reference arity", node);
            write("nullptr");
            return;
        }
        String name = lambdas.nextName();
        String samName = Mapper.instance.mapMethodName(sam.getName());
        String targetName = Mapper.instance.mapMethodName(target.getName());
        boolean samVoid = "void".equals(sam.getReturnType().getName());
        String ns = packageNamespace();

        //the struct is emitted at namespace scope: no enclosing template
        boolean savedSuppress = TypeVisitor.suppressTypeVars;
        if (!Config.useMappers) TypeVisitor.suppressTypeVars = true;
        StringBuilder decl = new StringBuilder();
        if (!ns.isEmpty()) decl.append("namespace ").append(ns).append(" {\n");
        decl.append("struct ").append(name).append(" : public ")
                .append(functionalInterfaceType(iface)).append(" {\n");
        if (bound) {
            decl.append("    ").append(bindType).append(" _recv;\n");
            decl.append("    ").append(name).append("(").append(bindType)
                    .append(" _recv) : _recv(_recv) {}\n");
        }
        else {
            decl.append("    ").append(name).append("() {}\n");
        }
        decl.append("    ").append(samVoid ? "void" : code.ptr(sam.getReturnType()))
                .append(" ").append(samName).append("(");
        for (int i = 0; i < samParams.length; i++) {
            if (i > 0) decl.append(", ");
            decl.append(samParamType(samParams[i])).append(" p").append(i);
        }
        decl.append(") {\n");
        String call = targetStatic ? ownerText + "::" + targetName
                : bound ? "_recv->" + targetName : "p0->" + targetName;
        StringBuilder arguments = new StringBuilder();
        for (int i = 0; i < targetParams.length; i++) {
            if (i > 0) arguments.append(", ");
            int parameter = i + offset;
            arguments.append(functorArgument(samParams[parameter], targetParams[i],
                    "p" + parameter));
        }
        String invocation = call + "(" + arguments + ")";
        boolean targetVoid = "void".equals(target.getReturnType().getName());
        if (!samVoid) {
            decl.append("        return ").append(functorResult(target.getReturnType(),
                    sam.getReturnType(), targetVoid ? "nullptr" : invocation)).append(";\n");
        }
        else {
            decl.append("        ").append(invocation).append(";\n");
        }
        decl.append("    }\n};\n");
        if (!ns.isEmpty()) decl.append("}\n");
        decl.append("\n");
        TypeVisitor.suppressTypeVars = savedSuppress;
        anonyDecls.append(decl);
        if (bound) write("new %s(%s)", name, bindText);
        else write("new %s()", name);
    }

    //SAM parameter type vs target parameter type: unbox a boxed argument when
    //the target takes a primitive, or box a primitive when the target takes a
    //wrapper (the common Function<Integer,Integer> Integer::sum case)
    private String functorArgument(ITypeBinding samType, ITypeBinding targetType,
            String expression) {
        if (samType == null || targetType == null) return expression;
        if (targetType.isPrimitive() && !samType.isPrimitive() && !samType.isTypeVariable()) {
            String name = targetType.getName();
            if ("boolean".equals(name)) return expression + "->booleanValue()";
            if ("char".equals(name)) return expression + "->charValue()";
            return expression + "->" + name + "Value()";
        }
        if (!targetType.isPrimitive() && samType.isPrimitive()) {
            String wrapper = wrapperName(samType.getName());
            if (wrapper != null) {
                includes.add(wrapperHeader(wrapper));
                return "new java::lang::" + wrapper + "(" + expression + ")";
            }
        }
        return expression;
    }

    private String functorResult(ITypeBinding targetReturn, ITypeBinding samReturn,
            String call) {
        if (targetReturn == null || samReturn == null) return call;
        if (targetReturn.isPrimitive() && !samReturn.isPrimitive()
                && !samReturn.isTypeVariable()) {
            String wrapper = wrapperName(targetReturn.getName());
            if (wrapper != null) {
                includes.add(wrapperHeader(wrapper));
                return "new java::lang::" + wrapper + "(" + call + ")";
            }
            return call;
        }
        if (!targetReturn.isPrimitive() && samReturn.isPrimitive()) {
            String name = targetReturn.getName();
            if ("boolean".equals(name)) return call + "->booleanValue()";
            if ("char".equals(name)) return call + "->charValue()";
            return call + "->" + name + "Value()";
        }
        return call;
    }

    List<IVariableBinding> collectLambdaCaptures(LambdaExpression node) {
        Set<IVariableBinding> declared = new HashSet<>();
        for (Object p : node.parameters()) {
            IBinding b = ((VariableDeclaration) p).resolveBinding();
            if (b instanceof IVariableBinding) declared.add((IVariableBinding) b);
        }
        node.getBody().accept(new ASTVisitor() {
            @Override
            public boolean visit(VariableDeclarationFragment n) {
                if (n.resolveBinding() instanceof IVariableBinding) {
                    declared.add((IVariableBinding) n.resolveBinding());
                }
                return true;
            }

            @Override
            public boolean visit(CatchClause n) {
                //a catch parameter is local to the body
                IBinding b = n.getException().resolveBinding();
                if (b instanceof IVariableBinding) declared.add((IVariableBinding) b);
                return true;
            }
        });
        List<IVariableBinding> captures = new ArrayList<>();
        Set<IVariableBinding> seen = new HashSet<>();
        //generated lambdas/anon classes are namespace-scope structs, so an outer
        //lambda must also capture values only a nested struct references
        node.getBody().accept(declaredAddingVisitor(declared));
        node.getBody().accept(new ASTVisitor() {
            @Override
            public boolean visit(SimpleName n) {
                IBinding b = n.resolveBinding();
                if (b instanceof IVariableBinding && !((IVariableBinding) b).isField()
                        && !declared.contains(b) && seen.add((IVariableBinding) b)) {
                    captures.add((IVariableBinding) b);
                }
                return true;
            }
        });
        return captures;
    }

    //adds every local declaration reachable below a node (including nested
    //lambda parameters and inner class locals) to the declared set
    private ASTVisitor declaredAddingVisitor(Set<IVariableBinding> declared) {
        return new ASTVisitor() {
            @Override
            public boolean visit(VariableDeclarationFragment n) {
                if (n.resolveBinding() instanceof IVariableBinding) declared.add((IVariableBinding) n.resolveBinding());
                return true;
            }

            @Override
            public boolean visit(SingleVariableDeclaration n) {
                if (n.resolveBinding() instanceof IVariableBinding) declared.add((IVariableBinding) n.resolveBinding());
                return true;
            }

            @Override
            public boolean visit(CatchClause n) {
                IBinding b = n.getException().resolveBinding();
                if (b instanceof IVariableBinding) declared.add((IVariableBinding) b);
                return true;
            }
        };
    }

    @Override
    public boolean visit(ClassInstanceCreation node) {
        creations.emit(node);
        return false;
    }

    @Override
    public boolean visit(ConditionalExpression node) {
        ITypeBinding target = node.resolveTypeBinding();
        if (patterns.hasPatterns(node.getExpression())) {
            //a pattern variable declared in the condition is in scope in both
            //branches; C++ has no such declaration, so hoist it into a lambda
            //that evaluates the whole ternary
            write("[&]() { ");
            patterns.hoistDecls(node.getExpression());
            write("return ");
            node.getExpression().accept(this);
            write(" ? ");
            emitConditionalBranch(node.getThenExpression(), target);
            write(" : ");
            emitConditionalBranch(node.getElseExpression(), target);
            write("; }()");
            return false;
        }
        node.getExpression().accept(this);
        write(" ? ");
        emitConditionalBranch(node.getThenExpression(), target);
        write(" : ");
        emitConditionalBranch(node.getElseExpression(), target);
        return false;
    }

    //C++ requires both ternary branches to convert to a common pointer type;
    //Java allows siblings (MethodType vs ForAll) so cast to the resolved type
    private void emitConditionalBranch(Expression expr, ITypeBinding target) {
        ITypeBinding bt = expr.resolveTypeBinding();
        boolean cast = target != null && bt != null
                && !target.isPrimitive() && !bt.isPrimitive()
                && !target.isTypeVariable() && !bt.isTypeVariable()
                && !bt.isNullType();
        if (cast) {
            String ts = code.ptr(target);
            String bs = code.ptr(bt);
            //skip when already the same type or when target is Object* and
            //the branch is a reference (implicit upcast is fine) - but keep
            //it simple: cast only when rendered types differ
            cast = !ts.equals(bs);
        }
        if (cast) {
            write("(%s)(", code.ptr(target));
            expr.accept(this);
            write(")");
        }
        else {
            expr.accept(this);
        }
    }

    //Outer.this / Outer.super refer to an enclosing instance through _parent_ref
    private CExpression qualifiedRef(ITypeBinding qualifier) {
        if (qualifier == null) return null;
        if (qualifier.equals(binding)) return lambdaBase();
        //an anonymous class created inside a lambda: the lambda's captured
        //parent ref already is the anonymous class's declaring class, so
        //Declaring.this needs no extra _parent_ref hop
        if (inLambdaBody && binding != null
                && qualifier.equals(binding.getDeclaringClass())) {
            return lambdaBase();
        }
        return enclosingRef(binding, qualifier);
    }

    //inside a generated lambda struct the enclosing instance is _parent_ref,
    //so a chain built from "this" needs one extra _parent_ref hop
    private CExpression lambdaBase() {
        return inLambdaBody ? new CName(Config.parentName) : new CName("this");
    }

    @Override
    public boolean visit(SuperMethodInvocation node) {
        ITypeBinding qualifier = node.getQualifier() == null ? null : node.getQualifier().resolveTypeBinding();
        ITypeBinding on = qualifier == null ? binding : qualifier;
        ITypeBinding superBinding = on == null ? null : on.getSuperclass();
        if (superBinding == null) {
            Logger.log(this.binding, "super method invocation has no superclass: " + node);
        }
        //a mapped supertype (e.g. ArrayList -> std::vector) has no generated C++
        //base method; fall back to the mapper's target for the call instead of
        //emitting an invalid std::vector<T>::javaName() scope
        Mapper.ClassInfo mappedSuper = superBinding == null ? null : Mapper.instance.findClass(superBinding);
        IMethodBinding method = node.resolveMethodBinding();
        if (mappedSuper != null && mappedSuper.target != null && method != null && qualifier == null) {
            List<String> res = Mapper.instance.mapMethod(method, node.arguments(), null,
                    this.binding, superBinding, includes);
            if (res != null && !res.isEmpty()) {
                //the last line is the call itself; earlier lines are temporaries
                for (int i = 0; i < res.size() - 1; i++) {
                    code.line("%s\n", res.get(i));
                }
                ITypeBinding ret = currentMethod == null ? null : currentMethod.getReturnType();
                boolean booleanResult = ret != null && ret.isPrimitive()
                        && "boolean".equals(ret.getName());
                //C++ container operations like push_back return void, while the
                //Java List method they replace returns boolean success
                if (booleanResult) write("(");
                write("this->");
                write(res.get(res.size() - 1));
                if (booleanResult) write(", true)");
                return false;
            }
            unsupported("super call on mapped type", node);
            return false;
        }
        CType superType = superBinding == null ? TypeHelper.getObjectType()
                : TypeVisitor.fromBinding(superBinding);
        if (qualifier != null) {
            CExpression ref = qualifiedRef(qualifier);
            if (ref == null) {
                unsupported("qualified super method invocation", node);
            }
            else {
                code.write("%s->", ref);
            }
        }
        code.write("%s::%s(", superType, Mapper.instance.mapMethodName(node.getName().getIdentifier()));
        args(node.arguments());
        write(")");
        return false;
    }

    void args(List<Expression> list) {
        args(list, null);
    }

    //JRE mode supplies real wrapper classes; mapper mode may only have a stub
    private static String wrapperHeader(String wrapper) {
        return JreRuntime.isImplemented("java.lang." + wrapper)
                ? JreRuntime.headerPath("java.lang." + wrapper)
                : "lib/java/lang/" + wrapper + ".h";
    }

    private static String wrapperName(String primitive) {
        switch (primitive) {
            case "boolean": return "Boolean";
            case "byte": return "Byte";
            case "char": return "Character";
            case "short": return "Short";
            case "int": return "Integer";
            case "long": return "Long";
            case "float": return "Float";
            case "double": return "Double";
            default: return null;
        }
    }

    private static String unboxedName(String wrapper) {
        switch (wrapper) {
            case "Boolean": return "boolean";
            case "Byte": return "byte";
            case "Character": return "char";
            case "Short": return "short";
            case "Integer": return "int";
            case "Long": return "long";
            case "Float": return "float";
            case "Double": return "double";
            default: return null;
        }
    }

    //true when visit(CastExpression) lowers this cast to an explicit unbox
    //(its resolveUnboxing branch: ::j2cpp::unbox<..> in mapper mode, a wrapper
    //dynamic_cast + ->xValue() in JRE mode), i.e. the emitted code is already
    //the primitive
    private static boolean castEmitsOwnUnbox(Expression e) {
        if (!(e instanceof CastExpression)) return false;
        CastExpression ce = (CastExpression) e;
        if (!ce.resolveUnboxing()) return false;
        ITypeBinding castType = ce.getType().resolveBinding();
        return castType != null && unboxedName(castType.getName()) != null;
    }

    //a wrapper reference used where a primitive is required (e.g. arithmetic)
    private void acceptOperand(Expression e) {
        //CastExpression already emits its own unboxing in visit(CastExpression)
        if (!Config.useMappers && e != null && !(e instanceof CastExpression) && e.resolveUnboxing()) {
            ITypeBinding boxed = e.resolveTypeBinding();
            String prim = boxed == null ? null : unboxedName(boxed.getName());
            if (prim != null) {
                e.accept(this);
                write("->%sValue()", prim);
                return;
            }
        }
        e.accept(this);
    }

    //Java boxing/unboxing is implicit; make it explicit in the generated C++
    //a call to a generic method whose declared return is a bare type variable
    //(e.g. <T> T Context.get(Class<T>)) is erased to Object* in default mode, so
    //the declared variable needs an explicit type and a downcast
    private static boolean erasedTypeVariableCall(Expression e) {
        if (Config.useMappers || !(e instanceof MethodInvocation)) return false;
        IMethodBinding mb = ((MethodInvocation) e).resolveMethodBinding();
        if (mb == null) return false;
        ITypeBinding rt = mb.getMethodDeclaration().getReturnType();
        if (!rt.isTypeVariable()) return false;
        ITypeBinding[] bounds = rt.getTypeBounds();
        return bounds.length == 0
                || "java.lang.Object".equals(bounds[0].getQualifiedName());
    }

    void writeValue(Expression e, ITypeBinding target) {
        if (Config.useMappers) {
            ITypeBinding et = e == null ? null : e.resolveTypeBinding();
            //a mapped wrapper (Integer -> int) behaves like a primitive here
            boolean prim = et != null && (et.isPrimitive() || TypeVisitor.fromBinding(et).isPrim());
            if (prim && target != null
                    && "java.lang.Number".equals(target.getQualifiedName())) {
                //box a mapped primitive when the target is java.lang.Number
                includes.add("j2cpp_num.h");
                write("new CppHelper::Number(");
                e.accept(this);
                write(")");
                return;
            }
            if (prim && target != null
                    && "java.lang.Object".equals(target.getQualifiedName())) {
                //mapped wrappers are primitives, so Object needs a polymorphic box
                includes.add("common.h");
                code.note("primitive boxed for Object-typed target");
                write("new ::j2cpp::Box<%s>(", code.ptr(et));
                e.accept(this);
                write(")");
                return;
            }
            if (e != null) e.accept(this);
            return;
        }
        if (e == null || target == null) {
            if (e != null) e.accept(this);
            return;
        }
        ITypeBinding exprType = e.resolveTypeBinding();
        //a bare nullptr cannot deduce a template parameter (accept(visitor, P));
        //the declared parameter type makes it unambiguous
        if (e instanceof NullLiteral && !target.isPrimitive()) {
            write("(%s)nullptr", code.ptr(target));
            return;
        }
        //Class<T> only stores the name, so a class literal can adopt the type
        //argument of the target (declared variable, parameter or return type)
        if (e instanceof TypeLiteral && target.isParameterizedType()
                && "java.lang.Class".equals(target.getErasure().getQualifiedName())) {
            ITypeBinding[] arguments = target.getTypeArguments();
            addClassLiteralInclude();
            emitClassLiteral(((TypeLiteral) e).getType().resolveBinding(),
                    arguments.length == 1 ? arguments[0] : null);
            return;
        }
        if (exprType != null && exprType.isPrimitive()
                && "java.lang.Object".equals(target.getQualifiedName())) {
            //a primitive assigned to Object must box to its real Java wrapper,
            //otherwise Object.equals/containsValue see a different type
            String wrapper = wrapperName(exprType.getName());
            if (wrapper != null) {
                includes.add(wrapperHeader(wrapper));
                code.note("primitive boxed to its Java wrapper");
                write("new java::lang::%s(", wrapper);
                e.accept(this);
                write(")");
                return;
            }
            includes.add("common.h");
            code.note("primitive boxed for Object-typed target");
            write("new ::j2cpp::Box<%s>(", code.ptr(exprType));
            e.accept(this);
            write(")");
            return;
        }
        //a generic parameter (e.g. List.add(E)) gives a type variable; infer the
        //wrapper from the primitive expression being passed
        if (exprType != null && exprType.isPrimitive() && target.isTypeVariable()) {
            String wrapper = wrapperName(exprType.getName());
            if (wrapper != null) {
                includes.add(wrapperHeader(wrapper));
                write("new java::lang::%s(", wrapper);
                e.accept(this);
                write(")");
                return;
            }
        }
        if (!Config.useMappers && !target.isPrimitive() && !target.isTypeVariable()
                && !"java.lang.Object".equals(target.getQualifiedName())
                && erasedTypeVariableCall(e)) {
            boolean saved = suppressErasedCast;
            suppressErasedCast = true;
            try {
                write("dynamic_cast<%s>(", code.ptr(target));
                e.accept(this);
                write(")");
            } finally {
                suppressErasedCast = saved;
            }
            return;
        }
        if (exprType != null && exprType.isPrimitive() && !target.isPrimitive()) {
            addLibInclude(target);
            write("new %s(", target);
            e.accept(this);
            write(")");
        }
        else if (exprType != null && !exprType.isPrimitive() && target.isPrimitive()) {
            //a CastExpression in an unboxing context already lowers to
            //::j2cpp::unbox<..>(..) in visit(CastExpression), which yields the
            //primitive itself; appending ->xValue() on top would not compile
            e.accept(this);
            if (!castEmitsOwnUnbox(e)) write("->%sValue()", target.getName());
        }
        else {
            e.accept(this);
        }
    }

    //autoboxing needs the constructor's declared parameter types; JDT returns
    //null when the binding is unresolved, so callers fall back to no coercion
    ITypeBinding[] ctorParamTypes(ClassInstanceCreation node) {
        IMethodBinding ctor = node.resolveConstructorBinding();
        return ctor == null ? null : ctor.getParameterTypes();
    }

    void args(List<Expression> list, ITypeBinding[] paramTypes) {
        int last = paramTypes == null ? -1 : paramTypes.length - 1;
        boolean directArray = last >= 0 && list.size() == paramTypes.length
                && paramTypes[last].isArray()
                && list.get(last).resolveTypeBinding() != null
                && list.get(last).resolveTypeBinding().isArray();
        boolean varargs = last >= 0 && paramTypes[last].isArray() && !directArray;
        int fixed = varargs ? last : (paramTypes == null ? list.size() : paramTypes.length);
        int count = varargs ? fixed + 1 : fixed;
        for (int i = 0; i < count; i++) {
            if (i > 0) write(", ");
            if (varargs && i == fixed) {
                //wrap the trailing arguments into the array the callee expects
                ITypeBinding element = paramTypes[i].getElementType();
                write("new std::vector<%s>{", code.ptr(element));
                boolean objectVarargs = Config.useMappers && element != null
                        && "java.lang.Object".equals(element.getQualifiedName());
                boolean objectElem = !Config.useMappers && element != null
                        && "java.lang.Object".equals(element.getQualifiedName());
                for (int j = fixed; j < list.size(); j++) {
                    if (j > fixed) write(", ");
                    ITypeBinding argType = list.get(j).resolveTypeBinding();
                    if (objectVarargs && (argType == null
                            || !"java.lang.Object".equals(argType.getQualifiedName()))) {
                        //Java boxes each vararg element; C++ needs it explicit
                        includes.add("common.h");
                        code.note("argument boxed for Object varargs");
                        write("::j2cpp::boxArg(");
                        writeValue(list.get(j), element);
                        write(")");
                    }
                    else if (objectElem && argType != null && argType.isArray()) {
                        //runtime arrays are std::vector<T>*, not Object
                        write("reinterpret_cast<java::lang::Object*>(");
                        list.get(j).accept(this);
                        write(")");
                    }
                    else {
                        writeValue(list.get(j), element);
                    }
                }
                write("}");
            }
            else {
                writeValue(list.get(i), paramTypes != null && i < paramTypes.length ? paramTypes[i] : null);
            }
        }
    }

    @Override
    public boolean visit(ThisExpression node) {
        if (inLambdaBody && node.getQualifier() == null) {
            //the generated lambda struct keeps the enclosing instance here
            code.write(Config.parentName);
            return false;
        }
        if (node.getQualifier() == null) {
            code.write("this");
        }
        else {
            ITypeBinding qualifier = node.getQualifier().resolveTypeBinding();
            CExpression r = qualifiedRef(qualifier);
            if (r != null) {
                code.write(r.toString());
            }
            else {
                unsupported("qualified this", node);
                code.write("this");
            }
        }
        return false;
    }

    @Override
    public boolean visit(NumberLiteral node) {
        write(node.getToken());
        return false;
    }

    @Override
    public boolean visit(SuperFieldAccess node) {
        ITypeBinding qualifier = node.getQualifier() == null ? null : node.getQualifier().resolveTypeBinding();
        ITypeBinding on = qualifier == null ? binding : qualifier;
        ITypeBinding superBinding = on == null ? null : on.getSuperclass();
        if (superBinding == null) {
            Logger.log(this.binding, "super field access has no superclass: " + node);
        }
        CType superType = superBinding == null ? TypeHelper.getObjectType()
                : TypeVisitor.fromBinding(superBinding);
        if (qualifier != null) {
            CExpression ref = qualifiedRef(qualifier);
            if (ref == null) {
                unsupported("qualified super field access", node);
            }
            else {
                code.write("%s->", ref);
            }
        }
        code.write("%s::%s", superType, node.getName());
        return false;
    }

    @Override
    public boolean visit(InfixExpression node) {
        String op = node.getOperator().toString();
        if (op.equals("+")) {
            List<Expression> ops = new ArrayList<>();
            ops.add(node.getLeftOperand());
            ops.add(node.getRightOperand());
            ops.addAll((List<Expression>) node.extendedOperands());
            int firstStr = -1;
            for (int i = 0; i < ops.size(); i++) {
                if (isStr(ops.get(i))) {
                    firstStr = i;
                    break;
                }
            }
            //Java's + is left associative: operands before the first string are
            //added numerically, the rest is concatenation. Grouping matters for
            //a + b + "x" (the sum, not two concatenated digits).
            if (firstStr >= 0) {
                emitConcat(ops, firstStr);
                return false;
            }
        }
        if (node.getOperator().toString().equals(">>>")) {
            CType type = TypeVisitor.fromBinding(node.getLeftOperand().resolveTypeBinding());
            write("(%s)(", unsignedShiftType(type));
            acceptOperand(node.getLeftOperand());
            write(")>>");
            acceptOperand(node.getRightOperand());
            return false;
        }

        acceptOperand(node.getLeftOperand());
        write(op);
        acceptOperand(node.getRightOperand());
        if (node.hasExtendedOperands()) {
            for (Expression e : (List<Expression>) node.extendedOperands()) {
                write(op);
                acceptOperand(e);
            }
        }
        return false;
    }

    private void emitConcat(List<Expression> ops, int firstStr) {
        if (Config.useMappers) {
            includes.add("j2cpp_str.h");
            code.write("CppHelper::concat(");
            boolean first = true;
            if (firstStr > 1) {
                //sum the numeric prefix as one operand
                write("(");
                for (int i = 0; i < firstStr; i++) {
                    if (i > 0) write("+");
                    acceptOperand(ops.get(i));
                }
                write(")");
                first = false;
            }
            for (int i = firstStr > 1 ? firstStr : 0; i < ops.size(); i++) {
                if (!first) code.write(", ");
                first = false;
                if (i == 0) acceptOperand(ops.get(i));
                else ops.get(i).accept(this);
            }
            code.write(")");
        }
        else {
            //without mappers Java strings remain objects with a concat method
            if (firstStr > 0) {
                write("%s::valueOf(", TypeHelper.getStringType());
                for (int i = 0; i < firstStr; i++) {
                    if (i > 0) write("+");
                    acceptOperand(ops.get(i));
                }
                write(")");
            }
            else {
                writeReceiver(ops.get(0));
            }
            for (int i = Math.max(firstStr, 1); i < ops.size(); i++) {
                concatPart(ops.get(i));
            }
        }
    }

    boolean isStr(Expression e) {
        ITypeBinding type = e.resolveTypeBinding();
        return type != null && type.getQualifiedName().equals("java.lang.String");
    }

    //mapped constant fields (e.g. Math.PI) emit their literal value
    private boolean writeMappedField(IVariableBinding binding) {
        String value = Mapper.instance.mapFieldValue(binding);
        if (value == null) return false;
        write(value);
        return true;
    }

    //a new-expression receiver needs parentheses before -> or . in C++
    private void writeReceiver(Expression e) {
        boolean paren = e instanceof ClassInstanceCreation
                || (!Config.useMappers && e instanceof StringLiteral);
        if (paren) write("(");
        e.accept(this);
        if (paren) write(")");
    }

    private void concatPart(Expression e) {
        code.write("->concat(");
        if (isStr(e)) {
            e.accept(this);
        }
        else {
            code.write("%s::valueOf(", TypeHelper.getStringType());
            e.accept(this);
            code.write(")");
        }
        code.write(")");
    }

    @Override
    public boolean visit(PostfixExpression node) {
        node.getOperand().accept(this);
        write(node.getOperator().toString());
        return false;
    }

    @Override
    public boolean visit(PrefixExpression node) {
        write(node.getOperator().toString());
        node.getOperand().accept(this);
        return false;
    }

    //Java generics are invariant, so `o instanceof List<String>` would never
    //match in C++. A wildcard/raw parameterization means "any element type";
    //for the runtime collection families we test the non-template family tag
    //instead (Map -> MapTag, and so on).
    @Override
    public boolean visit(InstanceofExpression node) {
        ITypeBinding target = node.getRightOperand().resolveBinding();
        if (Config.useMappers && target != null && Mapper.instance.mapType(target).mapped
                && !"java.lang.Object".equals(target.getQualifiedName())) {
            unsupported("instanceof on a mapped type", node);
            write("false");
            return false;
        }
        String tag = Config.useMappers ? null : PatternHoister.familyTag(target);
        if (tag != null) {
            includes.add("jre/java/util/Collection.h");
            write("(dynamic_cast<%s>(", tag);
            node.getLeftOperand().accept(this);
            write(") != nullptr)");
            return false;
        }
        code.write("(dynamic_cast<%s>(", code.ptr(target));
        node.getLeftOperand().accept(this);
        code.write(") != nullptr)");
        return false;
    }

    //o instanceof T t -- the declaration is emitted by hoistPatterns(); here we
    //only test the hoisted pointer
    @Override
    public boolean visit(PatternInstanceofExpression node) {
        String cond = patterns.conds.get(node);
        if (cond != null) {
            write(cond);
            return false;
        }
        String name = patterns.decls.get(node);
        if (name != null) {
            write("%s != nullptr", name);
            return false;
        }
        if (!(node.getPattern() instanceof TypePattern)) {
            unsupported("record patterns", node);
            write("false");
            return false;
        }
        //a pattern outside an if/while condition cannot be hoisted; keep the
        //variable name stable and rely on the enclosing statement's preamble
        SingleVariableDeclaration var = PatternHoister.patternVariable(node);
        ITypeBinding type = var == null ? null : var.getType().resolveBinding();
        if (type == null) type = node.getRightOperand().getType().resolveBinding();
        if (var != null) {
            String varName = Mapper.instance.mapParamName(var.getName().getIdentifier());
            patterns.casts.put(varName, varName);
        }
        if (type == null) {
            Logger.log(this.binding, "pattern type is unresolved: " + node);
            write("false");
            return false;
        }
        write("(dynamic_cast<%s>(", code.ptr(type));
        node.getLeftOperand().accept(this);
        write(") != nullptr)");
        return false;
    }

    @Override
    public boolean visit(ArrayAccess node) {
        node.getArray().accept(this);
        write("->at(");
        node.getIndex().accept(this);
        write(")");
        return false;
    }

    @Override
    public boolean visit(ArrayCreation node) {
        includes.add("j2cpp_arr.h");
        int dims = node.getType().getDimensions();
        if (node.getInitializer() != null) {
            //ArrayInitializer knows the element type and emits from*/from2* etc.
            node.getInitializer().accept(this);
        }
        else {
            ITypeBinding elemType = node.getType().getElementType().resolveBinding();
            write("arrays::make%d<%s>(", dims, code.ptr(elemType));
            args(node.dimensions());
            //set missing dims to zero
            for (int i = node.dimensions().size(); i < dims; i++) {
                write(", 0");
            }
            write(")");
        }
        return false;
    }

    //{...}
    @Override
    public boolean visit(ArrayInitializer node) {
        //nested arrays only contribute their braced row; the outermost wrapper
        //supplies arrays::from/from2/... with the leaf element type
        boolean nested = node.getParent() instanceof ArrayInitializer;
        ITypeBinding type = node.resolveTypeBinding();
        int dims = type != null && type.isArray() ? type.getDimensions() : 1;
        if (!nested) {
            includes.add("j2cpp_arr.h");
            if (dims > 1) {
                ITypeBinding leaf = type;
                for (int i = 1; i < dims && leaf != null; i++) leaf = leaf.getElementType();
                write("arrays::from%d<%s>(", dims, code.ptr(leaf));
            }
            else if (type != null && type.isArray() && type.getElementType() != null) {
                //name the element type: a Java initializer may hold subclass
                //pointers ({new Diamond(...), ...} for a base[]), which C++
                //template argument deduction cannot unify
                ITypeBinding elem = type.getElementType();
                if (elem.getTypeArguments().length == 0) {
                    //a raw creation (new StatementAnalyzer[]{...}) erases the
                    //arguments; the declared field type keeps them
                    ASTNode owner = node.getParent();
                    if (owner instanceof ArrayCreation) owner = owner.getParent();
                    if (owner instanceof VariableDeclarationFragment) {
                        IVariableBinding var =
                                ((VariableDeclarationFragment) owner).resolveBinding();
                        if (var != null && var.getType().isArray()) {
                            ITypeBinding declared = var.getType().getElementType();
                            if (declared.getTypeArguments().length > 0) elem = declared;
                        }
                    }
                }
                write("arrays::from<%s>(", code.ptr(elem));
            }
            else {
                write("arrays::from(");
            }
        }
        ITypeBinding elemType = !nested && dims == 1 && type != null && type.isArray()
                ? type.getElementType() : null;
        write("{");
        for (Object o : node.expressions()) {
            if (o != node.expressions().get(0)) write(", ");
            Expression e = (Expression) o;
            ITypeBinding et = e.resolveTypeBinding();
            //Java allows Class<URL[]> where Class<?>[] is expected; C++ has no
            //conversion between instantiations, and Class only stores a name
            boolean cast = elemType != null && et != null && elemType.isParameterizedType()
                    && et.isParameterizedType()
                    && elemType.getErasure().getQualifiedName()
                            .equals(et.getErasure().getQualifiedName())
                    && !code.ptr(elemType).equals(code.ptr(et));
            //Java arrays are Object; our runtime arrays are std::vector<T>*,
            //so storing one in an Object* array needs an explicit cast
            boolean arrayToObject = !cast && elemType != null && et != null
                    && "java.lang.Object".equals(elemType.getQualifiedName())
                    && et.isArray();
            if (cast || arrayToObject) {
                write("reinterpret_cast<%s>(", code.ptr(elemType));
                e.accept(this);
                write(")");
            }
            else {
                e.accept(this);
            }
        }
        write("}");
        if (!nested) write(")");
        return false;
    }

    @Override
    public boolean visit(CastExpression node) {
        ITypeBinding type = node.getType().resolveBinding();
        Expression operand = node.getExpression();
        ITypeBinding from = operand.resolveTypeBinding();
        if (type == null) {
            //classpath unresolved cast: emit the operand and let the note explain
            Logger.logBinding(this.binding, node.toString());
            code.note("cast type unresolved");
            operand.accept(this);
            return false;
        }
        boolean fromMappedPrimitive = from != null && TypeVisitor.fromBinding(from).isPrim();
        if (Config.useMappers && !fromMappedPrimitive && TypeVisitor.fromBinding(type).isPrim()) {
            //Integer -> int: the boxed value lives in ::j2cpp::Box (or is already
            //a mapped primitive); emit an explicit unbox instead of a pointer cast
            includes.add("common.h");
            code.note("cast to boxed primitive unboxed via ::j2cpp::unbox");
            write("::j2cpp::unbox<%s>(", code.ptr(type));
            operand.accept(this);
            write(")");
            return false;
        }
        if (!Config.useMappers && node.resolveUnboxing() && from != null && !from.isPrimitive()) {
            //a wrapper cast immediately unboxed, e.g. (Integer)object + 1 or
            //int a = (Integer)o; in JRE mode the boxed value is the real wrapper
            //(java::lang::Integer), not j2cpp::Box, so cast to it and call the
            //unboxing method instead of ::j2cpp::unbox (which only sees Box<T>)
            String prim = unboxedName(type.getName());
            if (prim != null) {
                addLibInclude(type);
                code.note("cast to boxed primitive unboxed via wrapper ->" + prim + "Value()");
                write("dynamic_cast<%s>(", code.ptr(type));
                operand.accept(this);
                write(")->%sValue()", prim);
                return false;
            }
        }
        if (!Config.useMappers && type.isPrimitive() && from != null && !from.isPrimitive()) {
            //unboxing cast in stub mode: Integer* -> int. A Character unboxes to
            //char, so widening (int) needs the wrapper's own charValue()
            String fromPrim = unboxedName(from.getName());
            if (fromPrim != null && !fromPrim.equals(type.getName())) {
                write("(%s)(", type.getName());
                operand.accept(this);
                write("->%sValue())", fromPrim);
            }
            else {
                operand.accept(this);
                write("->%sValue()", type.getName());
            }
            return false;
        }
        if (operand instanceof NullLiteral) {
            write("(%s)nullptr", code.ptr(type));
            return false;
        }
        if (TypeHelper.canCast(node.getExpression(), from, type)) {
            //System.out.println("static "+clazz.getType());
            //static cast
            write("(%s)", code.ptr(type));
            node.getExpression().accept(this);
        }
        else {
            //System.out.println("dynamic " + clazz.getType());
            //dynamic e.g derived class to base class
            write("dynamic_cast<%s>(", code.ptr(type));
            node.getExpression().accept(this);
            write(")");
        }
        return false;
    }

    @Override
    public boolean visit(ParenthesizedExpression node) {
        write("(");
        node.getExpression().accept(this);
        write(")");
        return false;
    }

    @SuppressWarnings("unchecked")
    @Override
    public boolean visit(MethodInvocation node) {
        IMethodBinding binding = node.resolveMethodBinding();
        if (binding == null) {
            Logger.logBinding(this.binding, node.toString());
            if (node.getExpression() != null) {
                node.getExpression().accept(this);
                write(".");
            }
            write(Mapper.instance.mapMethodName(node.getName().getIdentifier()));
            write("(");
            args(node.arguments());
            write(")");
            return false;
        }
        List<String> mapped = mapped(node);
        if (mapped != null) {
            emit(node, mapped);
            return false;
        }
        if (!binding.getDeclaringClass().isFromSource() && Config.writeLibHeader) {
            StubGenerator.instance.addMethod(binding);
        }
        addLibInclude(binding.getDeclaringClass());
        //the result is dereferenced at the call site (x->f), so the return
        //type's header is needed even when the type is never named in this file
        addTypeInclude(binding.getReturnType());
        //Object::getClass() is declared in Object.h but defined out of line in
        //Class.h; a call site that never names Class otherwise would fail to
        //link, so pull the defining header in here
        if (!Config.useMappers && "getClass".equals(binding.getName())
                && "java.lang.Object".equals(binding.getDeclaringClass().getQualifiedName())) {
            includes.add(JreRuntime.headerPath("java.lang.Class"));
        }
        //likewise Object::toString() is defined at the bottom of String.h; the
        //generated common.h already includes it, but keep the call site
        //self-sufficient
        if (!Config.useMappers && "toString".equals(binding.getName())
                && binding.getParameterTypes().length == 0
                && "java.lang.Object".equals(binding.getDeclaringClass().getQualifiedName())) {
            includes.add(JreRuntime.headerPath("java.lang.String"));
        }
        ITypeBinding ret = binding.getReturnType();
        ITypeBinding org = binding.getMethodDeclaration().getReturnType();
        //a generic return is erased to Object* in our JRE; cast to the resolved
        //type when JDT substituted a concrete reference type. Skip when the type
        //variable is a C++ template param in scope (e.g. Map<K,V>.get returns V).
        boolean erasedGeneric = !org.equals(ret)
                && (org.isWildcardType() || org.isTypeVariable());
        boolean erasedCast = !Config.useMappers && erasedGeneric
                && (org.isWildcardType() || !isCppTemplateParam(org))
                && !ret.isPrimitive() && !ret.isTypeVariable() && !ret.isWildcardType()
                && !"void".equals(ret.getName());
        //stub covariant override collapsed to base type (e.g. ByteBuffer.array()
        //returns Object* in C++ stub but byte[] in Java)
        boolean stubCollapsed = false;
        if (!erasedCast && !Config.useMappers && !binding.getDeclaringClass().isFromSource()
                && !ret.isPrimitive() && !ret.isTypeVariable() && !ret.isWildcardType()
                && !"void".equals(ret.getName())) {
            CClass stubCc = ClassMap.sourceMap.get(binding.getDeclaringClass().getErasure());
            if (stubCc != null) {
                CMethod stubCm = findStubMethod(stubCc, binding);
                if (stubCm != null && stubCm.type != null
                        && "java.lang.Object".equals(stubCm.type.realName)
                        && !"java.lang.Object".equals(ret.getErasure().getQualifiedName())) {
                    stubCollapsed = true;
                }
            }
        }
        if (erasedGeneric) {
            code.note("generic return type resolved by template deduction/erasure");
        }
        boolean doCast = (erasedCast || stubCollapsed) && !suppressErasedCast;
        if (doCast) {
            if (stubCollapsed && ret.isArray()) write("(%s)(", code.ptr(ret));
            else write("dynamic_cast<%s>(", code.ptr(ret));
        }
        boolean isStatic = Modifier.isStatic(binding.getModifiers());
        if (node.getExpression() == null) {
            ITypeBinding onType = binding.getDeclaringClass();
            //CType type = TypeVisitor.fromBinding(onType, cla);
            if (isStatic) {
                //static method needs qualifier
                writeStaticDeclaringType(binding);
                write("::");
            }
            else if (inLambdaBody && lambdaParent != null && onType != null
                    && (lambdaParent.equals(onType) || lambdaParent.isSubTypeCompatible(onType))) {
                //implicit this call inside a generated lambda struct
                write("%s->", Config.parentName);
            }
            else if (this.binding != null && this.binding.getTypeParameters().length > 0
                    && !this.binding.equals(onType)) {
                //dependent base members are not found by unqualified lookup in C++ templates
                write("this->");
            }
            else if (!this.binding.equals(onType) && !this.binding.isSubTypeCompatible(onType)) {
                //method of an enclosing class: qualify through the parent reference
                CExpression ref = enclosingRef(this.binding, onType);
                if (ref != null) {
                    write("%s->", ref);
                }
            }
            else if (Config.qualifyBaseMethod && !this.binding.equals(onType) && this.binding.isSubTypeCompatible(onType) && !onType.isInterface()) {
                //qualify super method,not needed but more precise
                code.write(onType);
                write("::");
            }
            write(Mapper.instance.mapMethodName(node.getName().getIdentifier()));
            writeMethodTypeArgs(binding);
            write("(");
            args(node.arguments(), binding.getParameterTypes());
            write(")");
        }
        else {
            Expression scope = node.getExpression();
            if (isTypeExpression(scope) && isStatic) {
                writeStaticDeclaringType(binding);
                write("::");
            }
            else {
                //new Foo().bar() needs parentheses around the receiver in C++
                boolean paren = scope instanceof ClassInstanceCreation
                        || (!Config.useMappers && scope instanceof StringLiteral);
                if (paren) write("(");
                scope.accept(this);
                if (paren) write(")");
                if (catchName != null && catchName.equals(scope.toString())) {
                    write(".");
                }
                else if (isStatic) {
                    write("::");
                }
                else {
                    write("->");
                }
            }
            write(Mapper.instance.mapMethodName(node.getName().getIdentifier()));
            writeMethodTypeArgs(binding);
            write("(");
            args(node.arguments(), binding.getParameterTypes());
            write(")");
        }
        if (doCast) write(")");
        return false;
    }

    //C++ cannot infer template arguments from the return type, so emit the
    //arguments JDT inferred for generic calls such as Collections.emptyList()
    private void writeMethodTypeArgs(IMethodBinding binding) {
        if (Config.useMappers) return;
        ITypeBinding[] params = binding.getMethodDeclaration().getTypeParameters();
        ITypeBinding[] args = binding.getTypeArguments();
        if (params.length == 0 || params.length != args.length) return;
        //on a generic class the qualifier already carries the type arguments
        //(List<String*>::of()), so C++ needs no explicit method arguments here
        ITypeBinding decl = binding.getDeclaringClass();
        ITypeBinding declDecl = decl == null ? null : decl.getTypeDeclaration();
        if (declDecl != null && declDecl.getTypeParameters().length > 0) return;
        //C++ deduces template arguments from the parameters; only methods whose
        //type parameters never occur there (Collections.emptyList()) need them
        for (ITypeBinding param : binding.getMethodDeclaration().getParameterTypes()) {
            if (containsTypeVariable(param, params)) return;
        }
        for (ITypeBinding arg : args) {
            if (arg == null || arg.isWildcardType() || arg.isCapture()) return;
        }
        write("<");
        for (int i = 0; i < args.length; i++) {
            if (i > 0) write(", ");
            write(code.ptr(args[i]));
        }
        write(">");
    }

    private static boolean containsTypeVariable(ITypeBinding type, ITypeBinding[] vars) {
        if (type == null) return false;
        if (type.isTypeVariable()) {
            for (ITypeBinding var : vars) {
                if (var.getName().equals(type.getName())) return true;
            }
            return false;
        }
        if (type.isArray()) return containsTypeVariable(type.getElementType(), vars);
        if (type.isWildcardType() || type.isCapture()) {
            return containsTypeVariable(type.getBound(), vars);
        }
        if (type.isParameterizedType()) {
            for (ITypeBinding arg : type.getTypeArguments()) {
                if (containsTypeVariable(arg, vars)) return true;
            }
        }
        return false;
    }

    //static calls on a generic class need explicit template arguments in C++.
    //JDT often reports the raw declaring class, so prefer the parameterized
    //return type when the method returns the class itself
    //(Optional.of(String) -> Optional<String*>).
    private void writeStaticDeclaringType(IMethodBinding binding) {
        ITypeBinding decl = binding.getDeclaringClass();
        //calling a static member needs the declaring class to be complete
        addStaticOwnerInclude(decl);
        if (Config.useMappers || decl == null) {
            code.write(decl);
            return;
        }
        ITypeBinding[] classParams;
        if (decl.getTypeArguments().length > 0) {
            classParams = decl.getTypeArguments();
        }
        else if (decl.getTypeParameters().length > 0) {
            classParams = decl.getTypeParameters();
        }
        else {
            //raw declaring class: a factory method returning the same generic
            //type still carries the inferred arguments
            ITypeBinding ret = binding.getReturnType();
            if (ret != null && ret.getErasure().equals(decl.getErasure())
                    && ret.getTypeArguments().length > 0) {
                classParams = ret.getTypeArguments();
            }
            else {
                code.write(decl);
                return;
            }
        }
        ITypeBinding[] methodParams = binding.getMethodDeclaration().getTypeParameters();
        ITypeBinding[] methodArgs = binding.getTypeArguments();
        Map<String, ITypeBinding> inferred = new HashMap<>();
        if (methodParams.length > 0 && methodParams.length == methodArgs.length) {
            for (int i = 0; i < methodParams.length; i++) {
                inferred.put(methodParams[i].getName(), methodArgs[i]);
            }
        }
        StringBuilder out = new StringBuilder(code.str(decl.getErasure()));
        int genericStart = out.indexOf("<");
        if (genericStart >= 0) out.setLength(genericStart);
        out.append('<');
        for (int i = 0; i < classParams.length; i++) {
            ITypeBinding arg = classParams[i].isTypeVariable()
                    ? inferred.get(classParams[i].getName()) : classParams[i];
            if (arg == null) {
                //cannot map this parameter; keep the erased form
                code.write(decl);
                return;
            }
            if (i > 0) out.append(", ");
            out.append(code.ptr(arg));
        }
        out.append('>');
        write(out.toString());
    }

    //t1 -> t2 -> ... -> target
    //is target outer of t1
    CExpression enclosingRef(ITypeBinding t1, ITypeBinding target) {
        return enclosingRef(t1, target, lambdaBase());
    }

    private CExpression enclosingRef(ITypeBinding t1, ITypeBinding target, CExpression base) {
        ITypeBinding parent = t1.getDeclaringClass();
        if (parent == null) {
            return null;
        }
        if (parent.equals(target) || parent.isSubTypeCompatible(target)) {
            //the method may be declared by a base of the enclosing class
            //(TreeTranslator.translate called from a nested class of a
            //TreeTranslator subclass); C++ finds it through the parent edge
            //keep the plain "_parent_ref" rendering when the chain starts at this
            if (base instanceof CName && "this".equals(((CName) base).name)) {
                return new CName(Config.parentName);
            }
            return new CFieldAccess(base, new CName(Config.parentName), true);
        }
        CExpression ref = enclosingRef(parent, target, base);
        if (ref == null) {
            return null;
        }
        return new CFieldAccess(ref, new CName(Config.parentName), true);
    }

    @Override
    public boolean visit(SimpleName node) {
        IBinding binding = node.resolveBinding();
        CName name = new CName(node.getIdentifier());
        if (binding == null) {
            Logger.logBinding(this.binding, node.toString());
            write(name.toString());
            return false;
        }
        //a statically imported field used bare (UTF_8) declares itself in the
        //stub header only through this reference
        if (binding instanceof IVariableBinding && Config.writeLibHeader) {
            StubGenerator.instance.addField((IVariableBinding) binding);
        }
        if (binding.getKind() != IBinding.VARIABLE) {
            //type names can appear as expression qualifiers (e.g. Integer.MAX_VALUE)
            write(name.toString());
            return false;
        }
        boolean isStatic = Modifier.isStatic(binding.getModifiers());
        IVariableBinding variableBinding = (IVariableBinding) binding;
        ITypeBinding onType = variableBinding.getDeclaringClass();
        String captured = anonCaptures.get(captureKey(variableBinding));
        if (captured != null) {
            write(captured);
            return false;
        }
        if (compactComponents.contains(node.getIdentifier())) {
            write("_" + node.getIdentifier());
            return false;
        }
        if (recordComponents.contains(node.getIdentifier()) && !variableBinding.isParameter()) {
            write("_" + node.getIdentifier());
            return false;
        }
        if (patterns.casts.containsKey(node.getIdentifier())) {
            write(node.getIdentifier());
            return false;
        }
        if (variableBinding.isParameter()) {
            write(Mapper.instance.mapParamName(node.getIdentifier()).toString());
            return false;
        }

        if (variableBinding.isField()) {
            name = mapAccessedField(variableBinding, name.name);
            if (isStatic) {
                if (writeMappedField(variableBinding)) return false;
                boolean asMethod = Config.static_field_cofui
                        && Modifier.isFinal(binding.getModifiers())
                        && !variableBinding.getType().isPrimitive()
                        && !variableBinding.isEnumConstant()
                        && onType.isFromSource()
                        //interface fields are emitted inline (inline static), so
                        //they are plain fields, not construct-on-first-use accessors
                        && !onType.isInterface();
                addStaticOwnerInclude(onType);
                write("%s::%s%s", onType, name.toString(), asMethod ? "()" : "");
            }
            else if (inLambdaBody && lambdaParent != null && onType != null
                    && (lambdaParent.equals(onType) || lambdaParent.isSubTypeCompatible(onType))) {
                //inside a generated lambda struct the enclosing instance is _parent_ref
                write("%s->%s", Config.parentName, name.toString());
            }
            else {
                if (this.binding.equals(onType)) {
                    write(name.toString());
                    return false;
                }
                if (this.binding.isSubTypeCompatible(onType)) {
                    //super field?
                    write(name.toString());
                    return false;
                }
                CExpression ref = enclosingRef(this.binding, onType);
                if (ref != null) {
                    //the header that reads an outer field needs the outer type
                    //complete (inline field initializers run in the header)
                    addTypeInclude(onType);
                    write("%s->%s", ref, name.toString());
                    return false;
                }
                Logger.logBinding(this.binding, node.toString());
                write(name.toString());
            }
        }
        else {
            //access to catch variable
            String localName = Mapper.instance.mapParamName(node.getIdentifier());
            if (catchName != null && name.is(catchName) && !(node.getParent() instanceof ThrowStatement)) {
                if (node.getParent() instanceof VariableDeclarationFragment || node.getParent() instanceof Assignment || node.getParent() instanceof ClassInstanceCreation) {
                    write("(&%s)", localName);
                    return false;
                }
            }
            write(localName);
        }
        return false;
    }

    //qualified class,array.length,field access
    @Override
    public boolean visit(QualifiedName node) {
        IBinding binding = node.resolveBinding();
        ITypeBinding typeBinding = node.getQualifier().resolveTypeBinding();

        if ((binding instanceof IVariableBinding) && Config.writeLibHeader) {
            StubGenerator.instance.addField((IVariableBinding) binding);
            addLibInclude(((IVariableBinding) binding).getDeclaringClass());
        }
        if (binding == null || typeBinding == null) {
            Logger.logBinding(this.binding, node.toString());
            write(node.getFullyQualifiedName().replace(".", "::"));
            return false;
        }

        String name = node.getName().getIdentifier();

        if (typeBinding.isArray() && name.equals("length")) {
            //array.length
            node.getQualifier().accept(this);
            write("->size()");
            return false;
        }

        boolean isStatic = Modifier.isStatic(binding.getModifiers());

        if (isStatic) {
            IVariableBinding variableBinding = (IVariableBinding) binding;
            if (writeMappedField(variableBinding)) return false;
            CName mapped = mapAccessedField(variableBinding, name);
            if (Config.static_field_cofui && Modifier.isFinal(binding.getModifiers()) && !variableBinding.getType().isPrimitive()
                    && !variableBinding.isEnumConstant() && typeBinding.isFromSource()
                    //interface fields are inline static, i.e. plain fields
                    && !typeBinding.isInterface()) {
                //the construct-on-first-use accessor is a static member of the
                //declaring class, which must therefore be complete here
                addStaticOwnerInclude(typeBinding);
                write("%s::%s()", typeBinding, mapped);
                return false;
            }
            if (variableBinding.isField()) {
                //a Java constant variable is inlined by javac too; using the
                //literal avoids needing the declaring class's complete header
                if (Modifier.isFinal(binding.getModifiers()) && variableBinding.getType().isPrimitive()
                        && variableBinding.getConstantValue() != null) {
                    String lit = HeaderWriter.constLiteral(variableBinding.getConstantValue());
                    if (lit != null) {
                        write(lit);
                        return false;
                    }
                }
                addStaticOwnerInclude(typeBinding);
                write("%s::%s", typeBinding, mapped);
                return false;
            }
        }

        if (binding.getKind() == IBinding.VARIABLE) {
            IVariableBinding variableBinding = (IVariableBinding) binding;
            if (variableBinding.isField()) {
                CName mapped = mapAccessedField(variableBinding, name);
                node.getQualifier().accept(this);
                //a catch parameter is a C++ reference, so member access is '.'
                boolean catchRef = catchName != null
                        && catchName.equals(node.getQualifier().toString());
                write(catchRef ? ".%s" : "->%s", mapped);
                return false;
            }
            else if (variableBinding.isParameter()) {
                String mapped = Mapper.instance.mapParamName(name);
                write("%s", mapped);
            }
        }
        return false;
    }

}
