package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.AJmmVisitor;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2025.ast.TypeUtils;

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
        addVisit(IMPORT_DECL, this::visitImportDecl);
        addVisit(CLASS_DECL, this::visitClass);
        addVisit(METHOD_DECL, this::visitMethodDecl);
        addVisit(PARAM, this::visitParam);
        addVisit(RETURN_STMT, this::visitReturn);
        addVisit(ASSIGN_STMT, this::visitAssignStmt);
        addVisit(VAR_DECL, this::defaultVisit);

        setDefaultVisit(this::defaultVisit);
    }


    private String visitAssignStmt(JmmNode node, Void unused) {
        // Check if the node has at least two children
        if (node.getNumChildren() < 2) {
            System.err.println("Warning: Assignment node does not have enough children. Skipping.");
            return "";
        }

        var rhs = exprVisitor.visit(node.getChild(1));

        StringBuilder code = new StringBuilder();

        // code to compute the children
        code.append(rhs.getComputation());

        // code to compute self
        // statement has type of lhs
        var left = node.getChild(0);

        // Check if the left child has a name attribute
        if (!left.hasAttribute("name")) {
            System.err.println("Warning: Left side of assignment does not have a name attribute. Skipping.");
            return "";
        }

        Type thisType = types.getExprType(left);
        String typeString = ollirTypes.toOllirType(thisType);
        var varCode = left.get("name") + typeString;

        code.append(varCode);
        code.append(SPACE);

        code.append(ASSIGN);
        code.append(typeString);
        code.append(SPACE);

        code.append(rhs.getCode());

        code.append(END_STMT);

        return code.toString();
    }


    private String visitReturn(JmmNode node, Void unused) {
        StringBuilder code = new StringBuilder();

        var expr = node.getNumChildren() > 0 ? exprVisitor.visit(node.getChild(0)) : OllirExprResult.EMPTY;

        // Get the return type from the expression or use int as fallback
        Type retType;
        if (node.getNumChildren() > 0) {
            retType = types.getExprType(node.getChild(0));
        } else {
            retType = TypeUtils.newIntType(); // Fallback to int if no expression
        }

        code.append(expr.getComputation());
        code.append("ret");
        code.append(ollirTypes.toOllirType(retType));
        code.append(SPACE);

        code.append(expr.getCode());

        code.append(END_STMT);

        return code.toString();
    }


    private String visitParam(JmmNode node, Void unused) {
        // Check if parameter is varargs
        boolean isVararg = node.getChildren().stream()
                .anyMatch(child -> "VarargsType".equals(child.getKind()));

        // Get type node (first child)
        JmmNode typeNode = node.getChild(0);
        String ollirType = ollirTypes.toOllirType(typeNode);

        // Handle varargs syntax
        if (isVararg) {
            ollirType = "varargs .array " + ollirType.replace(".array", "");
        }

        return node.get("name") + " " + ollirType;
    }


    private String visitMethodDecl(JmmNode node, Void unused) {
        StringBuilder code = new StringBuilder(".method ");

        // Handle access modifier (e.g., public/private)
        boolean isPublic = node.getBoolean("isPublic", true); // Default to public if not specified
        if (isPublic) {
            code.append("public ");
        } else {
            code.append("private ");
        }

        // Method name
        String methodName = node.get("name");
        code.append(methodName);

        // Parameters
        code.append("(");
        List<String> params = new ArrayList<>();
        for (JmmNode param : node.getChildren(PARAM)) {
            params.add(visit(param)); // Visit each parameter node
        }
        code.append(String.join(", ", params)).append(")");

        // Return type (from symbol table)
        Type returnType = table.getReturnType(methodName);
        String returnTypeOllir = ollirTypes.toOllirType(returnType);
        code.append(returnTypeOllir);

        code.append(L_BRACKET);

        // Method body (statements)
        String stmtsCode = node.getChildren(STMT).stream()
                .map(child -> visit(child))
                .collect(Collectors.joining("\n   ", "   ", ""));
        code.append(stmtsCode);

        code.append(R_BRACKET);
        code.append(NL);

        return code.toString();
    }


    private String visitClass(JmmNode node, Void unused) {

        StringBuilder code = new StringBuilder();

        code.append(NL);
        code.append(table.getClassName());

        // Add superclass if it exists
        if (table.getSuper() != null && !table.getSuper().isEmpty()) {
            code.append(" extends ").append(table.getSuper());
        }

        code.append(L_BRACKET);
        code.append(NL);
        code.append(NL);

        code.append(buildConstructor());
        code.append(NL);

        for (var child : node.getChildren(METHOD_DECL)) {
            var result = visit(child);
            code.append(result);
        }

        code.append(R_BRACKET);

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
}
