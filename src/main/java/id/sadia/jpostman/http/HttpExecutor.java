package id.sadia.jpostman.http;

import id.sadia.jpostman.model.AuthType;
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
import java.util.concurrent.atomic.AtomicReference;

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

    /** A request in flight; cancel it with {@link #cancel()}. */
    public static final class Call {
        private final AtomicReference<CompletableFuture<?>> current = new AtomicReference<>();
        private final CompletableFuture<ResponseModel> result = new CompletableFuture<>();

        public CompletableFuture<ResponseModel> result() {
            return result;
        }

        public void cancel() {
            CompletableFuture<?> f = current.get();
            if (f != null) {
                f.cancel(true);
            }
            ResponseModel r = new ResponseModel();
            r.error = CANCELLED;
            result.complete(r);
        }
    }

    public static final String CANCELLED = "Request cancelled";

    public Call send(RequestModel req) {
        Call call = new Call();
        long start = System.nanoTime();
        attempt(req, null, call, start);
        return call;
    }

    private void attempt(RequestModel req, String authorization, Call call, long start) {
        HttpRequest httpRequest;
        try {
            httpRequest = build(req, authorization);
        } catch (Exception e) {
            ResponseModel r = new ResponseModel();
            r.error = "Could not build request: " + e.getMessage();
            call.result.complete(r);
            return;
        }
        CompletableFuture<HttpResponse<byte[]>> raw = client.sendAsync(httpRequest, HttpResponse.BodyHandlers.ofByteArray());
        call.current.set(raw);
        raw.whenComplete((resp, ex) -> {
            if (call.result.isDone()) {
                return;
            }
            if (ex == null && authorization == null && needsDigest(req, resp)) {
                Map<String, String> challenge = DigestAuth.parseChallenge(
                        resp.headers().allValues("www-authenticate").stream()
                                .filter(v -> v.toLowerCase().startsWith("digest")).findFirst().orElse(null));
                String header = DigestAuth.authorization(challenge, req.method.name(), httpRequest.uri(),
                        req.auth.username, req.auth.password);
                attempt(req, header, call, start);
                return;
            }
            ResponseModel r = new ResponseModel();
            r.timeMillis = (System.nanoTime() - start) / 1_000_000;
            if (ex != null) {
                Throwable cause = ex instanceof CompletionException && ex.getCause() != null ? ex.getCause() : ex;
                r.error = cause instanceof CancellationException ? CANCELLED
                        : cause.getClass().getSimpleName() + (cause.getMessage() == null ? "" : ": " + cause.getMessage());
            } else {
                r.status = resp.statusCode();
                r.statusText = HttpStatus.reason(r.status);
                r.headers = copyHeaders(resp.headers().map());
                r.body = resp.body() == null ? new byte[0] : resp.body();
            }
            call.result.complete(r);
        });
    }

    private static boolean needsDigest(RequestModel req, HttpResponse<?> resp) {
        return resp.statusCode() == 401 && req.auth != null && req.auth.type == AuthType.DIGEST
                && resp.headers().allValues("www-authenticate").stream().anyMatch(v -> v.toLowerCase().startsWith("digest"));
    }

    HttpRequest build(RequestModel req, String authorization) throws IOException {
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
        if (authorization != null) {
            b.setHeader("Authorization", authorization);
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
