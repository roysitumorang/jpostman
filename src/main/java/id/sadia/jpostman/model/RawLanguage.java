package id.sadia.jpostman.model;

/** Language of a raw body; decides the default Content-Type and highlighting. */
public enum RawLanguage {
    JSON("JSON", "application/json"),
    XML("XML", "application/xml"),
    TEXT("Text", "text/plain"),
    HTML("HTML", "text/html"),
    JAVASCRIPT("JavaScript", "application/javascript");

    private final String label;
    private final String contentType;

    RawLanguage(String label, String contentType) {
        this.label = label;
        this.contentType = contentType;
    }

    public String contentType() {
        return contentType;
    }

    @Override
    public String toString() {
        return label;
    }
}
