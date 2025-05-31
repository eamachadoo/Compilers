package pt.up.fe.comp.cp1;

import org.junit.Test;
import pt.up.fe.comp.TestUtils;
import pt.up.fe.specs.util.SpecsIo;

public class SemanticAnalysisTest {

    @Test
    public void symbolTable() {

        var result = TestUtils.analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/SymbolTable.jmm"));
        TestUtils.noErrors(result);
    }

    @Test
    public void varNotDeclared() {
        var result = TestUtils.analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/VarNotDeclared.jmm"));
        TestUtils.mustFail(result);
    }

    @Test
    public void classNotImported() {
        var result = TestUtils.analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/ClassNotImported.jmm"));
        TestUtils.mustFail(result);
        System.out.println(result.getReports());
    }

    @Test
    public void intPlusObject() {
        var result = TestUtils.analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/IntPlusObject.jmm"));
        TestUtils.mustFail(result);
    }

    @Test
    public void boolTimesInt() {
        var result = TestUtils.analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/BoolTimesInt.jmm"));
        TestUtils.mustFail(result);
    }

    @Test
    public void arrayPlusInt() {
        var result = TestUtils.analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/ArrayPlusInt.jmm"));
        TestUtils.mustFail(result);
    }

    @Test
    public void arrayAccessOnInt() {
        var result = TestUtils.analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/ArrayAccessOnInt.jmm"));
        TestUtils.mustFail(result);
    }

    @Test
    public void arrayIndexNotInt() {
        var result = TestUtils.analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/ArrayIndexNotInt.jmm"));
        TestUtils.mustFail(result);
    }

    @Test
    public void assignIntToBool() {
        var result = TestUtils.analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/AssignIntToBool.jmm"));
        TestUtils.mustFail(result);
    }

    @Test
    public void objectAssignmentFail() {
        var result = TestUtils.analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/ObjectAssignmentFail.jmm"));
        //System.out.println(result.getReports());
        TestUtils.mustFail(result);
    }

    @Test
    public void objectAssignmentPassExtends() {
        var result = TestUtils.analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/ObjectAssignmentPassExtends.jmm"));
        TestUtils.noErrors(result);
    }

    @Test
    public void objectAssignmentPassImports() {
        var result = TestUtils.analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/ObjectAssignmentPassImports.jmm"));
        TestUtils.noErrors(result);
    }

    @Test
    public void intInIfCondition() {
        var result = TestUtils.analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/IntInIfCondition.jmm"));
        TestUtils.mustFail(result);
    }

    @Test
    public void arrayInWhileCondition() {
        var result = TestUtils.analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/ArrayInWhileCondition.jmm"));
        TestUtils.mustFail(result);
    }

    @Test
    public void callToUndeclaredMethod() {
        var result = TestUtils.analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/CallToUndeclaredMethod.jmm"));
        TestUtils.mustFail(result);
    }

    @Test
    public void callToMethodAssumedInExtends() {
        var result = TestUtils
                .analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/CallToMethodAssumedInExtends.jmm"));
        TestUtils.noErrors(result);
    }

    @Test
    public void callToMethodAssumedInImport() {
        var result = TestUtils
                .analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/CallToMethodAssumedInImport.jmm"));
        TestUtils.noErrors(result);
    }

    @Test
    public void incompatibleArguments() {
        var result = TestUtils
                .analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/IncompatibleArguments.jmm"));
        TestUtils.mustFail(result);
        System.out.println(result.getReports());
    }

    @Test
    public void incompatibleReturn() {
        var result = TestUtils
                .analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/IncompatibleReturn.jmm"));
        TestUtils.mustFail(result);
        System.out.println(result.getReports());
    }

    @Test
    public void assumeArguments() {
        var result = TestUtils
                .analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/AssumeArguments.jmm"));
        TestUtils.noErrors(result);
    }

    @Test
    public void varargs() {
        var result = TestUtils
                .analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/Varargs.jmm"));
        TestUtils.noErrors(result);
    }

    @Test
    public void varargsWrong() {
        var result = TestUtils
                .analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/VarargsWrong.jmm"));
        TestUtils.mustFail(result);
        System.out.println(result.getReports());
    }

