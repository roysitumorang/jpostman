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

    @Test
    void cancelStopsARequestInFlight() throws Exception {
        try (TestServer server = new TestServer()) {
            RequestModel req = new RequestModel();
            req.url = server.url("/slow?ms=5000");
            HttpExecutor.Call call = new HttpExecutor().send(req);
            Thread.sleep(200);
            long t = System.nanoTime();
            call.cancel();
            ResponseModel r = call.result().get(2, java.util.concurrent.TimeUnit.SECONDS);
            assertEquals(HttpExecutor.CANCELLED, r.error);
            assertTrue((System.nanoTime() - t) / 1_000_000 < 1000, "cancel should return at once");
        }
    }

    @Test
    void runsManyRequestsAtOnceOnVirtualThreads() throws Exception {
        try (TestServer server = new TestServer()) {
            HttpExecutor executor = new HttpExecutor();
            List<HttpExecutor.Call> calls = new java.util.ArrayList<>();
            long t = System.nanoTime();
            for (int i = 0; i < 200; i++) {
                RequestModel req = new RequestModel();
                req.url = server.url("/slow?ms=300");
                calls.add(executor.send(req));
            }
            for (HttpExecutor.Call c : calls) {
                ResponseModel r = c.result().get(20, java.util.concurrent.TimeUnit.SECONDS);
                assertNull(r.error);
                assertEquals(200, r.status);
            }
            long ms = (System.nanoTime() - t) / 1_000_000;
            // 200 requests of 300 ms each would take a minute one at a time.
            assertTrue(ms < 15_000, "took " + ms + " ms");
        }
    }
}
