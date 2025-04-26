package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.ast.PreorderJmmVisitor;
import pt.up.fe.comp2025.ast.TypeUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import static pt.up.fe.comp2025.ast.Kind.*;

/**
 * Generates OLLIR code from JmmNodes that are expressions.
 */
public class OllirExprGeneratorVisitor extends PreorderJmmVisitor<Void, OllirExprResult> {

    private static final String SPACE = " ";
    private static final String ASSIGN = ":=";
    private final String END_STMT = ";\n";

    private final SymbolTable table;

    private final TypeUtils types;
    private final OptUtils ollirTypes;


    public OllirExprGeneratorVisitor(SymbolTable table) {
        this.table = table;
        this.types = new TypeUtils(table);
        this.ollirTypes = new OptUtils(types);
    }


    @Override
    protected void buildVisitor() {
        addVisit(VAR_REF_EXPR, this::visitVarRef);
        addVisit(BINARY_EXPR, this::visitBinExpr);
        addVisit(INTEGER_LITERAL, this::visitInteger);
        addVisit(METHOD_CALL, this::visitMethodCall);
        addVisit(BOOLEAN_LITERAL, this::visitBool);
        addVisit("ArrayAccess", this::visitArrayAccess);

        setDefaultVisit(this::defaultVisit);
    }

    private OllirExprResult visitBool(JmmNode node, Void unused) {
        String boolType = ollirTypes.toOllirType(TypeUtils.newBooleanType());
        String value = node.get("name");
        String code = value + boolType;
        return new OllirExprResult(code);
    }

    private OllirExprResult visitInteger(JmmNode node, Void unused) {
        var intType = TypeUtils.newIntType();
        String ollirIntType = ollirTypes.toOllirType(intType);

        // Try different attribute names that might be used to store the integer value
        String value;
        try {
            if (node.hasAttribute("value")) {
                value = node.get("value");
            } else if (node.hasAttribute("val")) {
                value = node.get("val");
            } else if (node.hasAttribute("intValue")) {
                value = node.get("intValue");
            } else if (node.getKind().equals("IntegerLiteral") && node.toString().matches("\\d+")) {
                // If the node is an IntegerLiteral and its string representation is a number, use that
                value = node.toString();
            } else {
                // Try to extract a number from the node's string representation
                String nodeStr = node.toString();
                if (nodeStr != null && !nodeStr.isEmpty()) {
                    // Extract digits from the string
                    String digits = nodeStr.replaceAll("\\D", "");
                    if (!digits.isEmpty()) {
                        value = digits;
                    } else {
                        // Default to 0 if no digits are found
                        System.err.println("Warning: IntegerLiteral node does not have a value attribute. Using 0 as default.");
                        value = "0";
                    }
                } else {
                    // Default to 0 if no attribute is found
                    System.err.println("Warning: IntegerLiteral node does not have a value attribute. Using 0 as default.");
                    value = "0";
                }
            }
        } catch (Exception e) {
            System.err.println("Error getting value from IntegerLiteral node: " + e.getMessage());
            value = "0";
        }

        String code = value + ollirIntType;
        return new OllirExprResult(code);
    }


    private OllirExprResult visitBinExpr(JmmNode node, Void unused) {

        var lhs = visit(node.getChild(0));
        var rhs = visit(node.getChild(1));

        StringBuilder computation = new StringBuilder();

        // code to compute the children
        computation.append(lhs.getComputation());
        computation.append(rhs.getComputation());

        // code to compute self
        Type resType = types.getExprType(node);
        String resOllirType = ollirTypes.toOllirType(resType);
        String code = ollirTypes.nextTemp() + resOllirType;

        computation.append(code).append(SPACE)
                .append(ASSIGN).append(resOllirType).append(SPACE)
                .append(lhs.getCode()).append(SPACE);

        Type type = types.getExprType(node);
        computation.append(node.get("op")).append(ollirTypes.toOllirType(type)).append(SPACE)
                .append(rhs.getCode()).append(END_STMT);

        return new OllirExprResult(code, computation);
    }


    private OllirExprResult visitVarRef(JmmNode node, Void unused) {

        var id = node.get("name");
        Type type = types.getExprType(node);
        String ollirType = ollirTypes.toOllirType(type);

        String code = id + ollirType;

        return new OllirExprResult(code);
    }

