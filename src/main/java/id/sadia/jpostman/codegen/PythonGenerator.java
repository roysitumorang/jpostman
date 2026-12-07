package id.sadia.jpostman.codegen;

import id.sadia.jpostman.model.AuthType;
import id.sadia.jpostman.model.BodyModel;
import id.sadia.jpostman.model.KeyValue;
import id.sadia.jpostman.model.RequestModel;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;

import java.util.List;

import static id.sadia.jpostman.codegen.Shell.dq;

/** Python using the {@code requests} library. */
public final class PythonGenerator implements CodeGenerator {
    @Override
    public String name() {
        return "Python (requests)";
    }

    @Override
    public String syntax() {
        return SyntaxConstants.SYNTAX_STYLE_PYTHON;
    }

    @Override
    public String generate(RequestModel r) {
        BodyModel b = r.body;
        boolean digest = r.auth != null && r.auth.type == AuthType.DIGEST;
        StringBuilder sb = new StringBuilder("import requests\n");
        if (digest) {
            sb.append("from requests.auth import HTTPDigestAuth\n");
        }
        sb.append("\n");
        sb.append("url = ").append(dq(r.url)).append("\n");
        List<KeyValue> headers = CodeGenerator.headers(r);
        if (!headers.isEmpty()) {
            sb.append("headers = {\n");
            for (KeyValue h : headers) {
                sb.append("    ").append(dq(h.key)).append(": ").append(dq(h.value)).append(",\n");
            }
            sb.append("}\n");
        }
        String args = "";
        switch (b.type) {
            case RAW -> {
                sb.append("payload = ").append(dq(b.raw)).append("\n");
                args = ", data=payload.encode(\"utf-8\")";
            }
            case URLENCODED -> {
                sb.append("payload = [\n");
                for (KeyValue kv : KeyValue.active(b.urlencoded)) {
                    sb.append("    (").append(dq(kv.key)).append(", ").append(dq(kv.value)).append("),\n");
                }
                sb.append("]\n");
                args = ", data=payload";
            }
            case FORM_DATA -> {
                sb.append("payload = [\n");
                StringBuilder files = new StringBuilder();
                for (KeyValue kv : KeyValue.active(b.formData)) {
                    if (kv.file) {
                        files.append("    (").append(dq(kv.key)).append(", (").append(dq(CodeGenerator.fileName(kv.value)))
                                .append(", open(").append(dq(kv.value)).append(", \"rb\"))),\n");
                    } else {
                        sb.append("    (").append(dq(kv.key)).append(", ").append(dq(kv.value)).append("),\n");
                    }
                }
                sb.append("]\n");
                sb.append("files = [\n").append(files).append("]\n");
                args = ", data=payload, files=files";
            }
            case BINARY -> {
                sb.append("payload = open(").append(dq(b.binaryPath)).append(", \"rb\")\n");
                args = ", data=payload";
            }
            case NONE -> {
            }
        }
        sb.append("\nresponse = requests.request(").append(dq(r.method.name())).append(", url")
                .append(headers.isEmpty() ? "" : ", headers=headers").append(args)
                .append(digest ? ", auth=HTTPDigestAuth(" + dq(r.auth.username) + ", " + dq(r.auth.password) + ")" : "")
                .append(")\n\n");
        sb.append("print(response.status_code)\n");
        sb.append("print(response.text)\n");
        return sb.toString();
    }
}
