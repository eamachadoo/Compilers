package pt.up.fe.comp2025.backend;

import org.specs.comp.ollir.*;
import pt.up.fe.comp.jmm.ollir.OllirResult;

public class JasminUtils {

    private final OllirResult ollirResult;

    public JasminUtils(OllirResult ollirResult) {
        this.ollirResult = ollirResult;
    }

    /**
     * Converts an OLLIR type string to a Jasmin type descriptor
     * @param ollirType The OLLIR type string to convert
     * @return The corresponding Jasmin type descriptor
     */
    public static String convertOllirToJasminType(String ollirType) {
        if (ollirType == null || ollirType.isEmpty()) {
            return "V";
        }

        switch (ollirType) {
            case "INT32":
                return "I";
            case "BOOLEAN":
                return "Z";
            case "VOID":
                return "V";
            case "STRING":
                return "Ljava/lang/String;";
        }

        if (ollirType.endsWith("[]")) {
            String baseType = ollirType.substring(0, ollirType.length() - 2);
            return "[" + convertOllirToJasminType(baseType);
        }

        if (ollirType.contains(".")) {
            return "L" + ollirType.replace(".", "/") + ";";
        }

        return "L" + ollirType + ";";
    }

    /**
     * Extracts the class name from an object reference in OLLIR format
     * @param objectRefName The object reference (e.g., "var1.A")
     * @return The extracted class name or original string if pattern not found
     */
    public static String getFuncObj(String objectRefName) {
        int startIndex = objectRefName.indexOf('(');
        int endIndex = objectRefName.indexOf(')');

        if (startIndex >= 0 && endIndex > startIndex) {
            return objectRefName.substring(startIndex + 1, endIndex);
        } else {
            return objectRefName;
        }
    }

    /**
     * Converts an OLLIR type to a Jasmin type descriptor
     * @param accessModifier The OLLIR type to convert
     * @return The corresponding Jasmin type descriptor
     */
    public String getModifier(AccessModifier accessModifier) {
        return accessModifier != AccessModifier.DEFAULT ?
                accessModifier.name().toLowerCase() + " " :
                "";
    }
}
