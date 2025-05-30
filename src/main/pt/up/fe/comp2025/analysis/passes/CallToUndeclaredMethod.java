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

        if (!table.getMethods().contains(methodName) && table.getSuper() == null && table.getImports().isEmpty()) {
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

        TypeUtils typeUtils = new TypeUtils(table);
        String receiverType = typeUtils.getExprType(receiver, table).getName();

        boolean methodDeclaredLocally = table.getMethods().contains(methodName);
        boolean receiverIsThis = receiver.getKind().equals("This");
        boolean receiverIsCurrentClass = receiverType.equals(table.getClassName());
        boolean receiverIsSuperClass = receiverType.equals(table.getSuper());
        boolean receiverIsImported = table.getImports().stream().anyMatch(imp ->
                imp.endsWith(receiverType) || imp.equals(receiverType));
        boolean currentClassExtendsImported = table.getSuper() != null &&
                table.getImports().stream().anyMatch(imp ->
                        imp.endsWith(table.getSuper()) || imp.equals(table.getSuper()));

        boolean assumeMethodExists =
                methodDeclaredLocally ||
                        receiverIsSuperClass ||
                        receiverIsImported ||
                        (receiverType.equals(table.getClassName()) && currentClassExtendsImported);

        if (!assumeMethodExists) {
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