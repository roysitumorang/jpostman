package id.sadia.jpostman.model;

/** Kinds of request body. */
public enum BodyType {
    NONE("none"),
    FORM_DATA("form-data"),
    URLENCODED("x-www-form-urlencoded"),
    RAW("raw"),
    BINARY("binary");

    private final String label;

    BodyType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
