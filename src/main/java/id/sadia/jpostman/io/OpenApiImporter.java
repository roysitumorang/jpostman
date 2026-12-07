package id.sadia.jpostman.io;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import id.sadia.jpostman.model.AuthModel;
import id.sadia.jpostman.model.AuthType;
import id.sadia.jpostman.model.BodyModel;
import id.sadia.jpostman.model.BodyType;
import id.sadia.jpostman.model.CollectionNode;
import id.sadia.jpostman.model.HttpMethod;
import id.sadia.jpostman.model.KeyValue;
import id.sadia.jpostman.model.RawLanguage;
import id.sadia.jpostman.model.RequestModel;
import id.sadia.jpostman.util.Json;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Builds a collection from an OpenAPI 3.x or Swagger 2.0 document (JSON or YAML tree). */
public final class OpenApiImporter {
    private static final List<String> METHODS = List.of("get", "post", "put", "patch", "delete", "head", "options");
    private static final int MAX_DEPTH = 8;

    private final JsonNode root;
    private final boolean swagger2;

    private OpenApiImporter(JsonNode root) {
        this.root = root;
        this.swagger2 = root.has("swagger");
    }

    public static boolean matches(JsonNode root) {
        return root.has("openapi") || root.has("swagger");
    }

    public static CollectionNode read(JsonNode root) {
        return new OpenApiImporter(root).build();
    }

    private CollectionNode build() {
        JsonNode info = root.path("info");
        CollectionNode col = CollectionNode.collection(info.path("title").asText("Imported API"));
        col.description = info.path("description").asText("");
        col.variables.add(new KeyValue("baseUrl", baseUrl()));
        col.auth = securityAuth();
        Map<String, CollectionNode> folders = new LinkedHashMap<>();
        for (JsonNode tag : root.path("tags")) {
            CollectionNode f = CollectionNode.folder(tag.path("name").asText());
            f.description = tag.path("description").asText("");
            folders.put(f.name, f);
        }
        List<CollectionNode> untagged = new ArrayList<>();
        Iterator<Map.Entry<String, JsonNode>> paths = root.path("paths").fields();
        while (paths.hasNext()) {
            Map.Entry<String, JsonNode> p = paths.next();
            JsonNode pathItem = deref(p.getValue());
            for (String m : METHODS) {
                if (!pathItem.has(m)) {
                    continue;
                }
                JsonNode op = pathItem.path(m);
                RequestModel r = request(p.getKey(), m, op, pathItem.path("parameters"));
                CollectionNode node = CollectionNode.request(r);
                node.description = r.description;
                String tag = op.path("tags").path(0).asText("");
                if (tag.isEmpty()) {
                    untagged.add(node);
                } else {
                    folders.computeIfAbsent(tag, CollectionNode::folder).children.add(node);
                }
            }
        }
        folders.values().stream().filter(f -> !f.children.isEmpty()).forEach(col.children::add);
        col.children.addAll(untagged);
        return col;
    }

    /** Maps the first supported security scheme to collection auth with {{variable}} placeholders. */
    private AuthModel securityAuth() {
        JsonNode schemes = swagger2 ? root.path("securityDefinitions") : root.path("components").path("securitySchemes");
        Iterator<Map.Entry<String, JsonNode>> it = schemes.fields();
        while (it.hasNext()) {
            JsonNode s = deref(it.next().getValue());
            String type = s.path("type").asText();
            String scheme = s.path("scheme").asText("").toLowerCase();
            if ((type.equals("http") && scheme.equals("basic")) || type.equals("basic")) {
                return AuthModel.basic("{{username}}", "{{password}}");
            }
            if (type.equals("http") && scheme.equals("bearer") || type.equals("oauth2") || type.equals("openIdConnect")) {
                return AuthModel.bearer("{{token}}");
            }
            if (type.equals("http") && scheme.equals("digest")) {
                AuthModel a = AuthModel.basic("{{username}}", "{{password}}");
                a.type = AuthType.DIGEST;
                return a;
            }
            if (type.equals("apiKey") && !s.path("in").asText().equals("cookie")) {
                AuthModel a = new AuthModel(AuthType.API_KEY);
                a.keyName = s.path("name").asText("X-API-Key");
                a.keyValue = "{{apiKey}}";
                a.keyIn = s.path("in").asText().equals("query") ? AuthModel.KeyLocation.QUERY : AuthModel.KeyLocation.HEADER;
                return a;
            }
        }
        return new AuthModel(AuthType.NONE);
    }

