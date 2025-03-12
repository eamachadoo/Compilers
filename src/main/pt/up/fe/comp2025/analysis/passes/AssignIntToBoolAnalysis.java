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
public class AssignIntToBoolAnalysis extends AnalysisVisitor {

    @Override
    public void buildVisitor() {
        addVisit(Kind.ASSIGN_STMT, this::visitAssignStmt);
    }

    /**
     * Visits an assignment statement node and checks for invalid assignments.
     */
    private Void visitAssignStmt(JmmNode assignStmt, SymbolTable table) {
        if (!assignStmt.hasAttribute("name") || assignStmt.getNumChildren() != 1) {
            return null;
        }

        var varName = assignStmt.get("name");

        var expr = assignStmt.getChild(0);

        var currentMethod = assignStmt.getAncestor(Kind.METHOD_DECL).orElseThrow().get("name");
        var varType = getVariableType(varName, currentMethod, table);

        if (varType == null) {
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

    /**
     * Looks up the type of a variable in the symbol table.
     */
    private Type getVariableType(String varName, String currentMethod, SymbolTable table) {
        for (var local : table.getLocalVariables(currentMethod)) {
            if (local.getName().equals(varName)) {
                return local.getType();
            }
        }

        for (var param : table.getParameters(currentMethod)) {
            if (param.getName().equals(varName)) {
                return param.getType();
            }
        }

        for (var field : table.getFields()) {
            if (field.getName().equals(varName)) {
                return field.getType();
            }
        }

        return null;
    }
}