package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.ast.JmmNodeImpl;
import pt.up.fe.comp.jmm.ast.PreorderJmmVisitor;

import static pt.up.fe.comp2025.ast.Kind.*;

public class ConstantFoldingVisitor extends PreorderJmmVisitor<Void, Void> {
    private boolean modified;

    public ConstantFoldingVisitor() {
        this.modified = false;
    }

    @Override
    protected void buildVisitor() {
        addVisit("BinaryExpr", this::processBinaryExpression);
        setDefaultVisit(this::defaultVisit);
    }

    private Void defaultVisit(JmmNode node, Void context) {
        for (var child : node.getChildren()) {
            visit(child, context);
        }
        return null;
    }

    private Void processBinaryExpression(JmmNode node, Void context) {
        // First, visit children to fold any nested expressions
        visit(node.getChild(0), context);
        visit(node.getChild(1), context);

        JmmNode lhs = node.getChild(0);
        JmmNode rhs = node.getChild(1);

        if (isConstant(lhs) && isConstant(rhs)) {
            Object result = evaluateOperation(
                    getConstantValue(lhs),
                    getConstantValue(rhs),
                    node.get("op")
            );

            if (result != null) {
                replaceWithLiteral(node, result);
                modified = true;
            }
        }
        return null;
    }

    private boolean isConstant(JmmNode node) {
        return node.getKind().equals("IntegerLiteral") ||
                node.getKind().equals("BooleanLiteral");
    }

    private Object getConstantValue(JmmNode node) {
        switch (node.getKind()) {
            case "IntegerLiteral":
                // IntegerLiteral nodes have a 'name' attribute, not a 'value' attribute
                return Integer.parseInt(node.get("name"));
            case "BooleanLiteral":
                // BooleanLiteral nodes have a 'name' attribute, not a 'value' attribute
                return Boolean.parseBoolean(node.get("name"));
            default:
                return null;
        }
    }

    private Object evaluateOperation(Object left, Object right, String operator) {
        if (left instanceof Integer && right instanceof Integer) {
            return handleIntegerOperation((Integer) left, (Integer) right, operator);
        }
        if (left instanceof Boolean && right instanceof Boolean) {
            return handleBooleanOperation((Boolean) left, (Boolean) right, operator);
        }
        return null;
    }

    private Integer handleIntegerOperation(int left, int right, String operator) {
        switch (operator) {
            case "+": return left + right;
            case "-": return left - right;
            case "*": return left * right;
            case "/": return left / right;
            case "<": return left < right ? 1 : 0;
            case ">": return left > right ? 1 : 0;
            default: return null;
        }
    }

    private Boolean handleBooleanOperation(boolean left, boolean right, String operator) {
        switch (operator) {
            case "&&": return left && right;
            case "||": return left || right;
            default: return null;
        }
    }

    private void replaceWithLiteral(JmmNode node, Object value) {
        // Instead of creating a new node, modify the existing one
        String kind = value instanceof Integer ? "IntegerLiteral" : "BooleanLiteral";

        // Change the kind of the node
        node.put("kind", kind);

        // Set the value
        node.put("value", value.toString());

        // Remove any children if present
        node.getChildren().clear();
    }

    public boolean wasModified() {
        return modified;
    }
}
