package id.sadia.jpostman.http;

import id.sadia.jpostman.model.KeyValue;
import id.sadia.jpostman.model.RequestModel;
import id.sadia.jpostman.model.ResponseModel;
import id.sadia.jpostman.util.UrlUtil;

import java.io.IOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletionException;

/** Sends {@link RequestModel}s with {@link java.net.http.HttpClient}. */
public class HttpExecutor {
    public static final String USER_AGENT = "jpostman/0.1";
    /** Headers the JDK client manages itself and rejects when set by hand. */
    private static final Set<String> SKIPPED_HEADERS = Set.of("content-length", "connection", "upgrade", "expect");

    private final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
    private final HttpClient client;

    public HttpExecutor() {
        this.client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30))
                .cookieHandler(cookies)
                .build();
    }

    /** A request in flight; cancel it with {@link #cancel()}. */
    /** Cookie jar shared by all requests in this session. */
    public CookieManager cookieManager() {
        return cookies;
    }

    public record Call(CompletableFuture<?> raw, CompletableFuture<ResponseModel> result) {
        public void cancel() {
            raw.cancel(true);
            result.cancel(true);
        }
    }

    public Call send(RequestModel req) {
        HttpRequest httpRequest;
        try {
            httpRequest = build(req);
        } catch (Exception e) {
            ResponseModel r = new ResponseModel();
            r.error = "Could not build request: " + e.getMessage();
            CompletableFuture<ResponseModel> done = CompletableFuture.completedFuture(r);
            return new Call(done, done);
        }
        long start = System.nanoTime();
        CompletableFuture<HttpResponse<byte[]>> raw = client.sendAsync(httpRequest, HttpResponse.BodyHandlers.ofByteArray());
        CompletableFuture<ResponseModel> result = raw.handle((resp, ex) -> {
            ResponseModel r = new ResponseModel();
            r.timeMillis = (System.nanoTime() - start) / 1_000_000;
            if (ex != null) {
                Throwable cause = ex instanceof CompletionException && ex.getCause() != null ? ex.getCause() : ex;
                r.error = cause instanceof CancellationException ? "Request cancelled"
                        : cause.getClass().getSimpleName() + (cause.getMessage() == null ? "" : ": " + cause.getMessage());
                return r;
            }
            r.status = resp.statusCode();
            r.statusText = HttpStatus.reason(r.status);
            r.headers = copyHeaders(resp.headers().map());
            r.body = resp.body() == null ? new byte[0] : resp.body();
            return r;
        });
        return new Call(raw, result);
    }

    HttpRequest build(RequestModel req) throws IOException {
        HttpRequest.Builder b = HttpRequest.newBuilder(UrlUtil.toUri(req.url))
                .timeout(Duration.ofMinutes(5));
        boolean hasUserAgent = false;
        boolean hasContentType = false;
        for (KeyValue h : KeyValue.active(req.headers)) {
            String name = h.key.trim();
            if (SKIPPED_HEADERS.contains(name.toLowerCase())) {
                continue;
            }
            hasUserAgent |= name.equalsIgnoreCase("user-agent");
            hasContentType |= name.equalsIgnoreCase("content-type");
            b.header(name, h.value == null ? "" : h.value);
        }
        if (!hasUserAgent) {
            b.header("User-Agent", USER_AGENT);
        }
        BodyEncoder.Encoded body = BodyEncoder.encode(req.body);
        if (!hasContentType && body.contentType() != null) {
            b.header("Content-Type", body.contentType());
        }
        b.method(req.method.name(), body.publisher());
        return b.build();
    }

    private static Map<String, List<String>> copyHeaders(Map<String, List<String>> in) {
        Map<String, List<String>> out = new LinkedHashMap<>();
        in.forEach((k, v) -> {
            if (!k.startsWith(":")) {
                out.put(k, new ArrayList<>(v));
            }
        });
        return out;
    }
}
