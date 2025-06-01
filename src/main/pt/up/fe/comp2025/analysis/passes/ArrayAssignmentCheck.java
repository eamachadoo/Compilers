package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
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
        addVisit(Kind.ARRAY_ASSIGN_STMT, this::visitArrayAssignStmt);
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

    private Void visitArrayAssignStmt(JmmNode node, SymbolTable table) {
        var lhsArray = node.get("name"); // nome do array
        var indexExpr = node.getChild(0);
        var valueExpr = node.getChild(1);

        var typeUtils = new TypeUtils(table);

        var arrayType = TypeUtils.getVarRefExprType(node, table); // ainda é static
        var indexType = typeUtils.getExprType(indexExpr, table);
        var valueType = typeUtils.getExprType(valueExpr, table);

        if (!indexType.getName().equals("int") || indexType.isArray()) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    indexExpr.getLine(), indexExpr.getColumn(),
                    "Array index must be of type int, found: " + indexType,
                    null));
        }

        if (!valueType.getName().equals(arrayType.getName()) || valueType.isArray()) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    valueExpr.getLine(), valueExpr.getColumn(),
                    "Cannot assign value of type '" + valueType + "' to array of '" + arrayType + "'",
                    null));
        }

        getReports().addAll(typeUtils.getReports());

        return null;
    }
}