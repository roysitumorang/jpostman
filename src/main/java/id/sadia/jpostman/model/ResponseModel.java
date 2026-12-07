package id.sadia.jpostman.model;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The result of sending a request. */
public class ResponseModel {
    public int status;
    public String statusText = "";
    public Map<String, List<String>> headers = new LinkedHashMap<>();
    public byte[] body = new byte[0];
    public long timeMillis;
    public String error;

    public boolean isError() {
        return error != null;
    }

    /** First header value matching {@code name}, case-insensitive. */
    public String header(String name) {
        for (Map.Entry<String, List<String>> e : headers.entrySet()) {
            if (e.getKey().equalsIgnoreCase(name) && !e.getValue().isEmpty()) {
                return e.getValue().get(0);
            }
        }
        return null;
    }

    public String contentType() {
        String ct = header("content-type");
        return ct == null ? "" : ct.toLowerCase(Locale.ROOT);
    }

    public Charset charset() {
        String ct = contentType();
        int i = ct.indexOf("charset=");
        if (i >= 0) {
            String cs = ct.substring(i + 8).split("[;\\s]")[0].replace("\"", "");
            try {
                return Charset.forName(cs);
            } catch (Exception ignored) {
                // fall through to UTF-8
            }
        }
        return StandardCharsets.UTF_8;
    }

    public String bodyText() {
        return new String(body, charset());
    }
}
