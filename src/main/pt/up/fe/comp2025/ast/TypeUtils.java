package pt.up.fe.comp2025.ast;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2025.symboltable.JmmSymbolTable;

/**
 * Utility methods regarding types.
 */
public class TypeUtils {


    private final JmmSymbolTable table;

    public TypeUtils(SymbolTable table) {
        this.table = (JmmSymbolTable) table;
    }

    public static Type newIntType() {
        return new Type("int", false);
    }

    public static Type convertType(JmmNode typeNode) {
        String typeName;

        if (typeNode.getKind().equals("ArrayType")) {
            var baseTypeNode = typeNode.getChild(0);
            typeName = baseTypeNode.get("name");
        } else {
            typeName = typeNode.get("name");
        }

        boolean isArray = typeNode.getKind().equals("ArrayType") || typeNode.getKind().equals("VarargsType");

        return new Type(typeName, isArray);
    }

    /**
     * Gets the {@link Type} of an arbitrary expression.
     *
     * @param expr The expression node.
     * @return The type of the expression.
     */
    public Type getExprType(JmmNode expr) {
        switch (expr.getKind()) {
            case "Boolean":
                return new Type("boolean", false);

            case "VarRefExpr":
                var varName = expr.get("name");

                for (var method : table.getMethods()) {
                    var locals = table.getLocalVariables(method);
                    for (var local : locals) {
                        if (local.getName().equals(varName)) {
                            return local.getType();
                        }
                    }

                    var params = table.getParameters(method);
                    for (var param : params) {
                        if (param.getName().equals(varName)) {
                            return param.getType();
                        }
                    }
                }

                var fields = table.getFields();
                for (var field : fields) {
                    if (field.getName().equals(varName)) {
                        return field.getType();
                    }
                }

                return new Type("unknown", false);

            case "BinaryExpr":
                return getExprType(expr.getChild(0));

            case "ArrayAccess":
                var arrayType = getExprType(expr.getChild(0));
                return new Type(arrayType.getName(), false);

            case "MethodCall":
                var methodName = expr.get("name");
                return table.getReturnType(methodName);

            case "NewObject":
                var className = expr.get("name");
                return new Type(className, false);

            case "NewArray":
                var arrayBaseType = getExprType(expr.getChild(0));
                return new Type(arrayBaseType.getName(), true);

            case "This":
                return new Type(table.getClassName(), false);

            default:
                return new Type("int", false);
        }
    }


}
