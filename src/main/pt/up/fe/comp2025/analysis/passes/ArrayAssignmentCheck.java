package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.comp2025.ast.TypeUtils;

/**
 * Checks for invalid assignments of arrays to non-array variables.
 */
public class ArrayAssignmentCheck extends AnalysisVisitor {

    @Override
    public void buildVisitor() {
        addVisit(Kind.ASSIGN_STMT, this::visitAssignStmt);
    }

    /**
     * Visits an assignment statement node and checks for invalid array assignments.
     */
    private Void visitAssignStmt(JmmNode assignStmt, SymbolTable table) {
        var lhsVar = assignStmt.get("name");
        var rhsExpr = assignStmt.getChild(0);

        if (rhsExpr.getKind().equals("Array")) {
            var lhsType = TypeUtils.getVarRefExprType(assignStmt, table);

            if (lhsType == null) {
                return null;
            }

            if (!lhsType.isArray()) {
                var message = String.format("Cannot assign an array to a non-array variable '%s'.", lhsVar);
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        assignStmt.getLine(),
                        assignStmt.getColumn(),
                        message,
                        null)
                );
            }
        }

        return null;
    }
}