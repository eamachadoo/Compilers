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
        addVisit(NEW_ARRAY, this::visitNewArray);
        addVisit("IntType", this::visitIntType);
        addVisit("BooleanLiteral", this::visitBooleanLiteral);
        addVisit("Length", this::visitLength);
        addVisit(ARRAY_ACCESS, this::visitArrayAccess);
        addVisit(METHOD_CALL, this::visitMethodCall);
        addVisit("SimpleMethodCall", this::visitMethodCall);
        addVisit("NewObject", this::visitNewObject);
        addVisit(ARRAY, this::visitArray);

        setDefaultVisit(this::defaultVisit);
    }

    private OllirExprResult visitInteger(JmmNode node, Void unused) {
        var intType = TypeUtils.newIntType();
        String ollirIntType = ollirTypes.toOllirType(intType);
        String code = node.get("name") + ollirIntType;
        return new OllirExprResult(code);
    }

    private OllirExprResult visitArray(JmmNode node, Void unused) {

        List<JmmNode> elems = node.getChildren();
        int length         = elems.size();

        Type elemType = types.getExprType(elems.get(0), table);
        Type arrType = new Type(elemType.getName(), true);

        String oElem = ollirTypes.toOllirType(elemType);
        String oArr = ollirTypes.toOllirType(arrType);

        String arrTemp = ollirTypes.nextTemp() + oArr;
        StringBuilder sb = new StringBuilder();

        sb.append(arrTemp).append(" :=").append(oArr)
                .append(" new(array, ").append(length).append(".i32)")
                .append(oArr).append(END_STMT);

        for (int i = 0; i < length; i++) {
            OllirExprResult e = visit(elems.get(i));
            sb.append(e.getComputation());
            sb.append(arrTemp).append('[').append(i).append(".i32]")
                    .append(oElem)
                    .append(" :=").append(oElem).append(' ')
                    .append(e.getCode()).append(END_STMT);
        }

        return new OllirExprResult(arrTemp, sb);
    }


    private OllirExprResult visitBinExpr(JmmNode node, Void unused) {
        String op = node.get("op");

        if (op.equals("&&")) {
            return visitLogicalAnd(node, unused);
        }
        if (node.getKind().equals("IntegerLiteral") || node.getKind().equals("BooleanLiteral")) {
            return visit(node);
        }

        var lhs = visit(node.getChild(0));
        var rhs = visit(node.getChild(1));

        StringBuilder computation = new StringBuilder();

        computation.append(lhs.getComputation());
        computation.append(rhs.getComputation());

        Type resType = types.getExprType(node,table);
        String resOllirType = ollirTypes.toOllirType(resType);
        String code = ollirTypes.nextTemp() + resOllirType;

        computation.append(code).append(SPACE)
                .append(ASSIGN).append(resOllirType).append(SPACE)
                .append(lhs.getCode()).append(SPACE);

        Type type = types.getExprType(node,table);
        computation.append(op).append(ollirTypes.toOllirType(type)).append(SPACE)
                .append(rhs.getCode()).append(END_STMT);

        return new OllirExprResult(code, computation);
    }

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
        Type type = TypeUtils.getVarRefExprType(node, table);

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

    private OllirExprResult visitIntType(JmmNode node, Void unused) {
        Type intType = TypeUtils.newIntType();
        return new OllirExprResult(intType.getName());
    }

    private OllirExprResult visitBooleanLiteral(JmmNode node, Void unused) {
        Type boolType = new Type("boolean", false);
        String ollirBoolType = ollirTypes.toOllirType(boolType);
        String value = node.get("name").equals("true") ? "1" : "0";

        return new OllirExprResult(value + ollirBoolType);
    }

    private String generateTempAssignment(String expression, String ollirType, StringBuilder computation) {
        String tempVar = ollirTypes.nextTemp() + ollirType;
        computation.append(tempVar).append(" :=").append(ollirType)
                .append(" ").append(expression).append(ollirType)
                .append(END_STMT);
        return tempVar;
    }

    private OllirExprResult visitLength(JmmNode node, Void unused) {
        JmmNode arrayExpr = node.getChild(0);
        OllirExprResult arrayResult = visit(arrayExpr);

        Type intType = TypeUtils.newIntType();
        String ollirIntType = ollirTypes.toOllirType(intType);

        StringBuilder computation = new StringBuilder();
        computation.append(arrayResult.getComputation());

        String tempVar = generateTempAssignment("arraylength(" + arrayResult.getCode() + ")", ollirIntType, computation);

        return new OllirExprResult(tempVar, computation);
    }

    private OllirExprResult visitArrayAccess(JmmNode node, Void unused) {
        JmmNode arrayExpr = node.getChild(0);
        JmmNode indexExpr = node.getChild(1);

        OllirExprResult arrayResult = visit(arrayExpr);
        OllirExprResult indexResult = visit(indexExpr);

        StringBuilder computation = new StringBuilder();
        computation.append(arrayResult.getComputation());
        computation.append(indexResult.getComputation());

        Type elementType = types.getExprType(node,table);
        String ollirElementType = ollirTypes.toOllirType(elementType);

        String tempVar = generateTempAssignment(arrayResult.getCode() + "[" + indexResult.getCode() + "]", ollirElementType, computation);

        return new OllirExprResult(tempVar, computation);
    }

    public String generateMethodCall(JmmNode node, boolean useTempVar) {

        boolean isSimpleCall = node.getKind().equals("SimpleMethodCall");
        StringBuilder code   = new StringBuilder();

        String targetCode;
        if (isSimpleCall) {
            targetCode = table.getClassName();
        } else {
            JmmNode targetExpr = node.getChild(0);
            OllirExprResult tgtRes = visit(targetExpr);
            code.append(tgtRes.getComputation());

            targetCode = targetExpr.getKind().equals(VAR_REF_EXPR.name())
                    ? targetExpr.get("name")
                    : tgtRes.getCode();
        }

        List<OllirExprResult> argResults = new ArrayList<>();
        int firstArg = isSimpleCall ? 0 : 1;
        for (int i = firstArg; i < node.getNumChildren(); i++) {
            OllirExprResult res = visit(node.getChild(i));
            code.append(res.getComputation());
            argResults.add(res);
        }

        List<String> argCodes = argResults.stream()
                .map(OllirExprResult::getCode)
                .filter(c -> !c.isBlank())
                .collect(Collectors.toList());

        Type retType;
        try {
            retType = types.getExprType(node, table);
        } catch (RuntimeException e) {
            retType = TypeUtils.newVoidType();
        }
        String ollirRet = ollirTypes.toOllirType(retType);

        if (useTempVar) {
            code.append(ollirTypes.nextTemp())
                    .append(ollirRet).append(" :=").append(ollirRet).append(' ');
        }

        code.append("invokestatic(")
                .append(targetCode)
                .append(", \"").append(node.get("name")).append("\"");

        if (!argCodes.isEmpty()) {
            code.append(", ").append(String.join(", ", argCodes));
        }

        code.append(')').append(ollirRet).append(END_STMT);
        return code.toString();
    }

    private OllirExprResult visitMethodCall(JmmNode node, Void unused) {
        String computation = generateMethodCall(node, true);
        String resultVar = computation.substring(0, computation.indexOf(" :="));
        return new OllirExprResult(resultVar, new StringBuilder(computation));
    }


    private OllirExprResult visitNewObject(JmmNode node, Void unused) {
        String className = node.get("name");

        Type objectType = new Type(className, false);
        String ollirObjectType = ollirTypes.toOllirType(objectType);

        StringBuilder computation = new StringBuilder();
        String tempVar = ollirTypes.nextTemp() + ollirObjectType;

        computation.append(tempVar).append(" :=").append(ollirObjectType)
                .append(" new(").append(className).append(")").append(ollirObjectType)
                .append(END_STMT);

        computation.append("invokespecial(").append(tempVar).append(",\"<init>\").V").append(END_STMT);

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
