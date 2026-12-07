package id.sadia.jpostman.io;

import id.sadia.jpostman.model.AuthModel;
import id.sadia.jpostman.model.AuthType;
import id.sadia.jpostman.model.BodyModel;
import id.sadia.jpostman.model.BodyType;
import id.sadia.jpostman.model.HttpMethod;
import id.sadia.jpostman.model.KeyValue;
import id.sadia.jpostman.model.RawLanguage;
import id.sadia.jpostman.model.RequestModel;
import id.sadia.jpostman.util.Json;
import id.sadia.jpostman.util.UrlUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Parses a cURL command line into a {@link RequestModel}. */
public final class CurlParser {
    /** Options that take a value we do not use. */
    private static final Set<String> IGNORED_WITH_ARG = Set.of("-o", "--output", "-m", "--max-time",
            "--connect-timeout", "-x", "--proxy", "-c", "--cookie-jar", "--retry", "-w", "--write-out",
            "--cacert", "--cert", "--key", "-E", "-T", "--upload-file", "--resolve", "--limit-rate");

    private CurlParser() {
    }

    public static boolean looksLikeCurl(String text) {
        return text != null && text.trim().matches("(?s)^curl\\s.*");
    }

    public static RequestModel parse(String command) {
        List<String> args = tokenize(command);
        if (args.isEmpty() || !args.get(0).equals("curl")) {
            throw new IllegalArgumentException("Not a curl command");
        }
        RequestModel r = new RequestModel();
        List<KeyValue> headers = new ArrayList<>();
        List<String> data = new ArrayList<>();
        List<String> urlencoded = new ArrayList<>();
        List<KeyValue> form = new ArrayList<>();
        String method = null;
        String url = null;
        String binary = null;
        boolean get = false;
        boolean digest = false;
        AuthModel auth = null;

        for (int i = 1; i < args.size(); i++) {
            String a = args.get(i);
            String next = i + 1 < args.size() ? args.get(i + 1) : "";
            // Support --opt=value as well as --opt value.
            if (a.startsWith("--") && a.contains("=")) {
                next = a.substring(a.indexOf('=') + 1);
                a = a.substring(0, a.indexOf('='));
                i--;
            }
            switch (a) {
                case "-X", "--request" -> {
                    method = next;
                    i++;
                }
                case "-H", "--header" -> {
                    int c = next.indexOf(':');
                    if (c > 0) {
                        headers.add(new KeyValue(next.substring(0, c).trim(), next.substring(c + 1).trim()));
                    }
                    i++;
                }
                case "-d", "--data", "--data-raw", "--data-ascii" -> {
                    data.add(next);
                    i++;
                }
                case "--data-binary" -> {
                    if (next.startsWith("@")) {
                        binary = next.substring(1);
                    } else {
                        data.add(next);
                    }
                    i++;
                }
                case "--data-urlencode" -> {
                    urlencoded.add(next);
                    i++;
                }
                case "--json" -> {
                    data.add(next);
                    headers.add(new KeyValue("Content-Type", "application/json"));
                    headers.add(new KeyValue("Accept", "application/json"));
                    i++;
                }
                case "-F", "--form", "--form-string" -> {
                    int eq = next.indexOf('=');
                    if (eq > 0) {
                        KeyValue kv = new KeyValue(next.substring(0, eq), next.substring(eq + 1));
                        if (a.startsWith("-F") || a.equals("--form")) {
                            if (kv.value.startsWith("@")) {
                                kv.file = true;
                                kv.value = kv.value.substring(1).split(";")[0];
                            }
                        }
                        form.add(kv);
                    }
                    i++;
                }
                case "-u", "--user" -> {
                    int c = next.indexOf(':');
                    auth = AuthModel.basic(c < 0 ? next : next.substring(0, c), c < 0 ? "" : next.substring(c + 1));
                    i++;
                }
                case "--digest" -> digest = true;
                case "-A", "--user-agent" -> {
                    headers.add(new KeyValue("User-Agent", next));
                    i++;
                }
                case "-b", "--cookie" -> {
                    headers.add(new KeyValue("Cookie", next));
                    i++;
                }
                case "-e", "--referer" -> {
                    headers.add(new KeyValue("Referer", next));
                    i++;
                }
                case "--url" -> {
                    url = next;
                    i++;
                }
                case "-G", "--get" -> get = true;
                case "-I", "--head" -> method = "HEAD";
                default -> {
                    if (IGNORED_WITH_ARG.contains(a)) {
                        i++;
                    } else if (!a.startsWith("-") && url == null) {
                        url = a;
                    }
                }
            }
        }
        if (url == null) {
            throw new IllegalArgumentException("No URL found in curl command");
        }
        boolean hasBody = !data.isEmpty() || !urlencoded.isEmpty() || !form.isEmpty() || binary != null;
        if (get && (!data.isEmpty() || !urlencoded.isEmpty())) {
            List<String> q = new ArrayList<>(data);
            q.addAll(urlencoded);
            url += (url.contains("?") ? "&" : "?") + String.join("&", q);
            data.clear();
            urlencoded.clear();
            hasBody = !form.isEmpty() || binary != null;
        }
        r.url = url;
        r.params = UrlUtil.parseQuery(url);
        r.method = method != null ? HttpMethod.parse(method) : hasBody ? HttpMethod.POST : HttpMethod.GET;
        r.headers = headers;
        r.body = body(headers, data, urlencoded, form, binary);
        if (auth != null) {
            if (digest) {
                auth.type = AuthType.DIGEST;
            }
            r.auth = auth;
        }
        return r;
    }

