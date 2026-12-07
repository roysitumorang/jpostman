package id.sadia.jpostman.codegen;

import id.sadia.jpostman.model.BodyModel;
import id.sadia.jpostman.model.HttpMethod;
import id.sadia.jpostman.model.KeyValue;
import id.sadia.jpostman.model.RequestModel;

import java.util.ArrayList;
import java.util.List;

/** Generates a cURL command for a (resolved) request. */
public final class CurlGenerator {
    private CurlGenerator() {
    }

    public static String generate(RequestModel r) {
        List<String> parts = new ArrayList<>();
        parts.add("curl" + (r.method == HttpMethod.GET ? "" : " -X " + r.method.name()) + " " + Shell.sq(r.url));
        for (KeyValue h : KeyValue.active(r.headers)) {
            parts.add("-H " + Shell.sq(h.key + ": " + h.value));
        }
        BodyModel b = r.body;
        switch (b.type) {
            case RAW -> {
                if (!hasHeader(r, "content-type")) {
                    parts.add("-H " + Shell.sq("Content-Type: " + b.rawLanguage.contentType()));
                }
                parts.add("--data-raw " + Shell.sq(b.raw));
            }
            case URLENCODED -> KeyValue.active(b.urlencoded)
                    .forEach(kv -> parts.add("--data-urlencode " + Shell.sq(kv.key + "=" + kv.value)));
            case FORM_DATA -> KeyValue.active(b.formData)
                    .forEach(kv -> parts.add("-F " + Shell.sq(kv.key + "=" + (kv.file ? "@" : "") + kv.value)));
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

    static boolean hasHeader(RequestModel r, String name) {
        return KeyValue.active(r.headers).stream().anyMatch(h -> h.key.equalsIgnoreCase(name));
    }
}
