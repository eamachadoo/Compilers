package pt.up.fe.comp2025.backend;

import org.specs.comp.ollir.*;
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
    private  static final String SPACE = " ";

    private final OllirResult ollirResult;

    List<Report> reports;
    List<String> imports;
    List<String> labels;

    String code;

    Method currentMethod;
    ClassUnit currentClass;

    private int stackSize;
    private int maxStackSize;

    String binaryOpS = null;

    private final JasminUtils types;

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
        generators.put(OpCondInstruction.class, this::generateOpCond);
        generators.put(GotoInstruction.class, this::generateGoto);
        generators.put(SingleOpCondInstruction.class, this::generateSingleOpCond);
        generators.put(UnaryOpInstruction.class, this::generateUnaryOp);
        generators.put(PutFieldInstruction.class, this::generatePutField);
        generators.put(GetFieldInstruction.class, this::generateGetField);
        generators.put(NewInstruction.class, this::generateNew);
        generators.put(InvokeSpecialInstruction.class, this::generateInvokeSpecial);
        generators.put(InvokeStaticInstruction.class, this::generateInvokeStatic);
        generators.put(InvokeVirtualInstruction.class, this::generateInvokeVirtual);
        generators.put(ArrayLengthInstruction.class, this::generateArrayLength);

        //generators.put(ArrayOperand.class, this::generateArrayOperand);
        //generators.put(FieldInstruction.class, this::generateField);
        //generators.put(OpInstruction.class, this::generateOp);
    }

    private String apply(TreeNode node) {
        return generators.apply(node);
    }

    public List<Report> getReports() {
        return reports;
    }

    public String build() {
        if (code == null) code = apply(ollirResult.getOllirClass());

        return code;
    }

    private String generateClassUnit(ClassUnit classUnit) {
        this.currentClass = classUnit;
        this.imports = classUnit.getImports();

        StringBuilder code = new StringBuilder();

        String className = resolveClassImport(ollirResult.getOllirClass().getClassName());
        code.append(".class ").append(className).append(NL);

        String superClass = resolveSuperClass(classUnit.getSuperClass());
        code.append(".super ").append(superClass).append(NL).append(NL);

        code.append(generateFields(classUnit.getFields())).append(NL);

        code.append(generateDefaultConstructor(superClass));

        for (Method method : ollirResult.getOllirClass().getMethods()) {
            if (!method.isConstructMethod()) {
                code.append(generators.apply(method));
            }
        }

        this.currentClass = null;
        return code.toString();
    }

    private String resolveSuperClass(String superClassName) {
        String resolvedName = resolveClassImport(superClassName);
        return (resolvedName == null || resolvedName.equals("Object")) ?
               "java/lang/Object" : resolvedName;
    }

    private String generateFields(List<Field> fields) {
        StringBuilder fieldsCode = new StringBuilder();

        for (Field field : fields) {
            fieldsCode.append(".field public ")
                     .append(field.getFieldName())
                     .append(SPACE)
                     .append(JasminUtils.convertOllirToJasminType(field.getFieldType().toString()))
                     .append(NL);
        }

        return fieldsCode.toString();
    }

    private String generateDefaultConstructor(String superClass) {
        return ";default constructor" + NL +
               ".method public <init>()V" + NL +
               TAB + "aload_0" + NL +
               TAB + "invokespecial " + superClass + "/<init>()V" + NL +
               TAB + "return" + NL +
               ".end method" + NL;
    }

    private String generateMethod(Method method) {
        currentMethod = method;
        this.labels = new ArrayList<>();
        this.stackSize = 0;
        this.maxStackSize = 0;

        StringBuilder code = new StringBuilder();

        String staticModifier = method.isStaticMethod() ? "static " : "";
        String accessModifier = types.getModifier(method.getMethodAccessModifier());
        String methodName = method.getMethodName();
        String jasminReturnType = JasminUtils.convertOllirToJasminType(method.getReturnType().toString());

        String params = method.getParams().stream()
                .map(param -> JasminUtils.convertOllirToJasminType(param.getType().toString()))
                .collect(Collectors.joining());

        code.append("\n.method ")
            .append(accessModifier)
            .append(staticModifier)
            .append(methodName)
            .append("(")
            .append(params)
            .append(")")
            .append(jasminReturnType)
            .append(NL);

        StringBuilder bodyCode = new StringBuilder();
        for (var inst : method.getInstructions()) {
            if (!this.labels.isEmpty()) {
                for (int i = 0; i < this.labels.size(); i++) {
                    String label = this.labels.get(i);
                    if (method.getLabels().get(label).equals(inst)) {
                        bodyCode.append(label).append(" :").append(NL);
                        this.labels.remove(i);
                        i--;
                    }
                }
            }

            String instCode = StringLines.getLines(apply(inst)).stream()
                    .collect(Collectors.joining(NL + TAB, TAB, NL));
            bodyCode.append(instCode);
        }

        code.append(TAB).append(".limit stack ").append(this.maxStackSize).append(NL);

        int limitLocals = calculateLocalLimit(method);
        code.append(TAB).append(".limit locals ").append(limitLocals).append(NL);

        code.append(bodyCode);
        code.append(".end method\n");

        currentMethod = null;
        return code.toString();
    }

    private int calculateLocalLimit(Method method) {
        int limitLocals = method.getVarTable().size();

        for (var argument : method.getParams()) {
            int index1 = argument.toString().indexOf(" ");
            int index2 = argument.toString().indexOf(".");
            if (index1 >= 0 && index2 > index1) {
                String name = argument.toString().substring(index1+1, index2);
                if (method.getVarTable().get(name) == null) {
                    limitLocals++;
                }
            }
        }

        if (!method.isStaticMethod() && !method.getMethodName().equals("main")) {
            if (method.getVarTable().get("this") == null) limitLocals++;
        }

        return limitLocals;
    }

    private String generateAssign(AssignInstruction assign) {
        var code = new StringBuilder();
        var lhs = assign.getDest();

        if (!(lhs instanceof Operand operand)) {
            throw new NotImplementedException(lhs.getClass());
        }

        int register = currentMethod.getVarTable().get(operand.getName()).getVirtualReg();
        String operandType = operand.getType().toString();

        if (operand.getChildren().isEmpty()) {
            code.append(apply(assign.getRhs()));
            if (operandType.endsWith("[]") ||
                !(operandType.equals("INT32") || operandType.equals("BOOLEAN"))) {
                code.append(generateStore("a", register)).append(NL);
            } else {
                code.append(generateStore("i", register)).append(NL);
            }
        } else {
            code.append(generateLoad("a", register)).append(NL);
            Element indexElement = (Element) operand.getChildren().getFirst();
            if (indexElement instanceof LiteralElement) {
                code.append(apply(indexElement));
            } else if (indexElement instanceof Operand indexOperand) {
                int indexRegister = currentMethod.getVarTable().get(indexOperand.getName()).getVirtualReg();
                code.append(generateLoad("i", indexRegister)).append(NL);
            }

            code.append(apply(assign.getRhs()));
            code.append("iastore").append(NL);
            this.stackSize -= 3;
        }

        return code.toString();
    }

    private String generateSingleOp(SingleOpInstruction singleOp) {
        return apply(singleOp.getSingleOperand());
    }

    private String generateLiteral(LiteralElement literal) {
        this.stackSize++;
        if (this.stackSize > this.maxStackSize) {
            this.maxStackSize = this.stackSize;
        }

        int value = Integer.parseInt(literal.getLiteral());
        if (value >= 0 && value <= 5) {
            return "iconst_" + literal.getLiteral() + NL;
        } else if (value == -1) {
            return "iconst_m1" + NL;
        } else if (value >= Byte.MIN_VALUE && value <= Byte.MAX_VALUE) {
            return "bipush " + literal.getLiteral() + NL;
        } else if (value >= Short.MIN_VALUE && value <= Short.MAX_VALUE) {
            return "sipush " + literal.getLiteral() + NL;
        }

        return "ldc " + literal.getLiteral() + NL;
    }

    private String generateOperand(Operand operand) {
        var descriptor = currentMethod.getVarTable().get(operand.getName());
        if (descriptor == null) {
            return "iconst_0" + NL;
        }

        int reg = descriptor.getVirtualReg();
        String typeStr = operand.getType().toString();

        String loadType;
        if (typeStr.endsWith("[]") ||
            !(typeStr.equals("INT32") || typeStr.equals("BOOLEAN"))) {
            loadType = "a";
        } else {
            loadType = "i";
        }

        return generateLoad(loadType, reg) + NL;
    }

    private String generateBinaryOp(BinaryOpInstruction binaryOp) {
        StringBuilder code = new StringBuilder();
        OperationType opType = binaryOp.getOperation().getOpType();

        code.append(generators.apply(binaryOp.getLeftOperand()));
        code.append(generators.apply(binaryOp.getRightOperand()));

        this.stackSize--;
        this.maxStackSize = Math.max(this.maxStackSize, this.stackSize);

        switch (opType) {
            case ADD -> code.append("iadd").append(NL);
            case SUB -> code.append("isub").append(NL);
            case MUL -> code.append("imul").append(NL);
            case DIV -> code.append("idiv").append(NL);
            case OR -> code.append("ior").append(NL);
            case ANDB -> code.append("iand").append(NL);
            case LTH, LTE, GTE, GTH, EQ, NEQ ->
                this.binaryOpS = getComparisonOp(opType);
            default -> throw new NotImplementedException(opType);
        }

        return code.toString();
    }

    private String getComparisonOp(OperationType opType) {
        return switch (opType) {
            case LTH -> "if_icmplt";
            case LTE -> "if_icmple";
            case GTE -> "if_icmpge";
            case GTH -> "if_icmpgt";
            default -> throw new NotImplementedException(opType);
        };
    }

    private String generateSingleOpCond(SingleOpCondInstruction cond) {
        StringBuilder code = new StringBuilder();

        if (cond.getCondition().getInstType() == InstructionType.NOPER) {
            for (Element operand : cond.getOperands()) {
                if (operand instanceof LiteralElement) {
                    code.append(generators.apply(operand));
                } else if (operand instanceof Operand op) {
                    int register = currentMethod.getVarTable().get(op.getName()).getVirtualReg();
                    code.append(generateLoad("i", register)).append(NL);
                }
            }

            if (binaryOpS != null) {
                code.append(binaryOpS).append(" ");
                binaryOpS = null;
            } else {
                code.append("ifne ");
            }

            stackSize--;
        }

        code.append(cond.getLabel()).append(NL);
        labels.add(cond.getLabel());

        return code.toString();
    }

    private String generateGoto(GotoInstruction gotoInst) {
        String label = gotoInst.getLabel();
        this.labels.add(label);
        return "goto " + label + NL;
    }

    private String generateOpCond(OpCondInstruction opCond) {
        StringBuilder code = new StringBuilder();

        for (Element op : opCond.getOperands()) {
            if (op instanceof LiteralElement) {
                code.append(generators.apply(op));
            } else if (op instanceof Operand operand) {
                int register = currentMethod.getVarTable().get(operand.getName()).getVirtualReg();
                code.append(generateLoad("i", register)).append(NL);
            }
        }

        Operation operation = (opCond.getCondition()).getOperation();
        OperationType opType = operation.getOpType();

        stackSize -= 2;

        this.labels.add(opCond.getLabel());

        String comparisonInstruction = switch (opType) {
            case LTH -> "if_icmplt";
            case LTE -> "if_icmple";
            case GTE -> "if_icmpge";
            case GTH -> "if_icmpgt";
            case EQ -> "if_icmpeq";
            case NEQ -> "if_icmpne";
            default -> throw new NotImplementedException(opType);
        };

        code.append(comparisonInstruction).append(" ")
            .append(opCond.getLabel()).append(NL);

        return code.toString();
    }

    private String generateUnaryOp(UnaryOpInstruction unaryOp) {
        StringBuilder code = new StringBuilder();
        Element operand = unaryOp.getOperand();

        if (operand instanceof LiteralElement) {
            code.append(generators.apply(operand));
        } else if (operand instanceof Operand op) {
            int register = currentMethod.getVarTable().get(op.getName()).getVirtualReg();
            code.append(generateLoad("i", register)).append(NL);
        }

        code.append("iconst_1").append(NL);
        this.stackSize++;
        this.maxStackSize = Math.max(this.maxStackSize, this.stackSize);

        code.append("ixor").append(NL);
        this.stackSize--;

        return code.toString();
    }

    private String generatePutField(PutFieldInstruction putFieldInstruction) {
        StringBuilder code = new StringBuilder();

        code.append("aload_0").append(NL);
        this.stackSize++;

        Element value = putFieldInstruction.getValue();
        if (value instanceof LiteralElement) {
            code.append(apply(value));
        } else if (value instanceof Operand operand) {
            int reg = currentMethod.getVarTable().get(operand.getName()).getVirtualReg();
            String loadType = operand.getType().toString().equals("INT32") ||
                              operand.getType().toString().equals("BOOLEAN") ? "i" : "a";
            code.append(generateLoad(loadType, reg)).append(NL);
        } else {
            code.append(apply(value));
        }

        code.append("putfield ");

        String className = resolveClassImport(
            JasminUtils.getFuncObj(putFieldInstruction.getOperands().getFirst().toString()));

        String fieldName = putFieldInstruction.getField().getName();
        String fieldType = JasminUtils.convertOllirToJasminType(
            putFieldInstruction.getField().getType().toString());

        code.append(className)
            .append("/")
            .append(fieldName)
            .append(" ")
            .append(fieldType)
            .append(NL);

        this.stackSize -= 2;

        return code.toString();
    }

    private String generateGetField(GetFieldInstruction getFieldInstruction) {
        return "getfield" + SPACE +
                JasminUtils.getFuncObj(getFieldInstruction.getOperands().getFirst().toString()) + "/" +
                getFieldInstruction.getField().getName() + SPACE + JasminUtils.convertOllirToJasminType(getFieldInstruction.getField().getType().toString()) + NL;
    }

    private String generateNew(CallInstruction callInstruction) {
        StringBuilder answer = new StringBuilder();
        var args = callInstruction.getOperands();
        if (callInstruction.getCaller().toString().contains("array.<no type>")
                && args.get(1).getType().toString().equals("INT32")) {
            for (var x : args) {
                if (x.equals(callInstruction.getCaller())) continue;
                if (x instanceof LiteralElement) {
                    answer.append(generators.apply(x));
                } else {
                    Operand op = (Operand) x;
                    int reg = currentMethod.getVarTable().get(op.getName()).getVirtualReg();
                    answer.append(generateLoad("i", reg)).append(NL);
                }
            }
            answer.append("newarray int").append(NL);
        }
        return answer.toString();
    }

    private String generateInvokeStatic(InvokeStaticInstruction invokeStatic) {
        var code = new StringBuilder();

        var operands = invokeStatic.getOperands();

        var className = ((Operand) operands.get(0)).getName();
        var methodName = ((LiteralElement) operands.get(1)).getLiteral().replace("\"", "");

        for (int i = 2; i < operands.size(); i++) {
            code.append(apply(operands.get(i)));
        }

        code.append("invokestatic ").append(className).append("/").append(methodName).append("(");

        var params = operands.stream()
                .skip(2)
                .map(param -> JasminUtils.convertOllirToJasminType(param.getType().toString()))
                .collect(Collectors.joining("", "", ""));

        code.append(params).append(")");

        var returnType = JasminUtils.convertOllirToJasminType(invokeStatic.getReturnType().toString());
        code.append(returnType).append(NL);

        if (!returnType.equals("V")) {
            this.stackSize--;
            if (returnType.equals("I") || returnType.equals("Z")) {
                this.stackSize++;
            } else {
                this.stackSize += 2;
            }
        }

        return code.toString();
    }

    private String generateInvokeSpecial(InvokeSpecialInstruction invokeSpecial) {
        var code = new StringBuilder();

        var caller = invokeSpecial.getCaller().toString();

        int i = caller.indexOf("(");
        int j = caller.indexOf(")");

        var callerName = caller.substring(i + 1, j);

        for (var ii : this.imports) {
            if (ii.contains(".")) {
                var integer = ii.lastIndexOf(".");
                var substring = ii.substring(integer + 1);
                if (substring.equals(callerName)) {
                    callerName = ii;
                    callerName = callerName.replace(".", "/");
                }
            }
        }

        code.append("new ").append(callerName).append(NL);
        code.append("dup").append(NL);

        this.stackSize += 2;
        if (this.stackSize > this.maxStackSize) {
            this.maxStackSize = this.stackSize;
        }

        code.append("invokespecial ").append(callerName).append("/<init>()V").append(NL);

        var operands = (Operand) invokeSpecial.getOperands().getFirst();
        var reg = currentMethod.getVarTable().get(operands.getName()).getVirtualReg();

        code.append(generateStore("a", reg)).append(NL);
        return code.toString();
    }

    private String generateInvokeVirtual(InvokeVirtualInstruction invokeVirtual) {
        var code = new StringBuilder();

        var caller = invokeVirtual.getCaller();
        if (caller instanceof Operand operand) {
            var reg = currentMethod.getVarTable().get(operand.getName()).getVirtualReg();
            code.append(generateLoad("a", reg)).append(NL);
        } else {
            throw new NotImplementedException("Unsupported caller type: " + caller.getClass().getName());
        }

        var args = invokeVirtual.getArguments();
        for (var arg : args) {
            if (arg instanceof LiteralElement) {
                code.append(generators.apply(arg));
            } else if (arg instanceof Operand op) {
                var reg = currentMethod.getVarTable().get(op.getName()).getVirtualReg();
                switch (op.getType().toString()) {
                    case "INT32":
                    case "BOOLEAN":
                        code.append(generateLoad("i", reg)).append(NL);
                        break;
                    default:
                        code.append(generateLoad("a", reg)).append(NL);
                        break;
                }
            } else {
                throw new NotImplementedException("Unsupported argument type: " + arg.getClass().getName());
            }
        }

        String callerType;
        String callerStr = caller.toString();
        int i = callerStr.indexOf("(");
        int j = callerStr.indexOf(")");
        callerType = callerStr.substring(i + 1, j);

        String methodName;
        if (invokeVirtual.getMethodNameTry().isPresent()) {
            var method = invokeVirtual.getMethodName();
            if (method instanceof LiteralElement literal) {
                methodName = literal.getLiteral().replace("\"", "");
            } else {
                throw new NotImplementedException("Method name must be a literal");
            }
        } else {
            throw new NotImplementedException("Method name not present");
        }

        code.append("invokevirtual ").append(callerType).append("/").append(methodName).append("(");

        for (var arg : args) {
            code.append(JasminUtils.convertOllirToJasminType(arg.getType().toString()));
        }

        code.append(")").append(JasminUtils.convertOllirToJasminType(invokeVirtual.getReturnType().toString())).append(NL);

        this.stackSize -= (args.size() + 1);

        var returnType = JasminUtils.convertOllirToJasminType(invokeVirtual.getReturnType().toString());
        if (!returnType.equals("V")) {
            this.stackSize++;
        }

        return code.toString();
    }

    private String generateArrayLength(ArrayLengthInstruction arrayLengthInst) {
        var code = new StringBuilder();
        var caller = arrayLengthInst.getCaller();

        if (caller instanceof Operand operand) {
            var reg = currentMethod.getVarTable().get(operand.getName()).getVirtualReg();
            code.append(generateLoad("a", reg)).append(NL);
        } else if (caller instanceof LiteralElement) {
            code.append(generators.apply(caller));
        } else {
            throw new NotImplementedException("Unsupported caller type: " + caller.getClass().getName());
        }

        code.append("arraylength").append(NL);

        return code.toString();
    }

    private String generateLoad(String type, int reg) {
        this.stackSize++;
        if (this.stackSize > this.maxStackSize) {
            this.maxStackSize = this.stackSize;
        }
        if (reg < 4) {
            return type + "load_" + reg;
        } else {
            return type + "load " +reg;
        }
    }

    private String generateStore(String type, int reg) {
        this.stackSize--;
        if (reg < 4) {
            return type + "store_" + reg;
        } else {
            return type + "store " + reg;
        }
    }

    private String resolveClassImport(String className) {
        if (className == null) {
            return null;
        }

        if (className.equals("this")) {
            return className;
        }

        for (String importPath : this.currentClass.getImports()) {
            if (importPath.contains(".")) {
                int lastDotIndex = importPath.lastIndexOf(".");
                String simpleClassName = importPath.substring(lastDotIndex + 1);

                if (simpleClassName.equals(className)) {
                    return importPath.replace(".", "/");
                }
            }
        }

        return className;
    }

    private String generateReturn(ReturnInstruction returnInst) {
        var code = new StringBuilder();

        if (returnInst.getOperand().isEmpty()) {
            code.append("return");
        } else {
            Element operand = returnInst.getOperand().get();
            code.append(apply(operand));
            code.append("ireturn");
            this.stackSize--;
        }

        return code.toString();
    }
}
