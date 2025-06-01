/**
 * Copyright 2022 SPeCS.
 * <p>
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
 * the License. You may obtain a copy of the License at
 * <p>
 * http://www.apache.org/licenses/LICENSE-2.0
 * <p>
 * Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
 * an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations under the License. under the License.
 */

package pt.up.fe.comp.cp1;

import org.junit.Test;
import pt.up.fe.comp.TestUtils;

public class GrammarTest {


    private static final String IMPORT = "importDecl";
    private static final String MAIN_METHOD = "methodDecl";
    private static final String INSTANCE_METHOD = "methodDecl";
    private static final String STATEMENT = "stmt";
    private static final String EXPRESSION = "expr";
    private static final String VAR_DECL = "varDecl";

    @Test
    public void testImportSingle() {
        TestUtils.parseVerbose("import bar;", IMPORT);
    }

    @Test
    public void testImportMulti() {
        TestUtils.parseVerbose("import bar.foo.a;", IMPORT);
    }

    @Test
    public void testClass() {
        TestUtils.parseVerbose("class Foo extends Bar {}");
    }

    @Test
    public void testVarDecls() {
        TestUtils.parseVerbose("class Foo {int a; int[] b; int c; boolean d; Bar e;}");
    }

   @Test
    public void testVarDeclString() {
        TestUtils.parseVerbose("String aString;", VAR_DECL);
    }

    @Test
    public void testMainMethodEmpty() {
        TestUtils.parseVerbose("static void main(String[] args) {}", MAIN_METHOD);
    }

    @Test
    public void testInstanceMethodEmpty() {
        TestUtils.parseVerbose("int foo(int anInt, int[] anArray, boolean aBool, String aString) {return a;}",
                INSTANCE_METHOD);
    }

    @Test
    public void testInstanceMethodVarargs() {
        TestUtils.parseVerbose("int foo(int... ints) {return 0;}",
                INSTANCE_METHOD);
    }

    @Test
    public void testStmtScope() {
        TestUtils.parseVerbose("{a; b; c;}", STATEMENT);
    }

    @Test
    public void testStmtEmptyScope() {
        TestUtils.parseVerbose("{}", STATEMENT);
    }

    @Test
    public void testStmtIfElse() {
        TestUtils.parseVerbose("if(a){ifStmt1;ifStmt2;}else{elseStmt1;elseStmt2;}", STATEMENT);
    }

    @Test
    public void testStmtIfElseWithoutBrackets() {
        TestUtils.parseVerbose("if(a)ifStmt;else elseStmt;", STATEMENT);
    }

    @Test
    public void testStmtWhile() {
        TestUtils.parseVerbose("while(a){whileStmt1;whileStmt2;}", STATEMENT);
    }

    @Test
    public void testStmtWhileWithoutBrackets() {
        TestUtils.parseVerbose("while(a)whileStmt1;", STATEMENT);
    }

    @Test
    public void testStmtAssign() {
        TestUtils.parseVerbose("a=b;", STATEMENT);
    }

    @Test
    public void testStmtArrayAssign() {
        TestUtils.parseVerbose("anArray[a]=b;", STATEMENT);
    }

    @Test
    public void testExprTrue() {
        TestUtils.parseVerbose("true", EXPRESSION);
    }

    @Test
    public void testExprFalse() {
        TestUtils.parseVerbose("false", EXPRESSION);
    }

    @Test
    public void testExprThis() {
        TestUtils.parseVerbose("this", EXPRESSION);
    }

    @Test
    public void testExprId() {
        TestUtils.parseVerbose("a", EXPRESSION);
    }

    @Test
    public void testExprIntLiteral() {
        TestUtils.parseVerbose("10", EXPRESSION);
    }

    @Test
    public void testExprParen() {
        TestUtils.parseVerbose("(10)", EXPRESSION);
    }

    @Test
    public void testExprMemberCall() {
        TestUtils.parseVerbose("foo.bar(10, a, true)", EXPRESSION);
    }

