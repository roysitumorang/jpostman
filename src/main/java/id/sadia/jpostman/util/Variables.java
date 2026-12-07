package id.sadia.jpostman.util;

import id.sadia.jpostman.model.AuthModel;
import id.sadia.jpostman.model.BodyModel;
import id.sadia.jpostman.model.KeyValue;
import id.sadia.jpostman.model.RequestModel;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** {@code {{name}}} substitution, including a few dynamic variables such as {@code {{$guid}}}. */
public final class Variables {
    private static final Pattern VAR = Pattern.compile("\\{\\{\\s*([^{}\\s]+)\\s*}}");
    private static final int MAX_DEPTH = 5;

    private Variables() {
    }

    /** Replaces known variables; unknown ones are left as typed. Values may reference other variables. */
    public static String resolve(String text, Map<String, String> vars) {
        if (text == null || !text.contains("{{")) {
            return text;
        }
        String cur = text;
        for (int depth = 0; depth < MAX_DEPTH; depth++) {
            String next = resolveOnce(cur, vars);
            if (next.equals(cur)) {
                break;
            }
            cur = next;
        }
        return cur;
    }

    private static String resolveOnce(String text, Map<String, String> vars) {
        Matcher m = VAR.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String name = m.group(1);
            String value = name.startsWith("$") ? dynamic(name) : vars.get(name);
            m.appendReplacement(sb, Matcher.quoteReplacement(value != null ? value : m.group()));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static String dynamic(String name) {
        return switch (name) {
            case "$guid", "$randomUUID" -> UUID.randomUUID().toString();
            case "$timestamp" -> String.valueOf(Instant.now().getEpochSecond());
            case "$isoTimestamp" -> Instant.now().toString();
            case "$randomInt" -> String.valueOf(ThreadLocalRandom.current().nextInt(0, 1001));
            default -> null;
        };
    }

    /** Names of variables used in {@code text} that are not defined (dynamic ones excluded). */
    public static Set<String> unresolved(String text, Map<String, String> vars) {
        Set<String> out = new TreeSet<>();
        if (text == null) {
            return out;
        }
        Matcher m = VAR.matcher(resolve(text, vars));
        while (m.find()) {
            if (!m.group(1).startsWith("$")) {
                out.add(m.group(1));
            }
        }
        return out;
    }

    /** A copy of {@code req} with variables resolved in the URL, params, headers and body. */
    public static RequestModel resolveRequest(RequestModel req, Map<String, String> vars) {
        RequestModel r = req.copy();
        r.url = resolve(r.url, vars);
        resolveAll(r.params, vars);
        resolveAll(r.headers, vars);
        BodyModel b = r.body;
        b.raw = resolve(b.raw, vars);
        b.binaryPath = resolve(b.binaryPath, vars);
        resolveAll(b.formData, vars);
        resolveAll(b.urlencoded, vars);
        return r;
    }

    /** A copy of {@code auth} with variables resolved in all fields. */
    public static AuthModel resolveAuth(AuthModel auth, Map<String, String> vars) {
        if (auth == null) {
            return null;
        }
        AuthModel a = auth.copy();
        a.username = resolve(a.username, vars);
        a.password = resolve(a.password, vars);
        a.token = resolve(a.token, vars);
        a.keyName = resolve(a.keyName, vars);
        a.keyValue = resolve(a.keyValue, vars);
        return a;
    }

    private static void resolveAll(List<KeyValue> rows, Map<String, String> vars) {
        for (KeyValue kv : rows) {
            kv.key = resolve(kv.key, vars);
            kv.value = resolve(kv.value, vars);
        }
    }
}
