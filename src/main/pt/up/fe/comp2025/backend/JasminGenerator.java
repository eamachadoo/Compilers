package pt.up.fe.comp2025.backend;

import org.specs.comp.ollir.*;
import org.specs.comp.ollir.inst.*;
import org.specs.comp.ollir.tree.TreeNode;
import org.specs.comp.ollir.type.ArrayType;
import org.specs.comp.ollir.type.ClassType;
import org.specs.comp.ollir.type.Type;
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
        //generators.put(CallInstruction.class, this::generateCall);
        generators.put(NewInstruction.class, this::generateNew);
        generators.put(InvokeSpecialInstruction.class, this::generateInvokeSpecial);
        generators.put(InvokeStaticInstruction.class, this::generateInvokeStatic);
        generators.put(InvokeVirtualInstruction.class, this::generateInvokeVirtual);
        generators.put(ArrayLengthInstruction.class, this::generateArrayLength);
        generators.put(ArrayOperand.class, this::generateArrayOperand);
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

        var code = new StringBuilder();

        var className = resolveClassImport(ollirResult.getOllirClass().getClassName());
        code.append(".class ").append(className).append(NL);

        var superClass = resolveClassImport(classUnit.getSuperClass());
        if (superClass == null || superClass.equals("Object")) superClass = "java/lang/Object";

        code.append(".super ").append(superClass).append(NL).append(NL);
        code.append(generateFields(classUnit)).append(NL);
        code.append(generateDefaultConstructor(superClass));

        for (var method : ollirResult.getOllirClass().getMethods()) {
            if (!method.isConstructMethod()) code.append(apply(method));
        }

        this.currentClass = null;
        return code.toString();
    }

    private String generateFields(ClassUnit classUnit) {
        var fields = new StringBuilder();
        for (var field : classUnit.getFields()) {
            fields.append(".field public ")
                  .append(field.getFieldName()).append(SPACE)
                  .append(JasminUtils.convertOllirToJasminType(field.getFieldType().toString()))
                  .append(NL);
        }
        return fields.toString();
    }

    private String generateDefaultConstructor(String superClass) {
        return ";default constructor" + NL +
                ".method " + "public <init>()V" + NL +
                TAB + "aload_0" + NL +
                TAB + "invokespecial " + superClass + "/<init>()V" + NL +
                "    return" + NL +
                ".end method" + NL;
    }

    private String generateMethod(Method method) {
        currentMethod = method;
        this.labels = new ArrayList<>();
        this.stackSize = 0;
        this.maxStackSize = 0;

        var code = new StringBuilder();
        var params = new StringBuilder();
        var codeAux = new StringBuilder();

        var isStatic = method.isStaticMethod() ? "static " : "";
        var modifier = types.getModifier(method.getMethodAccessModifier());
        var methodName = method.getMethodName();
        var returnType = JasminUtils.convertOllirToJasminType(method.getReturnType().toString());

        for (var param : method.getParams()) {
            params.append(JasminUtils.convertOllirToJasminType(param.getType().toString()));
        }

        for (var inst : method.getInstructions()) {
            for (int i = 0; i < this.labels.size(); i++) {
                if (method.getLabels().get(this.labels.get(i)).equals(inst)) {
                    codeAux.append(this.labels.get(i)).append(" :").append(NL);
                    this.labels.remove(i);
                    i--;
                }
            }
            var instCode = StringLines.getLines(apply(inst))
                    .stream()
                    .collect(Collectors.joining(NL + TAB, TAB, NL));
            codeAux.append(instCode);
        }

        code.append("\n.method ")
            .append(modifier)
            .append(isStatic)
            .append(methodName)
            .append("(").append(params).append(")")
            .append(returnType).append(NL);

        code.append(TAB).append(".limit stack ").append(this.maxStackSize).append(NL);

        int limitLocals = this.currentMethod.getVarTable().size();
        for (var argument : this.currentMethod.getParams()) {
            int ind1 = argument.toString().indexOf(" ");
            int ind2 = argument.toString().indexOf(".");
            var name = argument.toString().substring(ind1 + 1, ind2);
            if (this.currentMethod.getVarTable().get(name) == null) {
                limitLocals++;
            }
        }

        if (!this.currentMethod.getMethodName().equals("main") &&
            this.currentMethod.getVarTable().get("this") == null) {
            limitLocals++;
        }

        code.append(TAB).append(".limit locals ").append(limitLocals).append(NL);
        code.append(codeAux);
        code.append(".end method\n");

        currentMethod = null;
        return code.toString();
    }

    private String loader(String type, int reg) {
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

    private String storer(String type, int reg) {
        this.stackSize--;
        if (reg < 4) {
            return type + "store_" + reg;
        } else {
            return type + "store " + reg;
        }
    }

    private String generateAssign(AssignInstruction assign) {
        var code = new StringBuilder();
        var lhs = assign.getDest();

        if (!(lhs instanceof Operand operand)) {
            throw new NotImplementedException(lhs.getClass());
        }

        int reg = currentMethod.getVarTable().get(operand.getName()).getVirtualReg();

        if (!operand.getChildren().isEmpty()) {
            code.append(generateLoad("a", reg)).append(NL);

            var child = operand.getChildren().get(0);
            if (child instanceof LiteralElement) {
                code.append(apply(child));
            } else if (child instanceof Operand ind) {
                int reg2 = currentMethod.getVarTable().get(ind.getName()).getVirtualReg();
                code.append(generateLoad("i", reg2)).append(NL);
            }

            code.append(apply(assign.getRhs()));
            code.append("iastore").append(NL);
            this.stackSize -= 3;
            return code.toString();
        }

        code.append(apply(assign.getRhs()));

        var type = operand.getType().toString();
        if (type.endsWith("[]")) {
            if (type.equals("INT32[]") || type.equals("BOOLEAN[]")) {
                code.append(generateStore("a", reg)).append(NL);
            }
        } else if (type.equals("INT32") || type.equals("BOOLEAN")) {
            code.append(generateStore("i", reg)).append(NL);
        } else if (!(assign.getRhs() instanceof NewInstruction)) {
            code.append(generateStore("a", reg)).append(NL);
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

        int register = descriptor.getVirtualReg();
        var typeStr = operand.getType().toString();
        var loadType = JasminUtils.determineLoadType(typeStr);

        return generateLoad(loadType, register) + NL;
    }

    private String generateBinaryOp(BinaryOpInstruction binaryOp) {
        var code = new StringBuilder();
        var opType = binaryOp.getOperation().getOpType();

        code.append(apply(binaryOp.getLeftOperand()));
        code.append(apply(binaryOp.getRightOperand()));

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
        var code = new StringBuilder();

        if (cond.getCondition().getInstType() == InstructionType.NOPER) {
            processOperandsForCondition(cond.getOperands(), code);

            if (binaryOpS != null) {
                code.append(binaryOpS).append(SPACE);
                binaryOpS = null;
            } else code.append("ifne ");

            stackSize--;
        }

        var conditionLabel = cond.getLabel();
        code.append(conditionLabel).append(NL);
        labels.add(conditionLabel);

        return code.toString();
    }

    private void processOperandsForCondition(List<Element> operands, StringBuilder code) {
        for (Element operand : operands) {
            if (operand instanceof LiteralElement) {
                code.append(apply(operand));
            } else if (operand instanceof Operand op) {
                int register = currentMethod.getVarTable().get(op.getName()).getVirtualReg();
                code.append(generateLoad("i", register)).append(NL);
            }
        }
    }

    private String generateGoto(GotoInstruction gotoInst) {
        String label = gotoInst.getLabel();
        this.labels.add(label);
        return "goto " + label + NL;
    }

    private String generateOpCond(OpCondInstruction opCond) {
        var code = new StringBuilder();
        processOperandsForCondition(opCond.getOperands(), code);
        var opType = opCond.getCondition().getOperation().getOpType();

        stackSize -= 2;
        var jumpLabel = opCond.getLabel();
        this.labels.add(jumpLabel);
        var comparisonInstruction = determineComparisonInstruction(opType);
        code.append(comparisonInstruction)
            .append(SPACE)
            .append(jumpLabel)
            .append(NL);

        return code.toString();
    }

    private String determineComparisonInstruction(OperationType opType) {
        return switch (opType) {
            case LTH -> "if_icmplt";
            case LTE -> "if_icmple";
            case GTE -> "if_icmpge";
            case GTH -> "if_icmpgt";
            case EQ -> "if_icmpeq";
            case NEQ -> "if_icmpne";
            default -> throw new NotImplementedException(opType);
        };
    }

    private String generateUnaryOp(UnaryOpInstruction unaryOp) {
        var code = new StringBuilder();
        var operand = unaryOp.getOperand();

        if (operand instanceof LiteralElement) {
            code.append(apply(operand));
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
        var code = new StringBuilder();

        code.append("aload_0").append(NL);
        this.stackSize++;

        var value = putFieldInstruction.getValue();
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

        var className = resolveClassImport(
                JasminUtils.getFuncObj(putFieldInstruction.getOperands().getFirst().toString()));

        var fieldName = putFieldInstruction.getField().getName();
        var fieldType = JasminUtils.convertOllirToJasminType(putFieldInstruction.getField().getType().toString());

        code.append(className)
                .append("/")
                .append(fieldName)
                .append(SPACE)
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

    private String generateNew(NewInstruction newInstruction) {
        var code = new StringBuilder();
        var args = newInstruction.getOperands();

        if ("Operand: array.INT32[]".equals(newInstruction.getCaller().toString())) {
            if (args.size() > 1 && "INT32".equals(args.get(1).getType().toString())) {
                for (var arg : args) {
                    if (arg.equals(newInstruction.getCaller())) continue;
                    if (arg instanceof LiteralElement) {
                        code.append(apply(arg));
                    } else if (arg instanceof Operand op) {
                        int reg = currentMethod.getVarTable().get(op.getName()).getVirtualReg();
                        code.append(generateLoad("i", reg)).append(NL);
                    }
                }
                code.append("newarray int").append(NL);
            }
        }
        return code.toString();
    }

    private String generateInvokeStatic(InvokeStaticInstruction invokeStatic) {
        var code = new StringBuilder();

        for (var arg : invokeStatic.getArguments()) {
            if (arg instanceof Operand operand) {
                int reg = currentMethod.getVarTable().get(operand.getName()).getVirtualReg();
                code.append(generateLoad("i", reg)).append(NL);
            } else if (arg instanceof LiteralElement) {
                code.append(apply(arg));
            }
        }

        var methodNameRaw = invokeStatic.getMethodName().toString();
        int colonIdx = methodNameRaw.indexOf(':');
        int dotIdx = methodNameRaw.indexOf('.');
        String function = methodNameRaw.substring(colonIdx + 2, dotIdx);

        var callerStr = invokeStatic.getCaller().toString();
        int spaceIdx = callerStr.indexOf(' ');
        var classAndType = callerStr.substring(spaceIdx + 1);
        int dotTypeIdx = classAndType.indexOf('.');
        var functionClass = classAndType.substring(0, dotTypeIdx);

        code.append("invokestatic ");
        functionClass = resolveClassImport(functionClass + "/" + function);
        code.append(functionClass).append("(");
        for (var arg : invokeStatic.getArguments()) {
            code.append(JasminUtils.convertOllirToJasminType(arg.getType().toString()));
        }
        code.append(")").append(JasminUtils.convertOllirToJasminType(invokeStatic.getReturnType().toString())).append(NL);

        return code.toString();
    }

    private String generateInvokeSpecial(InvokeSpecialInstruction invokeSpecial) {
        var code = new StringBuilder();

        var caller = invokeSpecial.getCaller().toString();
        int startIdx = caller.indexOf('(');
        int endIdx = caller.indexOf(')');
        var simpleClassName = caller.substring(startIdx + 1, endIdx);

        var resolvedClassName = simpleClassName;
        for (var importPath : this.imports) {
            int lastDot = importPath.lastIndexOf('.');
            if (lastDot != -1 && importPath.substring(lastDot + 1).equals(simpleClassName)) {
                resolvedClassName = importPath.replace('.', '/');
                break;
            }
        }

        code.append("new ").append(resolvedClassName).append(NL);
        code.append("dup").append(NL);

        this.stackSize += 2;
        if (this.stackSize > this.maxStackSize) {
            this.maxStackSize = this.stackSize;
        }

        code.append("invokespecial ").append(resolvedClassName).append("/<init>()V").append(NL);

        var targetOperand = (Operand) invokeSpecial.getOperands().get(0);
        int reg = currentMethod.getVarTable().get(targetOperand.getName()).getVirtualReg();
        code.append(generateStore("a", reg)).append(NL);

        return code.toString();
    }

    private String generateInvokeVirtual(InvokeVirtualInstruction invokeVirtual) {
        var code = new StringBuilder();

        var caller = invokeVirtual.getCaller().toString();
        int spaceIdx = caller.indexOf(" ");
        int dotIdx = caller.indexOf(".");
        var callerName = caller.substring(spaceIdx + 1, dotIdx);
        int reg = currentMethod.getVarTable().get(callerName).getVirtualReg();
        code.append(generateLoad("a", reg)).append(NL);

        var args = invokeVirtual.getArguments();
        for (var arg : args) {
            if (arg instanceof LiteralElement) {
                code.append(apply(arg));
            } else if (arg instanceof Operand op) {
                int argReg = currentMethod.getVarTable().get(op.getName()).getVirtualReg();
                String type = op.getType().toString();
                String loadType = JasminUtils.determineLoadType(type);
                code.append(generateLoad(loadType, argReg)).append(NL);
            } else {
                throw new NotImplementedException(arg.getClass());
            }
        }

        int parenStart = caller.indexOf("(");
        int parenEnd = caller.indexOf(")");
        var classType = caller.substring(parenStart + 1, parenEnd);

        var function = invokeVirtual.getMethodName().toString();
        int colonIdx = function.indexOf(':');
        int dotIdxFunc = function.indexOf('.');
        var methodName = function.substring(colonIdx + 2, dotIdxFunc);

        code.append("invokevirtual ")
            .append(classType).append("/")
            .append(methodName).append("(");
        for (var arg : args) {
            code.append(JasminUtils.convertOllirToJasminType(arg.getType().toString()));
        }
        code.append(")")
            .append(JasminUtils.convertOllirToJasminType(invokeVirtual.getReturnType().toString()))
            .append(NL);

        this.stackSize -= args.size();

        return code.toString();
    }

    private String generateArrayLength(ArrayLengthInstruction arrayLengthInst) {
        var code = new StringBuilder();
        var arrayOperand = (Operand) arrayLengthInst.getOperands().getFirst();
        int reg = currentMethod.getVarTable().get(arrayOperand.getName()).getVirtualReg();

        code.append(generateLoad("a", reg)).append(NL);
        code.append("arraylength").append(NL);

        if (++this.stackSize > this.maxStackSize) {
            this.maxStackSize = this.stackSize;
        }

        return code.toString();
    }

    private String generateArrayOperand(ArrayOperand arrayOperand) {
        var code = new StringBuilder();
        var indexOperand = arrayOperand.getIndexOperands().get(0);
        int arrayReg = currentMethod.getVarTable().get(arrayOperand.getName()).getVirtualReg();

        code.append(generateLoad("a", arrayReg)).append(NL);

        if (indexOperand instanceof LiteralElement) {
            code.append(apply(indexOperand));
        } else if (indexOperand instanceof Operand op) {
            int indexReg = currentMethod.getVarTable().get(op.getName()).getVirtualReg();
            code.append(generateLoad("i", indexReg)).append(NL);
        } else {
            throw new NotImplementedException(indexOperand.getClass());
        }

        var type = arrayOperand.getType().toString();
        if ("INT32".equals(type)) {
            code.append("iaload").append(NL);
        } else if ("BOOLEAN".equals(type)) {
            code.append("baload").append(NL);
        } else {
            throw new NotImplementedException(type);
        }

        this.stackSize++;
        if (this.stackSize > this.maxStackSize) {
            this.maxStackSize = this.stackSize;
        }

        return code.toString();
    }

    private String generateLoad(String type, int reg) {
        this.stackSize++;
        if (this.stackSize > this.maxStackSize) this.maxStackSize = this.stackSize;
        if (reg < 4) return type + "load_" + reg;
        else return type + "load " +reg;
    }

    private String generateStore(String type, int reg) {
        this.stackSize--;
        if (reg < 4) return type + "store_" + reg;
        else return type + "store " + reg;
    }

    private String resolveClassImport(String className) {
        if (className == null) return null;
        if (className.equals("this")) return className;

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
        if (returnInst.getOperand().isEmpty()) return "return";
        code.append(apply(returnInst.getOperand().get())).append("ireturn");
        this.stackSize--;
        return code.toString();
    }
}
