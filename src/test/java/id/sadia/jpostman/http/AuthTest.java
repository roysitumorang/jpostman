package id.sadia.jpostman.http;

import com.sun.net.httpserver.HttpServer;
import id.sadia.jpostman.AppContext;
import id.sadia.jpostman.model.AuthModel;
import id.sadia.jpostman.model.AuthType;
import id.sadia.jpostman.model.CollectionNode;
import id.sadia.jpostman.model.KeyValue;
import id.sadia.jpostman.model.RequestModel;
import id.sadia.jpostman.model.ResponseModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthTest {
    @Test
    void appliesBasicBearerAndApiKey() {
        RequestModel r = new RequestModel();
        r.url = "https://x.io/a";
        AuthApplier.apply(r, AuthModel.basic("Aladdin", "open sesame"));
        assertEquals("Basic QWxhZGRpbjpvcGVuIHNlc2FtZQ==", r.headers.get(0).value);

        RequestModel b = new RequestModel();
        AuthApplier.apply(b, AuthModel.bearer("t0k"));
        assertEquals("Bearer t0k", b.headers.get(0).value);

        RequestModel q = new RequestModel();
        q.url = "https://x.io/a?x=1";
        AuthModel key = new AuthModel(AuthType.API_KEY);
        key.keyName = "api key";
        key.keyValue = "v&1";
        key.keyIn = AuthModel.KeyLocation.QUERY;
        AuthApplier.apply(q, key);
        assertEquals("https://x.io/a?x=1&api+key=v%261", q.url);
    }

    @Test
    void explicitAuthorizationHeaderWins() {
        RequestModel r = new RequestModel();
        r.headers.add(new KeyValue("authorization", "Custom x"));
        AuthApplier.apply(r, AuthModel.bearer("t"));
        assertEquals(1, r.headers.size());
    }

    @Test
    void digestMatchesRfc2617Example() {
        Map<String, String> challenge = DigestAuth.parseChallenge("Digest realm=\"testrealm@host.com\", qop=\"auth,auth-int\", "
                + "nonce=\"dcd98b7102dd2f0e8b11d0f600bfb0c093\", opaque=\"5ccc069c403ebaf9f0171e9517f40e41\"");
        String header = DigestAuth.authorization(challenge, "GET", URI.create("http://host.com/dir/index.html"),
                "Mufasa", "Circle Of Life", "0a4f113b");
        assertTrue(header.contains("response=\"6629fae49393a05397450978507c4ef1\""), header);
        assertTrue(header.contains("opaque=\"5ccc069c403ebaf9f0171e9517f40e41\""));
    }

    @Test
    void executorAnswersDigestChallenge() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", ex -> {
            String auth = ex.getRequestHeaders().getFirst("Authorization");
            int code = 401;
            if (auth != null && auth.startsWith("Digest ")) {
                Map<String, String> p = DigestAuth.parseChallenge(auth);
                String ha1 = md5("u:r:p");
                String ha2 = md5(ex.getRequestMethod() + ":" + p.get("uri"));
                String expected = md5(ha1 + ":n1:" + p.get("nc") + ":" + p.get("cnonce") + ":auth:" + ha2);
                code = expected.equals(p.get("response")) && p.get("uri").equals("/secret?a=1") ? 200 : 403;
            } else {
                ex.getResponseHeaders().add("WWW-Authenticate", "Digest realm=\"r\", nonce=\"n1\", qop=\"auth\"");
            }
            ex.sendResponseHeaders(code, -1);
            ex.close();
        });
        server.start();
        try {
            RequestModel r = new RequestModel();
            r.url = "http://127.0.0.1:" + server.getAddress().getPort() + "/secret?a=1";
            AuthModel digest = AuthModel.basic("u", "p");
            digest.type = AuthType.DIGEST;
            r.auth = digest;
            ResponseModel resp = new HttpExecutor().send(r).result().get();
            assertEquals(200, resp.status);
        } finally {
            server.stop(0);
        }
    }

    @Test
    void inheritsFromNearestFolderOrCollection(@TempDir Path dir) {
        AppContext ctx = new AppContext(dir);
        CollectionNode col = ctx.collections().createCollection("C");
        col.auth = AuthModel.bearer("collection");
        CollectionNode folder = ctx.collections().addFolder(col, "F");
        RequestModel req = new RequestModel();
        ctx.collections().addRequest(folder, req);

        assertEquals("collection", ctx.effectiveAuth(req).token);
        folder.auth = AuthModel.bearer("folder");
        assertEquals("folder", ctx.effectiveAuth(req).token);
        req.auth = AuthModel.basic("own", "x");
        assertSame(req.auth, ctx.effectiveAuth(req));
        assertEquals(AuthType.NONE, ctx.effectiveAuth(new RequestModel()).type);
    }

    private static String md5(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("MD5").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
