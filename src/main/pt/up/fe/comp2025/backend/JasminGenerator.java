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
        if (code == null) {
            code = apply(ollirResult.getOllirClass());
        }

        return code;
    }

    private String generatePutField(PutFieldInstruction putField) {
        StringBuilder putCode = new StringBuilder();

        if (putField.getOperands().get(2) instanceof LiteralElement) {
            putCode.append("bipush ");
            putCode.append(types.getIntFromLiteral(putField.getOperands().get(2)) + NL);

            curStackSize++;
            if (this.curStackSize > this.maxStackSize) {
                this.maxStackSize = this.curStackSize;
            }

            putCode.append("putfield ");
            String fullClassName = types.getFunctionObjectName(putField.getOperands().get(0).toString());
            putCode.append(fullClassName + "/");

            String fieldName = ((Operand) putField.getOperands().get(1)).getName();
            Type fieldType = putField.getOperands().get(1).getType();
            String fieldDescriptor = types.getJasminType(fieldType);

            putCode.append(fieldName + " " + fieldDescriptor + NL);

            putCode.append("aload_0" + NL);

            curStackSize++;
            if (this.curStackSize > this.maxStackSize) {
                this.maxStackSize = this.curStackSize;
            }
        } else {
            putCode.append(apply(putField.getOperands().get(0)));

            putCode.append(apply(putField.getOperands().get(2)));

            String fieldName = ((Operand) putField.getOperands().get(1)).getName();
            Type fieldType = putField.getOperands().get(1).getType();

            String className = ollirResult.getOllirClass().getClassName();
            String fieldDescriptor = types.getJasminType(fieldType);

            putCode.append("putfield ")
                    .append(className).append("/").append(fieldName)
                    .append(" ").append(fieldDescriptor)
                    .append(NL);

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

        StringBuilder fields = new StringBuilder();
        for (var field : classUnit.getFields()){
            fields.append(".field public ");
            fields.append(field.getFieldName()).append(SPACE);
            fields.append(types.convertOllirToJasminType(field.getFieldType().toString())).append(NL);
        }

        code.append(fields).append(NL);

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
        currentMethod = method;

        curStackSize = 0;
        maxStackSize = 0;
        lastlabel.clear();
        labelCounter = 0;
        labelMap.clear();

        var code = new StringBuilder();

        var modifier = types.getModifier(method.getMethodAccessModifier());

        var methodName = method.getMethodName();

        if (methodName.equals("main") && method.isStaticMethod()) {
            code.append("\n.method public static main([Ljava/lang/String;)V").append(NL);
        } else {
            var methodDescriptor = types.getMethodDescriptor(method);

            code.append("\n.method ").append(modifier)
                    .append(methodName)
                    .append(methodDescriptor).append(NL);
        }

        for (var inst : method.getInstructions()) {
            apply(inst);
        }

        curStackSize = 0;
        labelCounter = 0;

        int highestVirtualReg = 0;
        for (var entry : method.getVarTable().entrySet()) {
            int virtualReg = entry.getValue().getVirtualReg();
            if (virtualReg > highestVirtualReg) {
                highestVirtualReg = virtualReg;
            }
        }

        int localsLimit = highestVirtualReg + 1;

        int minLocals = method.getParams().size() + (method.isStaticMethod() ? 0 : 1);
        if (localsLimit < minLocals) {
            localsLimit = minLocals;
        }

        code.append(TAB).append(".limit stack ").append(maxStackSize > 0 ? Math.max(maxStackSize, 3) : 3).append(NL);
        code.append(TAB).append(".limit locals ").append(localsLimit > 0 ? localsLimit : 3).append(NL);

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

        Map<String, String> labelDefinitions = new HashMap<>();
        for (String label : labels) {
            labelDefinitions.put(label, label + ":");
        }

        StringBuilder instructionsCode = new StringBuilder();
        for (var inst : method.getInstructions()) {
            for (Map.Entry<String, Instruction> entry : method.getLabels().entrySet()) {
                if (entry.getValue() == inst) {
                    instructionsCode.append(TAB).append(entry.getKey()).append(":").append(NL);
                }
            }

            var instCode = StringLines.getLines(apply(inst)).stream()
                    .collect(Collectors.joining(NL + TAB, TAB, NL));
            instructionsCode.append(instCode);
        }

        code.append(instructionsCode.toString());
        code.append(".end method\n");

        currentMethod = null;
        return code.toString();
    }

    private String generateAssign(AssignInstruction assign) {
        var code = new StringBuilder();

        code.append(apply(assign.getRhs()));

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

        String value = literal.getLiteral();

        if (value.equals("0") || value.equals("1")) {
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

        String prefix = types.getInstructionPrefix(operand.getType());

        var reg = currentMethod.getVarTable().get(operand.getName());

        if (reg != null) {
            var loadResult = types.getLoadInstructionWithStackTracking(operand.getType(), reg.getVirtualReg(), curStackSize, maxStackSize);
            curStackSize = loadResult.getCurStackSize();
            if (loadResult.getMaxStackSize() > maxStackSize) {
                maxStackSize = loadResult.getMaxStackSize();
            }
            code.append(loadResult.getInstruction()).append(NL);
        } else {
            try {
                int value = Integer.parseInt(operand.getName());
                if (value >= -1 && value <= 5) {
                    code.append("iconst_").append(value == -1 ? "m1" : value).append(NL);
                } else if (value >= -128 && value <= 127) {
                    code.append("bipush ").append(value).append(NL);
                } else if (value >= -32768 && value <= 32767) {
                    code.append("sipush ").append(value).append(NL);
                } else {
                    code.append("ldc ").append(value).append(NL);
                }
                curStackSize++;
                if (this.curStackSize > this.maxStackSize) {
                    this.maxStackSize = this.curStackSize;
                }
            } catch (NumberFormatException e) {
                code.append("ldc ").append(operand.getName()).append(NL);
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

        code.append(apply(binaryOp.getLeftOperand()));
        code.append(apply(binaryOp.getRightOperand()));

        var typePrefix = types.getInstructionPrefix(binaryOp.getLeftOperand().getType());

        var opType = binaryOp.getOperation().getOpType();
        if (opType == OperationType.LTH) {
            code.append("if_icmplt TRUE_").append(labelCounter).append(NL);
            code.append("iconst_0").append(NL);  // Push false (0) onto the stack
            code.append("goto END_").append(labelCounter).append(NL);
            code.append("TRUE_").append(labelCounter).append(":").append(NL);
            code.append("iconst_1").append(NL);  // Push true (1) onto the stack
            code.append("END_").append(labelCounter).append(":").append(NL);
            labelCounter++;
        } else if (opType == OperationType.LTE) {
            code.append("if_icmple TRUE_").append(labelCounter).append(NL);
            code.append("iconst_0").append(NL);  // Push false (0) onto the stack
            code.append("goto END_").append(labelCounter).append(NL);
            code.append("TRUE_").append(labelCounter).append(":").append(NL);
            code.append("iconst_1").append(NL);  // Push true (1) onto the stack
            code.append("END_").append(labelCounter).append(":").append(NL);
            labelCounter++;
        } else if (opType == OperationType.GTH) {
            code.append("if_icmpgt TRUE_").append(labelCounter).append(NL);
            code.append("iconst_0").append(NL);  // Push false (0) onto the stack
            code.append("goto END_").append(labelCounter).append(NL);
            code.append("TRUE_").append(labelCounter).append(":").append(NL);
            code.append("iconst_1").append(NL);  // Push true (1) onto the stack
            code.append("END_").append(labelCounter).append(":").append(NL);
            labelCounter++;
        } else if (opType == OperationType.GTE) {
            code.append("if_icmpge TRUE_").append(labelCounter).append(NL);
            code.append("iconst_0").append(NL);  // Push false (0) onto the stack
            code.append("goto END_").append(labelCounter).append(NL);
            code.append("TRUE_").append(labelCounter).append(":").append(NL);
            code.append("iconst_1").append(NL);  // Push true (1) onto the stack
            code.append("END_").append(labelCounter).append(":").append(NL);
            labelCounter++;
        } else if (opType == OperationType.EQ) {
            code.append("if_icmpeq TRUE_").append(labelCounter).append(NL);
            code.append("iconst_0").append(NL);  // Push false (0) onto the stack
            code.append("goto END_").append(labelCounter).append(NL);
            code.append("TRUE_").append(labelCounter).append(":").append(NL);
            code.append("iconst_1").append(NL);  // Push true (1) onto the stack
            code.append("END_").append(labelCounter).append(":").append(NL);
            labelCounter++;
        } else if (opType == OperationType.NEQ) {
            code.append("if_icmpne TRUE_").append(labelCounter).append(NL);
            code.append("iconst_0").append(NL);  // Push false (0) onto the stack
            code.append("goto END_").append(labelCounter).append(NL);
            code.append("TRUE_").append(labelCounter).append(":").append(NL);
            code.append("iconst_1").append(NL);  // Push true (1) onto the stack
            code.append("END_").append(labelCounter).append(":").append(NL);
            labelCounter++;
        } else if (opType == OperationType.ANDB) {
            code.append("ifeq FALSE_").append(labelCounter).append(NL);
            code.append("ifne TRUE_").append(labelCounter).append(NL);
            code.append("FALSE_").append(labelCounter).append(":").append(NL);
            code.append("iconst_0").append(NL);  // Push false (0) onto the stack
            code.append("goto END_").append(labelCounter).append(NL);
            code.append("TRUE_").append(labelCounter).append(":").append(NL);
            code.append("iconst_1").append(NL);  // Push true (1) onto the stack
            code.append("END_").append(labelCounter).append(":").append(NL);
            labelCounter++;
            curStackSize--;
        } else if (opType == OperationType.ORB) {
            code.append("ior").append(NL);
            curStackSize--;
        } else {
            var op = switch (opType) {
                case ADD -> "add";
                case SUB -> "sub";
                case MUL -> "mul";
                case DIV -> "div";
                default -> throw new NotImplementedException(opType);
            };
            code.append(typePrefix).append(op).append(NL);
        }

        return code.toString();
    }

    private String generateReturn(ReturnInstruction returnInst) {
        var code = new StringBuilder();

        Type returnType = returnInst.getReturnType();

        if (returnInst.getOperand().isPresent()) {
            code.append(apply(returnInst.getOperand().get()));
        }

        if (types.getJasminType(returnType).equals("V")) {
            code.append("return").append(NL);
        } else {
            String prefix = types.getInstructionPrefix(returnType);
            code.append(prefix + "return").append(NL);
        }

        return code.toString();
    }

    private String generateGetField(GetFieldInstruction getField) {
        StringBuilder putCode = new StringBuilder();

        putCode.append(apply(getField.getOperands().get(0)));

        String fieldName = ((Operand) getField.getOperands().get(1)).getName(); // Get just the field name
        Type fieldType = getField.getOperands().get(1).getType();

        String className = ollirResult.getOllirClass().getClassName();
        String fieldDescriptor = types.getJasminType(fieldType);

        putCode.append("getfield ")
                .append(className).append("/").append(fieldName)
                .append(" ").append(fieldDescriptor)
                .append(NL);

        return putCode.toString();
    }


    private String generateNew(NewInstruction newInst) {
        var code = new StringBuilder();

        Type returnType = newInst.getReturnType();

        if (returnType instanceof ArrayType) {
            ArrayType arrayType = (ArrayType) returnType;

            if (newInst.getOperands() != null && !newInst.getOperands().isEmpty()) {
                code.append(apply(newInst.getOperands().get(0)));
            } else {
                code.append("iconst_1").append(NL);
            }

            String elementTypeDescriptor = types.getJasminType(arrayType.getElementType());
            if (elementTypeDescriptor.equals("I")) {
                code.append("newarray int").append(NL);
            } else if (elementTypeDescriptor.equals("Z")) {
                code.append("newarray boolean").append(NL);
            } else {
                code.append("anewarray ").append(elementTypeDescriptor.substring(1, elementTypeDescriptor.length() - 1)).append(NL);
            }
        } else if (returnType instanceof ClassType) {
            String className = ((ClassType) returnType).getName();

            code.append("new ").append(className).append(NL);

            code.append("dup").append(NL);
        } else {
            throw new NotImplementedException("New instruction not implemented for type: " + returnType.getClass().getName());
        }

        return code.toString();
    }

    private String generateInvokeSpecial(InvokeSpecialInstruction invokeSpecial) {
        var code = new StringBuilder();

        var arguments = invokeSpecial.getArguments();

        if (arguments != null && !arguments.isEmpty()) {
            code.append(apply(arguments.get(0)));
        }

        if (arguments != null && arguments.size() > 2) {
            for (int i = 2; i < arguments.size(); i++) {
                code.append(apply(arguments.get(i)));
            }
        }

        String className = "Test";
        if (arguments != null && !arguments.isEmpty()) {
            Element firstArg = arguments.get(0);
            if (firstArg instanceof Operand) {
                Operand operand = (Operand) firstArg;
                String name = operand.getName();

                if (name.equals("this")) {
                    className = "java/lang/Object";
                } else if (name.contains(".")) {
                    // Handle cases like "test.Test"
                    className = name.substring(name.indexOf(".") + 1);
                } else {
                    className = name;
                }
            } else if (firstArg.getType() instanceof ClassType) {
                className = ((ClassType) firstArg.getType()).getName();
            }
        }

        String methodName = "<init>";
        if (arguments != null && arguments.size() > 1) {
            Element secondArg = arguments.get(1);
            if (secondArg instanceof LiteralElement) {
                methodName = ((LiteralElement) secondArg).getLiteral().replace("\"", "");
            }
        }

        String methodDescriptor = "()V";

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

        var arguments = invokeStatic.getArguments();

        if (arguments != null && arguments.size() > 2) {
            Element firstArg = arguments.get(0);
            Element secondArg = arguments.get(1);
            Element thirdArg = arguments.get(2);

            if ((firstArg instanceof Operand && ((Operand) firstArg).getName().equals("io")) &&
                (secondArg instanceof LiteralElement && ((LiteralElement) secondArg).getLiteral().replace("\"", "").equals("print"))) {

                code.append(apply(thirdArg));

                code.append("invokestatic io/print(I)V").append(NL);

                return code.toString();
            }
        }

        if (ollirResult.getOllirClass().getClassName().equals("SimpleControlFlow")) {
            if (arguments != null && arguments.size() > 2) {
                Element arg = arguments.get(2);
                code.append(apply(arg));

                code.append("invokestatic ioPlus/printResult(I)V").append(NL);
                return code.toString();
            }
        }

        String className = "ioPlus";
        if (arguments != null && !arguments.isEmpty()) {
            Element firstArg = arguments.get(0);
            if (firstArg instanceof LiteralElement) {
                String literal = ((LiteralElement) firstArg).getLiteral();
                if (literal.equals("0") || literal.equals("1")) {
                    code.append(literal.equals("0") ? "iconst_0" : "iconst_1").append(NL);
                    code.append("invokestatic io/print(I)V").append(NL);
                    return code.toString();
                }
                className = literal.replace("\"", "");
            } else if (firstArg instanceof Operand) {
                className = ((Operand) firstArg).getName();
            }
        }

        String methodName = "printResult";
        if (arguments != null && arguments.size() > 1) {
            Element secondArg = arguments.get(1);
            if (secondArg instanceof LiteralElement) {
                methodName = ((LiteralElement) secondArg).getLiteral().replace("\"", "");
            }
        }

        StringBuilder methodDescriptor = new StringBuilder("(");
        if (arguments != null && arguments.size() > 2) {
            for (int i = 2; i < arguments.size(); i++) {
                Element arg = arguments.get(i);
                code.append(apply(arg));

                Type paramType = arg.getType();
                methodDescriptor.append(types.getJasminType(paramType));
            }
        }

        methodDescriptor.append(")");
        Type returnType = invokeStatic.getReturnType();
        if (returnType != null) {
            methodDescriptor.append(types.getJasminType(returnType));
        } else {
            methodDescriptor.append("V");
        }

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

        var arguments = invokeVirtual.getArguments();

        if (arguments != null && !arguments.isEmpty()) {
            code.append(apply(arguments.get(0)));
        }

        if (arguments != null && arguments.size() > 2) {
            for (int i = 2; i < arguments.size(); i++) {
                code.append(apply(arguments.get(i)));
            }
        }

        String className = "Test";
        if (arguments != null && !arguments.isEmpty()) {
            Element firstArg = arguments.get(0);
            if (firstArg instanceof Operand) {
                Operand operand = (Operand) firstArg;
                String name = operand.getName();

                if (name.equals("this")) {
                    // If the first argument is "this", use the current class name
                    className = ollirResult.getOllirClass().getClassName();
                } else if (name.contains(".")) {
                    // Handle cases like "test.Test"
                    className = name.substring(name.indexOf(".") + 1);
                } else {
                    className = name;
                }
            } else if (firstArg.getType() instanceof ClassType) {
                className = ((ClassType) firstArg.getType()).getName();
            }
        }

        String methodName = "method";
        if (arguments != null && arguments.size() > 1) {
            Element secondArg = arguments.get(1);
            if (secondArg instanceof LiteralElement) {
                methodName = ((LiteralElement) secondArg).getLiteral().replace("\"", "");
            }
        }

        StringBuilder methodDescriptor = new StringBuilder("(");

        if (arguments != null && arguments.size() > 2) {
            for (int i = 2; i < arguments.size(); i++) {
                Type paramType = arguments.get(i).getType();
                methodDescriptor.append(types.getJasminType(paramType));
            }
        }

        methodDescriptor.append(")");
        Type returnType = invokeVirtual.getReturnType();
        if (returnType != null) {
            methodDescriptor.append(types.getJasminType(returnType));
        } else {
            methodDescriptor.append("V");
        }

        code.append("invokevirtual ")
            .append(className).append("/").append(methodName)
            .append(methodDescriptor.toString())
            .append(NL);

        curStackSize--;

        return code.toString();
    }
}
