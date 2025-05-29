package pt.up.fe.comp2025.backend;

import org.specs.comp.ollir.*;
import pt.up.fe.comp.jmm.ollir.OllirResult;

public class JasminUtils {

    private final OllirResult ollirResult;

    public JasminUtils(OllirResult ollirResult) {
        // Can be useful to have if you expand this class with more methods
        this.ollirResult = ollirResult;
    }

    /**
     * Converts an OLLIR type string to a Jasmin type descriptor
     * @param ollirType The OLLIR type string to convert
     * @return The corresponding Jasmin type descriptor
     */
    public static String convertOllirToJasminType(String ollirType) {
        String r = "";
        switch (ollirType) {
            case "INT32":
                r = "I";
                break;
            case "BOOLEAN":
                r = "Z";
                break;
            case "VOID":
                r = "V";
                break;
            case "STRING":
                r = "Ljava/lang/String;";
                break;
            default:
                String endAnswer = ollirType.substring(ollirType.length() - 2);
                if ("[]".equals(endAnswer)) {
                    r = "[" + convertOllirToJasminType(ollirType.substring(0, ollirType.length() - 2));
                } else {
                    r = "A";
                }
                break; // Move this inside the default case
        }
        return r;
    }

    public static String getInt(Element e){
        String fullElement = e.toString();
        String typeString = e.getType().toString();
        fullElement = fullElement.replaceAll(typeString,"");
        return getNumOfLit(fullElement);
    }

    public static String getNumOfLit(String literalElement) {
        var answer = new StringBuilder();

        int startInd = literalElement.indexOf(':');
        int endInd = literalElement.indexOf('.');
        answer.append(literalElement, startInd+1, endInd);
        String answer2 = answer.toString();
        answer2 = answer2.replaceAll(" ","");
        return answer2;
    }

    public static String getFuncObj(String objectRefName){
        var answer = new StringBuilder();

        int startInd = objectRefName.indexOf('(');
        int endInd = objectRefName.indexOf(')');
        answer.append(objectRefName, startInd+1, endInd);

        return answer.toString();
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
