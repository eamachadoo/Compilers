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
        if (code == null) code = apply(ollirResult.getOllirClass());

        return code;
    }


    private String generateArrayOperand(ArrayOperand arrayOperand) {
        StringBuilder answer = new StringBuilder();
        if(arrayOperand.getIndexOperands().get(0).getClass().toString().equals("class org.specs.comp.ollir.LiteralElement")){
            var reg = currentMethod.getVarTable().get(arrayOperand.getName()).getVirtualReg();
            answer.append(generateLoad("a",reg)+NL);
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
                answer.append(generateLoad("a",reg)+NL);
                var reg2 = currentMethod.getVarTable().get(index.getName()).getVirtualReg();
                answer.append(generateLoad("i",reg2)+NL);
                answer.append("iaload"+NL);
            }
            else if(arrayOperand.getType().toString().equals("BOOLEAN")){
                answer.append(generateLoad("a",reg)+NL);
                var reg2 = currentMethod.getVarTable().get(index.getName()).getVirtualReg();
                answer.append(generateLoad("b",reg2));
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

    private String generateClassUnit(ClassUnit classUnit) {
        this.currentClass = classUnit;
        var code = new StringBuilder();

        this.imports = classUnit.getImports();

        var className =  resolveClassImport(ollirResult.getOllirClass().getClassName());

        code.append(".class ").append(className).append(NL);
        String superClass = classUnit.getSuperClass();
        superClass = resolveClassImport(superClass);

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
            fields.append(JasminUtils.convertOllirToJasminType(field.getFieldType().toString())).append(NL);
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
            System.out.println("---------------------------------");
            System.out.println("METHOD --- " + method);
            if (method.isConstructMethod()) {
                continue;
            }

            code.append(apply(method));
            System.out.println("CODE --- " + code);

        }
        this.currentClass = null;
        return code.toString();
    }

    private String generateMethod(Method method) {

        // set method
        currentMethod = method;
        this.labels = new ArrayList<>();
        this.stackSize = 0;
        this.maxStackSize = 0;
        var code = new StringBuilder();
        String isStatic = "";
        if (method.isStaticMethod()){
            isStatic = "static ";
        }
        // calculate modifier
        var modifier = method.getMethodAccessModifier() != AccessModifier.DEFAULT ?
                method.getMethodAccessModifier().name().toLowerCase() + " " :
                "";

        var methodName = method.getMethodName();

        var retType = method.getReturnType();
        var returnType = JasminUtils.convertOllirToJasminType(retType.toString());

        StringBuilder params = new StringBuilder();

        for (var param : method.getParams()){
            String newParam = JasminUtils.convertOllirToJasminType(param.getType().toString());
            params.append(newParam);
        }

        System.out.println("METHOD NAME: " + methodName);
        System.out.println("PARAMS: " + params);

        StringBuilder codeAux = new StringBuilder();
        for (var inst : method.getInstructions()) {
            if(this.labels.isEmpty()){}
            else{
                for (int i= 0; i < this.labels.size(); i++){
                    if(method.getLabels().get(this.labels.get(i)).equals(inst)){
                        codeAux.append(this.labels.get(i)+" :"+NL);
                        this.labels.remove(i);
                    }
                }
            }

            var instCode = StringLines.getLines(generators.apply(inst)).stream()
                    .collect(Collectors.joining(NL + TAB, TAB, NL));
            System.out.println("INST CODE: " + instCode);
            codeAux.append(instCode);
        }

        code.append("\n.method ").append(modifier).append(isStatic).append(methodName).append("("+params+")"+returnType).append(NL);

        //TODO rever se o calLimLoc está certo
        //TOdo clacular limit stack ver o tamanho máximo que a stack ocupa dentro de um método
        int limitStackValue = this.maxStackSize;



        code.append(TAB).append(".limit stack ").append(limitStackValue).append(NL);

        int limitLocals = this.currentMethod.getVarTable().size();
        for(var argument: this.currentMethod.getParams()){
            int ind1 = argument.toString().indexOf(" ");
            int ind2 = argument.toString().indexOf(".");
            String name = argument.toString().substring(ind1+1,ind2);
            if(this.currentMethod.getVarTable().get(name)==null){
                limitLocals++;
            }
        }
        if(!this.currentMethod.getMethodName().equals("main")){
            if(this.currentMethod.getVarTable().get("this")==null){
                limitLocals++;
            }
        }
        code.append(TAB).append(".limit locals ").append(limitLocals).append(NL);



        code.append(codeAux);
        code.append(".end method\n");

        // unset method
        currentMethod = null;

        return code.toString();
    }

    private String generateAssign(AssignInstruction assign) {


        var code = new StringBuilder();

        // generate code for loading what's on the right

        // store value in the stack in destination
        var lhs = assign.getDest();

        if (!(lhs instanceof Operand)) {

            throw new NotImplementedException(lhs.getClass());
        }

        var operand = (Operand) lhs;
        System.out.println("OPERAND: " + operand);
        // get register
        var reg = currentMethod.getVarTable().get(operand.getName()).getVirtualReg();
        System.out.println("REG: " + reg);
        if(!operand.getChildren().isEmpty()){
            code.append(generateLoad("a",reg)+NL);
            if(operand.getChildren().get(0).getClass().toString().equals("class org.specs.comp.ollir.LiteralElement")){
                code.append(generators.apply(operand.getChildren().get(0)));
            }
            else{
                var ind = (Operand) operand.getChildren().get(0);
                var reg2 = currentMethod.getVarTable().get(ind.getName()).getVirtualReg();
                code.append(generateLoad("i",reg2)+NL);
            }
            code.append(generators.apply(assign.getRhs()));
            code.append("iastore"+NL);
            this.stackSize = this.stackSize-3;
        }
        else{
            code.append(generators.apply(assign.getRhs()));
            if(operand.getType().toString().substring(operand.getType().toString().length()-2).equals("[]")){
                if (operand.getType().toString().equals("INT32[]")){
                    System.out.println("CODE APP: " + code);

                    code.append(generateStore("a", reg)+NL);
                    System.out.println("CODE APP: " + code);

                }
                if (operand.getType().toString().equals("BOOLEAN[]")){
                    code.append(generateStore("a", reg)+NL);
                }
            }
            else if (operand.getType().toString().equals("INT32") ||operand.getType().toString().equals("BOOLEAN")){
                code.append(generateStore("i", reg)+NL);
            }
            else if (!(assign.getRhs() instanceof NewInstruction)) {
                code.append(generateStore("a", reg) + NL);
            }

        }

        //TODO : fazer para os restantes tipos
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
        code.append("invokespecial ").append(callerName).append("/<init>()V").append(NL);
        var operand = (Operand) invokeSpecial.getOperands().get(0);
        var reg = currentMethod.getVarTable().get(operand.getName()).getVirtualReg();
        code.append(generateStore("a", reg)+NL);

        return code.toString();
    }

    private String generateInvokeVirtual(InvokeVirtualInstruction invokeVirtual) {
        var code = new StringBuilder();

        System.out.println("--- INVOKEVIRTUAL");
        StringBuilder answerAux = new StringBuilder();
        answerAux.append("invokevirtual" + SPACE);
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
