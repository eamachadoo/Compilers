package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.AJmmVisitor;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2025.ast.TypeUtils;
import pt.up.fe.comp2025.ast.NodeUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import static pt.up.fe.comp2025.ast.Kind.*;

/**
 * Generates OLLIR code from JmmNodes that are not expressions.
 */
public class OllirGeneratorVisitor extends AJmmVisitor<Void, String> {

    private static final String SPACE = " ";
    private static final String ASSIGN = ":=";
    private final String END_STMT = ";\n";
    private final String NL = "\n";
    private final String L_BRACKET = " {\n";
    private final String R_BRACKET = "}\n";


    private final SymbolTable table;

    private final TypeUtils types;
    private final OptUtils ollirTypes;


    private final OllirExprGeneratorVisitor exprVisitor;

    public OllirGeneratorVisitor(SymbolTable table) {
        this.table = table;
        this.types = new TypeUtils(table);
        this.ollirTypes = new OptUtils(types);
        exprVisitor = new OllirExprGeneratorVisitor(table);
    }


    @Override
    protected void buildVisitor() {

        addVisit(PROGRAM, this::visitProgram);
        addVisit(CLASS_DECL, this::visitClass);
        addVisit(METHOD_DECL, this::visitMethodDecl);
        addVisit(PARAM, this::visitParam);
        addVisit(RETURN_STMT, this::visitReturn);
        addVisit(ASSIGN_STMT, this::visitAssignStmt);
        addVisit(IMPORT_DECL, this::visitImportDecl);
        addVisit(METHOD_CALL, this::visitMethodCall);
        addVisit("SimpleMethodCall", this::visitMethodCall);
        addVisit("ExprStmt", this::visitExprStmt);
        addVisit(IF_STMT, this::visitIfStmtOrSwitch);
        addVisit("WhileStmt", this::visitWhileStmt);
        addVisit("ArrayAssignStmt", this::visitArrayAssignStmt);
        addVisit(STMT, this::visitStmt);
        addVisit(VAR_DECL, this::visitVarDecl);

        setDefaultVisit(this::defaultVisit);
    }

    private String visitStmt(JmmNode node, Void unused) {
        StringBuilder code = new StringBuilder();
        for (JmmNode child : node.getChildren()) {
            code.append(visit(child));
        }
        return code.toString();
    }

    private String visitVarDecl(JmmNode node, Void unused) {
        StringBuilder code = new StringBuilder();

        String varName = node.get("name");
        Type   varType = TypeUtils.convertType(node.getChild(0));
        String ollirType = ollirTypes.toOllirType(varType);

        if (node.getNumChildren() > 1) {
            JmmNode initExpr = node.getChild(1);
            OllirExprResult rhs = exprVisitor.visit(initExpr);

            code.append(rhs.getComputation());

            String methodName = node.getAncestor("MethodDecl")
                    .map(m -> m.get("name"))
                    .orElse(null);
            boolean isField =
                    methodName == null ||
                            table.getFields().stream()
                                    .anyMatch(f -> f.getName().equals(varName));

            if (isField) {
                code.append("putfield(this, ")
                        .append(varName).append(ollirType)
                        .append(", ").append(rhs.getCode()).append(")")
                        .append(ollirType).append(END_STMT);
            } else {
                code.append(varName).append(ollirType)
                        .append(" :=").append(ollirType)
                        .append(' ').append(rhs.getCode())
                        .append(END_STMT);
            }
        }

        return code.toString();
    }

