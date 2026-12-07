package id.sadia.jpostman.http;

import id.sadia.jpostman.model.BodyModel;
import id.sadia.jpostman.model.BodyType;
import id.sadia.jpostman.model.HttpMethod;
import id.sadia.jpostman.model.KeyValue;
import id.sadia.jpostman.model.RequestModel;
import id.sadia.jpostman.model.ResponseModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BodyEncoderTest {
    @Test
    void urlencodesActiveRows() {
        BodyModel b = new BodyModel();
        KeyValue off = new KeyValue("skip", "x");
        off.enabled = false;
        b.urlencoded = List.of(new KeyValue("a b", "1&2"), off, new KeyValue("c", "é"));
        assertEquals("a+b=1%262&c=%C3%A9", BodyEncoder.urlencoded(b));
    }

    @Test
    void multipartIncludesTextAndFileParts(@TempDir Path dir) throws Exception {
        Path f = Files.writeString(dir.resolve("a.txt"), "FILE");
        BodyModel b = new BodyModel();
        KeyValue file = new KeyValue("upload", f.toString());
        file.file = true;
        b.formData = List.of(new KeyValue("name", "x"), file);
        String s = new String(BodyEncoder.multipart(b, "BND"), StandardCharsets.UTF_8);
        assertTrue(s.contains("--BND\r\nContent-Disposition: form-data; name=\"name\"\r\n\r\nx\r\n"));
        assertTrue(s.contains("name=\"upload\"; filename=\"a.txt\""));
        assertTrue(s.contains("FILE\r\n--BND--\r\n"));
    }

    @Test
    void setsDefaultContentTypeUnlessOverridden() throws Exception {
        try (TestServer server = new TestServer()) {
            RequestModel req = new RequestModel();
            req.method = HttpMethod.POST;
            req.url = server.url("/");
            req.body = new BodyModel();
            req.body.type = BodyType.URLENCODED;
            req.body.urlencoded = List.of(new KeyValue("a", "1"));
            ResponseModel r = new HttpExecutor().send(req).result().get();
            assertEquals(200, r.status);
            assertEquals("application/x-www-form-urlencoded", server.lastContentType);
            assertEquals("a=1", server.lastBody);

            req.headers = List.of(new KeyValue("Content-Type", "text/custom"));
            new HttpExecutor().send(req).result().get();
            assertEquals("text/custom", server.lastContentType);
        }
    }
}
