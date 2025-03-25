package pt.up.fe.comp2025.analysis.passes;

    import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
    import pt.up.fe.comp.jmm.ast.JmmNode;
    import pt.up.fe.comp.jmm.report.Report;
    import pt.up.fe.comp.jmm.report.Stage;
    import pt.up.fe.comp2025.analysis.AnalysisVisitor;
    import pt.up.fe.comp2025.ast.Kind;
    import pt.up.fe.comp2025.ast.TypeUtils;

    public class CheckReturnType extends AnalysisVisitor {

        @Override
        public void buildVisitor() {
            addVisit(Kind.METHOD_DECL, this::visitReturnType);
        }

        private Void visitReturnType(JmmNode methodNode, SymbolTable symbolTable) {
            System.out.println("Symbol Table before CheckReturnType: " + symbolTable);

            String methodName = methodNode.get("name");
            var declaredReturnType = symbolTable.getReturnType(methodName);

            var returnStmts = methodNode.getDescendants(Kind.RETURN_STMT);
            if (returnStmts.isEmpty()) {
                return null;
            }

            var returnStmt = returnStmts.get(0);
            var actualReturnType = new TypeUtils(symbolTable).getExprType(returnStmt.getChild(0));

            if (!declaredReturnType.equals(actualReturnType)) {
                var message = String.format("Method '%s' return type mismatch: expected '%s' but found '%s'.",
                        methodName, declaredReturnType, actualReturnType);
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        returnStmt.getLine(),
                        returnStmt.getColumn(),
                        message,
                        null)
                );
            }

            System.out.println("Symbol Table after CheckReturnType: " + symbolTable);

            return null;
        }
    }