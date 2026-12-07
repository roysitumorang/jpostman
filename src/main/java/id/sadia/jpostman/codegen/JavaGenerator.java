package id.sadia.jpostman.codegen;

import id.sadia.jpostman.http.BodyEncoder;
import id.sadia.jpostman.model.BodyModel;
import id.sadia.jpostman.model.BodyType;
import id.sadia.jpostman.model.KeyValue;
import id.sadia.jpostman.model.RequestModel;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;

import static id.sadia.jpostman.codegen.Shell.dq;

/** Java 11+ {@code java.net.http.HttpClient}. */
public final class JavaGenerator implements CodeGenerator {
    @Override
    public String name() {
        return "Java (HttpClient)";
    }

    @Override
    public String syntax() {
        return SyntaxConstants.SYNTAX_STYLE_JAVA;
    }

    @Override
    public String generate(RequestModel r) {
        BodyModel b = r.body;
        StringBuilder sb = new StringBuilder();
        sb.append(CodeGenerator.digestNote(r, "//"));
        sb.append("import java.net.URI;\n");
        sb.append("import java.net.http.HttpClient;\n");
        sb.append("import java.net.http.HttpRequest;\n");
        sb.append("import java.net.http.HttpResponse;\n");
        switch (b.type) {
            case FORM_DATA -> sb.append("import java.io.ByteArrayOutputStream;\nimport java.nio.charset.StandardCharsets;\n"
                    + "import java.nio.file.Files;\nimport java.nio.file.Path;\n");
            case BINARY -> sb.append("import java.nio.file.Path;\n");
            default -> {
            }
        }
        sb.append("\npublic class Main {\n");
        sb.append("    public static void main(String[] args) throws Exception {\n");
        String publisher = switch (b.type) {
            case NONE -> "HttpRequest.BodyPublishers.noBody()";
            case RAW -> "HttpRequest.BodyPublishers.ofString(" + dq(b.raw) + ")";
            case URLENCODED -> "HttpRequest.BodyPublishers.ofString(" + dq(BodyEncoder.urlencoded(b)) + ")";
            case BINARY -> "HttpRequest.BodyPublishers.ofFile(Path.of(" + dq(b.binaryPath) + "))";
            case FORM_DATA -> {
                sb.append("        String boundary = \"----jpostman\" + System.currentTimeMillis();\n");
                sb.append("        ByteArrayOutputStream form = new ByteArrayOutputStream();\n");
                for (KeyValue kv : KeyValue.active(b.formData)) {
                    if (kv.file) {
                        sb.append("        form.write((\"--\" + boundary + ").append(dq("\r\nContent-Disposition: form-data; name=\""
                                + kv.key + "\"; filename=\"" + CodeGenerator.fileName(kv.value)
                                + "\"\r\nContent-Type: application/octet-stream\r\n\r\n")).append(").getBytes(StandardCharsets.UTF_8));\n");
                        sb.append("        form.write(Files.readAllBytes(Path.of(").append(dq(kv.value)).append(")));\n");
                        sb.append("        form.write(\"\\r\\n\".getBytes(StandardCharsets.UTF_8));\n");
                    } else {
                        sb.append("        form.write((\"--\" + boundary + ").append(dq("\r\nContent-Disposition: form-data; name=\""
                                + kv.key + "\"\r\n\r\n" + kv.value + "\r\n")).append(").getBytes(StandardCharsets.UTF_8));\n");
                    }
                }
                sb.append("        form.write((\"--\" + boundary + \"--\\r\\n\").getBytes(StandardCharsets.UTF_8));\n\n");
                yield "HttpRequest.BodyPublishers.ofByteArray(form.toByteArray())";
            }
        };
        sb.append("        HttpClient client = HttpClient.newBuilder()\n");
        sb.append("                .followRedirects(HttpClient.Redirect.NORMAL)\n");
        sb.append("                .build();\n");
        sb.append("        HttpRequest request = HttpRequest.newBuilder()\n");
        sb.append("                .uri(URI.create(").append(dq(r.url)).append("))\n");
        for (KeyValue h : CodeGenerator.headers(r)) {
            sb.append("                .header(").append(dq(h.key)).append(", ").append(dq(h.value)).append(")\n");
        }
        if (b.type == BodyType.FORM_DATA) {
            sb.append("                .header(\"Content-Type\", \"multipart/form-data; boundary=\" + boundary)\n");
        }
        sb.append("                .method(").append(dq(r.method.name())).append(", ").append(publisher).append(")\n");
        sb.append("                .build();\n");
        sb.append("        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());\n");
        sb.append("        System.out.println(response.statusCode());\n");
        sb.append("        System.out.println(response.body());\n");
        sb.append("    }\n}\n");
        return sb.toString();
    }
}
