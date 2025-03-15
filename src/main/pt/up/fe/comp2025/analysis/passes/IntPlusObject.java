package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.comp2025.ast.TypeUtils;

/**
 * Checks for invalid arithmetic operations, such as adding an integer to an object.
 */
public class IntPlusObject extends AnalysisVisitor {

    @Override
    public void buildVisitor() {
        addVisit(Kind.BINARY_EXPR, this::visitBinaryExpr);
    }

    /**
     * Visits a binary expression node and checks for invalid arithmetic operations.
     */
    private Void visitBinaryExpr(JmmNode binaryExpr, SymbolTable table) {
        var leftExpr = binaryExpr.getChild(0);
        var rightExpr = binaryExpr.getChild(1);
        var operator = binaryExpr.get("op");

        // Only check arithmetic operators: +, -, *, /
        if (!operator.equals("+") && !operator.equals("-") && !operator.equals("*") && !operator.equals("/")) {
            return null;
        }

        var leftType = new TypeUtils(table).getExprType(leftExpr);
        var rightType = new TypeUtils(table).getExprType(rightExpr);

        // Skip if the types cannot be determined
        if (leftType == null || rightType == null) {
            return null;
        }

        // Check if the left-hand side is an int and the right-hand side is not an int
        if (leftType.getName().equals("int") && !rightType.getName().equals("int")) {
            var message = String.format("Cannot perform arithmetic operation between 'int' and '%s'.", rightType.getName());
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    binaryExpr.getLine(),
                    binaryExpr.getColumn(),
                    message,
                    null)
            );
        }
        // Check if the left-hand side is not an int and the right-hand side is an int
        else if (!leftType.getName().equals("int") && rightType.getName().equals("int")) {
            var message = String.format("Cannot perform arithmetic operation between '%s' and 'int'.", leftType.getName());
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    binaryExpr.getLine(),
                    binaryExpr.getColumn(),
                    message,
                    null)
            );
        }
        // Check if neither the left-hand side nor the right-hand side is an int
        else if (!leftType.getName().equals("int") && !rightType.getName().equals("int")) {
            var message = String.format("Cannot perform arithmetic operation between '%s' and '%s'.", leftType.getName(), rightType.getName());
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    binaryExpr.getLine(),
                    binaryExpr.getColumn(),
                    message,
                    null)
            );
        }

        return null;
    }
}