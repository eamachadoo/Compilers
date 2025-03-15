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

import java.util.List;

/**
 * Checks if the arguments passed to a method call are compatible with the method's parameter types.
 */
public class IncompatibleArguments extends AnalysisVisitor {

    @Override
    public void buildVisitor() {
        addVisit(Kind.METHOD_CALL, this::visitMethodCall);
    }

    /**
     * Visits a method call node and checks if the arguments are compatible with the method's parameter types.
     */
    private Void visitMethodCall(JmmNode methodCall, SymbolTable table) {
        var methodName = methodCall.get("name");

        var receiver = methodCall.getChild(0);
        var receiverType = new TypeUtils(table).getExprType(receiver);

        if (receiverType == null) {
            return null;
        }

        List<Symbol> paramTypes = null;

        if (table.getMethods().contains(methodName)) {
            paramTypes = table.getParameters(methodName);
        }

        if (paramTypes == null) {
            return null;
        }

        var arguments = methodCall.getChildren().subList(1, methodCall.getNumChildren());

        boolean isVarargs = !paramTypes.isEmpty() && paramTypes.get(paramTypes.size() - 1).getType().isArray();

        if (!isVarargs && arguments.size() != paramTypes.size()) {
            var message = String.format("Method '%s' expects %d arguments, but %d were provided.",
                    methodName, paramTypes.size(), arguments.size());
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    methodCall.getLine(),
                    methodCall.getColumn(),
                    message,
                    null)
            );
            return null;
        } else if (isVarargs && arguments.size() < paramTypes.size() - 1) {
            var message = String.format("Method '%s' expects at least %d arguments, but %d were provided.",
                    methodName, paramTypes.size() - 1, arguments.size());
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    methodCall.getLine(),
                    methodCall.getColumn(),
                    message,
                    null)
            );
            return null;
        }

        for (int i = 0; i < arguments.size(); i++) {
            var argument = arguments.get(i);
            var paramType = i < paramTypes.size() ? paramTypes.get(i).getType() : paramTypes.get(paramTypes.size() - 1).getType();
            var argType = new TypeUtils(table).getExprType(argument);

            if (argType == null) {
                continue;
            }

            if (!areTypesCompatible(argType, paramType, table)) {
                var message = String.format("Argument %d of method '%s' is incompatible: expected '%s', found '%s'.",
                        i + 1, methodName, paramType.getName(), argType.getName());
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        argument.getLine(),
                        argument.getColumn(),
                        message,
                        null)
                );
            }
        }

        return null;
    }

    /**
     * Checks if two types are compatible (i.e., one is a subclass of the other or they are the same type).
     */
    private boolean areTypesCompatible(Type argType, Type paramType, SymbolTable table) {
        if (argType.getName().equals(paramType.getName())) {
            return true;
        }

        return isSubclass(argType.getName(), paramType.getName(), table);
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
}