package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.ast.JmmNodeImpl;
import pt.up.fe.comp.jmm.ast.PreorderJmmVisitor;

import java.util.HashMap;
import java.util.Map;
import static pt.up.fe.comp2025.ast.Kind.*;

public class ConstantPropagationVisitor extends PreorderJmmVisitor<Map<String, String>, Void> {

    @Override
    protected void buildVisitor() {
        addVisit(ASSIGN_STMT, this::visitAssignStmt);
        addVisit(VAR_REF_EXPR, this::visitVarRef);
        setDefaultVisit(this::defaultVisit);
    }

    private Void defaultVisit(JmmNode node, Map<String, String> consts) {
        for (var child : node.getChildren()) {
            visit(child, consts);
        }
        return null;
    }

    private Void visitAssignStmt(JmmNode node, Map<String, String> consts) {
        var target = node.get("name");
        var valueNode = node.getChild(0);

        // Only track constants: IntegerLiteral or BooleanLiteral
        if (valueNode.getKind().equals("IntegerLiteral") || valueNode.getKind().equals("BooleanLiteral")) {
            consts.put(target, valueNode.get("name"));
        } else {
            // Clear from map if assigned a non-constant
            consts.remove(target);
        }

        visit(valueNode, consts);
        return null;
    }

    private Void visitVarRef(JmmNode node, Map<String, String> consts) {
        var varName = node.get("name");
        if (consts.containsKey(varName)) {
            String value = consts.get(varName);
            String kind = node.getParent().getKind().equals("AssignStmt") ? "VarRefExpr" : "IntegerLiteral"; // default

            if (value.equals("true") || value.equals("false")) {
                kind = "BooleanLiteral";
            } else {
                try {
                    Integer.parseInt(value);
                    kind = "IntegerLiteral";
                } catch (NumberFormatException ignored) {}
            }

            JmmNode foldedNode = new JmmNodeImpl(java.util.List.of(kind));
            foldedNode.put("name", value);
            ((JmmNodeImpl) node).swap(foldedNode);
        }
        return null;
    }
}
