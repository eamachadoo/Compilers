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
 * Checks for invalid object assignments where the types are not compatible.
 * Also handles specific cases like assigning an int to a boolean variable.
 */
public class ObjectAssignment extends AnalysisVisitor {

    @Override
    public void buildVisitor() {
        addVisit(Kind.ASSIGN_STMT, this::visitAssignStmt);
    }

    /**
     * Visits an assignment statement node and checks for invalid assignments.
     */
    private Void visitAssignStmt(JmmNode assignStmt, SymbolTable table) {
        var lhsVarName = assignStmt.get("name");
        var rhsExpr = assignStmt.getChild(0);

        if (rhsExpr.getKind().equals("MethodCall")) {
            return null;
        }

        var lhsType = TypeUtils.getVarRefExprType(assignStmt, table);
        if (lhsType == null) {
            return null;
        }

        var rhsType = new TypeUtils(table).getExprType(rhsExpr);
        if (rhsType == null) {
            return null;
        }

        if (lhsType.getName().equals("boolean") && rhsType.getName().equals("int")) {
            var message = "Cannot assign 'int' to 'boolean'.";
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    assignStmt.getLine(),
                    assignStmt.getColumn(),
                    message,
                    null)
            );
            return null;
        }

        if (lhsType.isArray() || rhsType.isArray()) {
            return null;
        }

        if (!areTypesCompatible(lhsType, rhsType, table)) {
            var message = String.format("Cannot assign '%s' (type: %s) to '%s' (type: %s).",
                    rhsExpr.get("name"), rhsType.getName(), lhsVarName, lhsType.getName());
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
     * Checks if two types are compatible (i.e., one is a subclass of the other or they are imported types).
     */
    private boolean areTypesCompatible(Type lhsType, Type rhsType, SymbolTable table) {
        if (lhsType.getName().equals(rhsType.getName())) {
            return true;
        }

        if (isSubclass(rhsType.getName(), lhsType.getName(), table)) {
            return true;
        }

        if (isSubclass(lhsType.getName(), rhsType.getName(), table)) {
            return true;
        }

        if (isImported(lhsType.getName(), table) && isImported(rhsType.getName(), table)) {
            return true;
        }

        return false;
    }

    /**
     * Checks if a class (subclassName) is a subclass of another class (superclassName).
     */
    private boolean isSubclass(String subclassName, String superclassName, SymbolTable table) {
        if (subclassName == null || superclassName == null) {
            return false;
        }

        if (subclassName.equals(superclassName)) {
            return true;
        }

        String superClass = table.getSuper();

        return isSubclass(superClass, superclassName, table);
    }

    /**
     * Checks if a class is imported.
     */
    private boolean isImported(String className, SymbolTable table) {
        return table.getImports().stream()
                .anyMatch(importedClass -> importedClass.equals(className));
    }
}