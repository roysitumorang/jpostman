package id.sadia.jpostman.http;

import id.sadia.jpostman.model.BodyModel;
import id.sadia.jpostman.model.HttpMethod;
import id.sadia.jpostman.model.KeyValue;
import id.sadia.jpostman.model.RawLanguage;
import id.sadia.jpostman.model.RequestModel;
import id.sadia.jpostman.model.ResponseModel;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HttpExecutorTest {
    @Test
    void sendsMethodHeadersAndBody() throws Exception {
        try (TestServer server = new TestServer()) {
            RequestModel req = new RequestModel();
            req.method = HttpMethod.POST;
            req.url = server.url("/echo?a=1");
            req.headers = List.of(new KeyValue("X-Test", "yes"));
            req.body = BodyModel.raw(RawLanguage.TEXT, "hello");
            ResponseModel r = new HttpExecutor().send(req).result().get();
            assertNull(r.error);
            assertEquals(200, r.status);
            assertEquals("OK", r.statusText);
            assertTrue(r.bodyText().startsWith("POST /echo?a=1\nX-Test=yes"));
            assertEquals("hello", server.lastBody);
        }
    }

    @Test
    void reportsConnectionErrors() throws Exception {
        RequestModel req = new RequestModel();
        req.url = "http://127.0.0.1:1/";
        ResponseModel r = new HttpExecutor().send(req).result().get();
        assertTrue(r.isError());
    }
}
