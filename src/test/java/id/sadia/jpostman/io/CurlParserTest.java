package id.sadia.jpostman.io;

import id.sadia.jpostman.codegen.CurlGenerator;
import id.sadia.jpostman.model.AuthType;
import id.sadia.jpostman.model.BodyType;
import id.sadia.jpostman.model.HttpMethod;
import id.sadia.jpostman.model.RawLanguage;
import id.sadia.jpostman.model.RequestModel;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CurlParserTest {
    @Test
    void tokenizesQuotesAndContinuations() {
        assertEquals(List.of("curl", "a b", "c\"d", "e'f", "g"),
                CurlParser.tokenize("curl 'a b' \"c\\\"d\" $'e\\'f' \\\n g"));
    }

    @Test
    void parsesJsonPost() {
        RequestModel r = CurlParser.parse("curl -X POST 'https://api.x.io/users?x=1' "
                + "-H 'Content-Type: application/json' -H 'X-Key: k' --data-raw '{\"a\":1}'");
        assertEquals(HttpMethod.POST, r.method);
        assertEquals("https://api.x.io/users?x=1", r.url);
        assertEquals(1, r.params.size());
        assertEquals(2, r.headers.size());
        assertEquals(BodyType.RAW, r.body.type);
        assertEquals(RawLanguage.JSON, r.body.rawLanguage);
        assertEquals("{\"a\":1}", r.body.raw);
    }

    @Test
    void parsesFormAndUrlencodedAndAuth() {
        RequestModel f = CurlParser.parse("curl https://x.io -F name=bob -F 'pic=@/tmp/a.png;type=image/png'");
        assertEquals(HttpMethod.POST, f.method);
        assertEquals(BodyType.FORM_DATA, f.body.type);
        assertTrue(f.body.formData.get(1).file);
        assertEquals("/tmp/a.png", f.body.formData.get(1).value);

        RequestModel u = CurlParser.parse("curl -u user:pass -d 'a=1&b=two%20words' https://x.io/login");
        assertEquals(BodyType.URLENCODED, u.body.type);
        assertEquals("two words", u.body.urlencoded.get(1).value);
        assertEquals(AuthType.BASIC, u.auth.type);
        assertEquals("user", u.auth.username);
        assertEquals("pass", u.auth.password);
        assertEquals(AuthType.DIGEST, CurlParser.parse("curl --digest -u a:b https://x.io").auth.type);

        RequestModel g = CurlParser.parse("curl -G https://x.io/s -d q=java");
        assertEquals(HttpMethod.GET, g.method);
        assertEquals("https://x.io/s?q=java", g.url);
    }

    @Test
    void generatorRoundTrips() {
        RequestModel r = CurlParser.parse("curl -X PUT 'https://x.io/a' -H 'A: it'\\''s' --data-raw '{\"k\":\"v\"}' -H 'Content-Type: application/json'");
        String cmd = CurlGenerator.command(r);
        RequestModel back = CurlParser.parse(cmd);
        assertEquals(r.method, back.method);
        assertEquals(r.url, back.url);
        assertEquals("it's", back.headers.get(0).value);
        assertEquals(r.body.raw, back.body.raw);
    }
}