    private String visitAssignStmt(JmmNode node, Void unused) {
        JmmNode rhsExpr = node.getChild(0);
        StringBuilder code = new StringBuilder();

        if (node.getKind().equals(ARRAY_ACCESS.name())) {
            JmmNode arrayExpr = node.getChild(0);
            JmmNode indexExpr = node.getChild(1);

            OllirExprResult arrayResult = exprVisitor.visit(arrayExpr);
            OllirExprResult indexResult = exprVisitor.visit(indexExpr);
            OllirExprResult rhsResult = exprVisitor.visit(rhsExpr);

            code.append(arrayResult.getComputation());
            code.append(indexResult.getComputation());
            code.append(rhsResult.getComputation());

            Type elementType = types.getExprType(rhsExpr,table);
            String ollirElementType = ollirTypes.toOllirType(elementType);

            code.append(arrayResult.getCode()).append("[").append(indexResult.getCode()).append("]")
                    .append(ollirElementType).append(" :=").append(ollirElementType)
                    .append(" ").append(rhsResult.getCode())
                    .append(END_STMT);

            return code.toString();
        }

        String lhsVar = node.get("name");
        String methodName = node.getAncestor("MethodDecl")
                .map(m -> m.get("name"))
                .orElse(null);

        Type lhsType = TypeUtils.getVarRefExprType(node, table);
        if (lhsType == null) {
            throw new RuntimeException("Unknown variable type for: " + lhsVar);
        }

        String ollirType = ollirTypes.toOllirType(lhsType);

        OllirExprResult rhsResult = exprVisitor.visit(rhsExpr);
        code.append(rhsResult.getComputation());

        boolean isLocal = methodName != null && table.getLocalVariables(methodName).stream()
                .anyMatch(v -> v.getName().equals(lhsVar));

        boolean isParam = methodName != null && table.getParameters(methodName).stream()
                .anyMatch(p -> p.getName().equals(lhsVar));

        if (!isLocal && !isParam) {
            code.append("putfield(this, ")
                    .append(lhsVar).append(ollirType).append(", ")
                    .append(rhsResult.getCode()).append(")")
                    .append(ollirType).append(END_STMT);
        } else {
            code.append(lhsVar).append(ollirType)
                    .append(" :=").append(ollirType)
                    .append(" ").append(rhsResult.getCode())
                    .append(END_STMT);
        }

        return code.toString();
    }



    private String visitReturn(JmmNode node, Void unused) {
        StringBuilder code = new StringBuilder();

        var methodNode = node.getAncestor("MethodDecl").orElseThrow();
        Type returnType = table.getReturnType(methodNode.get("name"));

        if (node.getNumChildren() > 0) {
            var exprResult = exprVisitor.visit(node.getChild(0));
            code.append(exprResult.getComputation());
            code.append("ret").append(ollirTypes.toOllirType(returnType)).append(" ");
            code.append(exprResult.getCode());
        } else {
            code.append("ret").append(ollirTypes.toOllirType(returnType));
        }

        code.append(";\n");

        return code.toString();
    }


    private String visitParam(JmmNode node, Void unused) {
        var typeNode = node.getChild(0);
        var type = TypeUtils.convertType(typeNode); // this handles arrays like String[]
        var typeCode = ollirTypes.toOllirType(type); // correctly gives `.array.String` for String[]
        var id = node.get("name");

        return id + typeCode;
    }

    private String visitMethodDecl(JmmNode node, Void unused) {
        StringBuilder code = new StringBuilder();

        boolean isPublic = node.getBoolean("isPublic", false);
        if (isPublic) {
            code.append(".method public ");
        } else {
            code.append(".method ");
        }

        String methodName = node.get("name");

        code.append(methodName);

        code.append("(");
        String paramsCode = node.getChildren(PARAM).stream()
                .map(this::visit)
                .collect(Collectors.joining(", "));
        code.append(paramsCode);
        code.append(")");

        Type returnType = table.getReturnType(node.get("name"));
        code.append(ollirTypes.toOllirType(returnType));

        code.append(" {\n");

        for (JmmNode stmt : node.getChildren(STMT)) {
            String stmtCode = visit(stmt);

            String[] lines = stmtCode.split("\n");
            for (String line : lines) {
                if (!line.trim().isEmpty()) {
                    code.append("    ").append(line).append("\n");
                }
            }
        }

        if (node.getChildren(RETURN_STMT).isEmpty()) {
            code.append("    ret").append(ollirTypes.toOllirType(returnType)).append(";\n");
        }

        code.append("}\n");

        return code.toString();
    }


    private String visitClass(JmmNode node, Void unused) {
        StringBuilder code = new StringBuilder();

        code.append(table.getClassName());
        if (table.getSuper() != null) {
            code.append(" extends ").append(table.getSuper());
        }
        code.append(" {\n");

        for (Symbol field : table.getFields()) {
            String fieldName = field.getName();
            String fieldType = ollirTypes.toOllirType(field.getType());
            code.append(".field public ").append(fieldName).append(fieldType).append(";\n");
        }
        code.append("\n");

        code.append(buildConstructor());
        code.append("\n");

        for (var method : table.getMethods()) {
            var methodNode = node.getChildren().stream()
                    .filter(child -> child.getKind().equals("MethodDecl") && child.get("name").equals(method))
                    .findFirst()
                    .orElseThrow();
            code.append(visit(methodNode));
        }

        code.append("}\n");
        return code.toString();
    }



