package id.sadia.jpostman.io;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import id.sadia.jpostman.model.AuthModel;
import id.sadia.jpostman.model.AuthType;
import id.sadia.jpostman.model.BodyType;
import id.sadia.jpostman.model.CollectionNode;
import id.sadia.jpostman.model.KeyValue;
import id.sadia.jpostman.model.RawLanguage;
import id.sadia.jpostman.model.RequestModel;
import id.sadia.jpostman.util.Json;
import id.sadia.jpostman.util.UrlUtil;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Writes a collection as an OpenAPI 3.0 document. */
public final class OpenApiExporter {
    private static final Pattern PATH_VAR = Pattern.compile("\\{\\{([^{}]+)}}|:([A-Za-z_][A-Za-z0-9_]*)");

    private OpenApiExporter() {
    }

    public static ObjectNode write(CollectionNode col) {
        ObjectNode root = Json.MAPPER.createObjectNode();
        root.put("openapi", "3.0.3");
        ObjectNode info = root.putObject("info");
        info.put("title", col.name);
        if (!col.description.isBlank()) {
            info.put("description", col.description);
        }
        info.put("version", "1.0.0");
        String server = serverUrl(col);
        root.putArray("servers").addObject().put("url", server);
        ArrayNode tags = root.putArray("tags");
        ObjectNode paths = root.putObject("paths");
        for (CollectionNode child : col.children) {
            if (child.isContainer()) {
                ObjectNode t = tags.addObject();
                t.put("name", child.name);
                if (!child.description.isBlank()) {
                    t.put("description", child.description);
                }
            }
            addNode(paths, child, child.isContainer() ? child.name : null);
        }
        if (tags.isEmpty()) {
            root.remove("tags");
        }
        ObjectNode scheme = securityScheme(col.auth);
        if (scheme != null) {
            root.putObject("components").putObject("securitySchemes").set("auth", scheme);
            root.putArray("security").addObject().putArray("auth");
        }
        return root;
    }

    private static void addNode(ObjectNode paths, CollectionNode node, String tag) {
        if (node.isContainer()) {
            node.children.forEach(c -> addNode(paths, c, tag));
            return;
        }
        RequestModel r = node.request;
        Set<String> pathParams = new LinkedHashSet<>();
        String path = toPath(r.url, pathParams);
        ObjectNode item = paths.has(path) ? (ObjectNode) paths.get(path) : paths.putObject(path);
        String method = r.method.name().toLowerCase(Locale.ROOT);
        if (item.has(method)) {
            return;
        }
        ObjectNode op = item.putObject(method);
        if (tag != null) {
            op.putArray("tags").add(tag);
        }
        op.put("summary", r.name);
        if (r.description != null && !r.description.isBlank()) {
            op.put("description", r.description);
        }
        ArrayNode params = op.putArray("parameters");
        for (String p : pathParams) {
            ObjectNode o = params.addObject();
            o.put("name", p);
            o.put("in", "path");
            o.put("required", true);
            o.putObject("schema").put("type", "string");
        }
        for (KeyValue kv : r.params) {
            params.add(param(kv, "query"));
        }
        for (KeyValue kv : KeyValue.active(r.headers)) {
            String k = kv.key.toLowerCase(Locale.ROOT);
            if (!k.equals("content-type") && !k.equals("accept") && !k.equals("authorization")) {
                params.add(param(kv, "header"));
            }
        }
        if (params.isEmpty()) {
            op.remove("parameters");
        }
        ObjectNode body = requestBody(r);
        if (body != null) {
            op.set("requestBody", body);
        }
        op.putObject("responses").putObject("200").put("description", "Successful response");
    }

    private static ObjectNode securityScheme(AuthModel auth) {
        if (auth == null) {
            return null;
        }
        ObjectNode s = Json.MAPPER.createObjectNode();
        switch (auth.type) {
            case BASIC, DIGEST, BEARER -> {
                s.put("type", "http");
                s.put("scheme", auth.type == AuthType.BASIC ? "basic" : auth.type == AuthType.DIGEST ? "digest" : "bearer");
            }
            case API_KEY -> {
                s.put("type", "apiKey");
                s.put("name", auth.keyName);
                s.put("in", auth.keyIn == AuthModel.KeyLocation.QUERY ? "query" : "header");
            }
            default -> {
                return null;
            }
        }
        return s;
    }

    private static ObjectNode param(KeyValue kv, String in) {
        ObjectNode o = Json.MAPPER.createObjectNode();
        o.put("name", kv.key);
        o.put("in", in);
        if (kv.description != null && !kv.description.isBlank()) {
            o.put("description", kv.description);
        }
        ObjectNode schema = o.putObject("schema");
        schema.put("type", "string");
        if (kv.value != null && !kv.value.isEmpty() && !kv.value.contains("{{")) {
            o.put("example", kv.value);
        }
        return o;
    }

