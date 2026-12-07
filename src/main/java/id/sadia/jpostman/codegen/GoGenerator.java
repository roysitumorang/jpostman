package id.sadia.jpostman.codegen;

import id.sadia.jpostman.http.BodyEncoder;
import id.sadia.jpostman.model.BodyModel;
import id.sadia.jpostman.model.BodyType;
import id.sadia.jpostman.model.KeyValue;
import id.sadia.jpostman.model.RequestModel;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;

import java.util.Set;
import java.util.TreeSet;

import static id.sadia.jpostman.codegen.Shell.dq;

/** Go using {@code net/http}. */
public final class GoGenerator implements CodeGenerator {
    @Override
    public String name() {
        return "Go (net/http)";
    }

    @Override
    public String syntax() {
        return SyntaxConstants.SYNTAX_STYLE_GO;
    }

    @Override
    public String generate(RequestModel r) {
        BodyModel b = r.body;
        Set<String> imports = new TreeSet<>(Set.of("fmt", "io", "net/http"));
        StringBuilder body = new StringBuilder();
        String reader = "nil";
        switch (b.type) {
            case RAW -> {
                imports.add("strings");
                body.append("\tpayload := strings.NewReader(").append(dq(b.raw)).append(")\n");
                reader = "payload";
            }
            case URLENCODED -> {
                imports.add("strings");
                body.append("\tpayload := strings.NewReader(").append(dq(BodyEncoder.urlencoded(b))).append(")\n");
                reader = "payload";
            }
            case BINARY -> {
                imports.add("bytes");
                imports.add("os");
                body.append("\tfileData, err := os.ReadFile(").append(dq(b.binaryPath)).append(")\n");
                body.append("\tif err != nil {\n\t\tpanic(err)\n\t}\n");
                body.append("\tpayload := bytes.NewReader(fileData)\n");
                reader = "payload";
            }
            case FORM_DATA -> {
                imports.add("bytes");
                imports.add("mime/multipart");
                body.append("\tpayload := &bytes.Buffer{}\n");
                body.append("\twriter := multipart.NewWriter(payload)\n");
                for (KeyValue kv : KeyValue.active(b.formData)) {
                    if (kv.file) {
                        imports.add("os");
                        body.append("\t{\n");
                        body.append("\t\tfile, err := os.Open(").append(dq(kv.value)).append(")\n");
                        body.append("\t\tif err != nil {\n\t\t\tpanic(err)\n\t\t}\n");
                        body.append("\t\tpart, err := writer.CreateFormFile(").append(dq(kv.key)).append(", ")
                                .append(dq(CodeGenerator.fileName(kv.value))).append(")\n");
                        body.append("\t\tif err != nil {\n\t\t\tpanic(err)\n\t\t}\n");
                        body.append("\t\tif _, err := io.Copy(part, file); err != nil {\n\t\t\tpanic(err)\n\t\t}\n");
                        body.append("\t\tfile.Close()\n");
                        body.append("\t}\n");
                    } else {
                        body.append("\tif err := writer.WriteField(").append(dq(kv.key)).append(", ").append(dq(kv.value))
                                .append("); err != nil {\n\t\tpanic(err)\n\t}\n");
                    }
                }
                body.append("\tif err := writer.Close(); err != nil {\n\t\tpanic(err)\n\t}\n");
                reader = "payload";
            }
            case NONE -> {
            }
        }
        StringBuilder sb = new StringBuilder(CodeGenerator.digestNote(r, "//"));
        sb.append("package main\n\nimport (\n");
        imports.forEach(i -> sb.append("\t\"").append(i).append("\"\n"));
        sb.append(")\n\nfunc main() {\n");
        sb.append(body);
        sb.append("\treq, err := http.NewRequest(").append(dq(r.method.name())).append(", ").append(dq(r.url))
                .append(", ").append(reader).append(")\n");
        sb.append("\tif err != nil {\n\t\tpanic(err)\n\t}\n");
        for (KeyValue h : CodeGenerator.headers(r)) {
            sb.append("\treq.Header.Add(").append(dq(h.key)).append(", ").append(dq(h.value)).append(")\n");
        }
        if (b.type == BodyType.FORM_DATA) {
            sb.append("\treq.Header.Set(\"Content-Type\", writer.FormDataContentType())\n");
        }
        sb.append("\n\tres, err := http.DefaultClient.Do(req)\n");
        sb.append("\tif err != nil {\n\t\tpanic(err)\n\t}\n");
        sb.append("\tdefer res.Body.Close()\n\n");
        sb.append("\tdata, err := io.ReadAll(res.Body)\n");
        sb.append("\tif err != nil {\n\t\tpanic(err)\n\t}\n");
        sb.append("\tfmt.Println(res.Status)\n");
        sb.append("\tfmt.Println(string(data))\n");
        sb.append("}\n");
        return sb.toString();
    }
}
