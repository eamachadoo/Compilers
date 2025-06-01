package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.analysis.JmmSemanticsResult;
import pt.up.fe.comp.jmm.ollir.JmmOptimization;
import pt.up.fe.comp.jmm.ollir.OllirResult;
import pt.up.fe.comp2025.ConfigOptions;
import pt.up.fe.comp2025.ast.TypeUtils;
import pt.up.fe.comp2025.symboltable.JmmSymbolTable;

import java.util.Collections;

public class JmmOptimizationImpl implements JmmOptimization {

    @Override
    public OllirResult toOllir(JmmSemanticsResult semanticsResult) {
        var table = (JmmSymbolTable) semanticsResult.getSymbolTable(); // 🔒 Cast garantido aqui
        var visitor = new OllirGeneratorVisitor(table);
        var ollirCode = visitor.visit(semanticsResult.getRootNode());
        return new OllirResult(semanticsResult, ollirCode, Collections.emptyList());
    }

    @Override
    public JmmSemanticsResult optimize(JmmSemanticsResult semanticsResult) {
        var config = semanticsResult.getConfig();

        if (ConfigOptions.getOptimize(config)) {
            var constantPropVisitor = new ConstantPropagationVisitor();
            constantPropVisitor.apply(semanticsResult.getRootNode());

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
            var registerAllocator = new RegisterAllocator(registerLimit);
            ollirResult = registerAllocator.optimize(ollirResult);
        }

        return ollirResult;
    }
}
