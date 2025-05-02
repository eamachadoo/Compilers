package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.ast.PreorderJmmVisitor;
import pt.up.fe.comp2025.ast.TypeUtils;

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
        addVisit(NEW_ARRAY, this::visitNewArray);
        addVisit("IntType", this::visitIntType);
        addVisit("BooleanLiteral", this::visitBooleanLiteral);
        addVisit("Length", this::visitLength);
        addVisit(ARRAY_ACCESS, this::visitArrayAccess);

        setDefaultVisit(this::defaultVisit);
    }


    private OllirExprResult visitInteger(JmmNode node, Void unused) {
        var intType = TypeUtils.newIntType();
        String ollirIntType = ollirTypes.toOllirType(intType);
        String code = node.get("name") + ollirIntType;
        return new OllirExprResult(code);
    }


    private OllirExprResult visitBinExpr(JmmNode node, Void unused) {
        String op = node.get("op");

        if (op.equals("&&")) {
            return visitLogicalAnd(node, unused);
        }

        var lhs = visit(node.getChild(0));
        var rhs = visit(node.getChild(1));

        StringBuilder computation = new StringBuilder();

        computation.append(lhs.getComputation());
        computation.append(rhs.getComputation());

        Type resType = types.getExprType(node);
        String resOllirType = ollirTypes.toOllirType(resType);
        String code = ollirTypes.nextTemp() + resOllirType;

        computation.append(code).append(SPACE)
                .append(ASSIGN).append(resOllirType).append(SPACE)
                .append(lhs.getCode()).append(SPACE);

        Type type = types.getExprType(node);
        computation.append(op).append(ollirTypes.toOllirType(type)).append(SPACE)
                .append(rhs.getCode()).append(END_STMT);

        return new OllirExprResult(code, computation);
    }

    /**
     * Handles logical AND expressions with short-circuit evaluation.
     */
    private OllirExprResult visitLogicalAnd(JmmNode node, Void unused) {
        var lhs = visit(node.getChild(0));
        var rhs = visit(node.getChild(1));

        StringBuilder computation = new StringBuilder();

        computation.append(lhs.getComputation());

        Type boolType = new Type("boolean", false);
        String boolOllirType = ollirTypes.toOllirType(boolType);
        String resultVar = ollirTypes.nextTemp() + boolOllirType;
        String falseLabel = "and_false_" + ollirTypes.nextLabelId();
        String endLabel = "and_end_" + ollirTypes.nextLabelId();

        computation.append("if (").append(lhs.getCode()).append(" ==").append(boolOllirType).append(" 0").append(boolOllirType).append(") goto ").append(falseLabel).append(";\n");
        computation.append(rhs.getComputation());
        computation.append(resultVar).append(" :=").append(boolOllirType).append(" ").append(rhs.getCode()).append(";\n");
        computation.append("goto ").append(endLabel).append(";\n");
        computation.append(falseLabel).append(":\n");
        computation.append(resultVar).append(" :=").append(boolOllirType).append(" 0").append(boolOllirType).append(";\n");
        computation.append(endLabel).append(":\n");

        return new OllirExprResult(resultVar, computation);
    }


    private OllirExprResult visitVarRef(JmmNode node, Void unused) {
        String varName = node.get("name");
        Type type = types.getVarRefExprType(node, table);

        if (type == null) {
            throw new RuntimeException("Undefined variable: " + varName);
        }

        String methodName = node.getAncestor("MethodDecl")
                .map(m -> m.get("name"))
                .orElse(null);

        boolean isLocal = methodName != null && table.getLocalVariables(methodName).stream()
                .anyMatch(v -> v.getName().equals(varName));

        boolean isParam = methodName != null && table.getParameters(methodName).stream()
                .anyMatch(p -> p.getName().equals(varName));

        if (isLocal || isParam) {
            return new OllirExprResult(varName + ollirTypes.toOllirType(type));
        }

        boolean isField = table.getFields().stream()
                .anyMatch(f -> f.getName().equals(varName));

        if (isField) {
            String ollirType = ollirTypes.toOllirType(type);
            String temp = ollirTypes.nextTemp() + ollirType;
            StringBuilder computation = new StringBuilder();
            computation.append(temp).append(" :=").append(ollirType)
                    .append(" getfield(this, ").append(varName).append(ollirType).append(")")
                    .append(ollirType).append(";\n");

            return new OllirExprResult(temp, computation);
        }

        if (table.getImports().stream().anyMatch(imp -> imp.endsWith("." + varName) || imp.equals(varName))) {
            return new OllirExprResult(varName);
        }

        throw new RuntimeException("Unresolved variable: " + varName);
    }

    /**
     * Handles new array expressions like 'new int[1]'.
     */
    private OllirExprResult visitNewArray(JmmNode node, Void unused) {
        JmmNode sizeExpr = node.getChild(1);
        OllirExprResult sizeResult = visit(sizeExpr);

        JmmNode typeNode = node.getChild(0);
        Type elementType = TypeUtils.convertType(typeNode);
        Type arrayType = new Type(elementType.getName(), true);
        String ollirArrayType = ollirTypes.toOllirType(arrayType);

        StringBuilder computation = new StringBuilder();
        computation.append(sizeResult.getComputation());

        String tempVar = ollirTypes.nextTemp() + ollirArrayType;

        computation.append(tempVar).append(" :=").append(ollirArrayType)
                .append(" new(array, ").append(sizeResult.getCode()).append(")").append(ollirArrayType)
                .append(END_STMT);

        return new OllirExprResult(tempVar, computation);
    }

    /**
     * Handles IntType nodes, which represent the type 'int' in the AST.
     */
    private OllirExprResult visitIntType(JmmNode node, Void unused) {
        Type intType = TypeUtils.newIntType();
        return new OllirExprResult(intType.getName());
    }

    /**
     * Handles boolean literals (true/false).
     */
    private OllirExprResult visitBooleanLiteral(JmmNode node, Void unused) {
        Type boolType = new Type("boolean", false);
        String ollirBoolType = ollirTypes.toOllirType(boolType);
        String value = node.get("name").equals("true") ? "1" : "0";

        return new OllirExprResult(value + ollirBoolType);
    }

    /**
     * Handles array length operations like 'array.length'.
     */
    private OllirExprResult visitLength(JmmNode node, Void unused) {
        JmmNode arrayExpr = node.getChild(0);
        OllirExprResult arrayResult = visit(arrayExpr);

        Type intType = TypeUtils.newIntType();
        String ollirIntType = ollirTypes.toOllirType(intType);

        StringBuilder computation = new StringBuilder();
        computation.append(arrayResult.getComputation());

        String tempVar = ollirTypes.nextTemp() + ollirIntType;

        computation.append(tempVar).append(" :=").append(ollirIntType)
                .append(" arraylength(").append(arrayResult.getCode()).append(")").append(ollirIntType)
                .append(END_STMT);

        return new OllirExprResult(tempVar, computation);
    }

    /**
     * Handles array access operations like 'array[index]'.
     */
    private OllirExprResult visitArrayAccess(JmmNode node, Void unused) {
        JmmNode arrayExpr = node.getChild(0);
        JmmNode indexExpr = node.getChild(1);

        OllirExprResult arrayResult = visit(arrayExpr);
        OllirExprResult indexResult = visit(indexExpr);

        StringBuilder computation = new StringBuilder();
        computation.append(arrayResult.getComputation());
        computation.append(indexResult.getComputation());

        Type elementType = types.getExprType(node);
        String ollirElementType = ollirTypes.toOllirType(elementType);

        String tempVar = ollirTypes.nextTemp() + ollirElementType;

        computation.append(tempVar).append(" :=").append(ollirElementType)
                .append(" ").append(arrayResult.getCode()).append("[")
                .append(indexResult.getCode()).append("]").append(ollirElementType)
                .append(END_STMT);

        return new OllirExprResult(tempVar, computation);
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

}
