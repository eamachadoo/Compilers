package pt.up.fe.comp2025.backend;

import org.specs.comp.ollir.*;
import org.specs.comp.ollir.type.*;
import pt.up.fe.comp.jmm.ollir.OllirResult;
import pt.up.fe.specs.util.SpecsCheck;
import pt.up.fe.specs.util.exceptions.NotImplementedException;

import java.util.HashMap;
import java.util.Map;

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
                break;
        }
        return r;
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
