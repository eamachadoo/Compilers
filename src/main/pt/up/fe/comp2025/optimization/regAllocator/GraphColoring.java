package pt.up.fe.comp2025.optimization.regAllocator;

import org.specs.comp.ollir.Method;
import org.specs.comp.ollir.Descriptor;
import org.specs.comp.ollir.Operand;

import java.util.*;

public class GraphColoring {

    public static void applyColoring(Method method, InterferenceGraph ig, int maxRegisters) {
        Map<String, Set<String>> graph = ig.getGraph();
        Map<String, Integer> coloring = new HashMap<>();

        // Extract list of parameters
        Set<String> params = new HashSet<>();
        method.getParams().forEach(param -> {
            if (param instanceof Operand operand) {
                params.add(operand.getName());
            }
        });


        System.out.println("[COLORING] Starting graph coloring...");
        System.out.println("  Interference Graph: " + graph);
        System.out.println("  Max registers: " + maxRegisters);

        List<String> vars = new ArrayList<>(graph.keySet());
        vars.sort((a, b) -> graph.get(b).size() - graph.get(a).size());

        System.out.println("[DEBUG] Vars in graph before coloring: " + vars);

        for (String var : vars) {
            // Skip 'this' and method parameters — they already have register assignments
            if (var.equals("this") || params.contains(var)) {
                System.out.println("  [SKIP] Skipping var: " + var);
                continue;
            }

            System.out.println("  [COLORING] Assigning color to var: " + var);
            Set<Integer> neighborColors = new HashSet<>();
            for (String neighbor : graph.get(var)) {
                if (coloring.containsKey(neighbor)) {
                    neighborColors.add(coloring.get(neighbor));
                }
            }

            boolean assigned = false;
            for (int reg = 0; reg < maxRegisters; reg++) {
                if (!neighborColors.contains(reg)) {
                    coloring.put(var, reg);
                    System.out.println("    Assigned reg " + reg + " to " + var);
                    assigned = true;
                    break;
                }
            }

            if (!assigned) {
                throw new RuntimeException("[REGALLOC] Unable to assign register for variable '" + var + "' with " + maxRegisters + " registers.");
            }
        }

        // Apply coloring to descriptors (only variables that were colored)
        for (Map.Entry<String, Integer> entry : coloring.entrySet()) {
            String varName = entry.getKey();
            int reg = entry.getValue();

            Descriptor descriptor = method.getVarTable().get(varName);
            if (descriptor != null) {
                descriptor.setVirtualReg(reg);
            }
        }

        System.out.println("[COLORING] Coloring complete.");
    }
}
