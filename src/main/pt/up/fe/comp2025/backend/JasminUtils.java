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
     * Track stack size changes when loading values
     * @param type The type of the value
     * @param index The register index
     * @param curStackSize Current stack size
     * @param maxStackSize Maximum stack size
     * @return Object containing the instruction and updated stack sizes
     */
    public StackTrackingResult getLoadInstructionWithStackTracking(Type type, int index, int curStackSize, int maxStackSize) {
        String prefix = getInstructionPrefix(type);

        // Increment stack size for load operations
        curStackSize++;
        if (curStackSize > maxStackSize) {
            maxStackSize = curStackSize;
        }

        String instruction;
        if (index >= 0 && index <= 3) {
            instruction = prefix + "load_" + index;
        } else {
            instruction = prefix + "load " + index;
        }

        return new StackTrackingResult(instruction, curStackSize, maxStackSize);
    }

    /**
     * Track stack size changes when storing values
     * @param type The type of the value
     * @param index The register index
     * @param curStackSize Current stack size
     * @return Object containing the instruction and updated stack size
     */
    public StackTrackingResult getStoreInstructionWithStackTracking(Type type, int index, int curStackSize) {
        String prefix = getInstructionPrefix(type);

        // Decrement stack size for store operations
        curStackSize--;

        String instruction;
        if (index >= 0 && index <= 3) {
            instruction = prefix + "store_" + index;
        } else {
            instruction = prefix + "store " + index;
        }

        return new StackTrackingResult(instruction, curStackSize, -1);
    }

    /**
     * Helper class to return both the instruction and updated stack sizes
     */
    public static class StackTrackingResult {
        private final String instruction;
        private final int curStackSize;
        private final int maxStackSize;

        public StackTrackingResult(String instruction, int curStackSize, int maxStackSize) {
            this.instruction = instruction;
            this.curStackSize = curStackSize;
            this.maxStackSize = maxStackSize;
        }

        public String getInstruction() {
            return instruction;
        }

        public int getCurStackSize() {
            return curStackSize;
        }

        public int getMaxStackSize() {
            return maxStackSize;
        }
    }

    /**
     * Extract the integer value from a literal element
     * @param ele The element to extract from
     * @return The extracted integer value as a string
     */
    public String getIntFromLiteral(Element ele) {
        String fullEle = ele.toString();
        String typeString = ele.getType().toString();
        fullEle = fullEle.replaceAll(typeString, "");
        return getNumberOfLiteral(fullEle);
    }

    /**
     * Extract the number from a literal element string
     * @param literalElement The literal element string
     * @return The extracted number as a string
     */
    public String getNumberOfLiteral(String literalElement) {
        StringBuilder answer = new StringBuilder();

        int startInd = literalElement.indexOf(':');
        int endInd = literalElement.indexOf('.');
        answer.append(literalElement.substring(startInd + 1, endInd));
        String answer2 = answer.toString();
        answer2 = answer2.replaceAll(" ", "");
        return answer2;
    }

    /**
     * Extract the class name from a full name
     * @param fullName The full name (e.g., "this.ClassName")
     * @return The extracted class name (e.g., "ClassName")
     */
    public String getFunctionObjectName(String fullName) {
        // Extract the class name from a full name (e.g., "this.ClassName" -> "ClassName")
        if (fullName.contains(".")) {
            return fullName.substring(fullName.indexOf('.') + 1);
        }
        return ollirResult.getOllirClass().getClassName();
    }

    /**
     * Resolves a class name by checking imports and converting to Jasmin format
     * @param className The class name to resolve
     * @param classUnit The class unit containing imports
     * @return The resolved class name in Jasmin format (with slashes instead of dots)
     */
    public String classImport(String className, ClassUnit classUnit) {
        // Handle special cases
        if (className == null) {
            return null;
        }

        if (className.equals("this")) {
            return className;
        }

        // If the class name already contains slashes, return it as is
        if (className.contains("/")) {
            return className;
        }

        // Check if the class name matches any import
        for (String importPath : classUnit.getImports()) {
            if (importPath.contains(".")) {
                int lastDotIndex = importPath.lastIndexOf(".");
                String importedClassName = importPath.substring(lastDotIndex + 1);

                if (importedClassName.equals(className)) {
                    // Convert dots to slashes for JVM class format
                    return importPath.replace(".", "/");
                }
            }
        }

        return className;
    }

    /**
     * Converts an OLLIR type string to a Jasmin type descriptor
     * @param ollirType The OLLIR type string to convert
     * @return The corresponding Jasmin type descriptor
     */
    public String convertOllirToJasminType(String ollirType) {
        // Handle primitive types
        switch (ollirType) {
            case "INT32":
            case "i32":
                return "I";

            case "BOOLEAN":
            case "bool":
                return "Z";

            case "VOID":
            case "V":
                return "V";

            case "STRING[]":
                return "[Ljava/lang/String;";
        }

        // Handle array types with "array." prefix
        if (ollirType.startsWith("array.")) {
            String elementType = ollirType.substring(6); // Remove "array."
            return "[" + convertOllirToJasminType(elementType);
        }

        // Handle array types with "[]" suffix
        if (ollirType.length() >= 2 && ollirType.endsWith("[]")) {
            String elementType = ollirType.substring(0, ollirType.length() - 2);
            return "[" + convertOllirToJasminType(elementType);
        }

        // Handle String type
        if (ollirType.equals("String")) {
            return "Ljava/lang/String;";
        }

        // Handle class types (default case)
        return "L" + ollirType.replace(".", "/") + ";";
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
