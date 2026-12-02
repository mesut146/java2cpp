package com.mesut.j2cpp.ast;

import com.mesut.j2cpp.Config;
import com.mesut.j2cpp.IncludeList;
import com.mesut.j2cpp.Logger;
import com.mesut.j2cpp.cppast.CStatement;
import com.mesut.j2cpp.map.ClassMap;
import com.mesut.j2cpp.map.Mapper;
import com.mesut.j2cpp.util.PrintHelper;
import com.mesut.j2cpp.util.TypeHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class CClass extends CStatement {

    public String name;
    public boolean isInterface = false;
    public boolean isStatic = false;
    public boolean isPublic = false;
    public boolean isAnonymous = false;
    public boolean isInner = false;
    public Namespace ns = new Namespace();
    public CType superClass;
    public List<CType> ifaces = new ArrayList<>();
    public Template template = new Template();
    public List<CField> fields = new ArrayList<>();
    public List<CMethod> methods = new ArrayList<>();
    public CClass parent;//outer
    public CHeader header;
    public List<CStatement> consStatements = new ArrayList<>();
    public boolean initialized = false;
    public boolean initMembers = false;
    public boolean fromSource = true;
    public IncludeList includes = new IncludeList();
    CType type;
    private boolean stubConstructorsReady = false;

    public CClass() {
        if (Config.baseClassObject) {
            superClass = TypeHelper.getObjectType();
        }
    }

    public CClass(CType type) {
        this();
        this.type = type;
        name = type.getName();
        ns = type.ns;
        fromSource = type.fromSource;
    }

    public String getHeaderPath() {
        return IncludeList.getHeaderPath(getType());
    }

    public void addMethod(CMethod cm) {
        cm.parent = this;
        methods.add(cm);
    }

    public void addField(CField cf) {
        cf.parent = this;
        fields.add(cf);
    }

    public CType getSuper() {
        return superClass;
    }

    public void setSuper(CType type) {
        if (type.equals(TypeHelper.getObjectType())) {
            //without mappers every class needs Object as its C++ base so Java
            //values can be passed where Object is expected
            if (Config.baseClassObject || !Config.useMappers) {
                superClass = type;
            }
        }
        else {
            superClass = type;
        }
    }

    public String forwardStr() {
        StringBuilder sb = new StringBuilder();
        if (template != null && !template.isEmpty()) {
            sb.append(template).append("\n");
        }
        sb.append("class ");
        sb.append(type.getName());
        sb.append(";");
        return sb.toString();
    }

    CMethod firstConstructor() {
        for (CMethod method : methods) {
            if (method.isCons) return method;
        }
        return null;
    }

    //stub hierarchies often declare only parameterized constructors; make sure
    //each class has a constructor forwarding the base constructor's arguments
    private void ensureStubConstructors() {
        if (stubConstructorsReady || fromSource || superClass == null) return;
        stubConstructorsReady = true;
        CClass base = ClassMap.sourceMap.get(superClass);
        if (base == null) return;
        base.ensureStubConstructors();
        CMethod baseCons = base.firstConstructor();
        if (baseCons == null) {
            //the base's constructors were not discovered from the classpath;
            //give it a default one so derived stubs have something to call
            baseCons = new CMethod();
            baseCons.isCons = true;
            baseCons.name = new CName(base.name);
            baseCons.setPublic(true);
            base.addMethod(baseCons);
        }
        if (firstConstructor() != null) return;
        CMethod cons = new CMethod();
        cons.isCons = true;
        cons.name = new CName(name);
        cons.setPublic(true);
        for (CParameter param : baseCons.params) {
            cons.addParam(new CParameter(param.type, param.name));
        }
        addMethod(cons);
    }

    @Override
    public String toString() {
        ensureStubConstructors();
        StringBuilder sb = new StringBuilder();
        printDecl(sb);
        sb.append("{\n");
        up();
        sb.append(getIndent()).append("public:\n");
        sb.append(getIndent()).append("virtual ~").append(name).append("() = default;\n");
        printUsingDecls(sb);
        printObjectMethods(sb);
        printFields(sb);
        printMethods(sb);
        sb.append("};//class ").append(name);
        return sb.toString();
    }

    //a derived declaration hides all base overloads with the same name in C++;
    //stub classes only declare a subset of methods, so bring base overloads in
    private void printUsingDecls(StringBuilder sb) {
        if (fromSource || superClass == null) return;
        //JRE bases are hand-written; their C++ surface may differ from the JDK
        if (com.mesut.j2cpp.JreRuntime.isImplemented(superClass.realName)) return;
        java.util.Set<String> declared = new java.util.HashSet<>();
        for (CMethod m : methods) {
            if (m.isCons || m.name == null) continue;
            declared.add(m.name.name);
        }
        if (declared.isEmpty()) return;
        //only pull from the superclass chain; interfaces may name methods the
        //superclass stub does not declare, and a wrong using breaks compilation
        java.util.Set<String> baseNames = new java.util.HashSet<>();
        collectBaseMethodNames(superClass, baseNames);
        String ind = getIndent();
        for (String n : declared) {
            if (baseNames.contains(n)) {
                sb.append(ind).append("using ").append(superClass.toString())
                        .append("::").append(n).append(";\n");
            }
        }
    }

    private void collectBaseMethodNames(CType baseType, java.util.Set<String> out) {
        if (baseType == null || baseType.mapped) return;
        if (com.mesut.j2cpp.JreRuntime.isImplemented(baseType.realName)) return;
        CClass base = ClassMap.sourceMap.get(baseType);
        if (base == null) return;
        for (CMethod m : base.methods) {
            if (m.isCons || m.name == null) continue;
            out.add(m.name.name);
        }
        if (base.superClass != null) collectBaseMethodNames(base.superClass, out);
        for (CType iface : base.ifaces) collectBaseMethodNames(iface, out);
    }

    //java.lang.Object declares the three methods Java synthesizes/inherits everywhere.
    //Emitting them as virtual on the stub lets generated subclasses override them and
    //allows calls through Object* to dispatch to the concrete implementation.
    private void printObjectMethods(StringBuilder sb) {
        if (type == null || !"java.lang.Object".equals(type.realName)) return;
        String ind = getIndent();

        CType str = Mapper.instance.mapType(TypeHelper.getStringType(), this);
        CType strPtr = str.copy();
        strPtr.setPointer(Config.ptr_method);
        strPtr.scope = scope;
        String toStringRet = strPtr.toString();
        String toStringBody = Config.useMappers
                ? "return new std::string(\"java.lang.Object\");"
                : "return nullptr;";

        //JDT may have added copies of these when walking up from an overriding method.
        //Drop them and emit controlled declarations with real default bodies.
        methods.removeIf(m -> m.name != null
                && (m.name.is("toString") || m.name.is("equals") || m.name.is("hashCode")));

        sb.append(ind).append("virtual ").append(toStringRet)
                .append(" toString() { ").append(toStringBody).append(" }\n");
        sb.append(ind).append("virtual bool equals(Object* o) { return this == o; }\n");
        sb.append(ind).append("virtual int hashCode() { return 0; }\n");
        //note: the lib/java/lang/Object.h stub file itself is written by
        //JreRuntime.ensureObjectHeader, which also adds the j2cpp_monitor
        //member; this branch only covers in-memory printing of the class
    }

    public void printDecl(StringBuilder sb) {
        getScope(template);
        if (isInterface) {
            sb.append("/*interface*/\n");
        }
        if (!template.isEmpty()) {
            sb.append("\n").append(template).append("\n");
        }
        //class decl
        sb.append("class ").append(name);
        printBase(sb);
    }

    void printBase(StringBuilder sb) {
        List<CType> all = new ArrayList<>();
        if (superClass != null) {
            all.add(superClass);
        }
        all.addAll(ifaces);
        int size = all.size();
        all = all.stream().filter(t -> !t.mapped).collect(Collectors.toList());
        if (all.size() != size) {
            Logger.warn(getType() + "these base types mapped and not printed -> " + all.stream().filter(t -> t.mapped).collect(Collectors.toList()));
        }
        //everything after the leading superclass slot is an interface edge
        int superCount = superClass != null && !superClass.mapped ? 1 : 0;
        if (!all.isEmpty()) {
            getScope(all);
            sb.append(": ");
            for (int i = 0; i < all.size(); i++) {
                sb.append("public ");
                //JRE mode: an interface edge has to be virtual, otherwise two
                //paths reaching the same interface (a superclass and a directly
                //listed one) create a duplicate subobject with no unique final
                //overrider. Mapper mode keeps the plain stub edge.
                if (!Config.useMappers && i >= superCount) {
                    sb.append("virtual ");
                }
                //JRE mode: a stub that extends Object must reach it virtually,
                //otherwise a class mixing it with a generated interface (whose
                //own Object edge is virtual) has two Object subobjects and an
                //ambiguous Object base. Mapper mode keeps the plain stub edge.
                if (!Config.useMappers && "java.lang.Object".equals(all.get(i).realName)) {
                    sb.append("virtual ");
                }
                sb.append(all.get(i));
                if (i < all.size() - 1) {
                    sb.append(", ");
                }
            }
        }
        else {
            sb.append("\n");
        }
    }

    private void printMethods(StringBuilder sb) {
        if (!methods.isEmpty()) {
            sb.append("//methods\n");
            if (Config.methods_public) {
                printMethods(methods, "public:", sb);
            }
            else {
                List<CMethod> public_methods = methods.stream().filter(CMethod::isPublic).collect(Collectors.toList());
                List<CMethod> priv_methods = methods.stream().filter(CMethod::isPrivate).collect(Collectors.toList());
                printMethods(public_methods, "public:", sb);
                printMethods(priv_methods, "private:", sb);
            }
            sb.append("\n");
        }
    }

    private void printMethods(List<CMethod> list, String modifier, StringBuilder sb) {
        if (!list.isEmpty()) {
            getScope(list);
            sb.append(modifier).append("\n");
            for (CMethod cm : list) {
                sb.append(PrintHelper.body(cm.toString(), getIndent())).append("\n");
            }
        }
    }

    private void printFields(StringBuilder sb) {
        if (!fields.isEmpty()) {
            sb.append("//fields\n");
            if (Config.fields_public) {
                printFields(fields, "public:", sb);
            }
            else {
                List<CField> public_fields = fields.stream().filter(CField::isPublic).collect(Collectors.toList());
                List<CField> priv_fields = fields.stream().filter(CField::isPrivate).collect(Collectors.toList());
                printFields(public_fields, "public:", sb);
                printFields(priv_fields, "private:", sb);
            }

            sb.append("\n");
        }
    }

    private void printFields(List<CField> list, String modifier, StringBuilder sb) {
        if (list.size() > 0) {
            getScope(list);
            sb.append(modifier).append("\n");
            for (CField cf : list) {
                sb.append(getIndent()).append(cf).append("\n");
            }
        }
    }

    public CType getType() {
        if (type == null) {
            if (ns.isEmpty()) {
                type = new CType(name);
            }
            else {
                type = new CType(ns.getAll() + "::" + name);
            }
            type.scope = header;//?
        }
        return type;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        CClass other = (CClass) o;
        return getType().equals(other.getType());
    }

    @Override
    public int hashCode() {
        return getType().hashCode();
    }
}
