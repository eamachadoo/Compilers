package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.comp2025.ast.TypeUtils;

/**
 * Checks for invalid operations involving arrays, such as adding an array to an integer.
 */
public class ArrayPlusInt extends AnalysisVisitor {

    @Override
    public void buildVisitor() {
        addVisit(Kind.BINARY_EXPR, this::visitBinaryExpr);
    }

    /**
     * Visits a binary expression node and checks for invalid operations involving arrays.
     */
    private Void visitBinaryExpr(JmmNode binaryExpr, SymbolTable table) {
        var leftOperand = binaryExpr.getChild(0);
        var rightOperand = binaryExpr.getChild(1);

        TypeUtils utils = new TypeUtils(table);
        var leftType = utils.getExprType(leftOperand,table);
        var rightType = utils.getExprType(rightOperand,table);

        if (leftType.isArray() || rightType.isArray()) {
            var operator = binaryExpr.get("op");

            if (operator.equals("+") || operator.equals("-") || operator.equals("*") || operator.equals("/")) {
                var message = String.format("Invalid operation: cannot use operator '%s' with an array.", operator);
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        binaryExpr.getLine(),
                        binaryExpr.getColumn(),
                        message,
                        null)
                );
            }
        }

        return null;
    }
}