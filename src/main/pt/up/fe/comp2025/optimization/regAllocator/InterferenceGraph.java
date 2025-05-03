package pt.up.fe.comp2025.optimization.regAllocator;

import org.specs.comp.ollir.Method;
import org.specs.comp.ollir.inst.Instruction;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class InterferenceGraph {
    private final Map<String, Set<String>> graph = new HashMap<>();

    public static InterferenceGraph build(Method method, LiveAnalysis liveness) {
        InterferenceGraph ig = new InterferenceGraph();
        System.out.println("[INTERFERENCE] Building graph...");

        for (Instruction inst : method.getInstructions()) {
            Set<String> def = LiveAnalysis.computeDef(inst);
            Set<String> out = liveness.getOut(inst);

            System.out.println("  [INTERFERENCE] Inst: " + inst);
            System.out.println("    DEF: " + def + ", OUT: " + out);

            for (String d : def) {
                ig.addNode(d);
                for (String o : out) {
                    if (!d.equals(o)) {
                        ig.addNode(o);
                        ig.addEdge(d, o);
                        System.out.println("    EDGE: " + d + " -- " + o);
                    }
                }
            }
        }

        return ig;
    }

    public void addNode(String var) {
        graph.putIfAbsent(var, new HashSet<>());
    }

    public void addEdge(String var1, String var2) {
        if (var1.equals(var2)) return; // No self-loops
        graph.get(var1).add(var2);
        graph.get(var2).add(var1);
    }

    public Set<String> getNeighbors(String var) {
        return graph.getOrDefault(var, Set.of());
    }

    public Set<String> getNodes() {
        return graph.keySet();
    }

    public int getDegree(String var) {
        return getNeighbors(var).size();
    }

    public Map<String, Set<String>> getGraph() {
        return graph;
    }

    @Override
    public String toString() {
        return graph.toString();
    }
}

