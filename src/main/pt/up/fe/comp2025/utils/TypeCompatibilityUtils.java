package pt.up.fe.comp2025.utils;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;

public class TypeCompatibilityUtils {


    /**
     * Checks if two types are compatible (i.e., one is a subclass of the other or they are imported types).
     */
    public static boolean areTypesCompatible(Type lhsType, Type rhsType, SymbolTable table) {
        if (lhsType.getName().equals(rhsType.getName())) {
            return true;
        }

        if (isSubclass(rhsType.getName(), lhsType.getName(), table)) {
            return true;
        }

        if (isSubclass(lhsType.getName(), rhsType.getName(), table)) {
            return true;
        }

        if (isImported(lhsType.getName(), table) && isImported(rhsType.getName(), table)) {
            return true;
        }

        return false;
    }

    /**
     * Checks if a class (subclassName) is a subclass of another class (superclassName).
     */
    private static boolean isSubclass(String subclassName, String superclassName, SymbolTable table) {
        if (subclassName == null || superclassName == null) {
            return false;
        }

        if (subclassName.equals(superclassName)) {
            return true;
        }

        String superClass = table.getSuper();

        return isSubclass(superClass, superclassName, table);
    }

    /**
     * Checks if a class is imported.
     */
    private static boolean isImported(String className, SymbolTable table) {
        return table.getImports().stream()
                .anyMatch(importedClass -> importedClass.equals(className));
    }
}