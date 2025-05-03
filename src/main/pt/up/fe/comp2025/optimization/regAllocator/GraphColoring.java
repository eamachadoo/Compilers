package pt.up.fe.comp2025.optimization.regAllocator;

import org.specs.comp.ollir.Method;
import org.specs.comp.ollir.Descriptor;

import java.util.*;

public class GraphColoring {

    public static void applyColoring(Method method, InterferenceGraph ig, int maxRegisters) {
        Map<String, Set<String>> graph = ig.getGraph();
        Map<String, Integer> coloring = new HashMap<>();

        // Sort variables by degree (number of interferences) in descending order
        List<String> vars = new ArrayList<>(graph.keySet());
        vars.sort((a, b) -> graph.get(b).size() - graph.get(a).size());

        System.out.println("[COLORING] Starting graph coloring...");
        System.out.println("  Interference Graph: " + graph);
        System.out.println("  Max registers: " + maxRegisters);

        // First pass: assign registers greedily
        for (String var : vars) {
            System.out.println("  [COLORING] Assigning color to var: " + var);
            Set<Integer> neighborColors = new HashSet<>();
            for (String neighbor : graph.get(var)) {
                if (coloring.containsKey(neighbor)) {
                    neighborColors.add(coloring.get(neighbor));
                }
            }

            // Find first available register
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
                // Could not assign register without conflict
                throw new RuntimeException("[REGALLOC] Unable to assign register for variable '" + var + "' with " + maxRegisters + " registers.");
            }
        }

        // Apply coloring to the method's varTable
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