    private static ObjectNode requestBody(RequestModel r) {
        ObjectNode rb = Json.MAPPER.createObjectNode();
        ObjectNode content = rb.putObject("content");
        switch (r.body.type) {
            case NONE -> {
                return null;
            }
            case RAW -> {
                ObjectNode media = content.putObject(r.body.rawLanguage.contentType());
                if (r.body.rawLanguage == RawLanguage.JSON && Json.isJson(r.body.raw)) {
                    try {
                        JsonNode ex = Json.MAPPER.readTree(r.body.raw);
                        media.set("schema", schemaOf(ex));
                        media.set("example", ex);
                    } catch (Exception _) {
                        media.put("example", r.body.raw);
                    }
                } else {
                    media.putObject("schema").put("type", "string");
                    if (!r.body.raw.isEmpty()) {
                        media.put("example", r.body.raw);
                    }
                }
            }
            case URLENCODED, FORM_DATA -> {
                boolean multipart = r.body.type == BodyType.FORM_DATA;
                ObjectNode schema = content.putObject(multipart ? "multipart/form-data"
                        : "application/x-www-form-urlencoded").putObject("schema");
                schema.put("type", "object");
                ObjectNode props = schema.putObject("properties");
                for (KeyValue kv : multipart ? r.body.formData : r.body.urlencoded) {
                    ObjectNode p = props.putObject(kv.key);
                    p.put("type", "string");
                    if (kv.file) {
                        p.put("format", "binary");
                    } else if (!kv.value.isEmpty()) {
                        p.put("example", kv.value);
                    }
                }
            }
            case BINARY -> content.putObject("application/octet-stream").putObject("schema")
                    .put("type", "string").put("format", "binary");
        }
        return rb;
    }

    /** Infers a simple JSON schema from an example value. */
    static ObjectNode schemaOf(JsonNode ex) {
        ObjectNode s = Json.MAPPER.createObjectNode();
        if (ex.isObject()) {
            s.put("type", "object");
            ObjectNode props = s.putObject("properties");
            ex.fields().forEachRemaining(e -> props.set(e.getKey(), schemaOf(e.getValue())));
        } else if (ex.isArray()) {
            s.put("type", "array");
            s.set("items", ex.isEmpty() ? Json.MAPPER.createObjectNode() : schemaOf(ex.get(0)));
        } else if (ex.isIntegralNumber()) {
            s.put("type", "integer");
        } else if (ex.isNumber()) {
            s.put("type", "number");
        } else if (ex.isBoolean()) {
            s.put("type", "boolean");
        } else {
            s.put("type", "string");
        }
        return s;
    }

    /** Path of a request URL relative to the server, with {{var}} and :var turned into {var}. */
    static String toPath(String url, Set<String> pathParams) {
        String base = UrlUtil.base(url);
        if (base.startsWith("{{")) {
            int end = base.indexOf("}}");
            base = end < 0 ? base : base.substring(end + 2);
        } else {
            int scheme = base.indexOf("://");
            String rest = scheme >= 0 ? base.substring(scheme + 3) : base;
            int slash = rest.indexOf('/');
            base = slash < 0 ? "" : rest.substring(slash);
        }
        if (!base.startsWith("/")) {
            base = "/" + base;
        }
        Matcher m = PATH_VAR.matcher(base);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String name = m.group(1) != null ? m.group(1).trim() : m.group(2);
            pathParams.add(name);
            m.appendReplacement(sb, Matcher.quoteReplacement("{" + name + "}"));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static String serverUrl(CollectionNode col) {
        for (KeyValue kv : col.variables) {
            if (kv.key.equalsIgnoreCase("baseUrl") && !kv.value.isBlank()) {
                return kv.value;
            }
        }
        RequestModel first = firstRequest(col);
        if (first != null) {
            String base = UrlUtil.base(first.url);
            if (base.startsWith("{{")) {
                return base.substring(0, base.indexOf("}}") + 2);
            }
            int scheme = base.indexOf("://");
            if (scheme > 0) {
                int slash = base.indexOf('/', scheme + 3);
                return slash < 0 ? base : base.substring(0, slash);
            }
        }
        return "/";
    }

    private static RequestModel firstRequest(CollectionNode n) {
        if (n.request != null) {
            return n.request;
        }
        for (CollectionNode c : n.children) {
            RequestModel r = firstRequest(c);
            if (r != null) {
                return r;
            }
        }
        return null;
    }
}
