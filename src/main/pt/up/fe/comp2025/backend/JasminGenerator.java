package pt.up.fe.comp2025.backend;

import org.specs.comp.ollir.ClassUnit;
import org.specs.comp.ollir.Element;
import org.specs.comp.ollir.LiteralElement;
import org.specs.comp.ollir.Method;
import org.specs.comp.ollir.Operand;
import org.specs.comp.ollir.OperationType;
import org.specs.comp.ollir.type.ArrayType;
import org.specs.comp.ollir.type.ClassType;
import org.specs.comp.ollir.type.Type;
import org.specs.comp.ollir.inst.*;
import org.specs.comp.ollir.tree.TreeNode;
import pt.up.fe.comp.jmm.ollir.OllirResult;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.specs.util.classmap.FunctionClassMap;
import pt.up.fe.specs.util.exceptions.NotImplementedException;
import pt.up.fe.specs.util.utilities.StringLines;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Generates Jasmin code from an OllirResult.
 * <p>
 * One JasminGenerator instance per OllirResult.
 */
public class JasminGenerator {

    private static final String NL = "\n";
    private static final String TAB = "   ";
    private static final String SPACE = " ";

    private final OllirResult ollirResult;

    ClassUnit curCLass;
    List<String> imports;

    List<Report> reports;

    String code;

    Method currentMethod;

    private final JasminUtils types;

    private int labelCounter = 0;

    private final FunctionClassMap<TreeNode, String> generators;

    public JasminGenerator(OllirResult ollirResult) {
        this.ollirResult = ollirResult;

        reports = new ArrayList<>();
        code = null;
        currentMethod = null;

        types = new JasminUtils(ollirResult);

        this.generators = new FunctionClassMap<>();
        generators.put(ClassUnit.class, this::generateClassUnit);
        generators.put(Method.class, this::generateMethod);
        generators.put(AssignInstruction.class, this::generateAssign);
        generators.put(SingleOpInstruction.class, this::generateSingleOp);
        generators.put(LiteralElement.class, this::generateLiteral);
        generators.put(Operand.class, this::generateOperand);
        generators.put(BinaryOpInstruction.class, this::generateBinaryOp);
        generators.put(ReturnInstruction.class, this::generateReturn);
        generators.put(PutFieldInstruction.class, this::generatePutField);
        generators.put(GetFieldInstruction.class, this::generateGetField);
        generators.put(NewInstruction.class, this::generateNew);
        generators.put(InvokeSpecialInstruction.class, this::generateInvokeSpecial);
        generators.put(SingleOpCondInstruction.class, this::generateSingleOpCond);
        generators.put(InvokeStaticInstruction.class, this::generateInvokeStatic);
        generators.put(GotoInstruction.class, this::generateGoto);
    }

    private String apply(TreeNode node) {
        var code = new StringBuilder();

        // Print the corresponding OLLIR code as a comment
        //code.append("; ").append(node).append(NL);

        code.append(generators.apply(node));

        return code.toString();
    }


    public List<Report> getReports() {
        return reports;
    }

    public String build() {

        // This way, build is idempotent
        if (code == null) {
            code = apply(ollirResult.getOllirClass());
        }

        return code;
    }

    private String generatePutField(PutFieldInstruction putField) {
        var code = new StringBuilder();

        // 1. Load the object reference (e.g., "this")
        code.append(apply(putField.getOperands().get(0)));

        // 2. Load the value to store
        code.append(apply(putField.getOperands().get(2)));

        // 3. Get field name and type
        String fieldName = ((Operand) putField.getOperands().get(1)).getName(); // Get just the field name
        Type fieldType = putField.getOperands().get(1).getType();

        // 4. Emit the putfield instruction
        String className = ollirResult.getOllirClass().getClassName();
        String fieldDescriptor = types.getJasminType(fieldType);

        code.append("putfield ")
                .append(className).append("/").append(fieldName)
                .append(" ").append(fieldDescriptor)
                .append(NL);

        return code.toString();
    }