    /**
     * Visitor for method calls.
     *
     * @param node
     * @param unused
     * @return
     */
    private OllirExprResult visitMethodCall(JmmNode node, Void unused) {
        StringBuilder computation = new StringBuilder();

        // Get method name
        String methodName = node.get("name");

        // Get target object (if any)
        JmmNode targetNode = null;
        if (node.getNumChildren() > 0 && !node.getChild(0).getKind().equals("Argument")) {
            targetNode = node.getChild(0);
        }

        // Get arguments
        List<JmmNode> args = new ArrayList<>();
        for (int i = 0; i < node.getNumChildren(); i++) {
            JmmNode child = node.getChild(i);
            if (child.getKind().equals("Argument") || (i > 0 && targetNode != null)) {
                args.add(child);
            }
        }

        // Process arguments
        List<String> argCodes = new ArrayList<>();
        for (JmmNode arg : args) {
            OllirExprResult argResult = visit(arg);
            computation.append(argResult.getComputation());
            argCodes.add(argResult.getCode());
        }

        // Determine return type
        Type returnType;
        try {
            returnType = types.getMethodCallReturnType(node);
        } catch (Exception e) {
            // Default to void if method not found
            returnType = TypeUtils.newVoidType();
        }
        String returnTypeOllir = ollirTypes.toOllirType(returnType);

        // Generate invocation code
        String targetCode;
        if (targetNode != null) {
            OllirExprResult targetResult = visit(targetNode);
            computation.append(targetResult.getComputation());
            targetCode = targetResult.getCode();
        } else {
            // Static method call
            if (methodName.contains(".")) {
                targetCode = methodName.substring(0, methodName.lastIndexOf("."));
                methodName = methodName.substring(methodName.lastIndexOf(".") + 1);
            } else {
                targetCode = "this";
            }
        }

        // Create temporary variable for result if needed
        String resultCode;
        if (!returnType.getName().equals("void")) {
            resultCode = ollirTypes.nextTemp() + returnTypeOllir;
            computation.append(resultCode).append(" :=").append(returnTypeOllir).append(" ");
        } else {
            resultCode = "";
        }

        // Build invocation
        // For static method calls to imported classes, use just the class name without package
        if (targetCode.contains(".")) {
            targetCode = targetCode.substring(targetCode.lastIndexOf(".") + 1);
        }
        computation.append("invokestatic(").append(targetCode).append(", \"")
                .append(methodName).append("\"");

        // Add arguments
        if (!argCodes.isEmpty()) {
            computation.append(", ");
            computation.append(String.join(", ", argCodes));
        }

        computation.append(")").append(returnTypeOllir).append(END_STMT);

        return new OllirExprResult(resultCode, computation);
    }

    /**
     * Default visitor. Visits every child node and return an empty result.
     *
     * @param node
     * @param unused
     * @return
     */
    private OllirExprResult defaultVisit(JmmNode node, Void unused) {

        for (var child : node.getChildren()) {
            visit(child);
        }

        return OllirExprResult.EMPTY;
    }

    /**
     * Visitor for array access expressions.
     *
     * @param node The array access node
     * @param unused Unused parameter
     * @return The OLLIR expression result
     */
    private OllirExprResult visitArrayAccess(JmmNode node, Void unused) {
        StringBuilder computation = new StringBuilder();

        // Get the base array expression
        JmmNode baseExpr = node.getChild(0);
        OllirExprResult baseResult = visit(baseExpr);
        computation.append(baseResult.getComputation());

        // Get the index expression
        JmmNode indexExpr = node.getChild(1);
        OllirExprResult indexResult = visit(indexExpr);
        computation.append(indexResult.getComputation());

        // Determine the element type (array element type)
        Type arrayType = types.getExprType(baseExpr);
        Type elementType = new Type(arrayType.getName(), false);
        String elementTypeOllir = ollirTypes.toOllirType(elementType);

        // Create a temporary variable for the array access result
        String resultCode = ollirTypes.nextTemp() + elementTypeOllir;
        computation.append(resultCode).append(" :=").append(elementTypeOllir).append(" ")
                .append(baseResult.getCode()).append("[").append(indexResult.getCode()).append("]")
                .append(END_STMT);

        return new OllirExprResult(resultCode, computation);
    }

}
