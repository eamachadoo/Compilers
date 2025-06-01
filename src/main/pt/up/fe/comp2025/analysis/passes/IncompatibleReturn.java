package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.comp2025.ast.TypeUtils;
import pt.up.fe.comp2025.utils.*;

/**
 * Checks if the return type of a method matches the expected return type declared in the method signature.
 */
public class IncompatibleReturn extends AnalysisVisitor {

    @Override
    public void buildVisitor() {
        addVisit(Kind.RETURN_STMT, this::visitReturnStmt);
    }

    /**
     * Visits a return statement node and checks if the return type matches the method's return type.
     */
    private Void visitReturnStmt(JmmNode returnStmt, SymbolTable table) {
        var methodDecl = returnStmt.getAncestor(Kind.METHOD_DECL).orElseThrow();

        var methodName = methodDecl.get("name");
        var expectedReturnType = table.getReturnType(methodName);

        var returnExpr = returnStmt.getChild(0);
        var actualReturnType = getReturnTypeFromExpression(returnExpr, table);

        if (actualReturnType != null && !TypeCompatibilityUtils.areTypesCompatible(expectedReturnType, actualReturnType, table)) {
            var message = String.format("Incompatible return type: expected '%s', but found '%s'.",
                    expectedReturnType.getName(), actualReturnType.getName());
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

    /**
     * Gets the return type of expression, handling method calls from imported classes.
     */
    private Type getReturnTypeFromExpression(JmmNode expr, SymbolTable table) {
        if (expr.getKind().equals("MethodCall")) {
            return getMethodCallReturnType(expr, table);
        } else {
            return new TypeUtils(table).getExprType(expr,table);
        }
    }

    /**
     * Gets the return type of method call, including methods from imported classes.
     */
    private Type getMethodCallReturnType(JmmNode methodCall, SymbolTable table) {
        var methodName = methodCall.get("name");

        if (table.getMethods().contains(methodName)) {
            return table.getReturnType(methodName);
        }

        var receiver = methodCall.getChild(0);
        if (receiver.getKind().equals("NewObject")) {
            var className = receiver.get("name");
            if (table.getImports().contains(className)) {
                return new Type("Object", false);
            }
        }

        return null;
    }
}