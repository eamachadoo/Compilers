package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.comp2025.ast.TypeUtils;

public class CheckReturnType extends AnalysisVisitor {

    @Override
    public void buildVisitor() {
        addVisit(Kind.METHOD_DECL, this::visitReturnType);
    }

    private Void visitReturnType(JmmNode methodNode, SymbolTable symbolTable) {
        // Get the method name
        String methodName = methodNode.get("name");

        // Get the declared return type of the method
        var declaredReturnType = symbolTable.getReturnType(methodName);

        // Find the return statement in the method body
        var returnStmt = methodNode.getDescendants(Kind.RETURN_STMT).get(0);

        // Get the actual return type from the return statement
        var actualReturnType = new TypeUtils(symbolTable).getExprType(returnStmt.getChild(0));

        // Compare the declared return type with the actual return type
        if (!declaredReturnType.equals(actualReturnType)) {
            // Create an error report if there is a mismatch
            var message = String.format("Method '%s' return type mismatch: expected '%s' but found '%s'.",
                    methodName, declaredReturnType, actualReturnType);
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    returnStmt.getLine(),
                    returnStmt.getColumn(),
                    message,
                    null)
            );
        }

        return null;
    }
}
