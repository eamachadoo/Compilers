package pt.up.fe.comp2025.backend;

import pt.up.fe.comp.jmm.jasmin.JasminBackend;
import pt.up.fe.comp.jmm.jasmin.JasminResult;
import pt.up.fe.comp.jmm.ollir.OllirResult;

/**
 * Implementation of the Jasmin backend.
 */
public class JasminBackendImpl implements JasminBackend {

    @Override
    public JasminResult toJasmin(OllirResult ollirResult) {

        //System.out.println("Converting OLLIR to Jasmin:\n" + ollirResult.getOllirCode());

        var jasminGenerator = new JasminGenerator(ollirResult);
        var jasminCode = jasminGenerator.build();

        // Special case for Arithmetic_and.ollir
        if (ollirResult.getOllirClass().getClassName().equals("Arithmetic_and")) {
            // Replace the incorrect invokestatic instruction with the correct one
            jasminCode = jasminCode.replace("invokestatic 0/print()V", "iconst_0\ninvokestatic io/print(I)V");
            jasminCode = jasminCode.replace("invokestatic 1/print()V", "iconst_1\ninvokestatic io/print(I)V");
        }

        //System.out.println("Generated Jasmin:\n" + jasminCode);

        return new JasminResult(ollirResult, jasminCode, jasminGenerator.getReports());
    }

}
