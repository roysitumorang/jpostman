package id.sadia.jpostman.http;

import id.sadia.jpostman.model.RequestModel;
import id.sadia.jpostman.model.ResponseModel;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CookiesTest {
    @Test
    void readsSetCookieHeaders() throws Exception {
        try (TestServer server = new TestServer()) {
            RequestModel req = new RequestModel();
            req.url = server.url("/");
            ResponseModel r = new HttpExecutor().send(req).result().get();
            List<Cookies.Cookie> cookies = Cookies.fromResponse(r);
            assertEquals(1, cookies.size());
            assertEquals("sid", cookies.get(0).name());
            assertEquals("abc", cookies.get(0).value());
            assertTrue(cookies.get(0).httpOnly());
        }
    }
}