    @Test
    public void testExprMemberCallChain() {
        TestUtils.parseVerbose("callee.level1().level2(false, 10).level3(true)", EXPRESSION);
    }

    @Test
    public void testExprLength() {
        TestUtils.parseVerbose("a.length", EXPRESSION);
    }

    @Test
    public void testExprLengthChain() {
        TestUtils.parseVerbose("a.length.length", EXPRESSION);
    }

    @Test
    public void testArrayAccess() {
        TestUtils.parseVerbose("a[10]", EXPRESSION);
    }

    @Test
    public void testArrayAccessChain() {
        TestUtils.parseVerbose("a[10][20]", EXPRESSION);
    }

    @Test
    public void testParenArrayChain() {
        TestUtils.parseVerbose("(a)[10]", EXPRESSION);
    }

    @Test
    public void testCallArrayAccessLengthChain() {
        TestUtils.parseVerbose("callee.foo()[10].length", EXPRESSION);
    }

    @Test
    public void testExprNot() {
        TestUtils.parseVerbose("!true", EXPRESSION);
    }

    @Test
    public void testExprNewArray() {
        TestUtils.parseVerbose("new int[!a]", EXPRESSION);
    }

    @Test
    public void testExprNewClass() {
        TestUtils.parseVerbose("new Foo()", EXPRESSION);
    }

    @Test
    public void testExprMult() {
        TestUtils.parseVerbose("2 * 3", EXPRESSION);
    }

    @Test
    public void testExprDiv() {
        TestUtils.parseVerbose("2 / 3", EXPRESSION);
    }

    @Test
    public void testExprMultChain() {
        TestUtils.parseVerbose("1 * 2 / 3 * 4", EXPRESSION);
    }

    @Test
    public void testExprAdd() {
        TestUtils.parseVerbose("2 + 3", EXPRESSION);
    }

    @Test
    public void testExprSub() {
        TestUtils.parseVerbose("2 - 3", EXPRESSION);
    }

    @Test
    public void testExprAddChain() {
        TestUtils.parseVerbose("1 + 2 - 3 + 4", EXPRESSION);
    }

    @Test
    public void testExprRelational() {
        TestUtils.parseVerbose("1 < 2", EXPRESSION);
    }

    @Test
    public void testExprRelationalChain() {
        TestUtils.parseVerbose("1 < 2 < 3 < 4", EXPRESSION);
    }

    @Test
    public void testExprLogical() {
        TestUtils.parseVerbose("1 && 2", EXPRESSION);
    }

    @Test
    public void testExprLogicalChain() {
        TestUtils.parseVerbose("1 && 2 && 3 && 4", EXPRESSION);
    }

    @Test
    public void testExprChain() {
        TestUtils.parseVerbose("1 && 2 < 3 + 4 - 5 * 6 / 7", EXPRESSION);
    }

    @Test
    public void testExprArrayInit() {
        TestUtils.parseVerbose("[10, 20, 30]", EXPRESSION);
    }

    @Test
    public void testVarDeclWithDollarID() {
        TestUtils.parseVerbose("int $var;", VAR_DECL); // ID com $
    }

    @Test
    public void testVarDeclWithUnderscoreID() {
        TestUtils.parseVerbose("int _var;", VAR_DECL); // ID com _
    }

    @Test
    public void testVarargsWithSpaces() {
        TestUtils.parseVerbose("int ... args;", VAR_DECL); // Varargs com espaços
    }

    @Test(expected = Exception.class)
    public void testInvalidIDStartingWithNumber() {
        TestUtils.parseVerbose("int 1var;", VAR_DECL); // ID inválido (começa com número)
    }

    @Test
    public void testArrayTypeWithVarargs() {
        TestUtils.parseVerbose("int[] ... arr;", VAR_DECL); // Varargs de array
    }

    @Test
    public void testComplexExpressionWithLength() {
        TestUtils.parseVerbose("a.length + b[0].length", EXPRESSION); // Uso de .length
    }

