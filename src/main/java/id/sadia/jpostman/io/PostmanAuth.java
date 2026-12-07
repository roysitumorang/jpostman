package id.sadia.jpostman.io;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import id.sadia.jpostman.model.AuthModel;
import id.sadia.jpostman.model.AuthType;
import id.sadia.jpostman.util.Json;

/** Maps Postman's {@code auth} objects to {@link AuthModel} and back. */
final class PostmanAuth {
    private PostmanAuth() {
    }

    /** Missing auth means "inherit"; returns null for unsupported types so the caller can fall back. */
    static AuthModel read(JsonNode auth, AuthType whenMissing) {
        if (auth == null || auth.isMissingNode() || auth.isNull()) {
            return new AuthModel(whenMissing);
        }
        String type = auth.path("type").asText("");
        JsonNode params = auth.path(type);
        return switch (type) {
            case "noauth" -> new AuthModel(AuthType.NONE);
            case "basic" -> AuthModel.basic(param(params, "username"), param(params, "password"));
            case "digest" -> {
                AuthModel a = AuthModel.basic(param(params, "username"), param(params, "password"));
                a.type = AuthType.DIGEST;
                yield a;
            }
            case "bearer" -> AuthModel.bearer(param(params, "token"));
            case "apikey" -> {
                AuthModel a = new AuthModel(AuthType.API_KEY);
                a.keyName = param(params, "key");
                a.keyValue = param(params, "value");
                a.keyIn = "query".equals(param(params, "in")) ? AuthModel.KeyLocation.QUERY : AuthModel.KeyLocation.HEADER;
                yield a;
            }
            default -> new AuthModel(whenMissing);
        };
    }

    /** v2.1 uses [{key, value}], v2.0 uses {key: value}. */
    private static String param(JsonNode params, String key) {
        if (params.isArray()) {
            for (JsonNode p : params) {
                if (key.equals(p.path("key").asText())) {
                    return p.path("value").asText("");
                }
            }
            return "";
        }
        return params.path(key).asText("");
    }

    /** Returns null for "inherit" (Postman omits the auth object). */
    static ObjectNode write(AuthModel a) {
        if (a == null || a.type == AuthType.INHERIT) {
            return null;
        }
        ObjectNode auth = Json.MAPPER.createObjectNode();
        switch (a.type) {
            case NONE -> auth.put("type", "noauth");
            case BASIC, DIGEST -> {
                String t = a.type == AuthType.BASIC ? "basic" : "digest";
                auth.put("type", t);
                ArrayNode arr = auth.putArray(t);
                add(arr, "username", a.username);
                add(arr, "password", a.password);
            }
            case BEARER -> {
                auth.put("type", "bearer");
                add(auth.putArray("bearer"), "token", a.token);
            }
            case API_KEY -> {
                auth.put("type", "apikey");
                ArrayNode arr = auth.putArray("apikey");
                add(arr, "key", a.keyName);
                add(arr, "value", a.keyValue);
                add(arr, "in", a.keyIn == AuthModel.KeyLocation.QUERY ? "query" : "header");
            }
            default -> {
            }
        }
        return auth;
    }

    private static void add(ArrayNode arr, String key, String value) {
        ObjectNode o = arr.addObject();
        o.put("key", key);
        o.put("value", value == null ? "" : value);
        o.put("type", "string");
    }
}
