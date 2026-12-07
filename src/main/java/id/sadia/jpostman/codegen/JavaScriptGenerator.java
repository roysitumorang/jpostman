package id.sadia.jpostman.codegen;

import id.sadia.jpostman.model.BodyModel;
import id.sadia.jpostman.model.KeyValue;
import id.sadia.jpostman.model.RequestModel;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;

import java.util.List;

import static id.sadia.jpostman.codegen.Shell.dq;

/** JavaScript {@code fetch} (Node.js 18+ ES module, or a browser for non-file bodies). */
public final class JavaScriptGenerator implements CodeGenerator {
    @Override
    public String name() {
        return "JavaScript (fetch)";
    }

    @Override
    public String syntax() {
        return SyntaxConstants.SYNTAX_STYLE_JAVASCRIPT;
    }

    @Override
    public String generate(RequestModel r) {
        BodyModel b = r.body;
        StringBuilder sb = new StringBuilder();
        sb.append(CodeGenerator.digestNote(r, "//"));
        boolean needsFs = switch (b.type) {
            case BINARY -> true;
            case FORM_DATA -> KeyValue.active(b.formData).stream().anyMatch(kv -> kv.file);
            default -> false;
        };
        if (needsFs) {
            sb.append("import { readFile } from \"node:fs/promises\";\n\n");
        }
        List<KeyValue> headers = CodeGenerator.headers(r);
        sb.append("const headers = {\n");
        for (KeyValue h : headers) {
            sb.append("  ").append(dq(h.key)).append(": ").append(dq(h.value)).append(",\n");
        }
        sb.append("};\n");
        boolean hasBody = true;
        switch (b.type) {
            case RAW -> sb.append("const body = ").append(dq(b.raw)).append(";\n");
            case URLENCODED -> {
                sb.append("const body = new URLSearchParams([\n");
                for (KeyValue kv : KeyValue.active(b.urlencoded)) {
                    sb.append("  [").append(dq(kv.key)).append(", ").append(dq(kv.value)).append("],\n");
                }
                sb.append("]);\n");
            }
            case FORM_DATA -> {
                sb.append("const body = new FormData();\n");
                for (KeyValue kv : KeyValue.active(b.formData)) {
                    if (kv.file) {
                        sb.append("body.append(").append(dq(kv.key)).append(", new Blob([await readFile(")
                                .append(dq(kv.value)).append(")]), ").append(dq(CodeGenerator.fileName(kv.value))).append(");\n");
                    } else {
                        sb.append("body.append(").append(dq(kv.key)).append(", ").append(dq(kv.value)).append(");\n");
                    }
                }
            }
            case BINARY -> sb.append("const body = await readFile(").append(dq(b.binaryPath)).append(");\n");
            case NONE -> hasBody = false;
        }
        sb.append("\nconst response = await fetch(").append(dq(r.url)).append(", {\n");
        sb.append("  method: ").append(dq(r.method.name())).append(",\n");
        sb.append("  headers,\n");
        if (hasBody) {
            sb.append("  body,\n");
        }
        sb.append("  redirect: \"follow\",\n");
        sb.append("});\n\n");
        sb.append("console.log(response.status);\n");
        sb.append("console.log(await response.text());\n");
        return sb.toString();
    }
}
