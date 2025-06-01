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

        if (!operator.equals("+") && !operator.equals("-") && !operator.equals("*") && !operator.equals("/")) {
            return null;
        }

        TypeUtils utils = new TypeUtils(table);
        var leftType = utils.getExprType(leftExpr, table);
        var rightType = utils.getExprType(rightExpr, table);

        if (leftType == null || rightType == null) {
            return null;
        }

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