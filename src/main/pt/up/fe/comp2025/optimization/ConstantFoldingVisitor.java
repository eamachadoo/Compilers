package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.ast.JmmNodeImpl;
import pt.up.fe.comp.jmm.ast.PreorderJmmVisitor;

import static pt.up.fe.comp2025.ast.Kind.*;

public class ConstantFoldingVisitor extends PreorderJmmVisitor<Void, Void> {
    @Override
    protected void buildVisitor() {
        setDefaultVisit(this::defaultVisit);
    }

    private Void defaultVisit(JmmNode node, Void context) {
        for (var child : node.getChildren()) {
            visit(child, context);
        }
        return null;
    }
}
