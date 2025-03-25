package pt.up.fe.comp2025.symboltable;

import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.comp2025.ast.TypeUtils;
import pt.up.fe.specs.util.SpecsCheck;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static pt.up.fe.comp2025.ast.Kind.*;

public class JmmSymbolTableBuilder {

    // In case we want to already check for some semantic errors during symbol table building.
    private List<Report> reports;

    public List<Report> getReports() {
        return reports;
    }

    private static Report newError(JmmNode node, String message) {
        return Report.newError(
                Stage.SEMANTIC,
                node.getLine(),
                node.getColumn(),
                message,
                null);
    }

    public JmmSymbolTable build(JmmNode root) {
        reports = new ArrayList<>();

        SpecsCheck.checkArgument(Kind.PROGRAM.check(root), () -> "Expected a PROGRAM node: " + root);

        var classDecl = root.getChildren().stream()
                .filter(child -> Kind.CLASS_DECL.check(child))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("No class declaration found in the program."));

        String className = classDecl.get("name");
        String superClass = classDecl.hasAttribute("superName") ? classDecl.get("superName") : null;
        var methods = buildMethods(classDecl);
        var returnTypes = buildReturnTypes(classDecl);
        var params = buildParams(classDecl);
        var locals = buildLocals(classDecl);
        var imports = buildImports(root);
        var fields = buildFields(classDecl);

        return new JmmSymbolTable(className, superClass, methods, returnTypes, params, locals, imports, fields);
    }


    private Map<String, Type> buildReturnTypes(JmmNode classDecl) {
        Map<String, Type> map = new HashMap<>();

        for (var method : classDecl.getChildren(METHOD_DECL)) {
            var name = method.get("name");
            var typeNodes = method.getChildren(TYPE);
            var returnType = TypeUtils.convertType(typeNodes.getFirst());
            map.put(name, returnType);
        }

        return map;
    }


    private Map<String, List<Symbol>> buildParams(JmmNode classDecl) {
        Map<String, List<Symbol>> map = new HashMap<>();

        for (var method : classDecl.getChildren(METHOD_DECL)) {
            var name = method.get("name");

            List<Symbol> params = new ArrayList<>();
            for (var paramNode : method.getChildren(PARAM)) {
                var typeNode = paramNode.getChild(0);
                var type = TypeUtils.convertType(typeNode);

                if (paramNode.getKind().equals("VarargsType")) {
                    type = new Type(type.getName(), true);
                }

                var paramName = paramNode.get("name");
                params.add(new Symbol(type, paramName));
            }

            map.put(name, params);
        }

        return map;
    }

    private Map<String, List<Symbol>> buildLocals(JmmNode classDecl) {
        Map<String, List<Symbol>> map = new HashMap<>();

        for (var method : classDecl.getChildren(METHOD_DECL)) {
            var name = method.get("name");

            List<Symbol> locals = new ArrayList<>();
            for (var varDeclNode : method.getChildren(VAR_DECL)) {
                var typeNode = varDeclNode.getChild(0);
                var type = TypeUtils.convertType(typeNode);

                var varName = varDeclNode.get("name");

                locals.add(new Symbol(type, varName));
            }

            map.put(name, locals);
        }

        return map;
    }

    private List<String> buildMethods(JmmNode classDecl) {

        var methods = classDecl.getChildren(METHOD_DECL).stream()
                .map(method -> method.get("name"))
                .toList();

        return methods;
    }

    private static List<String> buildImports(JmmNode root) {
        List<JmmNode> importList = root.getChildren("ImportDecl");
        return importList.stream().map(node -> node.get("ID")).toList();
    }

    /*private static List<String> buildImports(JmmNode root) {
        List<JmmNode> importList = root.getChildren("ImportDecl");
        var imports =  importList.stream()
                .map(node -> node.getChildren("ID").stream()
                        .map(idNode -> idNode.get("name"))
                        .collect(Collectors.joining(".")))
                .toList();
        System.out.println(imports);
        return imports;
    }*/


    private List<Symbol> buildFields(JmmNode classDecl) {
        List<Symbol> fields = new ArrayList<>();

        for (var fieldNode : classDecl.getChildren(VAR_DECL)) {
            var typeNode = fieldNode.getChild(0);
            var type = TypeUtils.convertType(typeNode);

            var fieldName = fieldNode.get("name");

            fields.add(new Symbol(type, fieldName));
        }

        return fields;
    }

}
