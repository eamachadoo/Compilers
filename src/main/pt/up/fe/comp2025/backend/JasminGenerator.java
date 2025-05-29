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

    int maxByte = java.lang.Byte.MAX_VALUE;

    int maxShort = java.lang.Short.MAX_VALUE;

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
        var code = new StringBuilder();

        this.imports = classUnit.getImports();

        var className =  classImport(ollirResult.getOllirClass().getClassName());

        code.append(".class ").append(className).append(NL);
        String superClass = classUnit.getSuperClass();
        superClass = classImport(superClass);

        if (superClass == null || superClass.equals("Object")){
            superClass = "java/lang/Object";
            code.append(".super ").append(superClass).append(NL).append(NL);
        }else{
            code.append(".super ").append(superClass).append(NL).append(NL);
        }

        StringBuilder fields = new StringBuilder();
        for (var field : classUnit.getFields()){
            fields.append(".field public ");
            fields.append(field.getFieldName()).append(SPACE);
            fields.append(JasminUtils.convertOllirToJasminType(field.getFieldType().toString())).append(NL);
        }

        code.append(fields).append(NL);

        String defaultConstructor =
                ";default constructor" + NL +
                        ".method" + SPACE +
                        "public <init>()V" + NL +
                        TAB + SPACE + "aload_0" + NL;

        defaultConstructor += TAB + " invokespecial " + superClass + "/<init>()V" + NL;
        defaultConstructor +=
                """
                    return
                .end method
                """
        ;
        code.append(defaultConstructor);

        for (var method : ollirResult.getOllirClass().getMethods()) {
            if (method.isConstructMethod()) {
                continue;
            }
            code.append(generators.apply(method));


        }
        this.currentClass = null;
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

        switch (binaryOp.getOperation().getOpType()) {
            case ADD:
                code.append("iadd").append(NL);
                break;
            case SUB:
                code.append("isub").append(NL);
                break;
            case MUL:
                code.append("imul").append(NL);
                break;
            case DIV:
                code.append("idiv").append(NL);
                break;
            case OR:
                code.append("ior").append(NL);
                break;
            case ANDB:
                code.append("iand").append(NL);
                break;
            case LTH:
            case LTE:
            case GTE:
            case GTH:
                this.binaryOpS = getComparisonOp(binaryOp.getOperation().getOpType());
                break;
            default:
                throw new NotImplementedException(binaryOp.getOperation().getOpType());
        }
        return code.toString();
    }

    private String getComparisonOp(OperationType opType) {
        switch (opType) {
            case LTH: return "if_icmplt";
            case LTE: return "if_icmple";
            case GTE: return "if_icmpge";
            case GTH: return "if_icmpgt";
            default: throw new NotImplementedException(opType);
        }
    }

    private String generateSingleOpCond(SingleOpCondInstruction cond) {
        var answer = new StringBuilder();
        if (cond.getCondition().getInstType().toString().equals("NOPER")) {
            var operands = cond.getOperands();
            for (var op : operands) {
                if (op.getClass().toString().equals("class org.specs.comp.ollir.LiteralElement")) {
                    answer.append(generators.apply(op));
                } else {
                    var ops = (Operand) op;
                    var reg = currentMethod.getVarTable().get(ops.getName()).getVirtualReg();
                    answer.append(loader("i", reg)).append(NL);
                }
            }

            if (this.binaryOpS != null) {
                answer.append(this.binaryOpS).append(" ");
                this.binaryOpS = null;
            } else {
                answer.append("ifne ");
            }
            stackSize = stackSize - 1;
        }
        answer.append(cond.getLabel()).append(NL);
        this.labels.add(cond.getLabel());
        return answer.toString();
    }


    private String generateGoto(GotoInstruction gotoInst) {
        var code = new StringBuilder();

        code.append("goto ").append(gotoInst.getLabel()).append(NL);
        this.labels.add(gotoInst.getLabel());

        return code.toString();
    }

    private String generateOpCond(OpCondInstruction opCond) {
        String fullCond = opCond.getCondition().toString();
        fullCond = fullCond.replace("Inst: BINARYOPER ","");
        StringBuilder answer = new StringBuilder();
        var operands = opCond.getOperands();
        for (var op : operands){
            if(op.getClass().toString().equals("class org.specs.comp.ollir.LiteralElement")){
                fullCond = fullCond.replace(op.toString(),"");
                answer.append(generators.apply(op));
            }
            else{
                var operand = (Operand) op;
                fullCond = fullCond.replace(operand.toString(),"");
                var reg = currentMethod.getVarTable().get(operand.getName()).getVirtualReg();
                answer.append(loader("i", reg)).append(NL);
            }
        }
        String condition = fullCond.replace(" ","");

        this.labels.add(opCond.getLabel());
        stackSize = stackSize-2;
        switch (condition){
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
        answer.append(opCond.getLabel()).append(NL);
        return answer.toString();
    }

    private String classImport(String className){
        if(className==null){
            return null;
        }
        if(className.equals("this")){
            return className;
        }
        for(var x : this.currentClass.getImports()){
            if(x.contains(".")) {
                var integer = x.lastIndexOf(".");
                var substring = x.substring(integer +1);
                if(substring.equals(className)) {
                    className = x;
                    className = className.replace(".", "/");
                }
            }
        }

        return className;
    }

    private String generateUnaryOp(UnaryOpInstruction unaryOp) {
        var answer = new StringBuilder();
        if(unaryOp.getOperand().getClass().toString().equals("class org.specs.comp.ollir.LiteralElement")){
            answer.append(generators.apply(unaryOp.getOperand()));
            answer.append("iconst_1"+NL);
        }
        else{
            var op = (Operand) unaryOp.getOperand();
            var reg = currentMethod.getVarTable().get(op.getName()).getVirtualReg();
            answer.append(loader("i",reg)+NL);
            answer.append("iconst_1"+NL);
        }
        this.stackSize = this.stackSize+1;
        if(this.stackSize>this.maxStackSize){
            this.maxStackSize=this.stackSize;
        }
        answer.append("ixor"+NL);
        this.stackSize = this.stackSize-1;
        return answer.toString();
    }

    private String generatePutField(PutFieldInstruction putFieldInstruction) {

        StringBuilder putCode = new StringBuilder();
        putCode.append("bipush ");
        putCode.append(JasminUtils.getInt(putFieldInstruction.getValue())+NL);
        putCode.append("putfield ");
        String fullClassName = classImport(JasminUtils.getFuncObj(putFieldInstruction.getOperands().getFirst().toString()));
        putCode.append(fullClassName + "/");
        putCode.append(putFieldInstruction.getField().getName() + SPACE + JasminUtils.convertOllirToJasminType(putFieldInstruction.getField().getType().toString())+NL);
        putCode.append("aload_0"+NL);
        this.stackSize++;
        if(this.stackSize>this.maxStackSize){
            this.maxStackSize=this.stackSize;
        }


        return putCode.toString();
    }

    private String generateGetField(GetFieldInstruction getFieldInstruction) {
        String putCode = "getfield" + SPACE +
                JasminUtils.getFuncObj(getFieldInstruction.getOperands().getFirst().toString()) + "/" +
                getFieldInstruction.getField().getName() + SPACE + JasminUtils.convertOllirToJasminType(getFieldInstruction.getField().getType().toString()) + NL;
        return putCode;
    }

    private String generateNew(CallInstruction callInstruction) {
        StringBuilder answer = new StringBuilder();
        // NEW invocation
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
                    answer.append(loader("i", reg)).append(NL);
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

        code.append(storer("a", reg)).append(NL);
        return code.toString();
    }

    private String generateInvokeVirtual(InvokeVirtualInstruction invokeVirtual) {
        var code = new StringBuilder();

        var caller = invokeVirtual.getCaller();
        if (caller instanceof Operand operand) {
            var reg = currentMethod.getVarTable().get(operand.getName()).getVirtualReg();
            code.append(loader("a", reg)).append(NL);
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
                        code.append(loader("i", reg)).append(NL);
                        break;
                    default:
                        code.append(loader("a", reg)).append(NL);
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
            code.append(loader("a", reg)).append(NL);
        } else if (caller instanceof LiteralElement) {
            code.append(generators.apply(caller));
        } else {
            throw new NotImplementedException("Unsupported caller type: " + caller.getClass().getName());
        }

        code.append("arraylength").append(NL);

        return code.toString();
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
