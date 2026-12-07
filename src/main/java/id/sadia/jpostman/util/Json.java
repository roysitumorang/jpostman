package id.sadia.jpostman.util;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

/** Shared Jackson mapper and JSON helpers. */
public final class Json {
    public static final ObjectMapper MAPPER = new ObjectMapper()
            .enable(SerializationFeature.INDENT_OUTPUT)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .setSerializationInclusion(JsonInclude.Include.NON_NULL);

    private Json() {
    }

    /** Pretty-prints {@code text} if it is valid JSON, otherwise returns it unchanged. */
    public static String prettyOrSame(String text) {
        try {
            JsonNode node = MAPPER.readTree(text);
            return node == null ? text : MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(node);
        } catch (Exception _) {
            return text;
        }
    }

    public static boolean isJson(String text) {
        if (text == null) {
            return false;
        }
        String t = text.trim();
        if (!(t.startsWith("{") || t.startsWith("["))) {
            return false;
        }
        try {
            MAPPER.readTree(t);
            return true;
        } catch (Exception _) {
            return false;
        }
    }
}
