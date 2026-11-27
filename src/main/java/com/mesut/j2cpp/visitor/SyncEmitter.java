package com.mesut.j2cpp.visitor;

import com.mesut.j2cpp.Config;
import com.mesut.j2cpp.Logger;
import org.eclipse.jdt.core.dom.IMethodBinding;
import org.eclipse.jdt.core.dom.Modifier;
import org.eclipse.jdt.core.dom.SynchronizedStatement;
import org.eclipse.jdt.core.dom.ITypeBinding;

/**
 * Lowers Java's synchronized to the object's intrinsic monitor: every Object
 * root carries a reentrant std::recursive_mutex j2cpp_monitor. A synchronized
 * block evaluates the monitor expression once and locks it for the body; a
 * synchronized instance method locks this; a synchronized static method locks
 * a per-method static mutex (the JVM locks the Class object - a documented
 * deviation). Arrays and mapped types carry no monitor and fall back to a
 * comment plus log entry. Extracted from SourceVisitor; output must stay
 * byte-identical.
 */
final class SyncEmitter {

    private final SourceVisitor sv;

    private int cnt;
    //-1 = no synchronized method body open, 0 = instance, 1 = static
    private int pending = -1;

    SyncEmitter(SourceVisitor sv) {
        this.sv = sv;
    }

    /** Called from visit(MethodDeclaration) when the method is synchronized. */
    void beginMethod(IMethodBinding b) {
        //a synchronized method locks its monitor for the whole body;
        //visit(Block) emits the guard as the first line of the method body
        pending = Modifier.isStatic(b.getModifiers()) ? 1 : 0;
        sv.includes.add("<mutex>");
    }

    /** Called from visit(MethodDeclaration) after the body was accepted. */
    void endMethod() {
        pending = -1;
    }

    /** Called from visit(Block) right after the opening brace. */
    void emitBodyLock() {
        if (pending < 0) return;
        //synchronized method: lock this->j2cpp_monitor, or a per-method
        //static mutex for static methods (the JVM would lock the Class)
        int sn = cnt++;
        if (pending == 0) {
            sv.code.line("std::lock_guard<std::recursive_mutex> _j2cpp_lock%d(this->j2cpp_monitor);", sn);
        }
        else {
            sv.code.line("static std::recursive_mutex _j2cpp_smon%d;", sn);
            sv.code.line("std::lock_guard<std::recursive_mutex> _j2cpp_lock%d(_j2cpp_smon%d);", sn, sn);
        }
        pending = -1;
    }

    /** Body of visit(SynchronizedStatement). */
    void emitStatement(SynchronizedStatement node) {
        ITypeBinding exprType = node.getExpression().resolveTypeBinding();
        //arrays are std::vector in the runtime and mapped jre types (mapper
        //mode String/boxed values) are C++ values: neither carries a monitor,
        //so only source-class monitors can be locked
        boolean canLock = exprType == null || (!exprType.isArray()
                && (!Config.useMappers || exprType.isFromSource()));
        if (!canLock) {
            Logger.log(sv.binding, "synchronized on " + exprType + " has no monitor, lowered to a comment: " + node);
            sv.code.line("/* synchronized ");
            node.getExpression().accept(sv);
            sv.code.write(" */");
            node.getBody().accept(sv);
            return;
        }
        //Java evaluates the monitor expression once, then locks the object's
        //reentrant intrinsic monitor for the duration of the body
        sv.includes.add("<mutex>");
        int n = cnt++;
        sv.code.line("{");
        sv.code.up();
        sv.code.line("auto* _j2cpp_mon%d = ", n);
        node.getExpression().accept(sv);
        sv.code.write(";");
        sv.code.line("std::lock_guard<std::recursive_mutex> _j2cpp_lock%d(_j2cpp_mon%d->j2cpp_monitor);", n, n);
        node.getBody().accept(sv);
        sv.code.down();
        sv.code.line("}");
    }
}
