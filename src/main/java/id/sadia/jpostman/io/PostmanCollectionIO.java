package id.sadia.jpostman.io;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import id.sadia.jpostman.model.AuthType;
import id.sadia.jpostman.model.BodyModel;
import id.sadia.jpostman.model.BodyType;
import id.sadia.jpostman.model.CollectionNode;
import id.sadia.jpostman.model.HttpMethod;
import id.sadia.jpostman.model.KeyValue;
import id.sadia.jpostman.model.RawLanguage;
import id.sadia.jpostman.model.RequestModel;
import id.sadia.jpostman.model.ResponseExample;
import id.sadia.jpostman.util.Json;
import id.sadia.jpostman.util.UrlUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Reads and writes Postman Collection Format v2.0/v2.1 JSON. */
public final class PostmanCollectionIO {
    public static final String SCHEMA_V21 = "https://schema.getpostman.com/json/collection/v2.1.0/collection.json";

    private PostmanCollectionIO() {
    }

    public static boolean matches(JsonNode root) {
        JsonNode info = root.path("info");
        return info.has("_postman_id") || info.path("schema").asText("").contains("getpostman.com/json/collection");
    }

    // ---------------------------------------------------------------- import

    public static CollectionNode read(JsonNode root) {
        JsonNode info = root.path("info");
        CollectionNode col = CollectionNode.collection(info.path("name").asText("Imported collection"));
        col.description = description(info.path("description"));
        col.variables = variables(root.path("variable"));
        col.auth = PostmanAuth.read(root.path("auth"), AuthType.NONE);
        readItems(root.path("item"), col);
        return col;
    }

    private static void readItems(JsonNode items, CollectionNode parent) {
        for (JsonNode it : items) {
            if (it.has("item")) {
                CollectionNode folder = CollectionNode.folder(it.path("name").asText("Folder"));
                folder.description = description(it.path("description"));
                folder.auth = PostmanAuth.read(it.path("auth"), AuthType.INHERIT);
                readItems(it.path("item"), folder);
                parent.children.add(folder);
            } else {
                RequestModel r = readRequest(it);
                CollectionNode n = CollectionNode.request(r);
                n.description = r.description;
                for (JsonNode resp : it.path("response")) {
                    n.examples.add(readExample(resp, r));
                }
                parent.children.add(n);
            }
        }
    }

    static RequestModel readRequest(JsonNode item) {
        RequestModel r = new RequestModel();
        r.name = item.path("name").asText("Request");
        JsonNode rq = item.path("request");
        if (rq.isTextual()) {
            r.url = rq.asText();
            r.params = UrlUtil.parseQuery(r.url);
            return r;
        }
        r.method = HttpMethod.parse(rq.path("method").asText("GET"));
        r.description = description(rq.path("description"));
        JsonNode url = rq.path("url");
        r.url = url.isTextual() ? url.asText() : url.path("raw").asText(rawFromParts(url));
        r.params = UrlUtil.parseQuery(r.url);
        for (JsonNode q : url.path("query")) {
            if (q.path("disabled").asBoolean(false)) {
                KeyValue kv = new KeyValue(q.path("key").asText(""), q.path("value").asText(""));
                kv.enabled = false;
                r.params.add(kv);
            }
        }
        r.headers = keyValues(rq.path("header"));
        r.body = readBody(rq.path("body"));
        r.auth = PostmanAuth.read(rq.path("auth"), AuthType.INHERIT);
        return r;
    }

    /** Reads one entry of an item's {@code response} array (a saved example). */
    static ResponseExample readExample(JsonNode resp, RequestModel fallback) {
        ResponseExample ex = new ResponseExample();
        ex.status = resp.path("code").asInt(0);
        ex.statusText = resp.path("status").asText("");
        ex.name = resp.path("name").asText((ex.status + " " + ex.statusText).trim());
        JsonNode original = resp.path("originalRequest");
        if (original.isMissingNode() || original.isNull()) {
            ex.request = fallback.copy();
        } else {
            ObjectNode wrapper = Json.MAPPER.createObjectNode();
            wrapper.put("name", fallback.name);
            wrapper.set("request", original);
            ex.request = readRequest(wrapper);
            ex.request.id = fallback.id;
        }
        ex.headers = keyValues(resp.path("header"));
        ex.body = resp.path("body").isNull() ? "" : resp.path("body").asText("");
        ex.savedAt = 0;
        return ex;
    }

    private static String rawFromParts(JsonNode url) {
        StringBuilder sb = new StringBuilder();
        if (url.has("protocol")) {
            sb.append(url.path("protocol").asText()).append("://");
        }
        sb.append(join(url.path("host"), "."));
        if (url.has("port")) {
            sb.append(':').append(url.path("port").asText());
        }
        String path = join(url.path("path"), "/");
        if (!path.isEmpty()) {
            sb.append('/').append(path);
        }
        return sb.toString();
    }

    private static String join(JsonNode n, String sep) {
        if (n.isTextual()) {
            return n.asText();
        }
        List<String> parts = new ArrayList<>();
        n.forEach(p -> parts.add(p.asText()));
        return String.join(sep, parts);
    }

