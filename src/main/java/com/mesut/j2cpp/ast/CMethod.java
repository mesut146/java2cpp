package com.mesut.j2cpp.ast;

import com.mesut.j2cpp.Config;
import com.mesut.j2cpp.cppast.stmt.CBlockStatement;
import com.mesut.j2cpp.JreRuntime;
import com.mesut.j2cpp.map.ClassMap;
import com.mesut.j2cpp.util.PrintHelper;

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
    public CClass parent;
    public CBlockStatement body;
    //explicit inline body for generated stubs (full text after the signature)
    public String inlineBody = null;

    private String baseInitializer() {
        if (parent == null || parent.superClass == null) return "";
        CClass base = ClassMap.sourceMap.get(parent.superClass);
        //a hand-written JRE base (Exception, RuntimeException, ...) is not in
        //the class map, so its real constructors are unknown here; forward our
        //arguments so the matching overload is selected. Object itself has no
        //such overload, so keep the default construction there.
        if (base == null || JreRuntime.isImplemented(parent.superClass.realName)) {
            boolean jreBase = JreRuntime.isImplemented(parent.superClass.realName);
            if (params.isEmpty() || (jreBase
                    && "java.lang.Object".equals(parent.superClass.realName))) {
                return "";
            }
            StringBuilder forwarded = new StringBuilder(" : ").append(parent.superClass).append("(");
            for (int i = 0; i < params.size(); i++) {
                if (i > 0) forwarded.append(", ");
                forwarded.append(params.get(i).name.name);
            }
            return forwarded.append(")").toString();
        }
        if (base == null) return "";
        CMethod baseCons = base.firstConstructor();
        if (baseCons == null) return "";
        //prefer a base constructor whose arity matches ours: Java stubs often
        //declare both a no-arg and (String) constructor, and picking the first
        //would silently drop a forwarded message argument
        if (baseCons.params.size() != params.size()) {
            for (CMethod candidate : base.methods) {
                if (candidate.isCons && candidate.params.size() == params.size()) {
                    baseCons = candidate;
                    break;
                }
            }
        }
        StringBuilder sb = new StringBuilder(" : ").append(parent.superClass).append("(");
        for (int i = 0; i < baseCons.params.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(i < params.size() ? params.get(i).name.name : "{}");
        }
        return sb.append(")").toString();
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

        if (isOverride) {
            sb.append(" override");
        }
        if (isPureVirtual && !isStatic()) {
            sb.append(" = 0;");
        }
        else if (parent != null && !parent.fromSource && template.isEmpty() && body == null) {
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
