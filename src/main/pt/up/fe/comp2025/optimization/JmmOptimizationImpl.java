package pt.up.fe.comp2025.optimization;

import org.specs.comp.ollir.Descriptor;
import org.specs.comp.ollir.Method;
import pt.up.fe.comp.jmm.analysis.JmmSemanticsResult;
import pt.up.fe.comp.jmm.ollir.JmmOptimization;
import pt.up.fe.comp.jmm.ollir.OllirResult;
import pt.up.fe.comp2025.optimization.regAllocator.GraphColoring;
import pt.up.fe.comp2025.optimization.regAllocator.InterferenceGraph;
import pt.up.fe.comp2025.optimization.regAllocator.LiveAnalysis;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class JmmOptimizationImpl implements JmmOptimization {

    @Override
    public OllirResult toOllir(JmmSemanticsResult semanticsResult) {

        // Create visitor that will generate the OLLIR code
        var visitor = new OllirGeneratorVisitor(semanticsResult.getSymbolTable());

        // Visit the AST and obtain OLLIR code
        var ollirCode = visitor.visit(semanticsResult.getRootNode());

        //System.out.println("\nOLLIR:\n\n" + ollirCode);

        return new OllirResult(semanticsResult, ollirCode, Collections.emptyList());
    }

    @Override
    public JmmSemanticsResult optimize(JmmSemanticsResult semanticsResult) {
        var root = semanticsResult.getRootNode();

        // First propagate
        var propagationVisitor = new ConstantPropagationVisitor();
        propagationVisitor.visit(root, new HashMap<>());

        // Then fold constants
        var foldingVisitor = new ConstantFoldingVisitor();
        foldingVisitor.visit(root);

        System.out.println(semanticsResult.getRootNode().toTree());
        return semanticsResult;
    }

    @Override
    public OllirResult optimize(OllirResult ollirResult) {
        System.out.println("[DEBUG] optimize(OllirResult) called");

        Map<String, String> config = ollirResult.getConfig();
        String regAllocStr = config.get("register");
        System.out.println("[DEBUG] Register config: " + regAllocStr);


        if (regAllocStr != null) {
            int maxRegisters = Integer.parseInt(regAllocStr);

            System.out.println("[REGALLOC] Starting register allocation with max " + maxRegisters + " registers");

            for (Method method : ollirResult.getOllirClass().getMethods()) {
                if (method.isConstructMethod()) continue;

                System.out.println("[REGALLOC] Processing method: " + method.getMethodName());

                LiveAnalysis liveness = new LiveAnalysis(method);
                System.out.println("[REGALLOC] Liveness Analysis complete for method: " + method.getMethodName());

                InterferenceGraph ig = InterferenceGraph.build(method, liveness);
                System.out.println("[REGALLOC] Interference Graph:\n" + ig);

                GraphColoring.applyColoring(method, ig, maxRegisters);
                System.out.println("[REGALLOC] Coloring applied for method: " + method.getMethodName());
            }

            System.out.println("[REGALLOC] Finished register allocation");
        }

        return ollirResult;
    }

}
