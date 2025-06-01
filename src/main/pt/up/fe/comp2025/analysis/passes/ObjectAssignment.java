package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.comp2025.ast.TypeUtils;
import pt.up.fe.comp2025.utils.TypeCompatibilityUtils;

/**
 * Checks for invalid object assignments where the types are not compatible.
 * Also handles specific cases like assigning an int to a boolean variable.
 */
public class ObjectAssignment extends AnalysisVisitor {

    @Override
    public void buildVisitor() {
        addVisit(Kind.ASSIGN_STMT, this::visitAssignStmt);
    }

    /**
     * Visits an assignment statement node and checks for invalid assignments.
     */
    private Void visitAssignStmt(JmmNode assignStmt, SymbolTable table) {
        var lhsVarName = assignStmt.get("name");
        var rhsExpr = assignStmt.getChild(0);

        if (rhsExpr.getKind().equals("MethodCall")) {
            return null;
        }

        try {
            TypeUtils typeUtils = new TypeUtils(table);

            var lhsType = typeUtils.getVarRefExprType(assignStmt,table);
            if (lhsType == null) {
                return null;
            }

            var rhsType = new TypeUtils(table).getExprType(rhsExpr,table);
            if (rhsType == null) {
                return null;
            }

            if (lhsType.isArray() || rhsType.isArray()) {
                return null;
            }

            if (!TypeCompatibilityUtils.areTypesCompatible(lhsType, rhsType, table)) {
                var message = String.format("Cannot assign '%s' (type: %s) to '%s' (type: %s).",
                        rhsExpr.get("name"), rhsType.getName(), lhsVarName, lhsType.getName());
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        assignStmt.getLine(),
                        assignStmt.getColumn(),
                        message,
                        null)
                );
            }

        } catch (RuntimeException e) {
            // Transforma o erro em Report para que o mustFail() o consiga encontrar
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    assignStmt.getLine(),
                    assignStmt.getColumn(),
                    e.getMessage(),
                    null)
            );
        }

        return null;
    }
}