    private String buildConstructor() {

        return """
                .construct %s().V {
                    invokespecial(this, "<init>").V;
                }
                """.formatted(table.getClassName());
    }


    private String visitProgram(JmmNode node, Void unused) {

        StringBuilder code = new StringBuilder();

        node.getChildren().stream()
                .map(this::visit)
                .forEach(code::append);

        return code.toString();
    }

    /**
     * Default visitor. Visits every child node and return an empty string.
     *
     * @param node
     * @param unused
     * @return
     */
    private String defaultVisit(JmmNode node, Void unused) {

        for (var child : node.getChildren()) {
            visit(child);
        }

        return "";
    }

    private String visitImportDecl(JmmNode node, Void unused) {
        StringBuilder code = new StringBuilder();

        code.append("import ");
        String importName = node.get("name");
        code.append(((importName.substring(1, importName.length()-1)).replace(',','.').trim()).replaceAll("\\s+", ""));
        code.append(';');
        code.append(NL);

        return code.toString();
    }

    private String visitMethodCall(JmmNode node, Void unused) {
        return buildMethodCall(node, true);
    }

    private String visitExprStmt(JmmNode node, Void unused) {
        JmmNode expr = node.getChild(0);

        if (expr.getKind().equals("MethodCall")       ||
                expr.getKind().equals("SimpleMethodCall")) {
            return buildMethodCall(expr, false);
        }

        OllirExprResult res = exprVisitor.visit(expr);
        return res.getComputation();
    }


    private String buildMethodCall(JmmNode expr, boolean useTempVar) {
        return exprVisitor.generateMethodCall(expr, useTempVar);
    }

    private String visitIfStmtOrSwitch(JmmNode node, Void unused) {
        if (isSwitchLike(node)) {
            return visitSwitchLikeIf(node, unused);
        } else {
            return visitIfStmt(node, unused);
        }
    }

    private String visitIfStmt(JmmNode node, Void unused) {
        if (isSwitchLike(node)) {
            return visitSwitchLikeIf(node, unused);
        }

        StringBuilder code = new StringBuilder();
        JmmNode condExpr = node.getChild(0);
        OllirExprResult condResult = exprVisitor.visit(condExpr);
        code.append(condResult.getComputation());

        String elseLabel = "else_" + ollirTypes.nextLabelId();
        String endLabel = "endif_" + ollirTypes.nextLabelId();

        code.append("if (").append(condResult.getCode()).append(") goto ").append(elseLabel).append(";\n");

        JmmNode thenBlock = node.getChild(1);
        for (JmmNode stmt : thenBlock.getChildren()) {
            code.append(visit(stmt));
        }

        code.append("goto ").append(endLabel).append(";\n");

        code.append(elseLabel).append(":\n");
        if (node.getNumChildren() > 2) {
            JmmNode elseBlock = node.getChild(2);
            for (JmmNode stmt : elseBlock.getChildren()) {
                code.append(visit(stmt));
            }
        }

        code.append(endLabel).append(":\n");

        return code.toString();
    }

    private boolean isSwitchLike(JmmNode node) {
        JmmNode current = node;
        while (current.getNumChildren() > 2) {
            JmmNode elseBlock = current.getChild(2);
            if (elseBlock.getNumChildren() == 1 && elseBlock.getChild(0).getKind().equals("IfStmt")) {
                current = elseBlock.getChild(0);
            } else {
                return true;
            }
        }
        return false;
    }

