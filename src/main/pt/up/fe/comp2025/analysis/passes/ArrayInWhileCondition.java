package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.comp2025.ast.TypeUtils;

/**
 * Checks if the condition in a while statement is of type boolean.
 */
public class ArrayInWhileCondition extends AnalysisVisitor {

    @Override
    public void buildVisitor() {
        addVisit(Kind.WHILE_STMT, this::visitWhileStmt);
    }

    /**
     * Visits a while statement node and checks if the condition is of type boolean.
     */
    private Void visitWhileStmt(JmmNode whileStmt, SymbolTable table) {
        var condition = whileStmt.getChild(0);

        var conditionType = new TypeUtils(table).getExprType(condition);

        if (conditionType == null || !conditionType.getName().equals("boolean")) {
            var message = "The condition of a while statement must be of type boolean, but found " +
                    (conditionType == null ? "unknown type" : conditionType.getName()) + ".";
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    whileStmt.getLine(),
                    whileStmt.getColumn(),
                    message,
                    null)
            );
        }

        return null;
    }
}