package id.sadia.jpostman.model;

/** HTTP methods supported by the request editor. */
public enum HttpMethod {
    GET, POST, PUT, PATCH, DELETE, HEAD, OPTIONS;

    /** Whether requests with this method normally carry a body. */
    public boolean allowsBody() {
        return this != GET && this != HEAD;
    }

    public static HttpMethod parse(String s) {
        if (s == null || s.isBlank()) {
            return GET;
        }
        try {
            return valueOf(s.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return GET;
        }
    }
}
