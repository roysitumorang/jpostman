package id.sadia.jpostman.codegen;

import java.util.List;

/** All available snippet generators, in menu order. */
public final class CodeGenerators {
    private static final List<CodeGenerator> ALL = List.of(
            new CurlGenerator(),
            new JavaGenerator(),
            new PythonGenerator(),
            new JavaScriptGenerator(),
            new GoGenerator(),
            new RustGenerator());

    private CodeGenerators() {
    }

    public static List<CodeGenerator> all() {
        return ALL;
    }
}
