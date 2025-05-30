package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;

import java.util.HashSet;

/**
 * Checks for duplicate variable declarations within a method.
 * This analysis pass ensures that no two variables in the same scope have the same name.
 */
public class DuplicateVariableCheck extends AnalysisVisitor {

    /**
     * Builds the visitor for the analysis pass.
     * It registers the visit method for method declarations.
     */
    @Override
    public void buildVisitor() {
        addVisit(Kind.METHOD_DECL, this::visitMethodDecl);
    }

    /**
     * Visits a method declaration node and checks for duplicate variable declarations.
     * It collects variable names in a set and reports an error if a name is declared more than once.
     *
     * @param methodDecl The method declaration node to check.
     * @param table      The symbol table containing method information.
     * @return null
     */
    private Void visitMethodDecl(JmmNode methodDecl, SymbolTable table) {
        var declared = new HashSet<String>();
        for (var varDecl : methodDecl.getChildren("VarDecl")) {
            String name = varDecl.get("name");
            if (!declared.add(name)) {
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        varDecl.getLine(),
                        varDecl.getColumn(),
                        "Duplicate variable declaration: " + name,
                        null
                ));
            }
        }
        return null;
    }
}
