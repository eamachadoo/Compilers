package pt.up.fe.comp2025.optimization.regAllocator;

import org.specs.comp.ollir.Method;
import org.specs.comp.ollir.Descriptor;

import java.util.*;

public class GraphColoring {

    public static void applyColoring(Method method, InterferenceGraph ig, int maxRegisters) {
        Map<String, Set<String>> graph = ig.getGraph();
        Map<String, Integer> coloring = new HashMap<>();

        List<String> vars = new ArrayList<>(graph.keySet());
        vars.sort((a, b) -> graph.get(b).size() - graph.get(a).size());

        System.out.println("[COLORING] Starting graph coloring...");
        System.out.println("  Interference Graph: " + graph);

        for (String var : vars) {
            System.out.println("  [COLORING] Assigning color to var: " + var);
            Set<Integer> neighborColors = new HashSet<>();
            for (String neighbor : graph.get(var)) {
                if (coloring.containsKey(neighbor)) {
                    neighborColors.add(coloring.get(neighbor));
                }
            }
            for (int reg = 0; reg < maxRegisters; reg++) {
                if (!neighborColors.contains(reg)) {
                    coloring.put(var, reg);
                    System.out.println("    Assigned reg " + reg + " to " + var);
                    break;
                }
            }
        }

        System.out.println("[COLORING] Final register mapping:");
        coloring.forEach((v, r) -> System.out.println("  " + v + " -> r" + r));

        for (Map.Entry<String, Integer> entry : coloring.entrySet()) {
            String varName = entry.getKey();
            int reg = entry.getValue();

            Descriptor descriptor = method.getVarTable().get(varName);
            if (descriptor != null) {
                descriptor.setVirtualReg(reg);
            }
        }
    }
}