    private String baseUrl() {
        if (swagger2) {
            String scheme = root.path("schemes").path(0).asText("https");
            String host = root.path("host").asText("localhost");
            return scheme + "://" + host + root.path("basePath").asText("");
        }
        JsonNode server = root.path("servers").path(0);
        String url = server.path("url").asText("/");
        Iterator<Map.Entry<String, JsonNode>> vars = server.path("variables").fields();
        while (vars.hasNext()) {
            Map.Entry<String, JsonNode> v = vars.next();
            url = url.replace("{" + v.getKey() + "}", v.getValue().path("default").asText(""));
        }
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private RequestModel request(String path, String method, JsonNode op, JsonNode commonParams) {
        RequestModel r = new RequestModel();
        r.method = HttpMethod.parse(method);
        r.name = op.path("summary").asText(op.path("operationId").asText(method.toUpperCase() + " " + path));
        r.description = op.path("description").asText("");
        String url = "{{baseUrl}}" + path.replaceAll("\\{([^}/]+)}", "{{$1}}");

        BodyModel body = new BodyModel();
        StringBuilder query = new StringBuilder();
        for (JsonNode params : List.of(commonParams, op.path("parameters"))) {
            for (JsonNode raw : params) {
                JsonNode p = deref(raw);
                String in = p.path("in").asText();
                String name = p.path("name").asText();
                String value = paramExample(p);
                switch (in) {
                    case "query" -> {
                        KeyValue kv = new KeyValue(name, value);
                        kv.description = p.path("description").asText("");
                        kv.enabled = p.path("required").asBoolean(false) || !value.isEmpty();
                        r.params.add(kv);
                    }
                    case "header" -> {
                        KeyValue kv = new KeyValue(name, value);
                        kv.description = p.path("description").asText("");
                        r.headers.add(kv);
                    }
                    case "body" -> body = BodyModel.raw(RawLanguage.JSON, pretty(example(p.path("schema"), 0)));
                    case "formData" -> {
                        boolean multipart = op.path("consumes").toString().contains("multipart")
                                || "file".equals(p.path("type").asText());
                        if (body.type != BodyType.FORM_DATA && body.type != BodyType.URLENCODED) {
                            body = new BodyModel();
                            body.type = multipart ? BodyType.FORM_DATA : BodyType.URLENCODED;
                        }
                        KeyValue kv = new KeyValue(name, "file".equals(p.path("type").asText()) ? "" : value);
                        kv.file = "file".equals(p.path("type").asText());
                        (body.type == BodyType.FORM_DATA ? body.formData : body.urlencoded).add(kv);
                    }
                    default -> {
                    }
                }
            }
        }
        for (KeyValue kv : r.params) {
            if (kv.enabled) {
                query.append(query.isEmpty() ? '?' : '&').append(kv.key).append('=').append(kv.value);
            }
        }
        r.url = url + query;
        if (!swagger2 && op.has("requestBody")) {
            body = requestBody(deref(op.path("requestBody")));
        }
        r.body = body;
        if (body.type != BodyType.NONE && !op.path("responses").isMissingNode()) {
            String accept = acceptType(op.path("responses"));
            if (accept != null) {
                r.headers.add(new KeyValue("Accept", accept));
            }
        }
        return r;
    }

    private String acceptType(JsonNode responses) {
        Iterator<Map.Entry<String, JsonNode>> it = responses.fields();
        while (it.hasNext()) {
            Map.Entry<String, JsonNode> e = it.next();
            if (e.getKey().startsWith("2")) {
                Iterator<String> types = deref(e.getValue()).path("content").fieldNames();
                if (types.hasNext()) {
                    return types.next();
                }
            }
        }
        return null;
    }

    private BodyModel requestBody(JsonNode rb) {
        JsonNode content = rb.path("content");
        Iterator<Map.Entry<String, JsonNode>> it = content.fields();
        if (!it.hasNext()) {
            return new BodyModel();
        }
        Map.Entry<String, JsonNode> first = it.next();
        String type = first.getKey().toLowerCase();
        JsonNode media = first.getValue();
        JsonNode schema = deref(media.path("schema"));
        if (type.contains("x-www-form-urlencoded") || type.contains("multipart")) {
            BodyModel b = new BodyModel();
            b.type = type.contains("multipart") ? BodyType.FORM_DATA : BodyType.URLENCODED;
            Iterator<Map.Entry<String, JsonNode>> props = schema.path("properties").fields();
            while (props.hasNext()) {
                Map.Entry<String, JsonNode> prop = props.next();
                JsonNode ps = deref(prop.getValue());
                boolean file = "binary".equals(ps.path("format").asText());
                KeyValue kv = new KeyValue(prop.getKey(), file ? "" : scalar(example(ps, 0)));
                kv.file = file && b.type == BodyType.FORM_DATA;
                (b.type == BodyType.FORM_DATA ? b.formData : b.urlencoded).add(kv);
            }
            return b;
        }
        if (type.contains("octet-stream")) {
            BodyModel b = new BodyModel();
            b.type = BodyType.BINARY;
            return b;
        }
        JsonNode ex = media.has("example") ? media.path("example")
                : media.path("examples").elements().hasNext()
                ? deref(media.path("examples").elements().next()).path("value")
                : example(schema, 0);
        if (type.contains("xml")) {
            return BodyModel.raw(RawLanguage.XML, ex.isTextual() ? ex.asText() : "");
        }
        if (type.contains("json")) {
            return BodyModel.raw(RawLanguage.JSON, pretty(ex));
        }
        return BodyModel.raw(RawLanguage.TEXT, ex.isTextual() ? ex.asText() : pretty(ex));
    }

    private String paramExample(JsonNode p) {
        if (p.has("example")) {
            return scalar(p.path("example"));
        }
        JsonNode schema = swagger2 ? p : deref(p.path("schema"));
        if (schema.has("example")) {
            return scalar(schema.path("example"));
        }
        if (schema.has("default")) {
            return scalar(schema.path("default"));
        }
        if (schema.has("enum")) {
            return scalar(schema.path("enum").path(0));
        }
        return "";
    }

    /** Generates a sample value for a JSON schema. */
    JsonNode example(JsonNode schemaNode, int depth) {
        JsonNode s = deref(schemaNode);
        if (s.has("example")) {
            return s.path("example");
        }
        if (s.has("default")) {
            return s.path("default");
        }
        if (s.has("enum")) {
            return s.path("enum").path(0);
        }
        if (depth > MAX_DEPTH) {
            return Json.MAPPER.nullNode();
        }
        if (s.has("allOf")) {
            ObjectNode merged = Json.MAPPER.createObjectNode();
            for (JsonNode part : s.path("allOf")) {
                JsonNode ex = example(part, depth + 1);
                if (ex.isObject()) {
                    merged.setAll((ObjectNode) ex);
                }
            }
            return merged;
        }
        for (String alt : List.of("oneOf", "anyOf")) {
            if (s.has(alt)) {
                return example(s.path(alt).path(0), depth + 1);
            }
        }
        String type = s.path("type").isArray() ? s.path("type").path(0).asText() : s.path("type").asText("");
        if (type.isEmpty() && s.has("properties")) {
            type = "object";
        }
        switch (type) {
            case "object" -> {
                ObjectNode o = Json.MAPPER.createObjectNode();
                Iterator<Map.Entry<String, JsonNode>> props = s.path("properties").fields();
                while (props.hasNext()) {
                    Map.Entry<String, JsonNode> e = props.next();
                    o.set(e.getKey(), example(e.getValue(), depth + 1));
                }
                return o;
            }
            case "array" -> {
                ArrayNode a = Json.MAPPER.createArrayNode();
                a.add(example(s.path("items"), depth + 1));
                return a;
            }
            case "integer" -> {
                return Json.MAPPER.getNodeFactory().numberNode(0);
            }
            case "number" -> {
                return Json.MAPPER.getNodeFactory().numberNode(0.0);
            }
            case "boolean" -> {
                return Json.MAPPER.getNodeFactory().booleanNode(true);
            }
            case "string" -> {
                return Json.MAPPER.getNodeFactory().textNode(switch (s.path("format").asText("")) {
                    case "date-time" -> "2024-01-01T00:00:00Z";
                    case "date" -> "2024-01-01";
                    case "email" -> "user@example.com";
                    case "uuid" -> "00000000-0000-0000-0000-000000000000";
                    case "uri", "url" -> "https://example.com";
                    default -> "string";
                });
            }
            default -> {
                return Json.MAPPER.nullNode();
            }
        }
    }

    /** Follows a local {@code $ref} such as {@code #/components/schemas/Pet}. */
    private JsonNode deref(JsonNode n) {
        JsonNode cur = n;
        for (int i = 0; i < 10 && cur.has("$ref"); i++) {
            String ref = cur.path("$ref").asText();
            if (!ref.startsWith("#/")) {
                return cur;
            }
            cur = root.at(ref.substring(1).replace("~1", "/"));
        }
        return cur;
    }

    private static String scalar(JsonNode n) {
        return n == null || n.isNull() || n.isMissingNode() ? "" : n.isValueNode() ? n.asText() : n.toString();
    }

    private static String pretty(JsonNode n) {
        return n == null || n.isNull() || n.isMissingNode() ? "" : n.toPrettyString();
    }
}
