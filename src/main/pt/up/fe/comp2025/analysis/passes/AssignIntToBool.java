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
 * Checks for invalid assignments, such as assigning an int to a boolean variable.
 */
public class AssignIntToBool extends AnalysisVisitor {

    @Override
    public void buildVisitor() {
        addVisit(Kind.ASSIGN_STMT, this::visitAssignStmt);
    }

    /**
     * Visits an assignment statement node and checks for invalid assignments.
     */
    private Void visitAssignStmt(JmmNode assignStmt, SymbolTable table) {
        var expr = assignStmt.getChild(0);

        // Skip array initializations
        if (expr.getKind().equals("Array")) {
            return null;
        }

        var varType = TypeUtils.getVarRefExprType(assignStmt, table);

        if (varType == null) {
            return null;
        }

        if (varType.isArray()) {
            return null;
        }

        var exprType = TypeUtils.convertType(expr);

        if (varType.getName().equals("boolean") && exprType.getName().equals("int")) {
            var message = "Cannot assign 'int' to 'boolean'.";
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    assignStmt.getLine(),
                    assignStmt.getColumn(),
                    message,
                    null)
            );
        }

        return null;
    }
}