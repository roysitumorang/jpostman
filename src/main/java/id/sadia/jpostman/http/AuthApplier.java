package id.sadia.jpostman.http;

import id.sadia.jpostman.model.AuthModel;
import id.sadia.jpostman.model.AuthType;
import id.sadia.jpostman.model.KeyValue;
import id.sadia.jpostman.model.RequestModel;
import id.sadia.jpostman.util.UrlUtil;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** Adds static auth (Basic, Bearer, API key) to a resolved request. Digest is handled by the executor. */
public final class AuthApplier {
    private AuthApplier() {
    }

    /**
     * Sets {@code request.auth} to {@code effective} and adds the matching header or query param.
     * An Authorization header the user typed takes precedence.
     */
    public static RequestModel apply(RequestModel request, AuthModel effective) {
        AuthModel a = effective == null ? new AuthModel(AuthType.NONE) : effective;
        request.auth = a;
        switch (a.type) {
            case BASIC -> putHeader(request, "Authorization", "Basic " + Base64.getEncoder()
                    .encodeToString((a.username + ":" + a.password).getBytes(StandardCharsets.UTF_8)));
            case BEARER -> putHeader(request, "Authorization", "Bearer " + a.token);
            case API_KEY -> {
                if (a.keyName == null || a.keyName.isBlank()) {
                    break;
                }
                if (a.keyIn == AuthModel.KeyLocation.QUERY) {
                    String sep = request.url.contains("?") ? "&" : "?";
                    request.url = request.url + sep + UrlUtil.encode(a.keyName) + "=" + UrlUtil.encode(a.keyValue);
                    request.params.add(new KeyValue(a.keyName, a.keyValue));
                } else {
                    putHeader(request, a.keyName, a.keyValue);
                }
            }
            default -> {
            }
        }
        return request;
    }

    private static void putHeader(RequestModel r, String name, String value) {
        boolean exists = KeyValue.active(r.headers).stream().anyMatch(h -> h.key.equalsIgnoreCase(name));
        if (!exists) {
            r.headers.add(new KeyValue(name, value));
        }
    }
}
