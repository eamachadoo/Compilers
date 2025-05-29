package pt.up.fe.comp2025.backend;

import org.specs.comp.ollir.ClassUnit;
import org.specs.comp.ollir.Element;
import org.specs.comp.ollir.LiteralElement;
import org.specs.comp.ollir.Method;
import org.specs.comp.ollir.Operand;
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
import java.util.Objects;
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
        generators.put(NewInstruction.class, this::generateNew);
        generators.put(CondBranchInstruction.class, this::generateCondBranch);
        generators.put(GotoInstruction.class, this::generateGoto);
        generators.put(InvokeSpecialInstruction.class, this::generateInvokeSpecial);
        generators.put(InvokeStaticInstruction.class, this::generateInvokeStatic);
        generators.put(SingleOpCondInstruction.class, this::generateSingleOpCond);
        //generators.put(OpCondInstruction.class, this::generateOpCond);
        //generators.put(ArrayLengthInstruction.class, this::generateArrayLength);
        //generators.put(CallInstruction.class, this::generateCall);
        //generators.put(FieldInstruction.class, this::generateField);
        //generators.put(GetFieldInstruction.class, this::generateGetField);
        generators.put(InvokeVirtualInstruction.class, this::generateInvokeVirtual);
        //generators.put(OpInstruction.class, this::generateOp);
        //generators.put(PutFieldInstruction.class, this::generatePutField);
        //generators.put(UnaryOpInstruction.class, this::generateUnaryOp);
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


    private String generateClassUnit(ClassUnit classUnit) {

        var code = new StringBuilder();

        // generate class name
        var className = ollirResult.getOllirClass().getClassName();
        code.append(".class ").append(className).append(NL).append(NL);

        // TODO: When you support 'extends', this must be updated
        var fullSuperClass = "java/lang/Object";

        code.append(".super ").append(fullSuperClass).append(NL);

        // generate a single constructor method
        var defaultConstructor = """
                ;default constructor
                .method public <init>()V
                    aload_0
                    invokespecial %s/<init>()V
                    return
                .end method
                """.formatted(fullSuperClass);
        code.append(defaultConstructor);

        // generate code for all other methods
        for (var method : ollirResult.getOllirClass().getMethods()) {

            // Ignore constructor, since there is always one constructor
            // that receives no arguments, and has been already added
            // previously
            if (method.isConstructMethod()) {
                continue;
            }

            code.append(apply(method));
        }

        return code.toString();
    }


    private String generateMethod(Method method) {
        currentMethod = method;
        this.labels = new ArrayList<>();
        this.stackSize = 0;
        this.maxStackSize = 0;

        var staticModifier = method.isStaticMethod() ? "static " : "";

        var code = new StringBuilder();

        // calculate modifier
        var modifier = types.getModifier(method.getMethodAccessModifier());

        var methodName = method.getMethodName();

        var returnType = method.getReturnType();
        var jasminReturnType = JasminUtils.convertOllirToJasminType(returnType.toString());

        var params = method.getParams().stream()
                .map(param -> JasminUtils.convertOllirToJasminType(param.getType().toString()))
                .collect(Collectors.joining("", "", ""));

        code.append("\n.method ").append(modifier)
                .append(staticModifier)
                .append(methodName).append("(").append(params).append(")").append(jasminReturnType).append(NL);

        var bodyCode = new StringBuilder();
        for (var inst : method.getInstructions()) {
            if (!this.labels.isEmpty()) {
                for (int i= 0; i < this.labels.size(); i++){
                    if(method.getLabels().get(this.labels.get(i)).equals(inst)){
                        bodyCode.append(this.labels.get(i)).append(" :").append(NL);
                        this.labels.remove(i);
                    }
                }
            }

            var instCode = StringLines.getLines(apply(inst)).stream()
                    .collect(Collectors.joining(NL + TAB, TAB, NL));
            bodyCode.append(instCode);
        }

        int limitStackValue = this.maxStackSize;
        code.append(TAB).append(".limit stack ").append(limitStackValue).append(NL);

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
            if (method.getVarTable().get("this") == null) {
                limitLocals++;
            }
        }

        code.append(TAB).append(".limit locals ").append(limitLocals).append(NL);

        code.append(bodyCode);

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

        // store value in the stack in destination
        var lhs = assign.getDest();

        if (!(lhs instanceof Operand operand)) {
            throw new NotImplementedException(lhs.getClass());
        }

        // get register
        var reg = currentMethod.getVarTable().get(operand.getName()).getVirtualReg();
        if(!operand.getChildren().isEmpty()){
            code.append(loader("a", reg)).append(NL);
            if(operand.getChildren().getFirst().getClass().toString().equals("class org.specs.comp.ollir.LiteralElement")){
                code.append(apply(operand.getChildren().getFirst()));
            }
            else{
                var ind = (Operand) operand.getChildren().getFirst();
                var reg2 = currentMethod.getVarTable().get(ind.getName()).getVirtualReg();
                code.append(loader("i", reg2)).append(NL);
            }
            code.append(apply(assign.getRhs()));
            code.append("iastore"+NL);
            this.stackSize = this.stackSize-3;
        }
        else{
            code.append(apply(assign.getRhs()));
            if(operand.getType().toString().endsWith("[]")){
                if (operand.getType().toString().equals("INT32[]")){
                    code.append(storer("a", reg)).append(NL);
                }
                if (operand.getType().toString().equals("BOOLEAN[]")){
                    code.append(storer("a", reg)).append(NL);
                }
            }
            else if (operand.getType().toString().equals("INT32") ||operand.getType().toString().equals("BOOLEAN")){
                code.append(storer("i", reg)).append(NL);
            }
            else if(!assign.getRhs().toString().contains(" NEW ")) {
                code.append(storer("a", reg)).append(NL);
            }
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
        var reg = descriptor.getVirtualReg();

        if (operand.getType().toString().endsWith("[]")) {
            if (operand.getType().toString().equals("INT32[]")) {
                return loader("a", reg) + NL;
            } else if (operand.getType().toString().equals("BOOLEAN[]")) {
                return loader("a", reg) + NL;
            }
        } else if (operand.getType().toString().equals("INT32") || operand.getType().toString().equals("BOOLEAN")) {
            return loader("i", reg) + NL;
        } else {
            return loader("a", reg) + NL;
        }

        return "";
    }

    private String generateBinaryOp(BinaryOpInstruction binaryOp) {

        var code = new StringBuilder();
        code.append(generators.apply(binaryOp.getLeftOperand()));
        code.append(generators.apply(binaryOp.getRightOperand()));
        this.stackSize = this.stackSize-1;
        switch (binaryOp.getOperation().getOpType()){
            case ADD :
                code.append("iadd").append(NL);
                break;
            case SUB :
                code.append("isub").append(NL);
                break;
            case MUL :
                code.append("imul").append(NL);
                break;
            case DIV :
                code.append("idiv").append(NL);
                break;
            case OR :
                code.append("ior").append(NL);
                break;
            case ANDB:
                code.append("iand").append(NL);
                break;
            case LTH:
                this.binaryOpS = "iflt";
                break;
            case LTE:
                this.binaryOpS = "ifle";
                break;
            case GTE:
                this.binaryOpS = "ifge";
                break;
            case GTH:
                this.binaryOpS = "ifeq";
                break;

            default:
                throw new NotImplementedException(binaryOp.getOperation().getOpType());
        }
        return code.toString();
    }


    private String generateNew(NewInstruction newInst) {
        var code = new StringBuilder();

        Type returnType = newInst.getReturnType();

        if (returnType instanceof ArrayType) {
            ArrayType arrayType = (ArrayType) returnType;

            if (newInst.getOperands() != null && !newInst.getOperands().isEmpty()) {
                code.append(apply(newInst.getOperands().getFirst()));
            } else {
                code.append("iconst_1").append(NL);
            }

            String elementTypeDescriptor = JasminUtils.convertOllirToJasminType(arrayType.getElementType().toString());
            if (elementTypeDescriptor.equals("I")) {
                code.append("newarray int").append(NL);
            } else if (elementTypeDescriptor.equals("Z")) {
                code.append("newarray boolean").append(NL);
            } else {
                code.append("anewarray ").append(elementTypeDescriptor, 1, elementTypeDescriptor.length() - 1).append(NL);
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

    private String generateSingleOpCond(SingleOpCondInstruction cond) {
        var answer = new StringBuilder();
        if(cond.getCondition().getInstType().toString().equals("NOPER")){
            var operands = cond.getOperands();
            for(var op : operands){
                if(op.getClass().toString().equals("class org.specs.comp.ollir.LiteralElement")){
                    answer.append(generators.apply(op));
                }
                else{
                    var ops = (Operand) op;
                    var reg = currentMethod.getVarTable().get(ops.getName()).getVirtualReg();
                    answer.append(loader("i", reg)).append(NL);
                }
            }

            answer.append(Objects.requireNonNullElse(this.binaryOpS, "ifne"));
            this.binaryOpS = null;
            stackSize = stackSize-1;

        }
        answer.append(SPACE).append(cond.getLabel()).append(NL);
        this.labels.add(cond.getLabel());
        return answer.toString();
    }


    private String generateGoto(GotoInstruction gotoInst) {
        var code = new StringBuilder();

        code.append("goto ").append(gotoInst.getLabel()).append(NL);
        this.labels.add(gotoInst.getLabel());

        return code.toString();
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

        var operands = invokeSpecial.getOperands();

        var className = ((Operand) operands.get(0)).getName();
        var methodName = ((LiteralElement) operands.get(1)).getLiteral().replace("\"", "");

        for (int i = 2; i < operands.size(); i++) {
            code.append(apply(operands.get(i)));
        }

        code.append("invokespecial ").append(className).append("/").append(methodName).append("(");

        var params = operands.stream()
                .skip(2)
                .map(param -> JasminUtils.convertOllirToJasminType(param.getType().toString()))
                .collect(Collectors.joining("", "", ""));

        code.append(params).append(")");

        var returnType = JasminUtils.convertOllirToJasminType(invokeSpecial.getReturnType().toString());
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

    private String generateOpCond(OpCondInstruction opCond) {
        var code = new StringBuilder();

        for (Element op : opCond.getOperands()) {
            if (op instanceof LiteralElement) {
                code.append(apply(op));
            } else {
                Operand v = (Operand) op;
                int r = currentMethod.getVarTable().get(v.getName()).getVirtualReg();
                code.append(loader("i", r)).append(NL);
            }
        }

        if (binaryOpS != null) {
            code.append("isub").append(NL);
            code.append(binaryOpS);
        } else {
            code.append("ifne");
        }

        code.append(" ").append(opCond.getLabel()).append(NL);
        labels.add(opCond.getLabel());

        stackSize -= 1;
        binaryOpS = null;

        return code.toString();
    }

    private String generateCondBranch(CondBranchInstruction condBranch) {
        String cond = condBranch.getCondition().toString();
        cond = cond.replace("Inst: BINARYOPER ", "");
        var answer = new StringBuilder();
        var operands = condBranch.getOperands();
        for (var op : operands) {
            if (op instanceof LiteralElement) {
                cond = cond.replace(op.toString(), "");
                answer.append(generators.apply(op));
            } else {
                var operand = (Operand) op;
                cond = cond.replace(operand.toString(), "");
                var reg = currentMethod.getVarTable().get(operand.getName()).getVirtualReg();
                answer.append(loader("i", reg)).append(NL);
            }
        }
        String condition = cond.replace(" ", "");

        this.labels.add(condBranch.getLabel());
        stackSize -= 2;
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
        answer.append(condBranch.getLabel()).append(NL);
        return answer.toString();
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
