package pt.up.fe.comp2025.optimization.regAllocator;

import org.specs.comp.ollir.*;
import org.specs.comp.ollir.inst.*;

import java.util.*;

public class LiveAnalysis {
    private final Method method;
    private final List<Instruction> instructions;
    private final Map<Instruction, Set<String>> in;
    private final Map<Instruction, Set<String>> out;
    private final Map<Instruction, Set<String>> use;
    private final Map<Instruction, Set<String>> def;

    public LiveAnalysis(Method method) {
        this.method = method;
        this.instructions = method.getInstructions();
        this.in = new HashMap<>();
        this.out = new HashMap<>();
        this.use = new HashMap<>();
        this.def = new HashMap<>();
        analyze();
    }

    private void analyze() {
        for (Instruction inst : instructions) {
            in.put(inst, new HashSet<>());
            out.put(inst, new HashSet<>());
            use.put(inst, computeUse(inst));
            def.put(inst, computeDef(inst));
        }

        boolean changed;
        do {
            changed = false;
            for (int i = instructions.size() - 1; i >= 0; i--) {
                Instruction inst = instructions.get(i);
                Set<String> inOld = new HashSet<>(in.get(inst));
                Set<String> outOld = new HashSet<>(out.get(inst));

                // out[n] = U in[s] for all successors s of n
                Set<String> newOut = new HashSet<>();
                for (Instruction succ : getSuccessors(i)) {
                    newOut.addAll(in.get(succ));
                }
                out.put(inst, newOut);

                // in[n] = use[n] U (out[n] - def[n])
                Set<String> newIn = new HashSet<>(use.get(inst));
                Set<String> outMinusDef = new HashSet<>(out.get(inst));
                outMinusDef.removeAll(def.get(inst));
                newIn.addAll(outMinusDef);
                in.put(inst, newIn);

                if (!inOld.equals(newIn) || !outOld.equals(newOut)) {
                    changed = true;
                }
            }
        } while (changed);
    }

    private Set<String> computeUse(Instruction inst) {
        Set<String> vars = new HashSet<>();
        if (inst instanceof AssignInstruction assign) {
            vars.addAll(getVarsFromInstruction(assign.getRhs()));
        } else if (inst instanceof BinaryOpInstruction binOp) {
            vars.addAll(getVarsFromElement(binOp.getLeftOperand()));
            vars.addAll(getVarsFromElement(binOp.getRightOperand()));
        } else if (inst instanceof UnaryOpInstruction unaryOp) {
            vars.addAll(getVarsFromElement(unaryOp.getOperand()));
        } else if (inst instanceof CallInstruction call) {
            call.getArguments().forEach(arg -> vars.addAll(getVarsFromElement(arg)));
        } else if (inst instanceof ReturnInstruction ret) {
            ret.getOperand().ifPresent(op -> vars.addAll(getVarsFromElement(op)));
        }
        return vars;
    }


    public static Set<String> computeDef(Instruction inst) {
        Set<String> vars = new HashSet<>();
        if (inst instanceof AssignInstruction assign && assign.getDest() instanceof Operand op) {
            vars.add(op.getName());
        }
        return vars;
    }

    private Set<Instruction> getSuccessors(int index) {
        Set<Instruction> successors = new HashSet<>();
        Instruction current = instructions.get(index);

        if (current instanceof GotoInstruction) {
            // OLLIR's getLabel method does not exist; use placeholder
            // successors.add(getInstructionByLabel(((GotoInstruction) current).getLabel()));
        } else if (current instanceof CondBranchInstruction) {
            // successors.add(getInstructionByLabel(((CondBranchInstruction) current).getLabel()));
        }

        if (index + 1 < instructions.size()) {
            successors.add(instructions.get(index + 1));
        }
        return successors;
    }

    private Set<String> getVarsFromElement(Element element) {
        Set<String> vars = new HashSet<>();
        if (element instanceof Operand op && op.getName() != null && !op.getName().equals("this")) {
            vars.add(op.getName());
        }
        return vars;
    }

    private Set<String> getVarsFromInstruction(Instruction instr) {
        Set<String> vars = new HashSet<>();
        if (instr instanceof BinaryOpInstruction binOp) {
            vars.addAll(getVarsFromElement(binOp.getLeftOperand()));
            vars.addAll(getVarsFromElement(binOp.getRightOperand()));
        } else if (instr instanceof UnaryOpInstruction unaryOp) {
            vars.addAll(getVarsFromElement(unaryOp.getOperand()));
        } else if (instr instanceof CallInstruction call) {
            for (Element arg : call.getArguments()) {
                vars.addAll(getVarsFromElement(arg));
            }
        }else if (instr instanceof GetFieldInstruction getField) {
            vars.addAll(getVarsFromElement(getField.getOperands().getFirst()));
        }
        else if (instr instanceof ReturnInstruction ret) {
            ret.getOperand().ifPresent(op -> vars.addAll(getVarsFromElement(op)));
        } else if (instr instanceof AssignInstruction assign) {
            vars.addAll(getVarsFromInstruction(assign.getRhs()));
        }
        return vars;
    }



    public Map<Instruction, Set<String>> getIn() {
        return in;
    }

    public Set<String> getOut(Instruction inst) {
        return out.getOrDefault(inst, Collections.emptySet());
    }
}