    private static BodyModel body(List<KeyValue> headers, List<String> data, List<String> urlencoded,
                                  List<KeyValue> form, String binary) {
        BodyModel b = new BodyModel();
        String contentType = headers.stream().filter(h -> h.key.equalsIgnoreCase("content-type"))
                .map(h -> h.value.toLowerCase()).findFirst().orElse("");
        if (!form.isEmpty()) {
            b.type = BodyType.FORM_DATA;
            b.formData = form;
        } else if (binary != null) {
            b.type = BodyType.BINARY;
            b.binaryPath = binary;
        } else if (!urlencoded.isEmpty() || (!data.isEmpty() && isFormData(data, contentType))) {
            b.type = BodyType.URLENCODED;
            for (String part : data) {
                b.urlencoded.addAll(pairs(part, true));
            }
            for (String part : urlencoded) {
                b.urlencoded.addAll(pairs(part, false));
            }
        } else if (!data.isEmpty()) {
            String text = String.join("&", data);
            b.type = BodyType.RAW;
            b.raw = text;
            b.rawLanguage = contentType.contains("json") || Json.isJson(text) ? RawLanguage.JSON
                    : contentType.contains("xml") || text.trim().startsWith("<") ? RawLanguage.XML
                    : contentType.contains("html") ? RawLanguage.HTML : RawLanguage.TEXT;
        }
        return b;
    }

    private static boolean isFormData(List<String> data, String contentType) {
        if (contentType.contains("x-www-form-urlencoded")) {
            return true;
        }
        if (!contentType.isEmpty()) {
            return false;
        }
        return data.stream().allMatch(d -> d.matches("[^=&\\s{}\\[\\]\"]+=[^&\\s]*(&[^=&\\s]+=[^&\\s]*)*"));
    }

    private static List<KeyValue> pairs(String s, boolean decode) {
        List<KeyValue> out = new ArrayList<>();
        for (String p : s.split("&")) {
            if (p.isEmpty()) {
                continue;
            }
            int eq = p.indexOf('=');
            String k = eq < 0 ? p : p.substring(0, eq);
            String v = eq < 0 ? "" : p.substring(eq + 1);
            out.add(decode ? new KeyValue(UrlUtil.decode(k), UrlUtil.decode(v)) : new KeyValue(k, v));
        }
        return out;
    }

    /** Splits a shell command into words, handling quotes, escapes and line continuations. */
    static List<String> tokenize(String cmd) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inWord = false;
        char quote = 0;
        for (int i = 0; i < cmd.length(); i++) {
            char c = cmd.charAt(i);
            if (quote == '\'') {
                if (c == '\'') {
                    quote = 0;
                } else {
                    cur.append(c);
                }
            } else if (quote == '"') {
                if (c == '"') {
                    quote = 0;
                } else if (c == '\\' && i + 1 < cmd.length() && "\"\\$`\n".indexOf(cmd.charAt(i + 1)) >= 0) {
                    cur.append(cmd.charAt(++i));
                } else {
                    cur.append(c);
                }
            } else if (c == '\'' || c == '"') {
                quote = c;
                inWord = true;
            } else if (c == '$' && i + 1 < cmd.length() && cmd.charAt(i + 1) == '\'') {
                // $'...' ANSI-C quoting (as produced by browsers' "copy as cURL")
                int end = i + 2;
                StringBuilder sb = new StringBuilder();
                while (end < cmd.length() && cmd.charAt(end) != '\'') {
                    char d = cmd.charAt(end);
                    if (d == '\\' && end + 1 < cmd.length()) {
                        char e = cmd.charAt(++end);
                        sb.append(switch (e) {
                            case 'n' -> '\n';
                            case 't' -> '\t';
                            case 'r' -> '\r';
                            default -> e;
                        });
                    } else {
                        sb.append(d);
                    }
                    end++;
                }
                cur.append(sb);
                i = end;
                inWord = true;
            } else if (c == '\\' && i + 1 < cmd.length()) {
                char n = cmd.charAt(++i);
                if (n == '\n' || n == '\r') {
                    if (n == '\r' && i + 1 < cmd.length() && cmd.charAt(i + 1) == '\n') {
                        i++;
                    }
                    continue;
                }
                cur.append(n);
                inWord = true;
            } else if (Character.isWhitespace(c)) {
                if (inWord) {
                    out.add(cur.toString());
                    cur.setLength(0);
                    inWord = false;
                }
            } else {
                cur.append(c);
                inWord = true;
            }
        }
        if (inWord) {
            out.add(cur.toString());
        }
        return out;
    }
}
