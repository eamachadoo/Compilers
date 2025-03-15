package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;

import java.util.List;

/**
 * Checks if a method being called is declared in the class, its superclass, or an imported class.
 */
public class CallToUndeclaredMethod extends AnalysisVisitor {

    @Override
    public void buildVisitor() {
        addVisit(Kind.METHOD_CALL, this::visitMethodCall);
    }

    /**
     * Visits a method call node and checks if the method is declared.
     */
    private Void visitMethodCall(JmmNode methodCall, SymbolTable table) {
        var methodName = methodCall.get("name");

        var receiver = methodCall.getChild(0);
        if (receiver.getKind().equals("This")) {
            return null;
        }

        var objectName = methodCall.getChild(0).get("name");

        if (!isMethodDeclared(methodName, objectName, table)) {
            var message = String.format("Method '%s' is not declared in class '%s', its superclass, or imported classes.",
                    methodName, objectName);
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    methodCall.getLine(),
                    methodCall.getColumn(),
                    message,
                    null)
            );
        }

        return null;
    }

    /**
     * Checks if a method is declared in the class, its superclass, or an imported class.
     */
    private boolean isMethodDeclared(String methodName, String className, SymbolTable table) {
        if (table.getMethods().contains(methodName)) {
            return true;
        }

        String superClass = table.getSuper();
        if (superClass != null) {
            return true;
        }

        List<String> imports = table.getImports();
        if (imports != null && !imports.isEmpty()) {
            return true;
        }

        return false;
    }
}