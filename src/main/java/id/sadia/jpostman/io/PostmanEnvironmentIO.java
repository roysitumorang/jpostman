package id.sadia.jpostman.io;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import id.sadia.jpostman.model.Environment;
import id.sadia.jpostman.model.KeyValue;
import id.sadia.jpostman.util.Json;

/** Reads and writes Postman environment JSON. */
public final class PostmanEnvironmentIO {
    private PostmanEnvironmentIO() {
    }

    public static boolean matches(JsonNode root) {
        return root.has("values") && root.path("values").isArray() && root.has("name") && !root.has("info");
    }

    public static Environment read(JsonNode root) {
        Environment env = new Environment(root.path("name").asText("Imported environment"));
        for (JsonNode v : root.path("values")) {
            KeyValue kv = new KeyValue(v.path("key").asText(""), v.path("value").asText(""));
            kv.enabled = v.path("enabled").asBoolean(true);
            env.variables.add(kv);
        }
        return env;
    }

    public static ObjectNode write(Environment env) {
        ObjectNode root = Json.MAPPER.createObjectNode();
        root.put("id", env.id);
        root.put("name", env.name);
        ArrayNode values = root.putArray("values");
        for (KeyValue kv : env.variables) {
            ObjectNode o = values.addObject();
            o.put("key", kv.key);
            o.put("value", kv.value);
            o.put("type", "default");
            o.put("enabled", kv.enabled);
        }
        root.put("_postman_variable_scope", "environment");
        return root;
    }
}
