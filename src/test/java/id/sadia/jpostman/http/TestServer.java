package id.sadia.jpostman.http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/** Tiny local server that echoes the request back as text. */
final class TestServer implements AutoCloseable {
    final HttpServer server;
    volatile String lastBody;
    volatile String lastContentType;
    volatile String lastAuthorization;

    TestServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::echo);
        server.createContext("/slow", this::slow);
        server.setExecutor(java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor());
        server.start();
    }

    String url(String path) {
        return "http://127.0.0.1:" + server.getAddress().getPort() + path;
    }

    /** Answers after {@code ?ms=} milliseconds (default 5000). */
    private void slow(HttpExchange ex) throws IOException {
        String q = ex.getRequestURI().getQuery();
        long ms = q != null && q.startsWith("ms=") ? Long.parseLong(q.substring(3)) : 5000;
        try {
            Thread.sleep(ms);
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
        }
        byte[] out = "done".getBytes(StandardCharsets.UTF_8);
        try {
            ex.sendResponseHeaders(200, out.length);
            ex.getResponseBody().write(out);
        } catch (IOException _) {
            // the client went away (cancelled)
        }
        ex.close();
    }

    private void echo(HttpExchange ex) throws IOException {
        lastBody = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.ISO_8859_1);
        lastContentType = ex.getRequestHeaders().getFirst("Content-Type");
        lastAuthorization = ex.getRequestHeaders().getFirst("Authorization");
        String text = ex.getRequestMethod() + " " + ex.getRequestURI() + "\nX-Test=" + ex.getRequestHeaders().getFirst("X-Test");
        byte[] out = text.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "text/plain; charset=utf-8");
        ex.getResponseHeaders().add("Set-Cookie", "sid=abc; Path=/; HttpOnly");
        ex.sendResponseHeaders(200, out.length);
        ex.getResponseBody().write(out);
        ex.close();
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
