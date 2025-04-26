package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.AJmmVisitor;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.ast.PreorderJmmVisitor;
import pt.up.fe.comp2025.ast.TypeUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static pt.up.fe.comp2025.ast.Kind.*;

public class ConstantPropagationVisitor extends PreorderJmmVisitor<Map<String, Object>, Void> {
    @Override
    protected void buildVisitor() {
        addVisit(ASSIGN_STMT, this::handleAssignment);
        addVisit(VAR_REF_EXPR, this::handleVarRef);
        addVisit(BINARY_EXPR, this::handleBinaryExpr);
        addVisit(WHILE_STMT, this::handleWhileStmt);
        setDefaultVisit(this::defaultVisit);
    }

    private Void defaultVisit(JmmNode node, Map<String, Object> constants) {
        for (var child : node.getChildren()) {
            visit(child, constants);
        }
        return null;
    }

    private Void handleAssignment(JmmNode node, Map<String, Object> constants) {
        // Check if the node has at least two children
        if (node.getNumChildren() < 2) {
            return null;
        }

        // Check if the first child has a name attribute
        if (!node.getChild(0).hasAttribute("name")) {
            return null;
        }

        String varName = node.getChild(0).get("name");
        JmmNode rhs = node.getChild(1);

        if (isConstant(rhs)) {
            constants.put(varName, getConstantValue(rhs));
        }
        return null;
    }

    private Void handleVarRef(JmmNode node, Map<String, Object> constants) {
        String varName = node.get("name");
        if (constants.containsKey(varName)) {
            replaceNodeWithLiteral(node, constants.get(varName));
        }
        return null;
    }

    private Void handleBinaryExpr(JmmNode node, Map<String, Object> constants) {
        // Visit the left and right operands to propagate constants
        visit(node.getChild(0), constants);
        visit(node.getChild(1), constants);

        // Check if both operands are now constants (after propagation)
        if (isConstant(node.getChild(0)) && isConstant(node.getChild(1))) {
            // If both operands are constants, we could perform constant folding here
            // But that's handled by the ConstantFoldingVisitor
        }

        return null;
    }

    private Void handleWhileStmt(JmmNode node, Map<String, Object> constants) {
        // Visit the condition to propagate constants
        visit(node.getChild(0), constants);

        // Visit the body to propagate constants
        visit(node.getChild(1), constants);

        return null;
    }

    private boolean isConstant(JmmNode node) {
        return node.getKind().equals(INTEGER_LITERAL.toString());
    }

    private Object getConstantValue(JmmNode node) {
        if (node.getKind().equals(INTEGER_LITERAL.toString())) {
            return Integer.parseInt(node.get("value"));
        }
        return null;
    }

    private void replaceNodeWithLiteral(JmmNode node, Object value) {
        // Modify the existing node to be a literal
        if (value instanceof Integer) {
            // Change the kind of the node to INTEGER_LITERAL
            node.put("kind", INTEGER_LITERAL.toString());
            // Set the value attribute
            node.put("value", value.toString());
            // Remove any children if present
            node.getChildren().clear();
        } else if (value instanceof Boolean) {
            // Change the kind of the node to BOOLEAN_LITERAL
            node.put("kind", BOOLEAN_LITERAL.toString());
            // Set the value attribute
            node.put("value", value.toString());
            // Remove any children if present
            node.getChildren().clear();
        }
    }
}
