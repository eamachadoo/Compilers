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
        // Since we can't directly modify the node structure, we'll use a workaround
        // We'll create a new node with the literal value and use node.replace
        // This is a placeholder implementation that might need to be adjusted
        // based on the actual JmmNode API

        if (value instanceof Integer) {
            // For now, just log that we would replace the node
            System.out.println("Would replace node " + node + " with integer literal " + value);

            // In a real implementation, we would do something like:
            // JmmNode literalNode = createIntegerLiteral((Integer) value);
            // node.replace(literalNode);
        } else if (value instanceof Boolean) {
            // Handle boolean literals if needed
            System.out.println("Would replace node " + node + " with boolean literal " + value);
        }
    }
}
