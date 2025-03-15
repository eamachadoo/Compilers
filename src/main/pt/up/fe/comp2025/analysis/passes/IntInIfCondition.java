package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.comp2025.ast.TypeUtils;

/**
 * Checks if the condition in an if statement is of type boolean.
 */
public class IntInIfCondition extends AnalysisVisitor {

    @Override
    public void buildVisitor() {
        addVisit(Kind.IF_STMT, this::visitIfStmt);
    }

    /**
     * Visits an if statement node and checks if the condition is of type boolean.
     */
    private Void visitIfStmt(JmmNode ifStmt, SymbolTable table) {
        var condition = ifStmt.getChild(0);

        var conditionType = new TypeUtils(table).getExprType(condition);

        if (conditionType == null || !conditionType.getName().equals("boolean")) {
            var message = "The condition of an if statement must be of type boolean, but found " +
                    (conditionType == null ? "unknown type" : conditionType.getName()) + ".";
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    ifStmt.getLine(),
                    ifStmt.getColumn(),
                    message,
                    null)
            );
        }

        return null;
    }
}