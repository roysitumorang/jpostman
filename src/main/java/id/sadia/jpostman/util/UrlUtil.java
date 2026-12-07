package id.sadia.jpostman.util;

import id.sadia.jpostman.model.KeyValue;

import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Helpers for keeping the URL bar and the params table in sync, and for building URIs. */
public final class UrlUtil {
    private UrlUtil() {
    }

    /** The URL without its query string and fragment. */
    public static String base(String url) {
        if (url == null) {
            return "";
        }
        int q = url.indexOf('?');
        int h = url.indexOf('#');
        int end = url.length();
        if (q >= 0) {
            end = q;
        } else if (h >= 0) {
            end = h;
        }
        return url.substring(0, end);
    }

    /** The raw query string (without '?'), or empty. */
    public static String query(String url) {
        if (url == null) {
            return "";
        }
        int q = url.indexOf('?');
        if (q < 0) {
            return "";
        }
        int h = url.indexOf('#', q);
        return h < 0 ? url.substring(q + 1) : url.substring(q + 1, h);
    }

    /** Parses the query string of {@code url} into rows, as typed (no decoding). */
    public static List<KeyValue> parseQuery(String url) {
        List<KeyValue> out = new ArrayList<>();
        String q = query(url);
        if (q.isEmpty()) {
            return out;
        }
        for (String part : q.split("&", -1)) {
            if (part.isEmpty()) {
                continue;
            }
            int eq = part.indexOf('=');
            out.add(eq < 0 ? new KeyValue(part, "") : new KeyValue(part.substring(0, eq), part.substring(eq + 1)));
        }
        return out;
    }

    /** Rebuilds a URL from its base and the enabled param rows, as typed (no encoding). */
    public static String withQuery(String url, List<KeyValue> params) {
        StringBuilder sb = new StringBuilder(base(url));
        boolean first = true;
        for (KeyValue kv : params) {
            if (!kv.enabled || kv.isBlank()) {
                continue;
            }
            sb.append(first ? '?' : '&');
            first = false;
            sb.append(kv.key);
            if (kv.value != null && !kv.value.isEmpty()) {
                sb.append('=').append(kv.value);
            }
        }
        return sb.toString();
    }

    /** Builds a URI, adding http:// when no scheme is given and escaping characters URIs reject. */
    public static URI toUri(String url) {
        String u = url == null ? "" : url.trim();
        if (!u.matches("(?i)^[a-z][a-z0-9+.-]*://.*")) {
            u = "http://" + u;
        }
        return URI.create(escapeIllegal(u));
    }

    /** Percent-encodes characters that are not legal in a URI, leaving existing escapes alone. */
    public static String escapeIllegal(String s) {
        StringBuilder sb = new StringBuilder();
        byte[] bytes = s.getBytes(StandardCharsets.UTF_8);
        for (int i = 0; i < bytes.length; i++) {
            int b = bytes[i] & 0xff;
            char c = (char) b;
            boolean legal = b < 0x80 && (Character.isLetterOrDigit(c) || "-._~:/?#[]@!$&'()*+,;=".indexOf(c) >= 0);
            if (c == '%' && i + 2 < bytes.length && isHex(bytes[i + 1]) && isHex(bytes[i + 2])) {
                legal = true;
            }
            if (legal) {
                sb.append(c);
            } else {
                sb.append('%').append(String.format("%02X", b));
            }
        }
        return sb.toString();
    }

    private static boolean isHex(byte b) {
        return (b >= '0' && b <= '9') || (b >= 'a' && b <= 'f') || (b >= 'A' && b <= 'F');
    }

    public static String encode(String s) {
        return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8);
    }

    public static String decode(String s) {
        try {
            return URLDecoder.decode(s == null ? "" : s, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException _) {
            return s;
        }
    }
}
