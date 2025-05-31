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

        var code = new StringBuilder()
                .append(".class ").append(resolveClassImport(ollirResult.getOllirClass().getClassName())).append(NL)
                .append(".super ").append(resolveSuperClass(classUnit.getSuperClass())).append(NL).append(NL)
                .append(generateFields(classUnit.getFields())).append(NL)
                .append(generateDefaultConstructor(resolveSuperClass(classUnit.getSuperClass())));

        ollirResult.getOllirClass().getMethods().stream()
                .filter(method -> !method.isConstructMethod())
                .forEach(method -> code.append(apply(method)));

        this.currentClass = null;
        return code.toString();
    }

    private String resolveSuperClass(String superClassName) {
        var resolvedName = resolveClassImport(superClassName);
        return (resolvedName == null || resolvedName.equals("Object")) ?
                "java/lang/Object" : resolvedName;
    }

    private String generateFields(List<Field> fields) {
        var fieldsCode = new StringBuilder();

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
        this.stackSize = this.maxStackSize = 0;

        var params = method.getParams().stream()
                .map(param -> JasminUtils.convertOllirToJasminType(param.getType().toString()))
                .collect(Collectors.joining());

        var code = new StringBuilder()
                .append("\n.method ")
                .append(types.getModifier(method.getMethodAccessModifier()))
                .append(method.isStaticMethod() ? "static " : "")
                .append(method.getMethodName())
                .append("(").append(params).append(")")
                .append(JasminUtils.convertOllirToJasminType(method.getReturnType().toString()))
                .append(NL);

        var bodyCode = new StringBuilder();
        for (var inst : method.getInstructions()) {
            for (int i = 0; !labels.isEmpty() && i < labels.size(); i++) {
                String label = labels.get(i);
                if (method.getLabels().get(label).equals(inst)) {
                    bodyCode.append(label).append(" :").append(NL);
                    labels.remove(i--);
                }
            }
            bodyCode.append(StringLines.getLines(apply(inst)).stream()
                    .collect(Collectors.joining(NL + TAB, TAB, NL)));
        }

        code.append(TAB).append(".limit stack ").append(maxStackSize).append(NL)
                .append(TAB).append(".limit locals ").append(calculateLocalLimit(method)).append(NL)
                .append(bodyCode)
                .append(".end method\n");

        currentMethod = null;
        return code.toString();
    }

    private int calculateLocalLimit(Method method) {
        int limitLocals = method.getVarTable().size();

        for (var argument : method.getParams()) {
            int index1 = argument.toString().indexOf(SPACE);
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
            var indexElement = (Element) operand.getChildren().getFirst();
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
            for (Element operand : cond.getOperands()) {
                if (operand instanceof LiteralElement) {
                    code.append(apply(operand));
                } else if (operand instanceof Operand op) {
                    int register = currentMethod.getVarTable().get(op.getName()).getVirtualReg();
                    code.append(generateLoad("i", register)).append(NL);
                }
            }

            if (binaryOpS != null) {
                code.append(binaryOpS).append(SPACE);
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
        var code = new StringBuilder();

        for (Element op : opCond.getOperands()) {
            if (op instanceof LiteralElement) {
                code.append(apply(op));
            } else if (op instanceof Operand operand) {
                int register = currentMethod.getVarTable().get(operand.getName()).getVirtualReg();
                code.append(generateLoad("i", register)).append(NL);
            }
        }

        var operation = (opCond.getCondition()).getOperation();
        var opType = operation.getOpType();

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

        code.append(comparisonInstruction).append(SPACE)
                .append(opCond.getLabel()).append(NL);

        return code.toString();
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

        String className = resolveClassImport(
                JasminUtils.getFuncObj(putFieldInstruction.getOperands().getFirst().toString()));

        String fieldName = putFieldInstruction.getField().getName();
        String fieldType = JasminUtils.convertOllirToJasminType(
                putFieldInstruction.getField().getType().toString());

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
        System.out.println("-- NEW");
        var code = new StringBuilder();
        var args = newInstruction.getOperands();
        //System.out.println("ARGS: " + args);
        if(newInstruction.getCaller().toString().equals("Operand: array.INT32[]")) {
            //System.out.println("NEW INS ----" + newInstruction.getCaller());
            if(newInstruction.getOperands().get(1).getType().toString().equals("INT32")) {
                for( var x : args){
                    if(x.equals(newInstruction.getCaller())){continue;}
                    if(x.getClass().toString().equals("class org.specs.comp.ollir.LiteralElement")){
                        code.append(generators.apply(x));
                    }
                    else{
                        var op = (Operand) x;
                        var reg = currentMethod.getVarTable().get(op.getName()).getVirtualReg();
                        code.append(generateLoad("i",reg)+NL);
                    }
                }
                code.append("newarray int"+NL);
                //System.out.println("NEWARRAY INT .... " + code);
            }
        }
        return code.toString();
    }

    private String generateInvokeStatic(InvokeStaticInstruction invokeStatic) {
        var code = new StringBuilder();
        System.out.println("-- INVOKESTATIC");

        var args = invokeStatic.getArguments();
        //System.out.println("ARGS: " + args);
        for(var x : args){
            if(x.getClass().toString().equals("class org.specs.comp.ollir.Operand")){
                var operand = (Operand) x;
                var reg = currentMethod.getVarTable().get(operand.getName()).getVirtualReg();
                code.append(generateLoad("i",reg)+NL);
            }
            if(x.getClass().toString().equals("class org.specs.comp.ollir.LiteralElement")){
                code.append(generators.apply(x));
            }
        }

        String methodNameRaw = invokeStatic.getMethodName().toString();
        int colonIdx = methodNameRaw.indexOf(':');
        int dotIdx = methodNameRaw.indexOf('.');
        String function = methodNameRaw.substring(colonIdx + 2, dotIdx);

        int ind1 = invokeStatic.getCaller().toString().indexOf(' ');
        String argAux2 = invokeStatic.getCaller().toString().substring(ind1 + 1);
        int ind2 = argAux2.indexOf('.');
        String functionClass = argAux2.substring(0, ind2);
        code.append("invokestatic ");
        functionClass = functionClass + "/" + function;
        functionClass = resolveClassImport(functionClass);
        code.append(functionClass + "(");
        for(var x : args){
            code.append(JasminUtils.convertOllirToJasminType(x.getType().toString()));
        }
        code.append(")" + JasminUtils.convertOllirToJasminType(invokeStatic.getReturnType().toString()) + NL);
        //System.out.println("INVOKESTATIC .... " + code);
        return code.toString();
    }

    private String generateInvokeSpecial(InvokeSpecialInstruction invokeSpecial) {
        var code = new StringBuilder();

        System.out.println("-- INVOKESPECIAL");
        String caller = invokeSpecial.getCaller().toString();
        int indx1 = caller.indexOf("(");
        int indx2 = caller.indexOf(")");
        String callerName = caller.substring(indx1 + 1, indx2);

        for(var i : this.imports)
        {
            if(i.contains("."))
            {
                var integer = i.lastIndexOf(".");
                var substring = i.substring(integer +1 ,i.length());
                if(substring.equals(callerName))
                {
                    callerName = i;
                    callerName = callerName.replace(".", "/");
                }
            }
        }
        code.append("new "+ callerName+NL);
        code.append("dup"+NL);
        this.stackSize = this.stackSize+2;
        if(this.stackSize>this.maxStackSize){
            this.maxStackSize=this.stackSize;
        }
        code.append(invokeSpecial.getInvocationKind() + SPACE);
        code.append(callerName);
        code.append("/<init>()V" + NL);
        var operand = (Operand) invokeSpecial.getOperands().get(0);
        var reg = currentMethod.getVarTable().get(operand.getName()).getVirtualReg();
        code.append(generateStore("a", reg)+NL);

        return code.toString();
    }

    private String generateInvokeVirtual(InvokeVirtualInstruction invokeVirtual) {
        var code = new StringBuilder();

        System.out.println("HELLLLOOO INVOKEVIRTUAL");
        StringBuilder answerAux = new StringBuilder();
        answerAux.append(invokeVirtual.getInvocationKind() + SPACE);
        String caller = invokeVirtual.getCaller().toString();
        int indx1 = caller.indexOf(" ");
        int indx2 = caller.indexOf(".");
        String callerName = caller.substring(indx1 + 1, indx2);
        var reg = currentMethod.getVarTable().get(callerName).getVirtualReg();
        code.append(generateLoad("a", reg) + NL);
        var args = invokeVirtual.getArguments();
        for (var arg : args) {
            if (arg.getClass().toString().equals("class org.specs.comp.ollir.LiteralElement")) {
                code.append(apply(arg));
            } else {
                var op = (Operand) arg;
                reg = currentMethod.getVarTable().get(op.getName()).getVirtualReg();
                switch (op.getType().toString()) {
                    case "INT32":
                    case "BOOLEAN":
                        code.append(generateLoad("i", reg) + NL);
                        break;
                    case "INT32[]":
                        code.append(generateLoad("a", reg) + NL);
                        break;
                    default:
                        throw new NotImplementedException(op.getType().toString());
                }
            }
        }

        indx1 = caller.indexOf("(");
        indx2 = caller.indexOf(")");
        String callerType = caller.substring(indx1 + 1, indx2);
        code.append("invokevirtual " + callerType + "/");
        String function = invokeVirtual.getMethodName().toString();
        int colonIdx = function.indexOf(':');
        int dotIdx = function.indexOf('.');
        function = function.substring(colonIdx + 2, dotIdx);
        code.append(function + "(");
        for (var arg : args) {
            code.append(JasminUtils.convertOllirToJasminType(arg.getType().toString()));
        }
        code.append(")");
        code.append(JasminUtils.convertOllirToJasminType(invokeVirtual.getReturnType().toString()) + NL);
        this.stackSize = this.stackSize - args.size();
        if (!invokeVirtual.getMethodName().getType().toString().equals("STRING")) {
            code.append("/<init>()V" + NL);
            code.append("pop" + NL);
        }

        return code.toString();
    }

    private String generateArrayLength(ArrayLengthInstruction arrayLengthInst) {
        System.out.println("-- ARRAY LENGTH");
        var code = new StringBuilder();
        var op = (Operand) arrayLengthInst.getOperands().getFirst();
        var reg = currentMethod.getVarTable().get(op.getName()).getVirtualReg();

        code.append(generateLoad("a", reg)).append(NL);
        code.append("arraylength"+NL);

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
