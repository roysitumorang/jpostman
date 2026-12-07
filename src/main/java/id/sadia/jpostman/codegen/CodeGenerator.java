package id.sadia.jpostman.codegen;

import id.sadia.jpostman.model.AuthType;
import id.sadia.jpostman.model.BodyType;
import id.sadia.jpostman.model.KeyValue;
import id.sadia.jpostman.model.RequestModel;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Generates a code snippet that sends a request. */
public interface CodeGenerator {
    /** Display name, e.g. "Python (requests)". */
    String name();

    /** RSyntaxTextArea syntax style for the output. */
    String syntax();

    String generate(RequestModel request);

    /** Enabled headers plus a default Content-Type for raw, urlencoded and binary bodies. */
    static List<KeyValue> headers(RequestModel r) {
        List<KeyValue> out = new ArrayList<>(KeyValue.active(r.headers));
        boolean hasType = out.stream().anyMatch(h -> h.key.equalsIgnoreCase("content-type"));
        if (!hasType) {
            String type = switch (r.body.type) {
                case RAW -> r.body.rawLanguage.contentType();
                case URLENCODED -> "application/x-www-form-urlencoded";
                case BINARY -> "application/octet-stream";
                default -> null;
            };
            if (type != null) {
                out.add(new KeyValue("Content-Type", type));
            }
        }
        if (r.body.type == BodyType.FORM_DATA) {
            // The library sets the multipart boundary itself.
            out.removeIf(h -> h.key.equalsIgnoreCase("content-type"));
        }
        return out;
    }

    /** A comment for languages whose snippet does not implement Digest auth, or empty. */
    static String digestNote(RequestModel r, String commentPrefix) {
        return r.auth != null && r.auth.type == AuthType.DIGEST
                ? commentPrefix + " Digest auth is not included: answer the server's WWW-Authenticate challenge"
                + " (user " + r.auth.username + ").\n"
                : "";
    }

    static String fileName(String path) {
        Path p = Path.of(path == null || path.isBlank() ? "file" : path).getFileName();
        return p == null ? "file" : p.toString();
    }
}