    @Test
    public void arrayInit() {
        var result = TestUtils
                .analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/ArrayInit.jmm"));
        TestUtils.noErrors(result);
    }

    @Test
    public void arrayInitWrong1() {
        var result = TestUtils
                .analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/ArrayInitWrong1.jmm"));
        TestUtils.mustFail(result);
        System.out.println(result.getReports());
    }

    @Test
    public void arrayInitWrong2() {
        var result = TestUtils
                .analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/ArrayInitWrong2.jmm"));
        TestUtils.mustFail(result);
        System.out.println(result.getReports());
    }

    // Test method call with wrong number of arguments
    @Test
    public void wrongNumberOfArguments() {
        var result = TestUtils.analyse(SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/WrongNumberOfArguments.jmm"));
        TestUtils.mustFail(result);
        System.out.println(result.getReports());
    }

    @Test
    public void negationNotBoolean() {
        var result = TestUtils.analyse(
                SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/NegationNotBoolean.jmm")
        );
        TestUtils.mustFail(result);
        System.out.println(result.getReports());
    }

    @Test
    public void invalidBinaryBoolOp() {
        var result = TestUtils.analyse(
                SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/InvalidBinaryBoolOp.jmm")
        );
        TestUtils.mustFail(result);
        System.out.println(result.getReports());
    }

    @Test
    public void duplicateVariables() {
        var result = TestUtils.analyse(
                SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/DuplicateVariables.jmm")
        );
        TestUtils.mustFail(result);
    }

    @Test
    public void missingReturn() {
        var result = TestUtils.analyse(
                SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/MissingReturn.jmm")
        );
        TestUtils.mustFail(result);
    }

    @Test
    public void wrongTypeReturn() {
        var result = TestUtils.analyse(
                SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/WrongTypeReturn.jmm")
        );
        TestUtils.mustFail(result);
    }

    @Test
    public void returnNotLast() {
        var result = TestUtils.analyse(
                SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/ReturnNotLast.jmm")
        );
        TestUtils.mustFail(result);
    }

    @Test
    public void undeclaredMethodCall() {
        var result = TestUtils.analyse(
                SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/UndeclaredMethodCall.jmm")
        );
        TestUtils.mustFail(result);
    }

    @Test
    public void thisInStatic() {
        var result = TestUtils.analyse(
                SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/ThisInStatic.jmm")
        );
        TestUtils.mustFail(result);
    }

    @Test
    public void voidVariable() {
        var result = TestUtils.analyse(
                SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/VoidVariable.jmm")
        );
        TestUtils.mustFail(result);
    }

    @Test
    public void arrayAssignmentWrong() {
        var result = TestUtils.analyse(
                SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/ArrayAssignmentWrong.jmm")
        );
        TestUtils.mustFail(result);
    }

    @Test
    public void varargsMisuse() {
        var result = TestUtils.analyse(
                SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/VarargsMisuse.jmm")
        );
        TestUtils.mustFail(result);
    }

    @Test
    public void arrayAssignTypeMismatch() {
        var result = TestUtils.analyse(
                SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/ArrayAssignTypeMismatch.jmm")
        );
        TestUtils.mustFail(result);
    }

    @Test
    public void arrayIndexWrongType() {
        var result = TestUtils.analyse(
                SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/ArrayIndexWrongType.jmm")
        );
        TestUtils.mustFail(result);
    }

    @Test
    public void arrayValidAccess() {
        var result = TestUtils.analyse(
                SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/ArrayValidAccess.jmm")
        );
        TestUtils.noErrors(result.getReports());
    }

    @Test
    public void arrayNestedAssignWrongType() {
        var result = TestUtils.analyse(
                SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/ArrayNestedAssignWrongType.jmm")
        );
        TestUtils.mustFail(result);
    }

    @Test
    public void arrayAssignCorrectType() {
        var result = TestUtils.analyse(
                SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/ArrayAssignCorrectType.jmm")
        );
        TestUtils.noErrors(result.getReports());
    }

    @Test
    public void arrayMultidimSymbolTableHandling() {
        var result = TestUtils.analyse(
                SpecsIo.getResource("pt/up/fe/comp/cp1/semanticanalysis/ArrayMultidimSymbolTableHandling.jmm")
        );
        TestUtils.noErrors(result.getReports());
    }






}
