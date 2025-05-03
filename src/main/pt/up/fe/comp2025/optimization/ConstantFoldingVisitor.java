package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.ast.JmmNodeImpl;
import pt.up.fe.comp.jmm.ast.PreorderJmmVisitor;

import java.util.List;

public class ConstantFoldingVisitor extends PreorderJmmVisitor<Void, Void> {

    @Override
    protected void buildVisitor() {
        addVisit("BinaryExpr", this::visitBinaryExpr);
        addVisit("AssignStmt", this::defaultVisit);
        addVisit("ReturnStmt", this::defaultVisit);
        addVisit("VarRefExpr", this::defaultVisit);
        setDefaultVisit(this::defaultVisit);
    }

    private Void defaultVisit(JmmNode node, Void context) {
        for (var child : node.getChildren()) {
            visit(child, context);
        }
        return null;
    }

    private Void visitBinaryExpr(JmmNode node, Void context) {
        var op = node.get("op");
        var lhs = node.getChild(0);
        var rhs = node.getChild(1);

        System.out.printf("[FOLD] Visiting BinaryExpr '%s', children: %s, %s%n", op, lhs.getKind(), rhs.getKind());

        // Visit children first to allow inner folding
        visit(lhs, context);
        visit(rhs, context);

        if (isLiteral(lhs) && isLiteral(rhs)) {
            try {
                var foldedNode = tryFold(op, lhs, rhs);
                if (foldedNode != null) {
                    System.out.printf("[FOLD] Folding %s %s %s => %s%n",
                            lhs.get("name"), op, rhs.get("name"), foldedNode.get("name"));
                    node.replace(foldedNode);
                }
            } catch (NumberFormatException e) {
                System.out.println("[FOLD] Error: could not parse literals for folding.");
            }
        } else {
            System.out.printf("[FOLD] Cannot fold: %s %s %s%n",
                    lhs.getKind(), op, rhs.getKind());
        }

        return null;
    }

    private boolean isLiteral(JmmNode node) {
        return node.getKind().equals("IntegerLiteral") || node.getKind().equals("BooleanLiteral");
    }

    private int parseLiteral(JmmNode node) {
        return Integer.parseInt(node.get("name"));
    }

    private JmmNode tryFold(String op, JmmNode lhs, JmmNode rhs) {
        if (lhs.getKind().equals("BooleanLiteral") || rhs.getKind().equals("BooleanLiteral")) {
            boolean leftVal = Boolean.parseBoolean(lhs.get("name"));
            boolean rightVal = Boolean.parseBoolean(rhs.get("name"));

            return switch (op) {
                case "&&" -> makeBoolLiteral(leftVal && rightVal);
                case "||" -> makeBoolLiteral(leftVal || rightVal);
                case "==" -> makeBoolLiteral(leftVal == rightVal);
                case "!=" -> makeBoolLiteral(leftVal != rightVal);
                default -> null;
            };
        }

        int leftVal = parseLiteral(lhs);
        int rightVal = parseLiteral(rhs);

        return switch (op) {
            case "+" -> makeIntLiteral(leftVal + rightVal);
            case "-" -> makeIntLiteral(leftVal - rightVal);
            case "*" -> makeIntLiteral(leftVal * rightVal);
            case "/" -> makeIntLiteral(rightVal != 0 ? leftVal / rightVal : leftVal); // avoid division by 0
            case "<" -> makeBoolLiteral(leftVal < rightVal);
            case ">" -> makeBoolLiteral(leftVal > rightVal);
            case "==" -> makeBoolLiteral(leftVal == rightVal);
            case "!=" -> makeBoolLiteral(leftVal != rightVal);
            default -> null;
        };
    }

    public JmmNode tryFoldPublic(String op, JmmNode lhs, JmmNode rhs) {
        return tryFold(op, lhs, rhs);
    }

    private JmmNode makeIntLiteral(int value) {
        var node = new JmmNodeImpl(List.of("IntegerLiteral"));
        node.put("name", String.valueOf(value));
        return node;
    }

    private JmmNode makeBoolLiteral(boolean value) {
        var node = new JmmNodeImpl(List.of("BooleanLiteral"));
        node.put("name", Boolean.toString(value));
        return node;
    }
}
