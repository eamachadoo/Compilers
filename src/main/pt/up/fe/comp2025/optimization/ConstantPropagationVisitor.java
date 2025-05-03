package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.ast.JmmNodeImpl;
import pt.up.fe.comp.jmm.ast.PreorderJmmVisitor;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import static pt.up.fe.comp2025.ast.Kind.*;

public class ConstantPropagationVisitor extends PreorderJmmVisitor<Map<String, String>, Boolean> {

    private boolean changed;

    public boolean apply(JmmNode root) {
        boolean changedInPass;
        do {
            changedInPass = false;
            changed = false;
            visit(root, new HashMap<>());
            changedInPass = changed;
        } while (changedInPass);
        return changed;
    }

    @Override
    protected void buildVisitor() {
        addVisit(ASSIGN_STMT, this::visitAssignStmt);
        addVisit("BinaryExpr", this::visitBinaryExpr);
        addVisit(VAR_REF_EXPR, this::visitVarRef);
        addVisit("WhileStmt", this::visitWhileStmt);
        setDefaultVisit(this::defaultVisit);
    }

    private Boolean defaultVisit(JmmNode node, Map<String, String> consts) {
        for (var child : node.getChildren()) {
            visit(child, consts);
        }
        return false;
    }

    private Boolean visitBinaryExpr(JmmNode node, Map<String, String> consts) {
        for (int i = 0; i < node.getNumChildren(); i++) {
            JmmNode child = node.getChild(i);

            visit(child, consts);

            if (child.getKind().equals("VarRefExpr")) {
                String varName = child.get("name");
                if (consts.containsKey(varName)) {
                    String value = consts.get(varName);
                    String kind = value.equals("true") || value.equals("false") ? "BooleanLiteral" : "IntegerLiteral";

                    JmmNodeImpl literal = new JmmNodeImpl(java.util.List.of(kind));
                    literal.put("name", value);

                    node.setChild(literal, i);
                    changed = true;

                    System.out.printf("[PROP] Replaced VarRef '%s' with literal %s in BinaryExpr%n", varName, value);
                }
            }

        }
        return false;
    }


    private Boolean visitAssignStmt(JmmNode node, Map<String, String> consts) {
        String name = node.get("name");
        JmmNode rhs = node.getChild(0);

        visit(rhs, consts); // apply constant propagation recursively

        if (rhs.getKind().equals("IntegerLiteral") || rhs.getKind().equals("BooleanLiteral")) {
            consts.put(name, rhs.get("name"));
            System.out.printf("[PROP] Assigned constant '%s' = %s%n", name, rhs.get("name"));
        } else if (rhs.getKind().equals("BinaryExpr")) {
            // Check if both children were replaced with literals
            JmmNode lhs = rhs.getChild(0);
            JmmNode rhsChild = rhs.getChild(1);
            if ((lhs.getKind().equals("IntegerLiteral") || lhs.getKind().equals("BooleanLiteral")) &&
                    (rhsChild.getKind().equals("IntegerLiteral") || rhsChild.getKind().equals("BooleanLiteral"))) {
                // Try folding it manually
                var op = rhs.get("op");
                var folded = new ConstantFoldingVisitor().tryFoldPublic(op, lhs, rhsChild);
                if (folded != null) {
                    consts.put(name, folded.get("name"));
                    node.setChild(folded, 0); // Replace RHS with folded node
                    changed = true;
                    System.out.printf("[PROP] Folded assignment '%s' = %s%n", name, folded.get("name"));
                } else {
                    consts.remove(name);
                    System.out.printf("[PROP] Cleared '%s' from constants%n", name);
                }
            } else {
                consts.remove(name);
                System.out.printf("[PROP] Cleared '%s' from constants%n", name);
            }
        } else {
            consts.remove(name);
            System.out.printf("[PROP] Cleared '%s' from constants%n", name);
        }

        return false;
    }


    private Boolean visitVarRef(JmmNode node, Map<String, String> consts) {
        String name = node.get("name");
        if (!consts.containsKey(name)) return false;

        String value = consts.get(name);
        String kind = value.equals("true") || value.equals("false") ? "BooleanLiteral" : "IntegerLiteral";

        var literal = new JmmNodeImpl(java.util.List.of(kind));
        literal.put("name", value);

        node.replace(literal);
        changed = true;
        return true;
    }

    private Boolean visitWhileStmt(JmmNode node, Map<String, String> consts) {
        System.out.println("[DEBUG] Entering WhileStmt with consts: " + consts);

        // Save current constants
        Map<String, String> beforeLoop = new HashMap<>(consts);
        Map<String, String> loopConsts = new HashMap<>(consts);

        // Visit condition and body with a copy
        visit(node.getChild(0), loopConsts);
        visit(node.getChild(1), loopConsts);

        // Detect all keys that were added or changed
        Set<String> affected = loopConsts.keySet().stream()
                .filter(k -> !Objects.equals(loopConsts.get(k), beforeLoop.get(k)))
                .collect(Collectors.toSet());

        // Also check for any new keys introduced in the loop
        loopConsts.keySet().stream()
                .filter(k -> !beforeLoop.containsKey(k))
                .forEach(affected::add);

        for (String var : affected) {
            consts.remove(var);
            System.out.printf("[PROP] Cleared '%s' from constants due to modification in loop%n", var);
        }

        System.out.println("[DEBUG] Leaving WhileStmt with consts: " + consts);
        return false;
    }


}
