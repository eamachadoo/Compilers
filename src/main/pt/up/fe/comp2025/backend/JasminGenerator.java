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
        generators.put(CallInstruction.class, this::generateCall);
        generators.put(NewInstruction.class, this::generateNew);
        generators.put(InvokeSpecialInstruction.class, this::generateInvokeSpecial);
        generators.put(InvokeStaticInstruction.class, this::generateInvokeStatic);
        generators.put(InvokeVirtualInstruction.class, this::generateInvokeVirtual);
        //generators.put(ArrayLengthInstruction.class, this::generateArrayLength);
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

    private String generateInvokeVirtual(InvokeVirtualInstruction invokeVirtual) {
        var code = new StringBuilder();

        var operands = invokeVirtual.getOperands();

        var className = ((Operand) operands.get(0)).getName();
        var methodName = ((LiteralElement) operands.get(1)).getLiteral().replace("\"", "");

        for (int i = 2; i < operands.size(); i++) {
            code.append(apply(operands.get(i)));
        }

        code.append("invokevirtual ").append(className).append("/").append(methodName).append("(");

        var params = operands.stream()
                .skip(2)
                .map(param -> JasminUtils.convertOllirToJasminType(param.getType().toString()))
                .collect(Collectors.joining("", "", ""));

        code.append(params).append(")");

        var returnType = JasminUtils.convertOllirToJasminType(invokeVirtual.getReturnType().toString());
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


    private String generateCall(CallInstruction callInstruction) {
        var answer = new StringBuilder();
        var invoker = callInstruction.getInvocationKind().toUpperCase();

        if(invoker.equals("NEW")){
            var args = callInstruction.getOperands();
            if(callInstruction.getCaller().toString().equals("Operand: array.<no type>")){
                if(callInstruction.getOperands().get(1).getType().toString().equals("INT32")) {
                    for( var x : args){
                        if(x.equals(callInstruction.getCaller())){continue;}
                        if(x.getClass().toString().equals("class org.specs.comp.ollir.LiteralElement")){
                            answer.append(generators.apply(x));
                        }
                        else{
                            var op = (Operand) x;
                            var reg = currentMethod.getVarTable().get(op.getName()).getVirtualReg();
                            answer.append(loader("i", reg)).append(NL);
                        }
                    }
                    answer.append("newarray int"+NL);
                }
            }
        }
        else if(invoker.equals("arraylength")){

            var op = (Operand) callInstruction.getOperands().get(0);
            var reg = currentMethod.getVarTable().get(op.getName()).getVirtualReg();

            answer.append(loader("a", reg)).append(NL);
            answer.append("arraylength"+NL);
        }
        else {
            if (callInstruction.getInvocationKind().equals("invokespecial")){


                String caller = callInstruction.getCaller().toString();
                int index1 = caller.indexOf("(");
                int index2 = caller.indexOf(")");
                String callerName = caller.substring(index1 + 1, index2);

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
                answer.append("new ").append(callerName).append(NL);
                answer.append("dup"+NL);
                this.stackSize = this.stackSize+2;
                if(this.stackSize>this.maxStackSize){
                    this.maxStackSize=this.stackSize;
                }
                answer.append(callInstruction.getInvocationKind()).append(SPACE);
                answer.append(callerName);
                answer.append("/<init>()V" + NL);
                var operand = (Operand) callInstruction.getOperands().get(0);
                var reg = currentMethod.getVarTable().get(operand.getName()).getVirtualReg();
                answer.append(storer("a", reg)).append(NL);

            }
            if(callInstruction.getInvocationKind().equals("invokestatic")){


                var args = callInstruction.getArguments();

                for(var x : args){
                    if(x.getClass().toString().equals("class org.specs.comp.ollir.Operand")){
                        var operand = (Operand) x;
                        var reg = currentMethod.getVarTable().get(operand.getName()).getVirtualReg();
                        answer.append(loader("i", reg)).append(NL);
                    }
                    if(x.getClass().toString().equals("class org.specs.comp.ollir.LiteralElement")){
                        answer.append(generators.apply(x));
                    }
                }


                int ind1 = callInstruction.getMethodName().toString().indexOf('"');
                String argAux = callInstruction.getMethodName().toString().substring(ind1 + 1);
                int ind2 = argAux.indexOf('"');
                String function = argAux.substring(0, ind2);

                ind1 = callInstruction.getCaller().toString().indexOf(' ');
                String argAux2 = callInstruction.getCaller().toString().substring(ind1 + 1);
                ind2 = argAux2.indexOf('.');
                String functionClass = argAux2.substring(0, ind2);
                answer.append("invokestatic ");
                functionClass = functionClass+"/"+function;
                functionClass = classImport(functionClass);
                answer.append(functionClass).append("(");
                for(var x : args){
                    answer.append(JasminUtils.convertOllirToJasminType(x.getType().toString()));
                }
                answer.append(")").append(JasminUtils.convertOllirToJasminType(callInstruction.getReturnType().toString())).append(NL);

            }
            if(callInstruction.getInvocationKind().toString().equals("invokevirtual")){
                var answerAux = new StringBuilder();
                answerAux.append(callInstruction.getInvocationKind()).append(SPACE);
                String caller = callInstruction.getCaller().toString();
                int indx1 = caller.indexOf(" ");
                int indx2 = caller.indexOf(".");
                String callerName = caller.substring(indx1+1, indx2);
                var reg = currentMethod.getVarTable().get(callerName).getVirtualReg();
                answer.append(loader("a", reg)).append(NL);
                var args = callInstruction.getArguments();
                for (var arg : args){
                    if(arg.getClass().toString().equals("class org.specs.comp.ollir.LiteralElement")){
                        answer.append(generators.apply(arg));
                    }
                    else {
                        var op = (Operand) arg;
                        reg = currentMethod.getVarTable().get(op.getName()).getVirtualReg();
                        switch (op.getType().toString()) {
                            case "INT32", "BOOLEAN":
                                answer.append(loader("i", reg)).append(NL);
                                break;
                            case "INT32[]":
                                answer.append(loader("a", reg)).append(NL);
                                break;
                            default:
                                throw new NotImplementedException(op.getType().toString());
                        }
                    }
                }

                indx1 = caller.indexOf("(");
                indx2 = caller.indexOf(")");
                String callerType = caller.substring(indx1+1,indx2);
                answer.append("invokevirtual "+callerType+"/");
                String function = callInstruction.getMethodName().toString();
                indx1 = function.indexOf(" ");
                function = function.substring(indx1+2);
                indx1 = function.indexOf('"');
                function = function.substring(0,indx1);
                answer.append(function+"(");
                for (var arg : args){
                    answer.append(JasminUtils.convertOllirToJasminType(arg.getType().toString()));
                }
                answer.append(")");
                answer.append(JasminUtils.convertOllirToJasminType(callInstruction.getReturnType().toString())+NL);
                this.stackSize = this.stackSize - args.size();
                if (callInstruction.getMethodName().getType().toString().equals("STRING")) {
                } else {
                    answer.append("/<init>()V" + NL);
                    answer.append("pop" + NL);
                }
            }
        }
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


    private String generateArrayOperand(ArrayOperand arrayOperand) {
        StringBuilder answer = new StringBuilder();
        if(arrayOperand.getIndexOperands().get(0).getClass().toString().equals("class org.specs.comp.ollir.LiteralElement")){
            var reg = currentMethod.getVarTable().get(arrayOperand.getName()).getVirtualReg();
            answer.append(loader("a",reg)+NL);
            answer.append(generators.apply(arrayOperand.getIndexOperands().get(0)));
            if(arrayOperand.getType().toString().equals("INT32")){
                answer.append("iaload"+NL);
            }
            if(arrayOperand.getType().toString().equals("BOOLEAN")){
                answer.append("baload"+NL);
            }
        }
        else{
            var index = (Operand) arrayOperand.getIndexOperands().get(0);
            var reg = currentMethod.getVarTable().get(arrayOperand.getName()).getVirtualReg();
            if(arrayOperand.getType().toString().equals("INT32")){
                answer.append(loader("a",reg)+NL);
                var reg2 = currentMethod.getVarTable().get(index.getName()).getVirtualReg();
                answer.append(loader("i",reg2)+NL);
                answer.append("iaload"+NL);
            }
            else if(arrayOperand.getType().toString().equals("BOOLEAN")){
                answer.append(loader("a",reg)+NL);
                var reg2 = currentMethod.getVarTable().get(index.getName()).getVirtualReg();
                answer.append(loader("b",reg2));
                answer.append("baload"+NL);
            }
        }
        this.stackSize = this.stackSize+2;
        if(this.stackSize>this.maxStackSize){
            this.maxStackSize=this.stackSize;
        }
        this.stackSize = this.stackSize-1;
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
