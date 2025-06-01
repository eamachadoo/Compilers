package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.comp2025.ast.TypeUtils;

/**
 * Checks if the condition in an if or while statement is of type boolean.
 */
public class ConditionType extends AnalysisVisitor {

    @Override
    public void buildVisitor() {
        addVisit(Kind.IF_STMT, this::visitCondition);
        addVisit(Kind.WHILE_STMT, this::visitCondition);
    }

    /**
     * Visits a condition node (if or while) and checks if it is of type boolean.
     */
    private Void visitCondition(JmmNode conditionNode, SymbolTable table) {
        var condition = conditionNode.getChild(0);

        var conditionType = new TypeUtils(table).getExprType(condition,table);

        if (conditionType == null || !conditionType.getName().equals("boolean")) {
            var message = "The condition of a " + conditionNode.getKind().toLowerCase() + " statement must be of type boolean, but found " +
                    (conditionType == null ? "unknown type" : conditionType.getName()) + ".";
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    conditionNode.getLine(),
                    conditionNode.getColumn(),
                    message,
                    null)
            );
        }

        return null;
    }
}