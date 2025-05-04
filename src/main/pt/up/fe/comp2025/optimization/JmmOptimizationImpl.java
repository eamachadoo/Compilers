package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.analysis.JmmSemanticsResult;
import pt.up.fe.comp.jmm.ollir.JmmOptimization;
import pt.up.fe.comp.jmm.ollir.OllirResult;
import pt.up.fe.comp2025.ConfigOptions;

import java.util.Collections;
import java.util.HashMap;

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
        var config = semanticsResult.getConfig();

        if (ConfigOptions.getOptimize(config)) {
            // Apply constant propagation
            var constantPropVisitor = new ConstantPropagationVisitor();
            constantPropVisitor.apply(semanticsResult.getRootNode());

            // Apply constant folding
            var constantFoldVisitor = new ConstantFoldingVisitor();
            constantFoldVisitor.visit(semanticsResult.getRootNode());
        }

        return semanticsResult;
    }


    @Override
    public OllirResult optimize(OllirResult ollirResult) {
        var config = ollirResult.getConfig();
        int registerLimit = ConfigOptions.getRegisterAllocation(config);

        if (registerLimit > 0) {
            // Apply register allocation optimization
            var registerAllocator = new RegisterAllocator(registerLimit);
            ollirResult = registerAllocator.optimize(ollirResult);
        }

        return ollirResult;
    }


}
