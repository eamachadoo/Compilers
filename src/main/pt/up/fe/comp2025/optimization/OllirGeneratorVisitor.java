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

        // Add visit method for ExprStmt nodes
        addVisit("ExprStmt", this::visitExprStmt);

//        setDefaultVisit(this::defaultVisit);
    }


    private String visitAssignStmt(JmmNode node, Void unused) {
        // Get left and right children - CORRECTED to match semantic analysis pattern
        String lhsVar = node.get("name");  // Get variable name directly from assign node
        JmmNode rhsExpr = node.getChild(0);  // First child is the RHS expression

        // Get types
        Type lhsType = types.getVarRefExprType(node, table);  // Get type from symbol table
        if (lhsType == null) {
            throw new RuntimeException("Unknown variable type for: " + lhsVar);
        }

        String ollirType = ollirTypes.toOllirType(lhsType);

        StringBuilder code = new StringBuilder();

        // Handle RHS expression
        OllirExprResult rhsResult = exprVisitor.visit(rhsExpr);
        code.append(rhsResult.getComputation());

        // Build assignment
        code.append(lhsVar).append(ollirType)        // LHS with type
                .append(" :=").append(ollirType)       // Assignment operator with type
                .append(" ").append(rhsResult.getCode()) // RHS value
                .append(END_STMT);                      // End statement

        return code.toString();
    }


    private String visitReturn(JmmNode node, Void unused) {
        StringBuilder code = new StringBuilder();

        // Get return type from method declaration
        var methodNode = node.getAncestor("MethodDecl").orElseThrow();
        Type returnType = table.getReturnType(methodNode.get("name"));

        // Handle return value if exists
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

        var typeCode = ollirTypes.toOllirType(node.getChild(0));
        var id = node.get("name");

        String code = id + typeCode;

        return code;
    }


    private String visitMethodDecl(JmmNode node, Void unused) {
        StringBuilder code = new StringBuilder();

        // Method modifiers
        boolean isPublic = node.getBoolean("isPublic", false);
        if (isPublic) {
            code.append(".method public ");
        } else {
            code.append(".method ");
        }

        // Method name
        code.append(node.get("name"));

        // Parameters
        code.append("(");
        String paramsCode = node.getChildren(PARAM).stream()
                .map(this::visit)
                .collect(Collectors.joining(", "));
        code.append(paramsCode);
        code.append(")");

        // Return type
        Type returnType = table.getReturnType(node.get("name"));
        code.append(ollirTypes.toOllirType(returnType));

        // Method body
        code.append(" {\n");

        // Statements
        String stmtsCode = node.getChildren(STMT).stream()
                .map(this::visit)
                .collect(Collectors.joining("\n    ", "    ", ""));
        code.append(stmtsCode);

        // Ensure there's at least a return statement
        if (node.getChildren(RETURN_STMT).isEmpty()) {
            code.append("\n    ret").append(ollirTypes.toOllirType(returnType)).append(";\n");
        }

        code.append("}\n");

        return code.toString();
    }


    private String visitClass(JmmNode node, Void unused) {
        StringBuilder code = new StringBuilder();

        // Class declaration
        code.append(table.getClassName());
        if (table.getSuper() != null) {
            code.append(" extends ").append(table.getSuper());
        }
        code.append(" {\n");

        // Constructor
        code.append(buildConstructor());
        code.append("\n");

        // Methods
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
        StringBuilder code = new StringBuilder();

        JmmNode targetExpr = node.getChild(0);
        String methodName = node.get("name");

        OllirExprResult targetResult = exprVisitor.visit(targetExpr);
        code.append(targetResult.getComputation());

        List<OllirExprResult> argResults = new ArrayList<>();
        for (int i = 1; i < node.getNumChildren(); i++) {
            OllirExprResult argResult = exprVisitor.visit(node.getChild(i));
            code.append(argResult.getComputation());
            argResults.add(argResult);
        }

        Type returnType;
        try {
            returnType = types.getExprType(node);
        } catch (RuntimeException e) {
            if (e.getMessage().startsWith("Method not found")) {
                String targetName = targetExpr.getKind().equals("VarRefExpr") ? targetExpr.get("name") : "";
                boolean isImported = table.getImports().stream()
                        .anyMatch(imp -> imp.endsWith("." + targetName) || imp.equals(targetName));

                if (isImported) {
                    returnType = TypeUtils.newVoidType();
                } else {
                    throw e;
                }
            } else {
                throw e;
            }
        }

        String returnOllirType = ollirTypes.toOllirType(returnType);

        String resultVar = ollirTypes.nextTemp() + returnOllirType;

        code.append(resultVar).append(" :=").append(returnOllirType).append(" invokestatic(");

        if (targetExpr.getKind().equals("VarRefExpr")) {
            code.append(targetExpr.get("name"));
        } else {
            code.append(targetResult.getCode());
        }

        code.append(", \"").append(methodName).append("\"");

        for (OllirExprResult arg : argResults) {
            code.append(", ").append(arg.getCode());
        }

        code.append(")").append(returnOllirType).append(END_STMT);

        return code.toString();
    }

    private String visitExprStmt(JmmNode node, Void unused) {
        JmmNode expr = node.getChild(0);

        if (expr.getKind().equals("MethodCall")) {
            StringBuilder code = new StringBuilder();
            JmmNode targetExpr = expr.getChild(0);
            String methodName = expr.get("name");
            OllirExprResult targetResult = exprVisitor.visit(targetExpr);
            code.append(targetResult.getComputation());
            List<OllirExprResult> argResults = new ArrayList<>();
            for (int i = 1; i < expr.getNumChildren(); i++) {
                OllirExprResult argResult = exprVisitor.visit(expr.getChild(i));
                code.append(argResult.getComputation());
                argResults.add(argResult);
            }

            Type returnType;
            try {
                returnType = types.getExprType(expr);
            } catch (RuntimeException e) {
                if (e.getMessage().startsWith("Method not found")) {
                    String targetName = targetExpr.getKind().equals("VarRefExpr") ? targetExpr.get("name") : "";
                    boolean isImported = table.getImports().stream()
                            .anyMatch(imp -> imp.endsWith("." + targetName) || imp.equals(targetName));

                    if (isImported) {
                        returnType = TypeUtils.newVoidType();
                    } else {
                        throw e;
                    }
                } else {
                    throw e;
                }
            }

            String returnOllirType = ollirTypes.toOllirType(returnType);

            code.append("invokestatic(");

            if (targetExpr.getKind().equals("VarRefExpr")) {
                code.append(targetExpr.get("name"));
            } else {
                code.append(targetResult.getCode());
            }

            code.append(", \"").append(methodName).append("\"");

            // Add arguments
            for (OllirExprResult arg : argResults) {
                code.append(", ").append(arg.getCode());
            }

            code.append(")").append(returnOllirType).append(END_STMT);

            return code.toString();
        }

        OllirExprResult exprResult = exprVisitor.visit(expr);
        return exprResult.getComputation();
    }
}
