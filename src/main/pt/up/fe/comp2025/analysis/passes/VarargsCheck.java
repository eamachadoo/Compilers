package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;

/**
 * Checks if varargs parameters are the last parameter in a method declaration.
 */
public class VarargsCheck extends AnalysisVisitor {

    @Override
    public void buildVisitor() {
        addVisit(Kind.METHOD_DECL, this::visitMethodDecl);
    }

    /**
     * Visits a method declaration node and checks if varargs parameters are the last parameter.
     */
    private Void visitMethodDecl(JmmNode methodDecl, SymbolTable table) {
        var params = methodDecl.getChildren(Kind.PARAM);

        // Check if any parameter is a varargs parameter
        for (int i = 0; i < params.size(); i++) {
            var param = params.get(i);
            var typeNode = param.getChild(0);

            if (typeNode.getKind().equals("VarargsType")) {
                // Varargs parameter must be the last parameter
                if (i != params.size() - 1) {
                    var message = "Varargs parameter must be the last parameter in the method declaration.";
                    addReport(Report.newError(
                            Stage.SEMANTIC,
                            methodDecl.getLine(),
                            methodDecl.getColumn(),
                            message,
                            null)
                    );
                }
            }
        }

        return null;
    }
}