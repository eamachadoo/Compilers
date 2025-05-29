package pt.up.fe.comp2025.ast;

import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2025.symboltable.JmmSymbolTable;

import java.util.List;

/**
 * Utility methods regarding types.
 */
public class TypeUtils {
    private static final String INT_TYPE = "int";
    private static final String BOOLEAN_TYPE = "boolean";
    private static final String STRING_TYPE = "String";
    private static final String VOID_TYPE = "void";

    private final JmmSymbolTable table;

    public TypeUtils(SymbolTable table) {
        this.table = (JmmSymbolTable) table;
    }

    public static Type newIntType() {
        return new Type(INT_TYPE, false);
    }

    public static Type newBooleanType() {
        return new Type(BOOLEAN_TYPE, false);
    }

    public static Type newStringType() {
        return new Type(STRING_TYPE, false);
    }

    public static Type newVoidType() {
        return new Type(VOID_TYPE, false);
    }

    /**
     * Converts a JmmNode representing a type into a Type object.
     */
    public static Type convertType(JmmNode typeNode) {
        if (typeNode == null) {
            throw new RuntimeException("Type node is null.");
        }

        // Caso seja SimpleType, obter o seu único filho (IntType, BooleanType, etc.)
        if (typeNode.getKind().equals("SimpleType")) {
            typeNode = typeNode.getChild(0);
        }

        // Caso seja ArrayType, recursivamente converter o tipo base e definir como array
        if (typeNode.getKind().equals("ArrayType")) {
            var innerType = convertType(typeNode.getChild(0)); // o filho será um SimpleType
            return new Type(innerType.getName(), true);
        }

        switch (typeNode.getKind()) {
            case "IntegerLiteral":
                return newIntType();
            case "BooleanLiteral":
                return newBooleanType();
            case "StringLiteral":
                return newStringType();
            case "ArrayLiteral":
                if (typeNode.getNumChildren() > 0) {
                    var firstElement = typeNode.getChild(0);
                    var elementType = convertType(firstElement);
                    return new Type(elementType.getName(), true);
                }
                return new Type("int", true);

            case "ArrayType": {
                var innerType = convertType(typeNode.getChild(0)); // filho é SimpleType
                return new Type(innerType.getName(), true);
            }

            case "VarargsType":
            case "VarargsTypeAlt": {
                var innerTypeNode = typeNode.getChild(0); // Ex: SimpleType ou ArrayType
                var innerType = convertType(innerTypeNode);
                return new Type(innerType.getName(), true); // Sempre array para varargs
            }

            case "BinaryExpr": {
                String operator = typeNode.get("op");
                return switch (operator) {
                    case "+", "-", "*", "/" -> newIntType();
                    case "==", "!=", "<", "<=", ">", ">=", "&&", "||" -> newBooleanType();
                    default -> throw new IllegalStateException("Unexpected operator: " + operator);
                };
            }

            default: {
                String typeName = typeNode.get("name");
                return new Type(typeName, false);
            }
        }
    }


        /**
         * Gets the type of arbitrary expression.
         */
    public Type getExprType(JmmNode expr) {
        String kind = expr.getKind();
        return switch (kind) {
            case "IntegerLiteral" -> newIntType();
            case "BooleanLiteral" -> newBooleanType();
            case "StringLiteral" -> newStringType();
            case "BinaryExpr" -> getBinaryExprType(expr);
            case "Array" -> getArrayType(expr);
            case "NewObject" -> new Type(expr.get("name"), false);
            case "NewArray" -> getNewArrayType(expr);
            case "This" -> new Type(table.getClassName(), false);
            case "VarRefExpr" -> getVarRefExprType(expr, table);
            case "MethodCall" -> getMethodCallReturnType(expr);
            case "ArrayAccess" -> {
                var baseExpr = expr.getChild(0);
                var baseType = getExprType(baseExpr);
                if (!baseType.isArray()) {
                    throw new RuntimeException("Array access on non-array type: " + baseType.getName());
                }
                yield new Type(baseType.getName(), false);
            }
            case "Length" -> newIntType();  // rever por causa de length como send um nome de var
            default -> throw new RuntimeException("Unsupported expression kind: " + kind);
        };
    }


    /**
     * Gets the type of binary expression.
     */
    private Type getBinaryExprType(JmmNode expr) {
        String operator = expr.get("op");

        return switch (operator) {
            case "+", "-", "*", "/" -> newIntType();
            case "==", "!=", "<", "<=", ">", ">=", "&&", "||" -> newBooleanType();
            default -> throw new IllegalStateException("Unexpected value: " + operator);
        };
    }

    /**
     * Gets the type of variable reference expression.
     */
    public static Type getVarRefExprType(JmmNode varRefExpr, SymbolTable table) {
        var currentMethod = varRefExpr.getAncestor(Kind.METHOD_DECL).orElseThrow().get("name");
        List<Symbol> fields = table.getFields();
        List<Symbol> locals = table.getLocalVariables(currentMethod);
        List<Symbol> params = table.getParameters(currentMethod);
        var varName = varRefExpr.get("name");

        // Check locals (method variables)
        for (var variable : locals) {
            if (variable.getName().equals(varName)) {
                return variable.getType();
            }
        }

        // Check fields (class fields)
        for (var field : fields) {
            if (field.getName().equals(varName)) {
                return field.getType();
            }
        }

        // Check parameters
        for (var param : params) {
            if (param.getName().equals(varName)) {
                return param.getType();
            }
        }

        // Check imports
        for (String importName : table.getImports()) {
            // Check if the import name matches the variable name exactly
            if (importName.equals(varName)) {
                // Return a type for the imported class
                return new Type(varName, false);
            }

            // Check if the variable is part of an imported package (e.g., io.println)
            String[] parts = importName.split("\\.");
            if (parts.length > 0 && parts[parts.length - 1].equals(varName)) {
                return new Type(varName, false);
            }
        }

        throw new RuntimeException("Variable not found: " + varName);
    }

    /**
     * Gets the type of array expression.
     */
    private Type getArrayType(JmmNode arrayNode) {
        if (arrayNode.getNumChildren() > 0) {
            var firstElement = arrayNode.getChild(0);
            var elementType = getExprType(firstElement);
            return new Type(elementType.getName(), true);
        }
        return new Type("int", true);
    }

    /**
     * Gets the type of NewArray expression.
     */
    private Type getNewArrayType(JmmNode newArrayNode) {
        var elementTypeNode = newArrayNode.getChild(0);
        var elementType = convertType(elementTypeNode);
        return new Type(elementType.getName(), true);
    }

    /**
     * Gets the return type of method call expression.
     */
    public Type getMethodCallReturnType(JmmNode methodCallNode) {
        if (!methodCallNode.getKind().equals("MethodCall")) {
            throw new RuntimeException("Expected a MethodCall node: " + methodCallNode);
        }

        String methodName = methodCallNode.get("name");

        if (table.getMethods().contains(methodName)) {
            return table.getReturnType(methodName);
        }

        String superClass = table.getSuper();
        if (superClass != null) {
            if (table.getMethods().contains(methodName)) {
                return table.getReturnType(methodName);
            }
        }

        throw new RuntimeException("Method not found: " + methodName);
    }

}
