package id.sadia.jpostman.http;

import id.sadia.jpostman.model.BodyModel;
import id.sadia.jpostman.model.KeyValue;
import id.sadia.jpostman.util.UrlUtil;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.stream.Collectors;

/** Turns a {@link BodyModel} into bytes on the wire plus a default Content-Type. */
public final class BodyEncoder {
    private BodyEncoder() {
    }

    /** Encoded body; {@code contentType} is null when no body is sent. */
    public record Encoded(HttpRequest.BodyPublisher publisher, String contentType) {
    }

    public static Encoded encode(BodyModel body) throws IOException {
        if (body == null) {
            return new Encoded(HttpRequest.BodyPublishers.noBody(), null);
        }
        return switch (body.type) {
            case NONE -> new Encoded(HttpRequest.BodyPublishers.noBody(), null);
            case RAW -> new Encoded(HttpRequest.BodyPublishers.ofString(body.raw == null ? "" : body.raw),
                    body.rawLanguage.contentType());
            case URLENCODED -> new Encoded(HttpRequest.BodyPublishers.ofString(urlencoded(body)),
                    "application/x-www-form-urlencoded");
            case FORM_DATA -> {
                String boundary = "----jpostman" + UUID.randomUUID().toString().replace("-", "");
                yield new Encoded(HttpRequest.BodyPublishers.ofByteArray(multipart(body, boundary)),
                        "multipart/form-data; boundary=" + boundary);
            }
            case BINARY -> {
                if (body.binaryPath == null || body.binaryPath.isBlank()) {
                    yield new Encoded(HttpRequest.BodyPublishers.noBody(), null);
                }
                Path p = Path.of(body.binaryPath);
                yield new Encoded(HttpRequest.BodyPublishers.ofFile(p), probe(p));
            }
        };
    }

    public static String urlencoded(BodyModel body) {
        return KeyValue.active(body.urlencoded).stream()
                .map(kv -> UrlUtil.encode(kv.key) + "=" + UrlUtil.encode(kv.value))
                .collect(Collectors.joining("&"));
    }

    public static byte[] multipart(BodyModel body, String boundary) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (KeyValue kv : KeyValue.active(body.formData)) {
            write(out, "--" + boundary + "\r\n");
            if (kv.file) {
                Path p = Path.of(kv.value);
                write(out, "Content-Disposition: form-data; name=\"" + escape(kv.key) + "\"; filename=\""
                        + escape(p.getFileName().toString()) + "\"\r\n");
                write(out, "Content-Type: " + probe(p) + "\r\n\r\n");
                out.write(Files.readAllBytes(p));
            } else {
                write(out, "Content-Disposition: form-data; name=\"" + escape(kv.key) + "\"\r\n\r\n");
                write(out, kv.value == null ? "" : kv.value);
            }
            write(out, "\r\n");
        }
        write(out, "--" + boundary + "--\r\n");
        return out.toByteArray();
    }

    private static String escape(String s) {
        return s.replace("\"", "%22").replace("\r", "%0D").replace("\n", "%0A");
    }

    private static void write(ByteArrayOutputStream out, String s) {
        out.writeBytes(s.getBytes(StandardCharsets.UTF_8));
    }

    static String probe(Path p) {
        try {
            String t = Files.probeContentType(p);
            return t == null ? "application/octet-stream" : t;
        } catch (IOException _) {
            return "application/octet-stream";
        }
    }
}
