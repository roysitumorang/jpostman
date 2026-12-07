package id.sadia.jpostman.model;

/** Supported authorization schemes. */
public enum AuthType {
    INHERIT("Inherit from parent"),
    NONE("No auth"),
    BASIC("Basic Auth"),
    BEARER("Bearer Token"),
    API_KEY("API Key"),
    DIGEST("Digest Auth");

    private final String label;

    AuthType(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
