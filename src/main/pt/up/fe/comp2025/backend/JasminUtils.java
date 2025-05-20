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

    public String getModifier(AccessModifier accessModifier) {
        return accessModifier != AccessModifier.DEFAULT ?
                accessModifier.name().toLowerCase() + " " :
                "";
    }

    /**
     * Convert an Ollir type to a Jasmin type descriptor
     */
    public String getJasminType(Type type) {
        if (type instanceof ArrayType) {
            ArrayType arrayType = (ArrayType) type;
            return "[" + getJasminType(arrayType.getElementType());
        }

        if (type instanceof ClassType) {
            ClassType classType = (ClassType) type;
            if (classType.getName().equals("this")) {
                return "L" + ollirResult.getOllirClass().getClassName() + ";";
            }
            return "L" + classType.getName() + ";";
        }

        if (type instanceof BuiltinType) {
            BuiltinType builtinType = (BuiltinType) type;
            switch (builtinType.getKind()) {
                case INT32:
                    return "I";
                case BOOLEAN:
                    return "Z";
                case STRING:
                    return "Ljava/lang/String;";
                case VOID:
                    return "V";
                default:
                    throw new NotImplementedException("BuiltinType not implemented: " + builtinType.getKind());
            }
        }

        // Use simple approach based on class name
        String className = type.getClass().getSimpleName();

        if (className.contains("Boolean")) {
            return "Z";
        } else if (className.contains("Integer")) {
            return "I";
        } else if (className.contains("Void")) {
            return "V";
        } else if (className.contains("String")) {
            return "Ljava/lang/String;";
        }

        throw new NotImplementedException("Type not implemented: " + type.getClass().getName());
    }

    /**
     * Get the appropriate Jasmin instruction prefix based on type
     */
    public String getInstructionPrefix(Type type) {
        if (type instanceof BuiltinType) {
            BuiltinType builtinType = (BuiltinType) type;
            switch (builtinType.getKind()) {
                case INT32:
                case BOOLEAN:
                    return "i";
                case STRING:
                    return "a";
                case VOID:
                    return ""; // Void doesn't have a prefix
                default:
                    throw new NotImplementedException("BuiltinType prefix not implemented: " + builtinType.getKind());
            }
        }

        // Use simple approach based on class name
        String className = type.getClass().getSimpleName();

        if (className.contains("Integer") || className.contains("Boolean")) {
            return "i";
        } else if (className.contains("Array") || className.contains("Class") || className.contains("String")) {
            return "a";
        }

        throw new NotImplementedException("Type prefix not implemented for: " + type.getClass().getName());
    }

    /**
     * Get the method descriptor for a given method
     */
    public String getMethodDescriptor(Method method) {
        StringBuilder descriptor = new StringBuilder("(");

        // Add parameter types
        for (Element param : method.getParams()) {
            descriptor.append(getJasminType(param.getType()));
        }

        descriptor.append(")").append(getJasminType(method.getReturnType()));

        return descriptor.toString();
    }

    /**
     * Get optimized instruction for loading constants
     */
    public String getLoadConstInstruction(int value) {
        if (value >= -1 && value <= 5) {
            return "iconst_" + (value == -1 ? "m1" : value);
        } else if (value >= -128 && value <= 127) {
            return "bipush " + value;
        } else if (value >= -32768 && value <= 32767) {
            return "sipush " + value;
        } else {
            return "ldc " + value;
        }
    }

    /**
     * Get optimized instruction for loading values from local variables
     */
    public String getLoadInstruction(Type type, int index) {
        String prefix = getInstructionPrefix(type);

        if (index >= 0 && index <= 3) {
            return prefix + "load_" + index;
        } else {
            return prefix + "load " + index;
        }
    }

    /**
     * Get optimized instruction for storing values to local variables
     */
    public String getStoreInstruction(Type type, int index) {
        String prefix = getInstructionPrefix(type);

        if (index >= 0 && index <= 3) {
            return prefix + "store_" + index;
        } else {
            return prefix + "store " + index;
        }
    }
}
