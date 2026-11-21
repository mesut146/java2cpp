package com.mesut.j2cpp.visitor;

import org.eclipse.jdt.core.dom.ASTVisitor;
import org.eclipse.jdt.core.dom.IMethodBinding;
import org.eclipse.jdt.core.dom.ITypeBinding;
import org.eclipse.jdt.core.dom.MethodInvocation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

public class Stats extends ASTVisitor {
    HashSet<String> types = new HashSet<>();
    Map<IMethodBinding, Integer> map = new TreeMap<>(get());

    Comparator<IMethodBinding> get() {
        //the same declaring class has many methods; the name and parameter types
        //must be part of the key or counts collapse into one entry
        return Comparator.comparing((IMethodBinding o) -> o.getDeclaringClass().getBinaryName())
                .thenComparing(IMethodBinding::getName)
                .thenComparing(o -> Arrays.toString(o.getParameterTypes()));
    }

    String printType(ITypeBinding type) {
        if (type.isArray()) {
            return printType(type.getElementType()) +
                    "[]".repeat(Math.max(0, type.getDimensions()));
        }
        return type.getErasure().getName();
    }

    public void write(Path destDir) throws IOException {
        Path file = destDir.resolve("stats.txt");
        StringBuilder sb = new StringBuilder();
        var byFreq =
                map.entrySet().stream().sorted(Map.Entry.comparingByValue()).collect(Collectors.toList());
        for (var e : byFreq) {
            var method = e.getKey().getMethodDeclaration();
            String params = Arrays.stream(method.getParameterTypes()).
                    map(this::printType).
                    collect(Collectors.joining(", "));
            var clazz = printType(method.getDeclaringClass());
            sb.append(String.format("%s.%s(%s) %s", clazz, method.getName(), params, e.getValue()));
            sb.append("\n");
        }
        Files.writeString(file, sb);
    }

    @Override
    public boolean visit(MethodInvocation node) {
        if (node.getExpression() != null) {
            var bind = node.resolveMethodBinding();
            if (bind != null && !bind.getDeclaringClass().isFromSource()) {
                map.put(bind, map.getOrDefault(bind, 0) + 1);
            }
        }
        //keep walking so calls used as arguments are counted too
        return true;
    }
}
