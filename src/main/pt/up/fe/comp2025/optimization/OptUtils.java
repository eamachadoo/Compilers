package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2025.ast.TypeUtils;
import pt.up.fe.comp2025.symboltable.JmmSymbolTable;
import pt.up.fe.specs.util.collections.AccumulatorMap;

import java.util.List;
import java.util.stream.Collectors;

import static pt.up.fe.comp2025.ast.Kind.TYPE;

/**
 * Utility methods related to the optimization middle-end.
 */
public class OptUtils {

    private final AccumulatorMap<String> temporaries;
    private final AccumulatorMap<String> labels;
    private final JmmSymbolTable table;
    private final TypeUtils types;
    private final List<String> imports;

    public OptUtils(TypeUtils types, JmmSymbolTable table) {
        this.types = types;
        this.table = table;
        this.temporaries = new AccumulatorMap<>();
        this.labels = new AccumulatorMap<>();
        this.imports = table.getImports();
    }

    public String nextTemp() {
        return nextTemp("tmp");
    }

    public String nextTemp(String prefix) {
        var nextTempNum = temporaries.add(prefix) - 1;
        return prefix + nextTempNum;
    }

    public int nextLabelId() {
        return labels.add("label");
    }

    public String toOllirType(JmmNode typeNode) {
        TYPE.checkOrThrow(typeNode);

        if (typeNode.getKind().equals("ArrayType") || typeNode.getKind().equals("VarargsType")) {
            JmmNode baseTypeNode = typeNode.getChild(0);
            String baseTypeOllir = toOllirType(baseTypeNode);
            return ".array" + baseTypeOllir;
        }

        String typeName = typeNode.get("name");
        boolean isArray = typeNode.getKind().equals("ArrayType");
        boolean isVarargs = typeNode.getKind().equals("VarargsType");
        return toOllirType(new Type(typeName, isArray || isVarargs));
    }

    public String toOllirType(Type type) {
        return toOllirType(type.getName(), type.isArray());
    }

    private String toOllirType(String typeName, boolean isArray) {
        String prefix = isArray ? ".array." : ".";

        String mapped = switch (typeName) {
            case "int" -> "i32";
            case "boolean" -> "bool";
            case "String" -> "String";
            case "void" -> "V";
            default -> resolveQualifiedImport(typeName); // Key change
        };

        return prefix + mapped;
    }

    private String resolveQualifiedImport(String typeName) {
        List<String> matched = imports.stream()
                .filter(imp -> imp.endsWith("." + typeName) || imp.equals(typeName))
                .collect(Collectors.toList());

        if (matched.size() == 1) {
            return matched.get(0); // fully qualified
        }

        if (matched.size() > 1) {
            System.out.println("WARNING: Import name collision for type '" + typeName + "', using: " + matched.get(0));
            return matched.get(0); // return first arbitrarily
        }

        return typeName; // not imported, return as is
    }
}