package id.sadia.jpostman.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A response saved under a request in a collection (an "example"), together with the request as it
 * was when the response came back. Exported to Postman as an entry of the item's {@code response} array.
 */
public class ResponseExample {
    public String id = UUID.randomUUID().toString();
    public String name = "";
    /** When it was saved, in epoch milliseconds (0 when imported). */
    public long savedAt;
    /** The request as edited, with {{variables}} unresolved (Postman's {@code originalRequest}). */
    public RequestModel request;
    public int status;
    public String statusText = "";
    public List<KeyValue> headers = new ArrayList<>();
    public String body = "";
    public long timeMillis;

    /** Builds an example from a response; {@code request} is copied. */
    public static ResponseExample of(RequestModel request, ResponseModel response) {
        ResponseExample ex = new ResponseExample();
        ex.request = request == null ? null : request.copy();
        ex.status = response.status;
        ex.statusText = response.statusText == null ? "" : response.statusText;
        ex.name = (ex.status + " " + ex.statusText).trim();
        for (Map.Entry<String, List<String>> e : response.headers.entrySet()) {
            for (String v : e.getValue()) {
                ex.headers.add(new KeyValue(e.getKey(), v));
            }
        }
        ex.body = response.bodyText();
        ex.timeMillis = response.timeMillis;
        ex.savedAt = System.currentTimeMillis();
        return ex;
    }

    /** The example as a response the response viewer can show. */
    public ResponseModel toResponse() {
        ResponseModel r = new ResponseModel();
        r.status = status;
        r.statusText = statusText == null ? "" : statusText;
        for (KeyValue kv : headers) {
            r.headers.computeIfAbsent(kv.key, _ -> new ArrayList<>()).add(kv.value);
        }
        // The text was decoded with the response charset; keep the viewer decoding it the same way.
        r.body = (body == null ? "" : body).getBytes(r.charset());
        r.timeMillis = timeMillis;
        return r;
    }

    /** Deep copy with a fresh id. */
    public ResponseExample duplicate() {
        ResponseExample ex = new ResponseExample();
        ex.name = name;
        ex.savedAt = savedAt;
        ex.request = request == null ? null : request.copy();
        ex.status = status;
        ex.statusText = statusText;
        ex.headers = KeyValue.copyAll(headers);
        ex.body = body;
        ex.timeMillis = timeMillis;
        return ex;
    }

    @Override
    public String toString() {
        return name;
    }
}
