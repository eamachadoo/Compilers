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

        switch (typeNode.getKind()) {
            case "IntegerLiteral":
                return newIntType();
            case "BooleanLiteral":
                return newBooleanType();
            case "StringLiteral":
                return newStringType();
        }

        String typeName;
        boolean isArray = false;

        if (typeNode.getKind().equals("ArrayType")) {
            var baseTypeNode = typeNode.getChild(0);
            typeName = baseTypeNode.get("name");
            isArray = true;
        } else if (typeNode.getKind().equals("VarargsType")) {
            var baseTypeNode = typeNode.getChild(0);
            typeName = baseTypeNode.get("name");
            isArray = true;
        } else {
            typeName = typeNode.get("name");
        }

        return new Type(typeName, isArray);
    }

    /**
     * Gets the type of an arbitrary expression.
     */
    public Type getExprType(JmmNode expr) {
        String kind = expr.getKind();
        return switch (kind) {
            case "IntegerLiteral" -> newIntType();
            case "BooleanLiteral" -> newBooleanType();
            case "StringLiteral" -> newStringType();
            case "BinaryExpr" -> getBinaryExprType(expr);
            case "VarRefExpr" -> getVarRefExprType(expr, table);
            default -> throw new RuntimeException("Unsupported expression kind: " + kind);
        };
    }

    /**
     * Gets the type of a binary expression.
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
     * Gets the type of a variable reference expression.
     */
    private static Type getVarRefExprType(JmmNode varRefExpr, SymbolTable table) {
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

        throw new RuntimeException("Variable not found: " + varName);
    }
}