    @Test
    public void testVarDeclWithCustomType() {
        TestUtils.parseVerbose("MyClass $customVar;", VAR_DECL); // ID com $ e tipo customizado
    }
    //Testes length
    @Test
    public void testLengthAsLocalVariable() {
        TestUtils.parseVerbose("int length;", VAR_DECL);
    }

    @Test
    public void testLengthAsField() {
        TestUtils.parseVerbose("class Foo { int length; }");
    }

    @Test
    public void testLengthAsParameter() {
        TestUtils.parseVerbose("int method(int length) { return length; }", INSTANCE_METHOD);
    }

    @Test
    public void testLengthAsMethodName() {
        TestUtils.parseVerbose("int length() { return 0; }", INSTANCE_METHOD);
    }

    @Test
    public void testLengthAsFieldAccess() {
        TestUtils.parseVerbose("class A { int length; void m() { this.length = 5; } }");
    }

    @Test
    public void testLengthAsPropertyAccess() {
        TestUtils.parseVerbose("class A { A a; void m() { int x = a.length; } }");
    }

    @Test
    public void testLengthAsArrayVariable() {
        TestUtils.parseVerbose("int[] length;", VAR_DECL);
    }

    @Test
    public void testLengthAsCustomType() {
        TestUtils.parseVerbose("Length length;", VAR_DECL); // classe Length é um ID válido
    }

    @Test
    public void testLengthAsClassName() {
        TestUtils.parseVerbose("class length { }");
    }

    @Test
    public void testLengthAsArgumentInCall() {
        TestUtils.parseVerbose("class A { int m(int a) { return f(length); } }");
    }

    @Test
    public void testLengthAsOneOfMultipleArgsInCall() {
        TestUtils.parseVerbose("int f(int a, int b) { return g(a, length); }", INSTANCE_METHOD);
    }

    //testes Identifiers
    @Test
    public void testIdentifierStartingWithUnderscore() {
        TestUtils.parseVerbose("int _var;", VAR_DECL);
    }

    @Test
    public void testIdentifierStartingWithDollar() {
        TestUtils.parseVerbose("int $var;", VAR_DECL);
    }

    @Test
    public void testIdentifierStartingWithAsciiLetter() {
        TestUtils.parseVerbose("int a123;", VAR_DECL);
    }

    @Test
    public void testIdentifierStartingWithUnicodeLetter() {
        TestUtils.parseVerbose("int ção123;", VAR_DECL); // ç é uma letra válida em Unicode
    }

    @Test
    public void testIdentifierStartingWithAccentedLetter() {
        TestUtils.parseVerbose("int éxito;", VAR_DECL); // é também é uma letra Unicode
    }

    //testes adicionais VarArgs

    @Test
    public void testVarargsWithoutSpaces() {
        TestUtils.parseVerbose("void m(int... nums) {}", INSTANCE_METHOD);
    }

    @Test
    public void testMultipleParamsWithVarargs() {
        TestUtils.parseVerbose("void m(String prefix, int ... nums) {}", INSTANCE_METHOD);
    }

    @Test
    public void testVarargsAfterNormalParams() {
        TestUtils.parseVerbose("void m(String prefix, int... nums) {}", INSTANCE_METHOD);
    }

    @Test
    public void testVarargsWithCustomType() {
        TestUtils.parseVerbose("void log(Logger... loggers) {}", INSTANCE_METHOD);
    }

    @Test
    public void testVarargsWithModifiers() {
        TestUtils.parseVerbose("public static void m(int... values) {}", INSTANCE_METHOD);
    }

    @Test
    public void testVarargsWithArrayInsideMethod() {
        TestUtils.parseVerbose("void m(int... nums) { int[] a = nums; }", INSTANCE_METHOD);
    }

    @Test
    public void testCallingMethodWithVarargs() {
        TestUtils.parseVerbose("class A { void m(int... nums) {} void x() { m(1, 2, 3); } }");
    }

}
