package id.sadia.jpostman.model;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.ArrayList;
import java.util.List;

/** A toggleable key/value pair used for query params, headers and form fields. */
public class KeyValue {
    public boolean enabled = true;
    public String key = "";
    public String value = "";
    public String description = "";
    /** For multipart form fields: {@code value} is a file path. */
    @JsonInclude(JsonInclude.Include.NON_DEFAULT)
    public boolean file;

    public KeyValue() {
    }

    public KeyValue(String key, String value) {
        this.key = key == null ? "" : key;
        this.value = value == null ? "" : value;
    }

    public KeyValue copy() {
        KeyValue kv = new KeyValue(key, value);
        kv.enabled = enabled;
        kv.description = description;
        kv.file = file;
        return kv;
    }

    public boolean isBlank() {
        return (key == null || key.isEmpty()) && (value == null || value.isEmpty());
    }

    public static List<KeyValue> copyAll(List<KeyValue> list) {
        List<KeyValue> out = new ArrayList<>();
        if (list != null) {
            for (KeyValue kv : list) {
                out.add(kv.copy());
            }
        }
        return out;
    }

    /** Enabled rows with a non-empty key. */
    public static List<KeyValue> active(List<KeyValue> list) {
        List<KeyValue> out = new ArrayList<>();
        if (list != null) {
            for (KeyValue kv : list) {
                if (kv.enabled && kv.key != null && !kv.key.isEmpty()) {
                    out.add(kv);
                }
            }
        }
        return out;
    }
}
