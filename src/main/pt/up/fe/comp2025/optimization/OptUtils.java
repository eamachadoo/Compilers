package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2025.ast.TypeUtils;
import pt.up.fe.comp2025.ast.NodeUtils;
import pt.up.fe.specs.util.collections.AccumulatorMap;
import pt.up.fe.specs.util.exceptions.NotImplementedException;

import static pt.up.fe.comp2025.ast.Kind.TYPE;
import static pt.up.fe.comp2025.ast.Kind.INTEGER_LITERAL;
import static pt.up.fe.comp2025.ast.Kind.*;

/**
 * Utility methods related to the optimization middle-end.
 */
public class OptUtils {


    private final AccumulatorMap<String> temporaries;
    private final AccumulatorMap<String> labels;

    private final TypeUtils types;

    public OptUtils(TypeUtils types) {
        this.types = types;
        this.temporaries = new AccumulatorMap<>();
        this.labels = new AccumulatorMap<>();
    }


    public String nextTemp() {

        return nextTemp("tmp");
    }

    public String nextTemp(String prefix) {

        // Subtract 1 because the base is 1
        var nextTempNum = temporaries.add(prefix) - 1;

        return prefix + nextTempNum;
    }

    /**
     * Generates a unique label ID for use in control flow instructions.
     * @return A unique integer ID for a label
     */
    public int nextLabelId() {
        return labels.add("label");
    }

    public String toOllirType(JmmNode typeNode) {
        TYPE.checkOrThrow(typeNode);

        // Handle ArrayType/VarargsType by checking their children
        if (typeNode.getKind().equals("ArrayType") || typeNode.getKind().equals("VarargsType")) {
            JmmNode baseTypeNode = typeNode.getChild(0);
            String baseTypeOllir = toOllirType(baseTypeNode);
            return ".array" + baseTypeOllir;
        }

        // Default case: get type name from node
        String typeName = typeNode.get("name");
        boolean isArray = typeNode.getKind().equals("ArrayType");
        boolean isVarargs = typeNode.getKind().equals("VarargsType");
        return toOllirType(typeName, isArray || isVarargs);
    }

    public String toOllirType(Type type) {
        return toOllirType(type.getName(), type.isArray());
    }

    private String toOllirType(String typeName, boolean isArray) {
        String prefix = isArray ? ".array." : ".";
        return prefix + switch (typeName) {
            case "int" -> "i32";
            case "boolean" -> "bool";
            case "String" -> "String";
            case "void" -> "V";
            default -> typeName;
        };

    }

}
