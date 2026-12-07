package id.sadia.jpostman.http;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** HTTP Digest access authentication (RFC 7616), qop "auth" or legacy, MD5 or SHA-256, with -sess variants. */
public final class DigestAuth {
    private static final Pattern PARAM = Pattern.compile("(\\w+)\\s*=\\s*(?:\"((?:[^\"\\\\]|\\\\.)*)\"|([^\\s,]+))");
    private static final SecureRandom RANDOM = new SecureRandom();

    private DigestAuth() {
    }

    /** Parses a {@code WWW-Authenticate: Digest ...} header value, or returns null if it is not Digest. */
    public static Map<String, String> parseChallenge(String header) {
        if (header == null) {
            return null;
        }
        String h = header.trim();
        int idx = h.toLowerCase(Locale.ROOT).indexOf("digest ");
        if (idx < 0) {
            return null;
        }
        Map<String, String> params = new LinkedHashMap<>();
        Matcher m = PARAM.matcher(h.substring(idx + 7));
        while (m.find()) {
            String value = m.group(2) != null ? m.group(2).replaceAll("\\\\(.)", "$1") : m.group(3);
            params.put(m.group(1).toLowerCase(Locale.ROOT), value);
        }
        return params;
    }

    public static String authorization(Map<String, String> challenge, String method, URI uri,
                                       String username, String password) {
        return authorization(challenge, method, uri, username, password, newCnonce());
    }

    static String authorization(Map<String, String> challenge, String method, URI uri,
                                String username, String password, String cnonce) {
        String realm = challenge.getOrDefault("realm", "");
        String nonce = challenge.getOrDefault("nonce", "");
        String opaque = challenge.get("opaque");
        String algorithm = challenge.getOrDefault("algorithm", "MD5");
        String qopOptions = challenge.get("qop");
        String qop = null;
        if (qopOptions != null) {
            for (String q : qopOptions.split(",")) {
                if (q.trim().equalsIgnoreCase("auth")) {
                    qop = "auth";
                }
            }
        }
        String digestUri = uri.getRawPath() == null || uri.getRawPath().isEmpty() ? "/" : uri.getRawPath();
        if (uri.getRawQuery() != null) {
            digestUri += "?" + uri.getRawQuery();
        }
        String nc = "00000001";
        boolean sess = algorithm.toLowerCase(Locale.ROOT).endsWith("-sess");
        String hashName = algorithm.toUpperCase(Locale.ROOT).startsWith("SHA-256") ? "SHA-256" : "MD5";

        String ha1 = hash(hashName, username + ":" + realm + ":" + password);
        if (sess) {
            ha1 = hash(hashName, ha1 + ":" + nonce + ":" + cnonce);
        }
        String ha2 = hash(hashName, method + ":" + digestUri);
        String response = qop == null
                ? hash(hashName, ha1 + ":" + nonce + ":" + ha2)
                : hash(hashName, ha1 + ":" + nonce + ":" + nc + ":" + cnonce + ":" + qop + ":" + ha2);

        StringBuilder sb = new StringBuilder("Digest ");
        sb.append("username=\"").append(quote(username)).append("\", ");
        sb.append("realm=\"").append(quote(realm)).append("\", ");
        sb.append("nonce=\"").append(quote(nonce)).append("\", ");
        sb.append("uri=\"").append(quote(digestUri)).append("\", ");
        sb.append("algorithm=").append(algorithm).append(", ");
        if (qop != null) {
            sb.append("qop=").append(qop).append(", nc=").append(nc).append(", cnonce=\"").append(cnonce).append("\", ");
        }
        sb.append("response=\"").append(response).append("\"");
        if (opaque != null) {
            sb.append(", opaque=\"").append(quote(opaque)).append("\"");
        }
        return sb.toString();
    }

    private static String quote(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String newCnonce() {
        byte[] b = new byte[8];
        RANDOM.nextBytes(b);
        return HexFormat.of().formatHex(b);
    }

    static String hash(String algorithm, String text) {
        try {
            MessageDigest md = MessageDigest.getInstance(algorithm);
            return HexFormat.of().formatHex(md.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
