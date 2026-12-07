package id.sadia.jpostman.codegen;

import id.sadia.jpostman.model.BodyModel;
import id.sadia.jpostman.model.BodyType;
import id.sadia.jpostman.model.HttpMethod;
import id.sadia.jpostman.model.KeyValue;
import id.sadia.jpostman.model.RawLanguage;
import id.sadia.jpostman.model.RequestModel;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CodeGeneratorsTest {
    private static RequestModel jsonPost() {
        RequestModel r = new RequestModel();
        r.method = HttpMethod.POST;
        r.url = "https://api.x.io/users";
        r.headers = List.of(new KeyValue("X-Q", "a\"b"));
        r.body = BodyModel.raw(RawLanguage.JSON, "{\"n\":\"x\\ny\"}");
        return r;
    }

    @Test
    void allSixLanguagesAreAvailable() {
        assertEquals(List.of("cURL", "Java (HttpClient)", "Python (requests)", "JavaScript (fetch)", "Go (net/http)", "Rust (reqwest)"),
                CodeGenerators.all().stream().map(CodeGenerator::name).toList());
    }

    @Test
    void everyGeneratorIncludesMethodUrlHeadersAndBody() {
        for (CodeGenerator g : CodeGenerators.all()) {
            String code = g.generate(jsonPost());
            assertTrue(code.contains("POST"), g.name());
            assertTrue(code.contains("https://api.x.io/users"), g.name());
            assertTrue(code.contains("application/json"), g.name() + " adds default Content-Type");
            assertTrue(code.contains("X-Q"), g.name());
        }
    }

    @Test
    void escapesStringLiterals() {
        assertEquals("\"a\\\"b\\\\c\\n\"", Shell.dq("a\"b\\c\n"));
        assertEquals("\"\\u{1}\"", Shell.rust("\u0001"));
        assertEquals("'it'\\''s'", Shell.sq("it's"));
    }

    @Test
    void rustListsRequiredFeatures() {
        RequestModel r = jsonPost();
        r.body = new BodyModel();
        r.body.type = BodyType.FORM_DATA;
        r.body.formData = List.of(new KeyValue("a", "b"));
        assertTrue(new RustGenerator().generate(r).contains("features = [\"blocking\", \"multipart\"]"));
        assertTrue(new GoGenerator().generate(r).contains("writer.FormDataContentType()"));
    }
}
