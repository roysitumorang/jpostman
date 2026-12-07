package id.sadia.jpostman.codegen;

import id.sadia.jpostman.model.AuthType;
import id.sadia.jpostman.model.BodyModel;
import id.sadia.jpostman.model.HttpMethod;
import id.sadia.jpostman.model.KeyValue;
import id.sadia.jpostman.model.RequestModel;
import id.sadia.jpostman.util.UrlUtil;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;

import java.util.ArrayList;
import java.util.List;

/** Generates a cURL command for a (resolved) request. */
public final class CurlGenerator implements CodeGenerator {
    @Override
    public String name() {
        return "cURL";
    }

    @Override
    public String syntax() {
        return SyntaxConstants.SYNTAX_STYLE_UNIX_SHELL;
    }

    @Override
    public String generate(RequestModel request) {
        return command(request);
    }

    public static String command(RequestModel r) {
        List<String> parts = new ArrayList<>();
        parts.add("curl" + (r.method == HttpMethod.GET ? "" : " -X " + r.method.name()) + " " + Shell.sq(r.url));
        for (KeyValue h : CodeGenerator.headers(r)) {
            parts.add("-H " + Shell.sq(h.key + ": " + h.value));
        }
        if (r.auth != null && r.auth.type == AuthType.DIGEST) {
            parts.add("--digest -u " + Shell.sq(r.auth.username + ":" + r.auth.password));
        }
        BodyModel b = r.body;
        switch (b.type) {
            case RAW -> parts.add("--data-raw " + Shell.sq(b.raw));
            case URLENCODED -> KeyValue.active(b.urlencoded)
                    .forEach(kv -> parts.add("--data-urlencode " + Shell.sq(UrlUtil.encode(kv.key) + "=" + kv.value)));
            case FORM_DATA -> KeyValue.active(b.formData)
                    .forEach(kv -> parts.add((kv.file ? "-F " : "--form-string ")
                            + Shell.sq(kv.key + "=" + (kv.file ? "@" : "") + kv.value)));
            case BINARY -> {
                if (b.binaryPath != null && !b.binaryPath.isBlank()) {
                    parts.add("--data-binary " + Shell.sq("@" + b.binaryPath));
                }
            }
            case NONE -> {
            }
        }
        return String.join(" \\\n  ", parts);
    }
}
