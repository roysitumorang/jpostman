package id.sadia.jpostman.codegen;

import id.sadia.jpostman.model.BodyModel;
import id.sadia.jpostman.model.BodyType;
import id.sadia.jpostman.model.KeyValue;
import id.sadia.jpostman.model.RequestModel;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;

import java.util.ArrayList;
import java.util.List;

import static id.sadia.jpostman.codegen.Shell.rust;

/** Rust using the blocking {@code reqwest} client. */
public final class RustGenerator implements CodeGenerator {
    static final String REQWEST_VERSION = "0.13";

    @Override
    public String name() {
        return "Rust (reqwest)";
    }

    @Override
    public String syntax() {
        return SyntaxConstants.SYNTAX_STYLE_RUST;
    }

    @Override
    public String generate(RequestModel r) {
        BodyModel b = r.body;
        List<String> features = new ArrayList<>(List.of("blocking"));
        if (b.type == BodyType.URLENCODED) {
            features.add("form");
        }
        if (b.type == BodyType.FORM_DATA) {
            features.add("multipart");
        }
        StringBuilder sb = new StringBuilder();
        sb.append(CodeGenerator.digestNote(r, "//"));
        sb.append("// Cargo.toml: reqwest = { version = \"").append(REQWEST_VERSION).append("\", features = [")
                .append(String.join(", ", features.stream().map(f -> "\"" + f + "\"").toList())).append("] }\n");
        sb.append("use reqwest::blocking::Client;\nuse reqwest::Method;\n\n");
        sb.append("fn main() -> Result<(), Box<dyn std::error::Error>> {\n");
        sb.append("    let client = Client::new();\n");
        if (b.type == BodyType.FORM_DATA) {
            sb.append("    let form = reqwest::blocking::multipart::Form::new()");
            for (KeyValue kv : KeyValue.active(b.formData)) {
                if (kv.file) {
                    sb.append("\n        .file(").append(rust(kv.key)).append(", ").append(rust(kv.value)).append(")?");
                } else {
                    sb.append("\n        .text(").append(rust(kv.key)).append(", ").append(rust(kv.value)).append(")");
                }
            }
            sb.append(";\n");
        }
        sb.append("    let response = client\n");
        sb.append("        .request(Method::").append(r.method.name()).append(", ").append(rust(r.url)).append(")\n");
        for (KeyValue h : CodeGenerator.headers(r)) {
            sb.append("        .header(").append(rust(h.key)).append(", ").append(rust(h.value)).append(")\n");
        }
        switch (b.type) {
            case RAW -> sb.append("        .body(").append(rust(b.raw)).append(")\n");
            case URLENCODED -> {
                sb.append("        .form(&[");
                List<String> pairs = new ArrayList<>();
                for (KeyValue kv : KeyValue.active(b.urlencoded)) {
                    pairs.add("(" + rust(kv.key) + ", " + rust(kv.value) + ")");
                }
                sb.append(String.join(", ", pairs)).append("])\n");
            }
            case FORM_DATA -> sb.append("        .multipart(form)\n");
            case BINARY -> sb.append("        .body(std::fs::read(").append(rust(b.binaryPath)).append(")?)\n");
            case NONE -> {
            }
        }
        sb.append("        .send()?;\n\n");
        sb.append("    println!(\"{}\", response.status());\n");
        sb.append("    println!(\"{}\", response.text()?);\n");
        sb.append("    Ok(())\n}\n");
        return sb.toString();
    }
}
