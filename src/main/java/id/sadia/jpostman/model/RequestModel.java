package id.sadia.jpostman.model;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Everything needed to describe and send one HTTP request. */
public class RequestModel {
    public String id = UUID.randomUUID().toString();
    public String name = "Untitled request";
    public HttpMethod method = HttpMethod.GET;
    public String url = "";
    public String description = "";
    public List<KeyValue> params = new ArrayList<>();
    public List<KeyValue> headers = new ArrayList<>();
    public BodyModel body = new BodyModel();
    public AuthModel auth = new AuthModel();

    /** Deep copy that keeps the same id. */
    public RequestModel copy() {
        RequestModel r = new RequestModel();
        r.id = id;
        r.name = name;
        r.method = method;
        r.url = url;
        r.description = description;
        r.params = KeyValue.copyAll(params);
        r.headers = KeyValue.copyAll(headers);
        r.body = body.copy();
        r.auth = auth == null ? new AuthModel() : auth.copy();
        return r;
    }

    /** Deep copy with a fresh id. */
    public RequestModel duplicate() {
        RequestModel r = copy();
        r.id = UUID.randomUUID().toString();
        return r;
    }

    /** Short label such as {@code GET https://example.com}. */
    public String displayName() {
        if (name != null && !name.isBlank() && !"Untitled request".equals(name)) {
            return name;
        }
        return url == null || url.isBlank() ? "Untitled request" : url;
    }
}
