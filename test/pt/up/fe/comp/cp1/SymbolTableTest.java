package pt.up.fe.comp.cp1;

import org.junit.Test;
import pt.up.fe.comp.TestUtils;
import pt.up.fe.comp.jmm.analysis.JmmSemanticsResult;
import pt.up.fe.comp.jmm.parser.JmmParserResult;
import pt.up.fe.specs.util.SpecsIo;

import static org.junit.Assert.*;

/**
 * Test variable lookup.
 */
public class SymbolTableTest {

    static JmmSemanticsResult getSemanticsResult(String filename) {
        return TestUtils.analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/" + filename));
    }

    static JmmSemanticsResult test(String filename, boolean fail) {
        var semantics = getSemanticsResult(filename);
        if (fail) {
            TestUtils.mustFail(semantics.getReports());
        } else {
            TestUtils.noErrors(semantics.getReports());
        }
        return semantics;
    }


    /**
     * Test if fields are not being accessed from static methods.
     */
    @Test
    public void NumImports() {
        var semantics = test("symboltable/Imports.jmm", false);
        assertEquals(2, semantics.getSymbolTable().getImports().size());
    }

    @Test
    public void ClassAndSuper() {
        var semantics = test("symboltable/Super.jmm", false);
        assertEquals("Super", semantics.getSymbolTable().getClassName());
        assertEquals("UltraSuper", semantics.getSymbolTable().getSuper());

    }

    @Test
    public void Fields() {
        var semantics = test("symboltable/MethodsAndFields.jmm", false);
        var fields = semantics.getSymbolTable().getFields();
        assertEquals(3, fields.size());
        var checkInt = 0;
        var checkBool = 0;
        var checkObj = 0;

        for (var f : fields) {
            switch (f.getType().getName()) {
                case "MethodsAndFields":
                    checkObj++;
                    break;
                case "boolean":
                    checkBool++;
                    break;
                case "int":
                    checkInt++;
                    break;
            }
        }
        ;
        assertEquals("Field of type int", 1, checkInt);
        assertEquals("Field of type boolean", 1, checkBool);
        assertEquals("Field of type object", 1, checkObj);

    }

    @Test
    public void Methods() {
        var semantics = test("symboltable/MethodsAndFields.jmm", false);
        var st = semantics.getSymbolTable();
        var methods = st.getMethods();
        assertEquals(5, methods.size());
        var checkInt = 0;
        var checkBool = 0;
        var checkObj = 0;
        var checkAll = 0;

        for (var m : methods) {
            var ret = st.getReturnType(m);
            var numParameters = st.getParameters(m).size();
            switch (ret.getName()) {
                case "MethodsAndFields":
                    checkObj++;
                    assertEquals("Method " + m + " parameters", 0, numParameters);
                    break;
                case "boolean":
                    checkBool++;
                    assertEquals("Method " + m + " parameters", 0, numParameters);
                    break;
                case "int":
                    if (ret.isArray()) {
                        checkAll++;
                        assertEquals("Method " + m + " parameters", 3, numParameters);
                    } else {
                        checkInt++;
                        assertEquals("Method " + m + " parameters", 0, numParameters);
                    }
                    break;

            }
        }
        ;
        assertEquals("Method with return type int", 1, checkInt);
        assertEquals("Method with return type boolean", 1, checkBool);
        assertEquals("Method with return type object", 1, checkObj);
        assertEquals("Method with three arguments", 1, checkAll);


    }

    @Test
    public void Parameters() {
        var semantics = test("symboltable/Parameters.jmm", false);
        var st = semantics.getSymbolTable();
        var methods = st.getMethods();
        assertEquals(1, methods.size());

        var parameters = st.getParameters(methods.get(0));
        assertEquals(3, parameters.size());
        assertEquals("Parameter 1", "int", parameters.get(0).getType().getName());
        assertEquals("Parameter 2", "boolean", parameters.get(1).getType().getName());
        assertEquals("Parameter 3", "Parameters", parameters.get(2).getType().getName());
    }

    @Test
    public void symbolTableHandlesArrays() {
        var semantics = getSemanticsResult("symboltable/ArraySymbolTable.jmm");
        TestUtils.noErrors(semantics.getReports());

        var table = semantics.getSymbolTable();

        // Verifica que o campo 'f' é int[]
        var f = table.getFields().stream()
                .filter(s -> s.getName().equals("f"))
                .findAny().orElseThrow();
        assertTrue("Esperava f ser array", f.getType().isArray());
        assertEquals("int", f.getType().getName());
        assertEquals("Esperava dimensão 1 para f", 1, (int) f.getType().getObject("dim"));

        // Verifica que o campo 'g' é boolean[][]
        var g = table.getFields().stream()
                .filter(s -> s.getName().equals("g"))
                .findAny().orElseThrow();
        assertTrue("Esperava g ser array", g.getType().isArray());
        assertEquals("boolean", g.getType().getName());
        assertEquals("Esperava dimensão 2 para g", 2, (int) g.getType().getObject("dim"));
    }

    @Test
    public void boolean2DArrayField() {
        var semantics = test("symboltable/Boolean2DArray.jmm", false);
        var f = semantics.getSymbolTable().getFields().stream()
                .filter(sym -> sym.getName().equals("f")).findFirst().orElseThrow();

        assertEquals("boolean", f.getType().getName());
        assertTrue(f.getType().isArray());
        assertEquals(2, (int) f.getType().getObject("dim"));
    }

    @Test
    public void parseArraySymbolTable() {
        var code = SpecsIo.getResource("pt/up/fe/comp/cp1/symboltable/ArraySymbolTable.jmm");
        JmmParserResult result = TestUtils.parse(code);

        // Mostra relatórios de erro (se existirem)
        if (!result.getReports().isEmpty()) {
            System.out.println("=== Erros encontrados ===");
            result.getReports().forEach(System.out::println);
        }

        // Mostra a árvore, se existir
        if (result.getRootNode() != null) {
            System.out.println("=== Árvore de parsing ===");
            System.out.println(result.getRootNode().toTree());
        } else {
            System.out.println("Erro: o RootNode é null — o parsing falhou.");
        }
    }

}
