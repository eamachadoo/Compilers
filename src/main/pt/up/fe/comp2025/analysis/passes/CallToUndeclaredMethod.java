package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.comp2025.ast.TypeUtils;

import java.util.List;

/**
 * Checks if a method being called is declared in the class, its superclass, or an imported class.
 */
public class CallToUndeclaredMethod extends AnalysisVisitor {

    @Override
    public void buildVisitor() {
        addVisit(Kind.METHOD_CALL, this::visitMethodCall);
        addVisit("SimpleMethodCall", this::visitSimpleMethodCall);
    }

    /**
     * Visits a method call node and checks if the method is declared.
     */
    private Void visitSimpleMethodCall(JmmNode methodCall, SymbolTable table) {
        String methodName = methodCall.get("name");

        if (!table.getMethods().contains(methodName)) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    methodCall.getLine(),
                    methodCall.getColumn(),
                    "Call to undeclared method '" + methodName + "'",
                    null)
            );
        }

        return null;
    }

    private Void visitMethodCall(JmmNode methodCall, SymbolTable table) {
        String methodName = methodCall.get("name");
        JmmNode receiver = methodCall.getChild(0);

        // 1. If 'this.bar()' or 'bar()', it's valid if bar is in this class, superclass, or imported
        if (receiver.getKind().equals("This")) {
            if (!isMethodDeclared(methodName, table)) {
                report(methodCall, methodName);
            }
            return null;
        }

        // 2. If it's a call like 'a.bar()', try to infer the type of 'a'
        TypeUtils typeUtils = new TypeUtils(table);
        String varType = typeUtils.getExprType(receiver,table).getName(); // e.g., A

        if (table.getClassName().equals(varType)) {
            // Case: same class
            if (!table.getMethods().contains(methodName)) {
                report(methodCall, methodName);
            }
        } else if (varType.equals(table.getSuper())) {
            // Case: method in superclass
            // We assume valid
        } else if (table.getImports().stream().anyMatch(imp -> imp.endsWith(varType))) {
            // Case: method in imported class
            // We assume valid
        } else {
            // We don't recognize this type: we assume the method is not declared
            report(methodCall, methodName);
        }

        return null;
    }

    /**
     * Checks if a method is declared in the class, its superclass, or an imported class.
     */
    private boolean isMethodDeclared(String methodName, SymbolTable table) {
        // Está na própria classe
        if (table.getMethods().contains(methodName)) {
            return true;
        }

        // Assumimos que existe na superclasse
        if (table.getSuper() != null) {
            return true;
        }

        // Assumimos que existe numa classe importada
        List<String> imports = table.getImports();
        return imports != null && !imports.isEmpty();
    }

    private void report(JmmNode methodCall, String methodName) {
        addReport(Report.newError(
                Stage.SEMANTIC,
                methodCall.getLine(),
                methodCall.getColumn(),
                "Call to undeclared method '" + methodName + "'",
                null
        ));
    }


}