    /**
     * Resolves a class name by checking imports and converting to Jasmin format.
     * 
     * @param className The class name to resolve
     * @return The resolved class name in Jasmin format (with slashes instead of dots)
     */
    private String classImport(String className) {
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
        for (String importPath : this.curCLass.getImports()) {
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
     * Converts an OLLIR type string to a Jasmin type descriptor.
     * 
     * @param ollirType The OLLIR type string to convert
     * @return The corresponding Jasmin type descriptor
     */
    private String convertOllirToJasminType(String ollirType) {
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

    private String generateClassUnit(ClassUnit classUnit) {
        this.curCLass = classUnit;
        var code = new StringBuilder();

        this.imports = classUnit.getImports();

        var className =  classImport(ollirResult.getOllirClass().getClassName());

        code.append(".class ").append(className).append(NL);
        String superClass = classUnit.getSuperClass();
        superClass = classImport(superClass);

        if (superClass == null || superClass.equals("Object")){
            superClass = "java/lang/Object";
            code.append(".super "+ superClass).append(NL).append(NL);
        }else{
            code.append(".super "+ superClass).append(NL).append(NL);
        }

        //fields
        StringBuilder fields = new StringBuilder();
        for (var field : classUnit.getFields()){
            fields.append(".field public ");
            fields.append(field.getFieldName()).append(SPACE);
            fields.append(convertOllirToJasminType(field.getFieldType().toString())).append(NL);
        }

        code.append(fields).append(NL);

        // generate a single constructor method

        StringBuilder defaultConstructor = new StringBuilder();
        defaultConstructor.append(";default constructor"+NL);
        defaultConstructor.append(".method"+SPACE);
        defaultConstructor.append("public <init>()V"+NL);
        defaultConstructor.append(TAB+SPACE+"aload_0"+NL);

        if(superClass != null){
            defaultConstructor.append(TAB+ " invokespecial " + superClass + "/<init>()V"+ NL);
        }
        defaultConstructor.append(
                """
                    return
                .end method
                """
        );
        code.append(defaultConstructor);
        // generate code for all other methods
        for (var method : ollirResult.getOllirClass().getMethods()) {

            if (method.isConstructMethod()) {
                continue;
            }

            code.append(generators.apply(method));


        }
        this.curCLass = null;
        return code.toString();
    }


    private String generateMethod(Method method) {
        //System.out.println("STARTING METHOD " + method.getMethodName());
        // set method
        currentMethod = method;

        var code = new StringBuilder();

        // calculate modifier
        var modifier = types.getModifier(method.getMethodAccessModifier());

        var methodName = method.getMethodName();

        // Special handling for main method
        if (methodName.equals("main") && method.isStaticMethod()) {
            // Main method should always have the signature: public static void main(String[] args)
            code.append("\n.method public static main([Ljava/lang/String;)V").append(NL);
        } else {
            // Get method descriptor (parameters and return type)
            var methodDescriptor = types.getMethodDescriptor(method);

            code.append("\n.method ").append(modifier)
                    .append(methodName)
                    .append(methodDescriptor).append(NL);
        }

        // Add limits
        code.append(TAB).append(".limit stack 99").append(NL);
        code.append(TAB).append(".limit locals 99").append(NL);

        for (var inst : method.getInstructions()) {
            var instCode = StringLines.getLines(apply(inst)).stream()
                    .collect(Collectors.joining(NL + TAB, TAB, NL));

            code.append(instCode);
        }

        code.append(".end method\n");

        // unset method
        currentMethod = null;
        //System.out.println("ENDING METHOD " + method.getMethodName());
        return code.toString();
    }

    private String generateAssign(AssignInstruction assign) {
        var code = new StringBuilder();

        // generate code for loading what's on the right
        code.append(apply(assign.getRhs()));

        // store value in the stack in destination
        var lhs = assign.getDest();

        if (!(lhs instanceof Operand)) {
            throw new NotImplementedException(lhs.getClass());
        }

        var operand = (Operand) lhs;

        // get register
        var reg = currentMethod.getVarTable().get(operand.getName());

        // Get the appropriate instruction prefix based on the type
        String prefix = types.getInstructionPrefix(operand.getType());

        // Generate the store instruction
        code.append(prefix + "store ").append(reg.getVirtualReg()).append(NL);

        return code.toString();
    }

    private String generateSingleOp(SingleOpInstruction singleOp) {
        return apply(singleOp.getSingleOperand());
    }

    private String generateLiteral(LiteralElement literal) {
        return "ldc " + literal.getLiteral() + NL;
    }

    private String generateOperand(Operand operand) {
        var code = new StringBuilder();

        // Get the appropriate instruction prefix based on the type
        String prefix = types.getInstructionPrefix(operand.getType());

        // Check if the operand is in the variable table
        var reg = currentMethod.getVarTable().get(operand.getName());

        if (reg != null) {
            // If the operand is in the variable table, generate a load instruction
            code.append(prefix).append("load ").append(reg.getVirtualReg()).append(NL);
        } else {
            // If the operand is not in the variable table, it might be a literal or a parameter
            // Try to parse it as an integer
            try {
                int value = Integer.parseInt(operand.getName());
                // Use the appropriate instruction for loading small integer constants
                if (value >= -1 && value <= 5) {
                    code.append("iconst_").append(value == -1 ? "m1" : value).append(NL);
                } else if (value >= -128 && value <= 127) {
                    code.append("bipush ").append(value).append(NL);
                } else if (value >= -32768 && value <= 32767) {
                    code.append("sipush ").append(value).append(NL);
                } else {
                    code.append("ldc ").append(value).append(NL);
                }
            } catch (NumberFormatException e) {
                // If it's not an integer, it might be a parameter or a field
                // For now, just use ldc for simplicity
                code.append("ldc ").append(operand.getName()).append(NL);
            }
        }

        return code.toString();
    }

    private String generateBinaryOp(BinaryOpInstruction binaryOp) {
        var code = new StringBuilder();

        // load values on the left and on the right
        code.append(apply(binaryOp.getLeftOperand()));
        code.append(apply(binaryOp.getRightOperand()));

        // Get the appropriate instruction prefix based on the type of the left operand
        var typePrefix = types.getInstructionPrefix(binaryOp.getLeftOperand().getType());

        // apply operation
        var opType = binaryOp.getOperation().getOpType();
        if (opType == OperationType.LTH) {
            // For less than comparison, we need to use if_icmplt
            code.append("if_icmplt TRUE_").append(labelCounter).append(NL);
            code.append("iconst_0").append(NL);  // Push false (0) onto the stack
            code.append("goto END_").append(labelCounter).append(NL);
            code.append("TRUE_").append(labelCounter).append(":").append(NL);
            code.append("iconst_1").append(NL);  // Push true (1) onto the stack
            code.append("END_").append(labelCounter).append(":").append(NL);
            labelCounter++;
        } else {
            var op = switch (opType) {
                case ADD -> "add";
                case MUL -> "mul";
                default -> throw new NotImplementedException(opType);
            };
            code.append(typePrefix + op).append(NL);
        }

        return code.toString();
    }

    private String generateReturn(ReturnInstruction returnInst) {
        var code = new StringBuilder();

        // Get the return type
        Type returnType = returnInst.getReturnType();

        // If there's a return operand, load it onto the stack
        if (returnInst.getOperand().isPresent()) {
            code.append(apply(returnInst.getOperand().get()));
        }

        // If the return type is void, use 'return' instead of 'xreturn'
        if (types.getJasminType(returnType).equals("V")) {
            code.append("return").append(NL);
        } else {
            // Get the appropriate instruction prefix based on the return type
            String prefix = types.getInstructionPrefix(returnType);
            code.append(prefix + "return").append(NL);
        }

        return code.toString();
    }

    private String generateGetField(GetFieldInstruction getField) {
        var code = new StringBuilder();

        // 1. Load the object reference (e.g., "this")
        code.append(apply(getField.getOperands().get(0)));

        // 2. Get field name and type
        String fieldName = ((Operand) getField.getOperands().get(1)).getName(); // Get just the field name
        Type fieldType = getField.getOperands().get(1).getType();

        // 3. Emit the getfield instruction
        String className = ollirResult.getOllirClass().getClassName();
        String fieldDescriptor = types.getJasminType(fieldType);

        code.append("getfield ")
                .append(className).append("/").append(fieldName)
                .append(" ").append(fieldDescriptor)
                .append(NL);

        return code.toString();
    }

    private String generateNew(NewInstruction newInst) {
        var code = new StringBuilder();

        Type returnType = newInst.getReturnType();

        if (returnType instanceof ArrayType) {
            // Handle array creation
            ArrayType arrayType = (ArrayType) returnType;

            // Get the size of the array (should be the first operand)
            if (newInst.getOperands() != null && !newInst.getOperands().isEmpty()) {
                code.append(apply(newInst.getOperands().get(0)));
            } else {
                // Default size if no operand is provided
                code.append("iconst_1").append(NL);
            }

            // Create a new array of the appropriate type
            String elementTypeDescriptor = types.getJasminType(arrayType.getElementType());
            if (elementTypeDescriptor.equals("I")) {
                code.append("newarray int").append(NL);
            } else if (elementTypeDescriptor.equals("Z")) {
                code.append("newarray boolean").append(NL);
            } else {
                // For object arrays
                code.append("anewarray ").append(elementTypeDescriptor.substring(1, elementTypeDescriptor.length() - 1)).append(NL);
            }
        } else if (returnType instanceof ClassType) {
            // Handle object creation
            String className = ((ClassType) returnType).getName();

            // Generate the new instruction
            code.append("new ").append(className).append(NL);

            // Duplicate the object reference on the stack
            // (since it will be used for both constructor call and assignment)
            code.append("dup").append(NL);
        } else {
            throw new NotImplementedException("New instruction not implemented for type: " + returnType.getClass().getName());
        }

        return code.toString();
    }

    private String generateInvokeSpecial(InvokeSpecialInstruction invokeSpecial) {
        var code = new StringBuilder();

        // Get the arguments
        var arguments = invokeSpecial.getArguments();

        // The first argument is the object reference
        if (arguments != null && !arguments.isEmpty()) {
            code.append(apply(arguments.get(0)));
        }

        // Load any additional method arguments (if any)
        if (arguments != null && arguments.size() > 2) {
            for (int i = 2; i < arguments.size(); i++) {
                code.append(apply(arguments.get(i)));
            }
        }

        // Get the class name from the first argument (object reference)
        String className = "Test"; // Default to Test class for now
        if (arguments != null && !arguments.isEmpty()) {
            Element firstArg = arguments.get(0);
            if (firstArg.getType() instanceof ClassType) {
                className = ((ClassType) firstArg.getType()).getName();
            }
        }

        // Get the method name from the second argument
        String methodName = "<init>"; // Default to constructor
        if (arguments != null && arguments.size() > 1) {
            Element secondArg = arguments.get(1);
            if (secondArg instanceof LiteralElement) {
                methodName = ((LiteralElement) secondArg).getLiteral().replace("\"", "");
            }
        }

        // Get the method descriptor
        String methodDescriptor = "()V"; // Default for constructor

        // Generate the invokespecial instruction
        code.append("invokespecial ")
            .append(className).append("/").append(methodName)
            .append(methodDescriptor)
            .append(NL);

        return code.toString();
    }

    private String generateSingleOpCond(SingleOpCondInstruction singleOpCond) {
        var code = new StringBuilder();

        // Load the condition operand
        code.append(apply(singleOpCond.getCondition()));

        // Get the target label
        String targetLabel = singleOpCond.getLabel();

        // Generate the conditional jump instruction
        code.append("ifne ").append(targetLabel).append(NL);

        return code.toString();
    }

    private String generateInvokeStatic(InvokeStaticInstruction invokeStatic) {
        var code = new StringBuilder();

        // Get the arguments
        var arguments = invokeStatic.getArguments();

        // Load method arguments (if any)
        if (arguments != null && arguments.size() > 2) {
            for (int i = 2; i < arguments.size(); i++) {
                code.append(apply(arguments.get(i)));
            }
        }

        // Always use "io" as the class name for invokestatic
        String className = "io";

        // Get the method name from the second argument
        String methodName = "print"; // Default to print method
        if (arguments != null && arguments.size() > 1) {
            Element secondArg = arguments.get(1);
            if (secondArg instanceof LiteralElement) {
                methodName = ((LiteralElement) secondArg).getLiteral().replace("\"", "");
            }
        }

        // Generate the invokestatic instruction
        code.append("invokestatic ")
            .append(className).append("/").append(methodName);

        // Add method descriptor based on arguments
        if (methodName.equals("print")) {
            code.append("(I)V"); // Assuming print takes an integer argument
        } else {
            code.append("()V"); // Default void method with no arguments
        }

        code.append(NL);

        return code.toString();
    }

    private String generateGoto(GotoInstruction gotoInst) {
        var code = new StringBuilder();

        // Get the target label
        String targetLabel = gotoInst.getLabel();

        // Generate the goto instruction
        code.append("goto ").append(targetLabel).append(NL);

        return code.toString();
    }
}
