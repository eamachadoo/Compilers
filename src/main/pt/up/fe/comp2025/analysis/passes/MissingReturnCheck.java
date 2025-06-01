package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;

import java.util.List;

/**
 * Checks if methods that are not 'main' and have a non-void return type contain at least one return statement.
 */
public class MissingReturnCheck extends AnalysisVisitor {

    /**
     * Registers the visitor for method declaration nodes.
     */
    @Override
    public void buildVisitor() {
        addVisit(Kind.METHOD_DECL, this::visitMethodDecl);
    }

    /**
     * Visits a method declaration node and checks if it has a return statement.
     * If the method is not 'main' and has a non-void return type, it must contain at least one return statement.
     *
     * @param methodNode The method declaration node to check.
     * @param table      The symbol table containing method information.
     * @return null
     */
    private Void visitMethodDecl(JmmNode methodNode, SymbolTable table) {
        String methodName = methodNode.get("name");

        // Ignora o método main
        if (methodName.equals("main")) return null;

        var returnType = table.getReturnType(methodName);
        if (returnType.getName().equals("void")) return null;

        // Procura instruções return nos filhos do corpo do método
        var body = methodNode.getChild(methodNode.getNumChildren() - 1); // Último filho é o bloco do método

        boolean hasReturn = hasReturnStatement(body);

        if (!hasReturn) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    methodNode.getLine(),
                    methodNode.getColumn(),
                    String.format("Method '%s' must return a value of type '%s', but no return statement was found.", methodName, returnType.getName()),
                    null
            ));
        }

        return null;
    }
    /**
     * Recursively checks if the given node or its children contain a return statement.
     *
     * @param node The JmmNode to check.
     * @return true if a return statement is found, false otherwise.
     */
    private boolean hasReturnStatement(JmmNode node) {
        if (node.getKind().equals("ReturnStmt")) return true;

        for (JmmNode child : node.getChildren()) {
            if (hasReturnStatement(child)) return true;
        }

        return false;
    }
}