    private static BodyModel readBody(JsonNode body) {
        BodyModel b = new BodyModel();
        if (body.isMissingNode() || body.path("disabled").asBoolean(false)) {
            return b;
        }
        switch (body.path("mode").asText("")) {
            case "raw" -> {
                b.type = BodyType.RAW;
                b.raw = body.path("raw").asText("");
                String lang = body.path("options").path("raw").path("language").asText("");
                b.rawLanguage = switch (lang) {
                    case "json" -> RawLanguage.JSON;
                    case "xml" -> RawLanguage.XML;
                    case "html" -> RawLanguage.HTML;
                    case "javascript" -> RawLanguage.JAVASCRIPT;
                    case "text" -> RawLanguage.TEXT;
                    default -> Json.isJson(b.raw) ? RawLanguage.JSON : RawLanguage.TEXT;
                };
            }
            case "urlencoded" -> {
                b.type = BodyType.URLENCODED;
                b.urlencoded = keyValues(body.path("urlencoded"));
            }
            case "formdata" -> {
                b.type = BodyType.FORM_DATA;
                for (JsonNode f : body.path("formdata")) {
                    KeyValue kv = new KeyValue(f.path("key").asText(""), "");
                    kv.enabled = !f.path("disabled").asBoolean(false);
                    kv.description = description(f.path("description"));
                    if ("file".equals(f.path("type").asText())) {
                        kv.file = true;
                        JsonNode src = f.path("src");
                        kv.value = src.isArray() ? (src.isEmpty() ? "" : src.get(0).asText()) : src.asText("");
                    } else {
                        kv.value = f.path("value").asText("");
                    }
                    b.formData.add(kv);
                }
            }
            case "file" -> {
                b.type = BodyType.BINARY;
                b.binaryPath = body.path("file").path("src").asText("");
            }
            case "graphql" -> {
                b.type = BodyType.RAW;
                b.rawLanguage = RawLanguage.JSON;
                ObjectNode gql = Json.MAPPER.createObjectNode();
                gql.put("query", body.path("graphql").path("query").asText(""));
                String vars = body.path("graphql").path("variables").asText("");
                try {
                    gql.set("variables", vars.isBlank() ? Json.MAPPER.createObjectNode() : Json.MAPPER.readTree(vars));
                } catch (Exception _) {
                    gql.put("variables", vars);
                }
                b.raw = gql.toPrettyString();
            }
            default -> {
            }
        }
        return b;
    }

    static List<KeyValue> keyValues(JsonNode arr) {
        List<KeyValue> out = new ArrayList<>();
        for (JsonNode n : arr) {
            KeyValue kv = new KeyValue(n.path("key").asText(""), n.path("value").asText(""));
            kv.enabled = !n.path("disabled").asBoolean(false) && n.path("enabled").asBoolean(true);
            kv.description = description(n.path("description"));
            out.add(kv);
        }
        return out;
    }

    static List<KeyValue> variables(JsonNode arr) {
        return keyValues(arr);
    }

    static String description(JsonNode d) {
        if (d.isTextual()) {
            return d.asText();
        }
        return d.path("content").asText("");
    }

    // ---------------------------------------------------------------- export

    public static ObjectNode write(CollectionNode col) {
        ObjectNode root = Json.MAPPER.createObjectNode();
        ObjectNode info = root.putObject("info");
        info.put("_postman_id", UUID.randomUUID().toString());
        info.put("name", col.name);
        if (!col.description.isBlank()) {
            info.put("description", col.description);
        }
        info.put("schema", SCHEMA_V21);
        root.set("item", writeItems(col.children));
        if (!col.variables.isEmpty()) {
            root.set("variable", writeKeyValues(col.variables));
        }
        ObjectNode auth = PostmanAuth.write(col.auth);
        if (auth != null) {
            root.set("auth", auth);
        }
        return root;
    }

    private static ArrayNode writeItems(List<CollectionNode> nodes) {
        ArrayNode arr = Json.MAPPER.createArrayNode();
        for (CollectionNode n : nodes) {
            ObjectNode it = arr.addObject();
            it.put("name", n.name);
            if (n.kind == CollectionNode.Kind.REQUEST) {
                it.set("request", writeRequest(n.request));
                ArrayNode responses = it.putArray("response");
                for (ResponseExample ex : n.examples) {
                    responses.add(writeExample(ex, n.request));
                }
            } else {
                if (!n.description.isBlank()) {
                    it.put("description", n.description);
                }
                it.set("item", writeItems(n.children));
                ObjectNode auth = PostmanAuth.write(n.auth);
                if (auth != null) {
                    it.set("auth", auth);
                }
            }
        }
        return arr;
    }

