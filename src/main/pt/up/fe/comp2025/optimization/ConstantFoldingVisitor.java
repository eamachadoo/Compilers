package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.ast.JmmNodeImpl;
import pt.up.fe.comp.jmm.ast.PreorderJmmVisitor;

import static pt.up.fe.comp2025.ast.Kind.BINARY_EXPR;

public class ConstantFoldingVisitor extends PreorderJmmVisitor<Void, Void> {

    @Override
    protected void buildVisitor() {
        addVisit(BINARY_EXPR, this::visitBinaryExpr);
        setDefaultVisit(this::defaultVisit);
    }

    private Void defaultVisit(JmmNode node, Void context) {
        for (var child : node.getChildren()) {
            visit(child, context);
        }
        return null;
    }

    private Void visitBinaryExpr(JmmNode node, Void context) {
        JmmNode left = node.getChild(0);
        JmmNode right = node.getChild(1);
        String op = node.get("op");

        if (left.getKind().equals("IntegerLiteral") && right.getKind().equals("IntegerLiteral")) {
            int lhs = Integer.parseInt(left.get("name"));
            int rhs = Integer.parseInt(right.get("name"));

            switch (op) {
                case "+", "-", "*", "/" -> {
                    int result;
                    switch (op) {
                        case "+" -> result = lhs + rhs;
                        case "-" -> result = lhs - rhs;
                        case "*" -> result = lhs * rhs;
                        case "/" -> {
                            if (rhs == 0) return null; // prevent division by zero
                            result = lhs / rhs;
                        }
                        default -> throw new RuntimeException("Unexpected operator: " + op);
                    }

                    JmmNode foldedNode = new JmmNodeImpl(java.util.List.of("IntegerLiteral"));
                    foldedNode.put("name", String.valueOf(result));
                    replaceWith(node, foldedNode);
                    return null;
                }

                case "<", "<=", ">", ">=", "==", "!=" -> {
                    boolean result;
                    switch (op) {
                        case "<" -> result = lhs < rhs;
                        case "<=" -> result = lhs <= rhs;
                        case ">" -> result = lhs > rhs;
                        case ">=" -> result = lhs >= rhs;
                        case "==" -> result = lhs == rhs;
                        case "!=" -> result = lhs != rhs;
                        default -> throw new RuntimeException("Unexpected operator: " + op);
                    }

                    JmmNode foldedNode = new JmmNodeImpl(java.util.List.of("BooleanLiteral"));
                    foldedNode.put("name", result ? "true" : "false");
                    replaceWith(node, foldedNode);
                    return null;
                }
            }
        }

        return null;
    }

    private void replaceWith(JmmNode node, JmmNode foldedNode) {
        while (!node.getChildren().isEmpty()) {
            node.removeChild(0);
        }
        ((JmmNodeImpl) node).swap(foldedNode);
    }
}
