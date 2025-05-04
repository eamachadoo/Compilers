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
        Map<String, String> config = ollirResult.getConfig();
        String regAllocStr = config.get("register");
        System.out.println("[DEBUG] Register config: " + regAllocStr);

        if (regAllocStr != null) {
            int maxRegisters = Integer.parseInt(regAllocStr);


            for (Method method : ollirResult.getOllirClass().getMethods()) {
                if (method.isConstructMethod()) continue;


                LiveAnalysis liveness = new LiveAnalysis(method);

                InterferenceGraph ig = InterferenceGraph.build(method, liveness);

                GraphColoring.applyColoring(method, ig, maxRegisters);
            }

        }

        return ollirResult;
    }

}
