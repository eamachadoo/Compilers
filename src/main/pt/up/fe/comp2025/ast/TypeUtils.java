package pt.up.fe.comp2025.ast;

import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.symboltable.JmmSymbolTable;

import java.util.ArrayList;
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

    private final List<Report> reports = new ArrayList<>();

    public void addReport(Report report) {
        reports.add(report);
    }

    public List<Report> getReports() {
        return reports;
    }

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
        if (typeNode == null) throw new RuntimeException("Type node is null.");

        int dimensions = 0;
        while (typeNode.getKind().equals("ArrayType")) {
            dimensions++;
            typeNode = typeNode.getChild(0);
        }

        if (typeNode.getKind().equals("SimpleType")) {
            typeNode = typeNode.getChild(0);
        }

        String typeName = switch (typeNode.getKind()) {
            case "IntegerLiteral" -> "int";
            case "BooleanLiteral" -> "boolean";
            case "StringLiteral" -> "String";
            case "VarargsType", "VarargsTypeAlt" -> {
                var innerType = convertType(typeNode.getChild(0));
                dimensions++; // varargs = array
                yield innerType.getName();
            }
            case "BinaryExpr" -> {
                String op = typeNode.get("op");
                yield switch (op) {
                    case "+", "-", "*", "/" -> "int";
                    case "==", "!=", "<", "<=", ">", ">=", "&&", "||" -> "boolean";
                    default -> throw new IllegalStateException("Unexpected operator: " + op);
                };
            }
            default -> typeNode.hasAttribute("name") ? typeNode.get("name") : "unknown";
        };

        Type result = new Type(typeName, dimensions > 0);
        if (dimensions > 0) {
            result.putObject("dim", dimensions); // Guarda o número de dimensões extra
        }
        return result;
    }

    /**
     * Gets the type of arbitrary expression.
     */
    public Type getExprType(JmmNode expr, SymbolTable table) {
        return switch (expr.getKind()) {
            case "IntegerLiteral" -> newIntType();
            case "BooleanLiteral" -> newBooleanType();
            case "StringLiteral" -> newStringType();
            case "BinaryExpr" -> getBinaryExprType(expr, table);
            case "Array" -> getArrayType(expr, table);
            case "NewObject" -> new Type(expr.get("name"), false);
            case "NewArray" -> getNewArrayType(expr, table);
            case "This" -> new Type(table.getClassName(), false);
            case "VarRefExpr" -> getVarRefExprType(expr, table);
            case "MethodCall" -> getMethodCallReturnType(expr, table);
            case "ArrayAccess" -> {
                var baseExpr = expr.getChild(0);
                var baseType = getExprType(baseExpr, table);
                if (!baseType.isArray()) {
                    throw new RuntimeException("Array access on non-array type: " + baseType.getName());
                }
                yield new Type(baseType.getName(), false);
            }
            case "PropertyAccess" -> {
                var baseExpr = expr.getChild(0);
                var baseType = getExprType(baseExpr, table);
                var propertyName = expr.get("name");
                
                // For now, we'll assume the property is of type int
                // In a real implementation, you would look up the property type in the class definition
                yield newIntType();
            }
            case "Length" -> newIntType();
            case "Not" -> {
                var operandType = getExprType(expr.getChild(0),table);
                if (!operandType.getName().equals("boolean") || operandType.isArray()) {
                    throw new RuntimeException("Operator '!' applied to non-boolean type '" + operandType.getName() + "'.");
                }
                yield newBooleanType();
            }
            default -> throw new RuntimeException("Unsupported expression kind: " + expr.getKind());
        };
    }

    private Type getBinaryExprType(JmmNode expr, SymbolTable table) {
        String operator = expr.get("op");
        var leftType = getExprType(expr.getChild(0),table);
        var rightType = getExprType(expr.getChild(1),table);

        switch (operator) {
            case "&&", "||" -> {
                if (!leftType.getName().equals("boolean") || leftType.isArray() ||
                        !rightType.getName().equals("boolean") || rightType.isArray()) {
                    addReport(Report.newError(
                            Stage.SEMANTIC,
                            expr.getLine(),
                            expr.getColumn(),
                            "Operator '" + operator + "' applied to non-boolean operands: '" +
                                    leftType + "' and '" + rightType + "'",
                            null
                    ));
                    return new Type("error", false);
                }
                return newBooleanType();
            }

            case "+", "-", "*", "/" -> {
                if (!leftType.getName().equals("int") || leftType.isArray() ||
                        !rightType.getName().equals("int") || rightType.isArray()) {
                    addReport(Report.newError(
                            Stage.SEMANTIC,
                            expr.getLine(),
                            expr.getColumn(),
                            "Operator '" + operator + "' applied to non-int operands: '" +
                                    leftType + "' and '" + rightType + "'",
                            null
                    ));
                    return new Type("error", false);
                }
                return newIntType();
            }

            case "==", "!=", "<", "<=", ">", ">=" -> {
                // Tipicamente estes operadores são usados com ints ou refs
                if (!leftType.getName().equals(rightType.getName()) || leftType.isArray() != rightType.isArray()) {
                    addReport(Report.newError(
                            Stage.SEMANTIC,
                            expr.getLine(),
                            expr.getColumn(),
                            "Incompatible types for comparison: '" +
                                    leftType + "' and '" + rightType + "'",
                            null
                    ));
                    return new Type("error", false);
                }
                return newBooleanType();
            }

            default -> {
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        expr.getLine(),
                        expr.getColumn(),
                        "Unsupported binary operator '" + operator + "'.",
                        null
                ));
                return new Type("error", false);
            }
        }
    }

    public static Type getVarRefExprType(JmmNode varRefExpr, SymbolTable table) {
        var currentMethod = varRefExpr.getAncestor(Kind.METHOD_DECL).orElseThrow().get("name");
        List<Symbol> fields = table.getFields();
        List<Symbol> locals = table.getLocalVariables(currentMethod);
        List<Symbol> params = table.getParameters(currentMethod);
        var varName = varRefExpr.get("name");

        for (var variable : locals) {
            if (variable.getName().equals(varName)) return variable.getType();
        }
        for (var field : fields) {
            if (field.getName().equals(varName)) return field.getType();
        }
        for (var param : params) {
            if (param.getName().equals(varName)) return param.getType();
        }

        for (String importName : table.getImports()) {
            if (importName.equals(varName)) return new Type(varName, false);
            var parts = importName.split("\\.");
            if (parts.length > 0 && parts[parts.length - 1].equals(varName)) return new Type(varName, false);
        }

        throw new RuntimeException("Variable not found: " + varName);
    }

    private Type getArrayType(JmmNode arrayNode, SymbolTable table) {
        if (arrayNode.getNumChildren() > 0) {
            var firstElement = arrayNode.getChild(0);
            var elementType = getExprType(firstElement, table);
            return new Type(elementType.getName(), true);
        }
        return new Type("int", true);
    }

    private Type getNewArrayType(JmmNode newArrayNode, SymbolTable table) {
        var elementTypeNode = newArrayNode.getChild(0);
        var elementType = convertType(elementTypeNode);
        return new Type(elementType.getName(), true);
    }

    public Type getMethodCallReturnType(JmmNode methodCallNode, SymbolTable table) {
        if (!methodCallNode.getKind().equals("MethodCall")) {
            throw new RuntimeException("Expected a MethodCall node: " + methodCallNode);
        }

        String methodName = methodCallNode.get("name");

        if (table.getMethods().contains(methodName)) {
            return table.getReturnType(methodName);
        }

        String superClass = table.getSuper();
        if (superClass != null && table.getMethods().contains(methodName)) {
            return table.getReturnType(methodName);
        }

        throw new RuntimeException("Method not found: " + methodName);
    }
}