package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.comp2025.ast.TypeUtils;

/**
 * Checks if all elements in an array initialization have the same type.
 */
public class ArrayInitCheck extends AnalysisVisitor {

    @Override
    public void buildVisitor() {
        addVisit(Kind.ARRAY, this::visitArray);
    }

    /**
     * Visits an array initialization node and checks if all elements have the same type.
     */
    private Void visitArray(JmmNode arrayNode, SymbolTable table) {
        var elements = arrayNode.getChildren(Kind.EXPR);

        if (elements.isEmpty()) {
            return null;
        }

        var firstElementType = new TypeUtils(table).getExprType(elements.get(0),table);

        for (var element : elements) {
            var elementType = new TypeUtils(table).getExprType(element,table);

            if (!elementType.getName().equals(firstElementType.getName())) {
                var message = String.format("Array initialization contains incompatible types: expected '%s', found '%s'.",
                        firstElementType.getName(), elementType.getName());
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        arrayNode.getLine(),
                        arrayNode.getColumn(),
                        message,
                        null)
                );
                break;
            }
        }

        return null;
    }
}