package id.sadia.jpostman.model;

import java.util.ArrayList;
import java.util.List;

/** Request body in any of the supported forms. Only the part matching {@link #type} is sent. */
public class BodyModel {
    public BodyType type = BodyType.NONE;
    public RawLanguage rawLanguage = RawLanguage.JSON;
    public String raw = "";
    /** Multipart fields; rows with {@code file=true} hold a file path in {@code value}. */
    public List<KeyValue> formData = new ArrayList<>();
    public List<KeyValue> urlencoded = new ArrayList<>();
    public String binaryPath = "";

    public BodyModel copy() {
        BodyModel b = new BodyModel();
        b.type = type;
        b.rawLanguage = rawLanguage;
        b.raw = raw;
        b.formData = KeyValue.copyAll(formData);
        b.urlencoded = KeyValue.copyAll(urlencoded);
        b.binaryPath = binaryPath;
        return b;
    }

    public static BodyModel raw(RawLanguage language, String text) {
        BodyModel b = new BodyModel();
        b.type = BodyType.RAW;
        b.rawLanguage = language;
        b.raw = text;
        return b;
    }
}
