package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.comp2025.ast.TypeUtils;

/**
 * Checks for invalid array access operations, such as accessing an array element on a non-array type.
 */
public class ArrayAccessOnIntAnalysis extends AnalysisVisitor {

    @Override
    public void buildVisitor() {
        addVisit(Kind.ARRAY_ACCESS, this::visitArrayAccess);
    }

    /**
     * Visits an array access node and checks if the base is an array.
     */
    private Void visitArrayAccess(JmmNode arrayAccess, SymbolTable table) {
        // Get the base expression (the array) and the index expression
        var baseExpr = arrayAccess.getChild(0);
        var indexExpr = arrayAccess.getChild(1);

        // Check if the base is an array
        var baseType = TypeUtils.convertType(baseExpr);
        if (!baseType.isArray()) {
            var message = String.format("Array access on non-array type '%s'.", baseType.getName());
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    arrayAccess.getLine(),
                    arrayAccess.getColumn(),
                    message,
                    null)
            );
        }

        // Check if the index is an integer
        var indexType = TypeUtils.convertType(indexExpr);
        if (!indexType.getName().equals("int") || indexType.isArray()) {
            var message = String.format("Array index must be of type 'int', but found '%s'.", indexType.getName());
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    indexExpr.getLine(),
                    indexExpr.getColumn(),
                    message,
                    null)
            );
        }

        return null;
    }
}