    private String visitSwitchLikeIf(JmmNode node, Void unused) {
        StringBuilder code = new StringBuilder();

        List<JmmNode> ifChain = new ArrayList<>();
        JmmNode current = node;

        while (current != null && current.getKind().equals("IfStmt")) {
            ifChain.add(current);
            if (current.getNumChildren() > 2 && current.getChild(2).getKind().equals("IfStmt")) {
                current = current.getChild(2);
            } else {
                break;
            }
        }

        String endLabel = "endif_" + ollirTypes.nextLabelId();

        for (int i = 0; i < ifChain.size(); i++) {
            JmmNode ifNode = ifChain.get(i);
            String thenLabel = "then_" + ollirTypes.nextLabelId();
            String elseLabel = (i == ifChain.size() - 1) ? endLabel : "else_" + ollirTypes.nextLabelId();

            OllirExprResult condResult = exprVisitor.visit(ifNode.getChild(0));
            code.append(condResult.getComputation());
            code.append("if (").append(condResult.getCode()).append(") goto ").append(thenLabel).append(";\n");
            code.append("goto ").append(elseLabel).append(";\n");

            code.append(thenLabel).append(":\n");
            for (JmmNode stmt : ifNode.getChild(1).getChildren()) {
                code.append(visit(stmt));
            }
            code.append("goto ").append(endLabel).append(";\n");

            code.append(elseLabel).append(":\n");

            if (i == ifChain.size() - 1 && ifNode.getNumChildren() > 2 && !ifNode.getChild(2).getKind().equals("IfStmt")) {
                for (JmmNode stmt : ifNode.getChild(2).getChildren()) {
                    code.append(visit(stmt));
                }
            }
        }

        code.append(endLabel).append(":\n");

        return code.toString();
    }

    private String visitArrayAssignStmt(JmmNode node, Void unused) {
        String arrayName = node.get("name");

        JmmNode indexExpr = node.getChild(0);
        JmmNode valueExpr = node.getChild(1);

        String methodName = node.getAncestor("MethodDecl")
                .map(m -> m.get("name"))
                .orElse(null);

        Type arrayType = null;
        if (methodName != null) {
            arrayType = table.getLocalVariables(methodName).stream()
                    .filter(v -> v.getName().equals(arrayName))
                    .map(Symbol::getType)
                    .findFirst()
                    .orElse(null);

            if (arrayType == null) {
                arrayType = table.getParameters(methodName).stream()
                        .filter(p -> p.getName().equals(arrayName))
                        .map(Symbol::getType)
                        .findFirst()
                        .orElse(null);
            }
        }

        if (arrayType == null) {
            arrayType = table.getFields().stream()
                    .filter(f -> f.getName().equals(arrayName))
                    .map(Symbol::getType)
                    .findFirst()
                    .orElse(null);
        }

        if (arrayType == null) {
            throw new RuntimeException("Unknown array variable: " + arrayName);
        }

        Type elementType = new Type(arrayType.getName(), false);
        String ollirElementType = ollirTypes.toOllirType(elementType);
        String ollirArrayType = ollirTypes.toOllirType(arrayType);

        StringBuilder code = new StringBuilder();

        OllirExprResult indexResult = exprVisitor.visit(indexExpr);
        code.append(indexResult.getComputation());

        OllirExprResult valueResult = exprVisitor.visit(valueExpr);
        code.append(valueResult.getComputation());

        code.append(arrayName).append(ollirArrayType).append("[")
                .append(indexResult.getCode()).append("]")
                .append(ollirElementType).append(" :=").append(ollirElementType)
                .append(" ").append(valueResult.getCode())
                .append(END_STMT);

        return code.toString();
    }

    private String visitWhileStmt(JmmNode node, Void unused) {
        StringBuilder code = new StringBuilder();
        String loopStartLabel = "loop_" + ollirTypes.nextLabelId();
        String loopEndLabel = "endloop_" + ollirTypes.nextLabelId();

        code.append(loopStartLabel).append(":\n");

        JmmNode condExpr = node.getChild(0);
        OllirExprResult condResult = exprVisitor.visit(condExpr);
        code.append(condResult.getComputation());
        code.append("if (").append(condResult.getCode()).append(") goto ").append(loopEndLabel).append(";\n");

        JmmNode bodyStmt = node.getChild(1);
        if (bodyStmt.getKind().equals("BlockStmt")) {
            for (JmmNode stmt : bodyStmt.getChildren()) {
                code.append(visit(stmt));
            }
        } else {
            code.append(visit(bodyStmt));
        }

        code.append("goto ").append(loopStartLabel).append(";\n");
        code.append(loopEndLabel).append(":\n");

        return code.toString();
    }
}
