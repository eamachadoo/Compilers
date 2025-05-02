package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.AJmmVisitor;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.ast.PreorderJmmVisitor;
import pt.up.fe.comp2025.ast.TypeUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static pt.up.fe.comp2025.ast.Kind.*;

public class ConstantPropagationVisitor extends PreorderJmmVisitor<Map<String, Object>, Void> {
    @Override
    protected void buildVisitor() {
        setDefaultVisit(this::defaultVisit);
    }

    private Void defaultVisit(JmmNode node, Map<String, Object> constants) {
        for (var child : node.getChildren()) {
            visit(child, constants);
        }
        return null;
    }
}
