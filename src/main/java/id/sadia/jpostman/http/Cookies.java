package id.sadia.jpostman.http;

import id.sadia.jpostman.model.ResponseModel;

import java.net.HttpCookie;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Reads cookies set by a response. */
public final class Cookies {
    private Cookies() {
    }

    public record Cookie(String name, String value, String domain, String path, String expires,
                         boolean httpOnly, boolean secure) {
    }

    public static List<Cookie> fromResponse(ResponseModel r) {
        List<Cookie> out = new ArrayList<>();
        for (Map.Entry<String, List<String>> e : r.headers.entrySet()) {
            if (!e.getKey().equalsIgnoreCase("set-cookie")) {
                continue;
            }
            for (String header : e.getValue()) {
                try {
                    for (HttpCookie c : HttpCookie.parse("set-cookie:" + header)) {
                        String expires = c.getMaxAge() < 0 ? "Session" : c.getMaxAge() + " s";
                        out.add(new Cookie(c.getName(), c.getValue(), nz(c.getDomain()), nz(c.getPath()),
                                expires, c.isHttpOnly(), c.getSecure()));
                    }
                } catch (IllegalArgumentException ignored) {
                    // malformed cookie: skip it
                }
            }
        }
        return out;
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
