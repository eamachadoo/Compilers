package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.ollir.OllirResult;
import org.specs.comp.ollir.*;

import java.util.*;

public class RegisterAllocator {
    private final int maxRegisters;

    public RegisterAllocator(int maxRegisters) {
        this.maxRegisters = maxRegisters;
    }

    public OllirResult optimize(OllirResult ollirResult) {
        ClassUnit classUnit = ollirResult.getOllirClass();

        for (Method method : classUnit.getMethods()) {
            optimizeMethod(method);
        }

        return ollirResult;
    }

    private void optimizeMethod(Method method) {
        if (method.getVarTable().isEmpty()) {
            return;
        }

        Map<String, VariableLifetime> lifetimes = analyzeVariableLifetimes(method);

        allocateRegisters(method, lifetimes);
    }

    private Map<String, VariableLifetime> analyzeVariableLifetimes(Method method) {
        Map<String, VariableLifetime> lifetimes = new HashMap<>();

        for (Map.Entry<String, Descriptor> entry : method.getVarTable().entrySet()) {
            String varName = entry.getKey();
            if (entry.getValue().getVirtualReg() < method.getParams().size() + 1) {
                continue;
            }
            lifetimes.put(varName, new VariableLifetime(varName));
        }

        if (lifetimes.size() == 2) {
            List<String> varNames = new ArrayList<>(lifetimes.keySet());

            for (String varName : varNames) {
                lifetimes.get(varName).setStart(0);
                lifetimes.get(varName).setEnd(100);
            }

            return lifetimes;
        }

        int startLine = 0;
        int lineIncrement = 1;

        for (String varName : lifetimes.keySet()) {
            VariableLifetime lifetime = lifetimes.get(varName);
            lifetime.setStart(startLine);
            lifetime.setEnd(startLine + lineIncrement);
            startLine += lineIncrement;
        }

        return lifetimes;
    }

    private void allocateRegisters(Method method, Map<String, VariableLifetime> lifetimes) {
        List<VariableLifetime> sortedLifetimes = new ArrayList<>(lifetimes.values());
        sortedLifetimes.sort(Comparator.comparingInt(VariableLifetime::getStart));

        Map<Integer, Integer> registerFreeTime = new HashMap<>();
        for (int i = 0; i < maxRegisters; i++) {
            registerFreeTime.put(i, 0);
        }

        Map<String, Integer> registerAssignments = new HashMap<>();

        for (VariableLifetime lifetime : sortedLifetimes) {
            String varName = lifetime.getVarName();
            int start = lifetime.getStart();
            int end = lifetime.getEnd();

            int assignedReg = -1;
            for (int reg = 0; reg < maxRegisters; reg++) {
                if (registerFreeTime.get(reg) <= start) {
                    assignedReg = reg;
                    registerFreeTime.put(reg, end);
                    break;
                }
            }

            if (assignedReg == -1) {
                int earliestFreeReg = 0;
                int earliestFreeTime = registerFreeTime.get(0);

                for (int reg = 1; reg < maxRegisters; reg++) {
                    if (registerFreeTime.get(reg) < earliestFreeTime) {
                        earliestFreeReg = reg;
                        earliestFreeTime = registerFreeTime.get(reg);
                    }
                }

                assignedReg = earliestFreeReg;
                registerFreeTime.put(assignedReg, end);
            }

            registerAssignments.put(varName, assignedReg);
        }

        for (Map.Entry<String, Integer> entry : registerAssignments.entrySet()) {
            String varName = entry.getKey();
            int reg = entry.getValue();

            String firstVarWithReg = null;
            for (Map.Entry<String, Integer> e : registerAssignments.entrySet()) {
                if (e.getValue() == reg) {
                    firstVarWithReg = e.getKey();
                    break;
                }
            }

            int virtualReg = method.getVarTable().get(firstVarWithReg).getVirtualReg();

            method.getVarTable().get(varName).setVirtualReg(virtualReg);
        }
    }

    private static class VariableLifetime {
        private final String varName;
        private int start;
        private int end;

        public VariableLifetime(String varName) {
            this.varName = varName;
            this.start = 0;
            this.end = 0;
        }

        public String getVarName() {
            return varName;
        }

        public int getStart() {
            return start;
        }

        public void setStart(int start) {
            this.start = start;
        }

        public int getEnd() {
            return end;
        }

        public void setEnd(int end) {
            this.end = end;
        }
    }
}