    /** One entry of an item's {@code response} array, in Postman's example format. */
    static ObjectNode writeExample(ResponseExample ex, RequestModel fallback) {
        ObjectNode o = Json.MAPPER.createObjectNode();
        o.put("name", ex.name);
        o.set("originalRequest", writeRequest(ex.request != null ? ex.request : fallback));
        o.put("status", ex.statusText == null ? "" : ex.statusText);
        o.put("code", ex.status);
        o.put("_postman_previewlanguage", previewLanguage(ex));
        ArrayNode header = o.putArray("header");
        for (KeyValue kv : ex.headers) {
            header.addObject().put("key", kv.key).put("value", kv.value);
        }
        o.putArray("cookie");
        o.put("body", ex.body == null ? "" : ex.body);
        return o;
    }

    private static String previewLanguage(ResponseExample ex) {
        String ct = "";
        for (KeyValue kv : ex.headers) {
            if ("content-type".equalsIgnoreCase(kv.key)) {
                ct = kv.value.toLowerCase(java.util.Locale.ROOT);
            }
        }
        if (ct.contains("json")) {
            return "json";
        }
        if (ct.contains("html")) {
            return "html";
        }
        if (ct.contains("xml")) {
            return "xml";
        }
        if (ct.contains("javascript")) {
            return "javascript";
        }
        return "text";
    }

    static ObjectNode writeRequest(RequestModel r) {
        ObjectNode rq = Json.MAPPER.createObjectNode();
        rq.put("method", r.method.name());
        ObjectNode auth = PostmanAuth.write(r.auth);
        if (auth != null) {
            rq.set("auth", auth);
        }
        rq.set("header", writeKeyValues(r.headers));
        ObjectNode body = writeBody(r.body);
        if (body != null) {
            rq.set("body", body);
        }
        rq.set("url", writeUrl(r));
        if (r.description != null && !r.description.isBlank()) {
            rq.put("description", r.description);
        }
        return rq;
    }

    private static ObjectNode writeUrl(RequestModel r) {
        ObjectNode url = Json.MAPPER.createObjectNode();
        url.put("raw", r.url);
        String base = UrlUtil.base(r.url);
        int scheme = base.indexOf("://");
        if (scheme > 0) {
            url.put("protocol", base.substring(0, scheme));
            base = base.substring(scheme + 3);
        }
        int slash = base.indexOf('/');
        String host = slash < 0 ? base : base.substring(0, slash);
        String path = slash < 0 ? "" : base.substring(slash + 1);
        int colon = host.lastIndexOf(':');
        if (colon > 0 && !host.endsWith("}}") && host.substring(colon + 1).matches("\\d+")) {
            url.put("port", host.substring(colon + 1));
            host = host.substring(0, colon);
        }
        ArrayNode hostArr = url.putArray("host");
        if (host.startsWith("{{")) {
            hostArr.add(host);
        } else {
            for (String h : host.split("\\.")) {
                hostArr.add(h);
            }
        }
        if (!path.isEmpty()) {
            ArrayNode pathArr = url.putArray("path");
            for (String p : path.split("/", -1)) {
                pathArr.add(p);
            }
        }
        if (!r.params.isEmpty()) {
            ArrayNode q = url.putArray("query");
            for (KeyValue kv : r.params) {
                ObjectNode o = q.addObject();
                o.put("key", kv.key);
                o.put("value", kv.value);
                if (!kv.enabled) {
                    o.put("disabled", true);
                }
            }
        }
        return url;
    }

    private static ObjectNode writeBody(BodyModel b) {
        ObjectNode body = Json.MAPPER.createObjectNode();
        switch (b.type) {
            case NONE -> {
                return null;
            }
            case RAW -> {
                body.put("mode", "raw");
                body.put("raw", b.raw);
                body.putObject("options").putObject("raw").put("language", switch (b.rawLanguage) {
                    case JSON -> "json";
                    case XML -> "xml";
                    case HTML -> "html";
                    case JAVASCRIPT -> "javascript";
                    case TEXT -> "text";
                });
            }
            case URLENCODED -> {
                body.put("mode", "urlencoded");
                body.set("urlencoded", writeKeyValues(b.urlencoded));
            }
            case FORM_DATA -> {
                body.put("mode", "formdata");
                ArrayNode arr = body.putArray("formdata");
                for (KeyValue kv : b.formData) {
                    ObjectNode o = arr.addObject();
                    o.put("key", kv.key);
                    if (kv.file) {
                        o.put("type", "file");
                        o.put("src", kv.value);
                    } else {
                        o.put("type", "text");
                        o.put("value", kv.value);
                    }
                    if (!kv.enabled) {
                        o.put("disabled", true);
                    }
                }
            }
            case BINARY -> {
                body.put("mode", "file");
                body.putObject("file").put("src", b.binaryPath);
            }
        }
        return body;
    }

    static ArrayNode writeKeyValues(List<KeyValue> rows) {
        ArrayNode arr = Json.MAPPER.createArrayNode();
        for (KeyValue kv : rows) {
            ObjectNode o = arr.addObject();
            o.put("key", kv.key);
            o.put("value", kv.value);
            if (!kv.enabled) {
                o.put("disabled", true);
            }
            if (kv.description != null && !kv.description.isBlank()) {
                o.put("description", kv.description);
            }
        }
        return arr;
    }
}
