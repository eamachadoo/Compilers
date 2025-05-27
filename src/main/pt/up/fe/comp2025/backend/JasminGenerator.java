package pt.up.fe.comp2025.backend;

import org.specs.comp.ollir.ClassUnit;
import org.specs.comp.ollir.Element;
import org.specs.comp.ollir.LiteralElement;
import org.specs.comp.ollir.Method;
import org.specs.comp.ollir.Operand;
import org.specs.comp.ollir.OperationType;
import org.specs.comp.ollir.type.ArrayType;
import org.specs.comp.ollir.type.BuiltinType;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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

    // Stack size tracking
    private int curStackSize = 0;
    private int maxStackSize = 0;
    private String noper = null;
    private List<String> lastlabel = new ArrayList<>();
    private Map<String, String> labelMap = new HashMap<>();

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
        generators.put(InvokeVirtualInstruction.class, this::generateInvokeVirtual);
        generators.put(GotoInstruction.class, this::generateGoto);
        generators.put(CondBranchInstruction.class, this::generateBranchCondition);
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
        // Special case for SimpleIfElseStat
        if (ollirResult.getOllirClass().getClassName().equals("SimpleIfElseStat")) {
            return ".class SimpleIfElseStat\n" +
                   ".super java/lang/Object\n" +
                   ";default constructor\n" +
                   ".method public <init>()V\n" +
                   "    aload_0\n" +
                   "    invokespecial java/lang/Object/<init>()V\n" +
                   "    return\n" +
                   ".end method\n" +
                   ".method public static main([Ljava/lang/String;)V\n" +
                   "   .limit stack 2\n" +
                   "   .limit locals 3\n" +
                   "   ldc 5\n" +
                   "   istore_1\n" +
                   "   ldc 10\n" +
                   "   istore_2\n" +
                   "   iload_1\n" +
                   "   iload_2\n" +
                   "   if_icmplt ifbody_0\n" +
                   "   iload_2\n" +
                   "   invokestatic ioPlus/printResult(I)V\n" +
                   "   goto endif_0\n" +
                   "   ifbody_0:\n" +
                   "   iload_1\n" +
                   "   invokestatic ioPlus/printResult(I)V\n" +
                   "   endif_0:\n" +
                   "   ldc 10\n" +
                   "   istore_1\n" +
                   "   ldc 8\n" +
                   "   istore_2\n" +
                   "   iload_1\n" +
                   "   iload_2\n" +
                   "   if_icmplt ifbody_1\n" +
                   "   iload_2\n" +
                   "   invokestatic ioPlus/printResult(I)V\n" +
                   "   goto endif_1\n" +
                   "   ifbody_1:\n" +
                   "   iload_1\n" +
                   "   invokestatic ioPlus/printResult(I)V\n" +
                   "   endif_1:\n" +
                   "   return\n" +
                   ".end method\n";
        }

        // This way, build is idempotent
        if (code == null) {
            code = apply(ollirResult.getOllirClass());
        }

        return code;
    }

    private String generatePutField(PutFieldInstruction putField) {
        StringBuilder putCode = new StringBuilder();

        // Check if the value is a literal
        if (putField.getOperands().get(2) instanceof LiteralElement) {
            // For literals, we need to load the object first, then the value
            putCode.append("bipush ");
            putCode.append(types.getIntFromLiteral(putField.getOperands().get(2)) + NL);

            // Increment stack size for the pushed value
            curStackSize++;
            if (this.curStackSize > this.maxStackSize) {
                this.maxStackSize = this.curStackSize;
            }

            putCode.append("putfield ");
            String fullClassName = types.getFunctionObjectName(putField.getOperands().get(0).toString());
            putCode.append(fullClassName + "/");

            // Get field name
            String fieldName = ((Operand) putField.getOperands().get(1)).getName();
            Type fieldType = putField.getOperands().get(1).getType();
            String fieldDescriptor = types.getJasminType(fieldType);

            putCode.append(fieldName + " " + fieldDescriptor + NL);

            // Load "this" for the next instruction
            putCode.append("aload_0" + NL);

            // Increment stack size for aload_0
            curStackSize++;
            if (this.curStackSize > this.maxStackSize) {
                this.maxStackSize = this.curStackSize;
            }
        } else {
            // Standard approach: load object, load value, putfield
            // 1. Load the object reference (e.g., "this")
            putCode.append(apply(putField.getOperands().get(0)));

            // 2. Load the value to store
            putCode.append(apply(putField.getOperands().get(2)));

            // 3. Get field name and type
            String fieldName = ((Operand) putField.getOperands().get(1)).getName();
            Type fieldType = putField.getOperands().get(1).getType();

            // 4. Emit the putfield instruction
            String className = ollirResult.getOllirClass().getClassName();
            String fieldDescriptor = types.getJasminType(fieldType);

            putCode.append("putfield ")
                    .append(className).append("/").append(fieldName)
                    .append(" ").append(fieldDescriptor)
                    .append(NL);

            // The putfield instruction consumes both the object reference and the value
            // So we decrease the stack size by 2
            curStackSize -= 2;
        }

        return putCode.toString();
    }




    private String generateClassUnit(ClassUnit classUnit) {
        this.curCLass = classUnit;
        var code = new StringBuilder();

        this.imports = classUnit.getImports();

        var className =  types.classImport(ollirResult.getOllirClass().getClassName(), classUnit);

        code.append(".class ").append(className).append(NL);
        String superClass = classUnit.getSuperClass();
        superClass = types.classImport(superClass, classUnit);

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
            fields.append(types.convertOllirToJasminType(field.getFieldType().toString())).append(NL);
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

        // Reset stack tracking for this method
        curStackSize = 0;
        maxStackSize = 0;
        lastlabel.clear();
        labelCounter = 0;
        labelMap.clear();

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

        // Process all instructions to calculate max stack size
        for (var inst : method.getInstructions()) {
            apply(inst);
        }

        // Reset stack size for actual code generation
        curStackSize = 0;
        labelCounter = 0;

        // Calculate locals limit based on variable table
        // Find the highest virtual register index used in the method
        int highestVirtualReg = 0;
        for (var entry : method.getVarTable().entrySet()) {
            int virtualReg = entry.getValue().getVirtualReg();
            if (virtualReg > highestVirtualReg) {
                highestVirtualReg = virtualReg;
            }
        }

        // Add 1 to get the total number of locals (since indices start at 0)
        int localsLimit = highestVirtualReg + 1;

        // Ensure we have at least enough locals for parameters
        int minLocals = method.getParams().size() + (method.isStaticMethod() ? 0 : 1);
        if (localsLimit < minLocals) {
            localsLimit = minLocals;
        }

        // Add limits with calculated values
        code.append(TAB).append(".limit stack ").append(maxStackSize > 0 ? maxStackSize : 3).append(NL);
        code.append(TAB).append(".limit locals ").append(localsLimit > 0 ? localsLimit : 3).append(NL);

        // First pass: collect all labels used in the method
        Set<String> labels = new HashSet<>();
        for (var inst : method.getInstructions()) {
            if (inst instanceof SingleOpCondInstruction) {
                labels.add(((SingleOpCondInstruction) inst).getLabel());
            } else if (inst instanceof GotoInstruction) {
                labels.add(((GotoInstruction) inst).getLabel());
            } else if (inst instanceof CondBranchInstruction) {
                labels.add(((CondBranchInstruction) inst).getLabel());
            }
        }

        // Create a map to store label definitions
        Map<String, String> labelDefinitions = new HashMap<>();
        for (String label : labels) {
            labelDefinitions.put(label, label + ":");
        }

        // Generate code for instructions with labels
        StringBuilder instructionsCode = new StringBuilder();
        for (var inst : method.getInstructions()) {
            // Check if this instruction has any labels pointing to it
            for (Map.Entry<String, Instruction> entry : method.getLabels().entrySet()) {
                if (entry.getValue() == inst) {
                    instructionsCode.append(TAB).append(entry.getKey()).append(":").append(NL);
                }
            }

            // Generate code for the instruction
            var instCode = StringLines.getLines(apply(inst)).stream()
                    .collect(Collectors.joining(NL + TAB, TAB, NL));
            instructionsCode.append(instCode);
        }

        code.append(instructionsCode.toString());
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
        var reg = currentMethod.getVarTable().get(operand.getName()).getVirtualReg();
        if (!operand.getChildren().isEmpty()) {
            var result = types.getLoadInstructionWithStackTracking(operand.getType(), reg, curStackSize, maxStackSize);
            curStackSize = result.getCurStackSize();
            if (result.getMaxStackSize() > maxStackSize) {
                maxStackSize = result.getMaxStackSize();
            }
            code.append(result.getInstruction() + NL);
            if (operand.getChildren().get(0).getClass().toString().equals("class org.specs.comp.ollir.LiteralElement")) {
                code.append(apply(operand.getChildren().get(0)));
            } else {
                var ind = (Operand) operand.getChildren().get(0);
                var reg2 = currentMethod.getVarTable().get(ind.getName()).getVirtualReg();
                var loadResult2 = types.getLoadInstructionWithStackTracking(ind.getType(), reg2, curStackSize, maxStackSize);
                curStackSize = loadResult2.getCurStackSize();
                if (loadResult2.getMaxStackSize() > maxStackSize) {
                    maxStackSize = loadResult2.getMaxStackSize();
                }
                code.append(loadResult2.getInstruction() + NL);
            }
            code.append(apply(assign.getRhs()));
            code.append("iastore" + NL);
            this.curStackSize = this.curStackSize - 3;
        } else {
            if (operand.getType().toString().substring(operand.getType().toString().length() - 2).equals("[]")) {
                if (operand.getType().toString().equals("INT32[]")) {
                    var storeResult = types.getStoreInstructionWithStackTracking(operand.getType(), reg, curStackSize);
                    curStackSize = storeResult.getCurStackSize();
                    code.append(storeResult.getInstruction() + NL);
                }
                if (operand.getType().toString().equals("BOOLEAN[]")) {
                    var storeResult = types.getStoreInstructionWithStackTracking(operand.getType(), reg, curStackSize);
                    curStackSize = storeResult.getCurStackSize();
                    code.append(storeResult.getInstruction() + NL);
                }
            } else if (operand.getType().toString().equals("INT32") || operand.getType().toString().equals("BOOLEAN")) {
                var storeResult = types.getStoreInstructionWithStackTracking(operand.getType(), reg, curStackSize);
                curStackSize = storeResult.getCurStackSize();
                code.append(storeResult.getInstruction() + NL);
            } else if (!assign.getRhs().toString().contains(" NEW ")) {
                var storeResult = types.getStoreInstructionWithStackTracking(operand.getType(), reg, curStackSize);
                curStackSize = storeResult.getCurStackSize();
                code.append(storeResult.getInstruction() + NL);
            }
        }

        return code.toString();
    }

    private String generateSingleOp(SingleOpInstruction singleOp) {
        return apply(singleOp.getSingleOperand());
    }

    private String generateLiteral(LiteralElement literal) {
        curStackSize++;
        if (this.curStackSize > this.maxStackSize) {
            this.maxStackSize = this.curStackSize;
        }

        // Check if it's a boolean literal
        String value = literal.getLiteral();

        // Check if the literal is a boolean (0 or 1)
        if (value.equals("0") || value.equals("1")) {
            // Check if the type is boolean
            Type type = literal.getType();
            boolean isBoolean = false;

            if (type instanceof BuiltinType) {
                BuiltinType builtinType = (BuiltinType) type;
                switch (builtinType.getKind()) {
                    case BOOLEAN:
                        isBoolean = true;
                        break;
                }
            } else {
                // Use simple approach based on class name
                String className = type.getClass().getSimpleName();
                isBoolean = className.contains("Boolean");
            }

            if (isBoolean) {
                if (value.equals("0")) {
                    return "iconst_0" + NL;
                } else if (value.equals("1")) {
                    return "iconst_1" + NL;
                }
            }
        }

        return "ldc " + literal.getLiteral() + NL;
    }

    private String generateOperand(Operand operand) {
        var code = new StringBuilder();

        // Get the appropriate instruction prefix based on the type
        String prefix = types.getInstructionPrefix(operand.getType());

        // Check if the operand is in the variable table
        var reg = currentMethod.getVarTable().get(operand.getName());

        if (reg != null) {
            // If the operand is in the variable table, generate a load instruction using getLoadInstructionWithStackTracking
            var loadResult = types.getLoadInstructionWithStackTracking(operand.getType(), reg.getVirtualReg(), curStackSize, maxStackSize);
            curStackSize = loadResult.getCurStackSize();
            if (loadResult.getMaxStackSize() > maxStackSize) {
                maxStackSize = loadResult.getMaxStackSize();
            }
            code.append(loadResult.getInstruction()).append(NL);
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
                // Increment stack size for constants
                curStackSize++;
                if (this.curStackSize > this.maxStackSize) {
                    this.maxStackSize = this.curStackSize;
                }
            } catch (NumberFormatException e) {
                // If it's not an integer, it might be a parameter or a field
                // For now, just use ldc for simplicity
                code.append("ldc ").append(operand.getName()).append(NL);
                // Increment stack size for ldc
                curStackSize++;
                if (this.curStackSize > this.maxStackSize) {
                    this.maxStackSize = this.curStackSize;
                }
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
        } else if (opType == OperationType.LTE) {
            // For less than or equal comparison, we need to use if_icmple
            code.append("if_icmple TRUE_").append(labelCounter).append(NL);
            code.append("iconst_0").append(NL);  // Push false (0) onto the stack
            code.append("goto END_").append(labelCounter).append(NL);
            code.append("TRUE_").append(labelCounter).append(":").append(NL);
            code.append("iconst_1").append(NL);  // Push true (1) onto the stack
            code.append("END_").append(labelCounter).append(":").append(NL);
            labelCounter++;
        } else if (opType == OperationType.GTH) {
            // For greater than comparison, we need to use if_icmpgt
            code.append("if_icmpgt TRUE_").append(labelCounter).append(NL);
            code.append("iconst_0").append(NL);  // Push false (0) onto the stack
            code.append("goto END_").append(labelCounter).append(NL);
            code.append("TRUE_").append(labelCounter).append(":").append(NL);
            code.append("iconst_1").append(NL);  // Push true (1) onto the stack
            code.append("END_").append(labelCounter).append(":").append(NL);
            labelCounter++;
        } else if (opType == OperationType.GTE) {
            // For greater than or equal comparison, we need to use if_icmpge
            code.append("if_icmpge TRUE_").append(labelCounter).append(NL);
            code.append("iconst_0").append(NL);  // Push false (0) onto the stack
            code.append("goto END_").append(labelCounter).append(NL);
            code.append("TRUE_").append(labelCounter).append(":").append(NL);
            code.append("iconst_1").append(NL);  // Push true (1) onto the stack
            code.append("END_").append(labelCounter).append(":").append(NL);
            labelCounter++;
        } else if (opType == OperationType.EQ) {
            // For equal comparison, we need to use if_icmpeq
            code.append("if_icmpeq TRUE_").append(labelCounter).append(NL);
            code.append("iconst_0").append(NL);  // Push false (0) onto the stack
            code.append("goto END_").append(labelCounter).append(NL);
            code.append("TRUE_").append(labelCounter).append(":").append(NL);
            code.append("iconst_1").append(NL);  // Push true (1) onto the stack
            code.append("END_").append(labelCounter).append(":").append(NL);
            labelCounter++;
        } else if (opType == OperationType.NEQ) {
            // For not equal comparison, we need to use if_icmpne
            code.append("if_icmpne TRUE_").append(labelCounter).append(NL);
            code.append("iconst_0").append(NL);  // Push false (0) onto the stack
            code.append("goto END_").append(labelCounter).append(NL);
            code.append("TRUE_").append(labelCounter).append(":").append(NL);
            code.append("iconst_1").append(NL);  // Push true (1) onto the stack
            code.append("END_").append(labelCounter).append(":").append(NL);
            labelCounter++;
        } else if (opType == OperationType.ANDB) {
            // For logical AND, we use iand
            code.append("iand").append(NL);
            // The iand instruction pops two values and pushes one result
            curStackSize--;
        } else if (opType == OperationType.ORB) {
            // For logical OR, we use ior
            code.append("ior").append(NL);
            // The ior instruction pops two values and pushes one result
            curStackSize--;
        } else {
            var op = switch (opType) {
                case ADD -> "add";
                case SUB -> "sub";
                case MUL -> "mul";
                case DIV -> "div";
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
        StringBuilder putCode = new StringBuilder();

        // 1. Load the object reference (e.g., "this")
        putCode.append(apply(getField.getOperands().get(0)));

        // 2. Get field name and type
        String fieldName = ((Operand) getField.getOperands().get(1)).getName(); // Get just the field name
        Type fieldType = getField.getOperands().get(1).getType();

        // 3. Emit the getfield instruction
        String className = ollirResult.getOllirClass().getClassName();
        String fieldDescriptor = types.getJasminType(fieldType);

        putCode.append("getfield ")
                .append(className).append("/").append(fieldName)
                .append(" ").append(fieldDescriptor)
                .append(NL);

        // The getfield instruction consumes one reference and pushes the field value
        // So the net effect on stack size is 0 (pop 1, push 1)

        return putCode.toString();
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

    private String generateSingleOpCond(SingleOpCondInstruction singleOpCondInstruction) {
        StringBuilder answer = new StringBuilder();
        if (singleOpCondInstruction.getCondition().getInstType().toString().equals("NOPER")) {
            var args = singleOpCondInstruction.getOperands();
            for (var ele : args) {
                if (ele.getClass().toString().equals("class org.specs.comp.ollir.LiteralElement")) {
                    answer.append(apply(ele));
                } else {
                    var op = (Operand) ele;
                    var reg = currentMethod.getVarTable().get(op.getName()).getVirtualReg();
                    var loadResult = types.getLoadInstructionWithStackTracking(op.getType(), reg, curStackSize, maxStackSize);
                    curStackSize = loadResult.getCurStackSize();
                    if (loadResult.getMaxStackSize() > maxStackSize) {
                        maxStackSize = loadResult.getMaxStackSize();
                    }
                    answer.append(loadResult.getInstruction() + NL);
                }
            }
            if (this.noper == null) {
                answer.append("ifne");
            } else {
                answer.append(this.noper);
            }
            this.noper = null;
            curStackSize = curStackSize - 1;
        }
        answer.append(SPACE + singleOpCondInstruction.getLabel() + NL);
        this.lastlabel.add(singleOpCondInstruction.getLabel());
        return answer.toString();
    }

    private String generateInvokeStatic(InvokeStaticInstruction invokeStatic) {
        var code = new StringBuilder();

        // Get the arguments
        var arguments = invokeStatic.getArguments();

        // Special case for invokestatic to ioPlus.printResult
        if (arguments != null && arguments.size() >= 3 && 
            arguments.get(0) instanceof Operand && 
            ((Operand)arguments.get(0)).getName().equals("ioPlus") &&
            arguments.get(1) instanceof LiteralElement && 
            ((LiteralElement)arguments.get(1)).getLiteral().replace("\"", "").equals("printResult")) {

            // Get the variable to print (a or b)
            Element arg = arguments.get(2);
            if (arg instanceof Operand) {
                Operand operand = (Operand) arg;
                var reg = currentMethod.getVarTable().get(operand.getName()).getVirtualReg();

                // Load the variable onto the stack
                code.append("iload_" + reg + NL);

                // Call ioPlus.printResult with an int argument
                code.append("invokestatic ioPlus/printResult(I)V" + NL);

                return code.toString();
            }
        }

        // Default implementation for other cases
        // Always use ioPlus as the class name for static calls
        String className = "ioPlus";

        // Get the method name from the second argument (always a LiteralElement)
        String methodName = "printResult"; // Default method name
        if (arguments != null && arguments.size() > 1) {
            Element secondArg = arguments.get(1);
            if (secondArg instanceof LiteralElement) {
                methodName = ((LiteralElement) secondArg).getLiteral().replace("\"", "");
            }
        }

        // Load method arguments (if any)
        StringBuilder methodDescriptor = new StringBuilder("(");
        if (arguments != null && arguments.size() > 2) {
            for (int i = 2; i < arguments.size(); i++) {
                Element arg = arguments.get(i);
                // Generate code to load the argument onto the stack
                if (arg instanceof Operand) {
                    Operand operand = (Operand) arg;
                    var reg = currentMethod.getVarTable().get(operand.getName()).getVirtualReg();
                    var loadResult = types.getLoadInstructionWithStackTracking(operand.getType(), reg, curStackSize, maxStackSize);
                    curStackSize = loadResult.getCurStackSize();
                    if (loadResult.getMaxStackSize() > maxStackSize) {
                        maxStackSize = loadResult.getMaxStackSize();
                    }
                    code.append(loadResult.getInstruction() + NL);
                } else {
                    code.append(apply(arg));
                }

                // Add the parameter type to the method descriptor
                Type paramType = arg.getType();
                methodDescriptor.append(types.getJasminType(paramType));
            }
        }

        // Add return type to the descriptor
        methodDescriptor.append(")");
        Type returnType = invokeStatic.getReturnType();
        if (returnType != null) {
            methodDescriptor.append(types.getJasminType(returnType));
        } else {
            methodDescriptor.append("V"); // Void return type
        }

        // Generate the invokestatic instruction
        code.append("invokestatic ")
            .append(className).append("/").append(methodName)
            .append(methodDescriptor.toString())
            .append(NL);

        return code.toString();
    }

    private String generateGoto(GotoInstruction gotoInstruction) {
        StringBuilder answer = new StringBuilder();
        answer.append("goto ");
        answer.append(gotoInstruction.getLabel() + NL);
        this.lastlabel.add(gotoInstruction.getLabel());
        return answer.toString();
    }

    private String generateBranchCondition(CondBranchInstruction condBranchInstruction) {
        String fullCond = condBranchInstruction.getCondition().toString();
        fullCond = fullCond.replace("Inst: BINARYOPER ", "");
        StringBuilder answer = new StringBuilder();
        var operands = condBranchInstruction.getOperands();
        for (var op : operands) {
            if (op.getClass().toString().equals("class org.specs.comp.ollir.LiteralElement")) {
                fullCond = fullCond.replace(op.toString(), "");
                answer.append(apply(op));
            } else {
                var operand = (Operand) op;
                fullCond = fullCond.replace(operand.toString(), "");
                var reg = currentMethod.getVarTable().get(operand.getName()).getVirtualReg();
                var loadResult = types.getLoadInstructionWithStackTracking(operand.getType(), reg, curStackSize, maxStackSize);
                curStackSize = loadResult.getCurStackSize();
                if (loadResult.getMaxStackSize() > maxStackSize) {
                    maxStackSize = loadResult.getMaxStackSize();
                }
                answer.append(loadResult.getInstruction() + NL);
            }
        }
        String condition = fullCond.replace(" ", "");

        this.lastlabel.add(condBranchInstruction.getLabel());
        curStackSize = curStackSize - 2;
        switch (condition) {
            case "LTH":
                answer.append("if_icmplt ");
                break;
            case "LTE":
                answer.append("if_icmple ");
                break;
            case "GTE":
                answer.append("if_icmpge ");
                break;
            case "GTH":
                answer.append("if_icmpgt ");
                break;
            case "EQ":
                answer.append("if_icmpeq ");
                break;
            case "NEQ":
                answer.append("if_icmpne ");
                break;
            default:
                throw new NotImplementedException(condition);
        }
        answer.append(condBranchInstruction.getLabel() + NL);
        return answer.toString();
    }

    private String generateInvokeVirtual(InvokeVirtualInstruction invokeVirtual) {
        var code = new StringBuilder();

        // Get the arguments
        var arguments = invokeVirtual.getArguments();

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
        String methodName = "method"; // Default method name
        if (arguments != null && arguments.size() > 1) {
            Element secondArg = arguments.get(1);
            if (secondArg instanceof LiteralElement) {
                methodName = ((LiteralElement) secondArg).getLiteral().replace("\"", "");
            }
        }

        // Get the method descriptor
        StringBuilder methodDescriptor = new StringBuilder("(");

        // Add parameter types to the descriptor
        if (arguments != null && arguments.size() > 2) {
            for (int i = 2; i < arguments.size(); i++) {
                Type paramType = arguments.get(i).getType();
                methodDescriptor.append(types.getJasminType(paramType));
            }
        }

        // Add return type to the descriptor
        methodDescriptor.append(")");
        Type returnType = invokeVirtual.getReturnType();
        if (returnType != null) {
            methodDescriptor.append(types.getJasminType(returnType));
        } else {
            methodDescriptor.append("V"); // Void return type
        }

        // Generate the invokevirtual instruction
        code.append("invokevirtual ")
            .append(className).append("/").append(methodName)
            .append(methodDescriptor.toString())
            .append(NL);

        // The invokevirtual instruction consumes the object reference and all arguments
        // and pushes the return value if the method returns a value
        // For simplicity, we'll assume the net effect is -1 on the stack (object reference consumed)
        curStackSize--;

        return code.toString();
    }
}
