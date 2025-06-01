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

/**
 * Builds a symbol table for the whole program, including correct handling of array types.
 */
public class JmmSymbolTableBuilder {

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
                null
        );
    }

    public JmmSymbolTable build(JmmNode root) {
        reports = new ArrayList<>();

        SpecsCheck.checkArgument(PROGRAM.check(root), () -> "Expected a PROGRAM node: " + root);

        var classDecl = root.getChildren().stream()
                .filter(child -> CLASS_DECL.check(child))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("No class declaration found."));

        String className  = classDecl.get("name");
        String superClass = classDecl.hasAttribute("superName") ? classDecl.get("superName") : null;

        var methods     = buildMethods(classDecl);
        var returnTypes = buildReturnTypes(classDecl);
        var params      = buildParams(classDecl);
        var locals      = buildLocals(classDecl);
        var imports     = buildImports(root);
        var fields      = buildFields(classDecl);

        return new JmmSymbolTable(className, superClass,
                methods, returnTypes, params,
                locals, imports, fields);
    }

    private List<String> buildMethods(JmmNode classDecl) {
        return classDecl.getChildren(METHOD_DECL)
                .stream()
                .map(m -> m.get("name"))
                .collect(Collectors.toList());
    }

    private Map<String, Type> buildReturnTypes(JmmNode classDecl) {
        var map = new HashMap<String,Type>();
        for (var method : classDecl.getChildren(METHOD_DECL)) {
            String name = method.get("name");
            JmmNode returnTypeNode = method.getChild(0);
            Type returnType = TypeUtils.convertType(returnTypeNode);
            map.put(name, returnType);
        }
        return map;
    }

    private Map<String, List<Symbol>> buildParams(JmmNode classDecl) {
        var map = new HashMap<String,List<Symbol>>();
        for (var method : classDecl.getChildren(METHOD_DECL)) {
            String name = method.get("name");
            List<Symbol> params = new ArrayList<>();
            for (var param : method.getChildren(PARAM)) {
                JmmNode typeNode = param.getChild(0);
                String paramName = param.get("name");
                Type type = TypeUtils.convertType(typeNode);
                params.add(new Symbol(type, paramName));
            }
            map.put(name, params);
        }
        return map;
    }

    private Map<String, List<Symbol>> buildLocals(JmmNode classDecl) {
        var map = new HashMap<String,List<Symbol>>();
        for (var method : classDecl.getChildren(METHOD_DECL)) {
            String name = method.get("name");
            List<Symbol> locals = new ArrayList<>();
            for (var varDecl : method.getChildren(VAR_DECL)) {
                JmmNode typeNode = varDecl.getChild(0);
                String varName = varDecl.get("name");
                Type type = TypeUtils.convertType(typeNode);
                if (type.getName().equals("void")) {
                    reports.add(Report.newError(
                        Stage.SEMANTIC,
                        varDecl.getLine(),
                        varDecl.getColumn(),
                        "Variable '" + varName + "' cannot have type void.",
                        null
                    ));
                } else {
                    locals.add(new Symbol(type, varName));
                }
            }
            map.put(name, locals);
        }
        return map;
    }

    private List<Symbol> buildFields(JmmNode classDecl) {
        List<Symbol> fields = new ArrayList<>();
        for (var field : classDecl.getChildren(VAR_DECL)) {
            JmmNode typeNode = field.getChild(0);
            String name = field.get("name");
            Type type = TypeUtils.convertType(typeNode);
            if (type.getName().equals("void")) {
                reports.add(Report.newError(
                    Stage.SEMANTIC,
                    field.getLine(),
                    field.getColumn(),
                    "Field '" + name + "' cannot have type void.",
                    null
                ));
            } else {
                fields.add(new Symbol(type, name));
            }
        }
        return fields;
    }

    private List<String> buildImports(JmmNode root) {
        return root.getChildren("ImportDecl")
                .stream()
                .map(n -> n.get("ID"))
                .collect(Collectors.toList());
    }
}