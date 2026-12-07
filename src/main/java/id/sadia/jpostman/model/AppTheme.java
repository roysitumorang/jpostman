package id.sadia.jpostman.model;

/** Look-and-feel choices. */
public enum AppTheme {
    LIGHT("Light", false),
    DARK("Dark", true),
    MAC_LIGHT("macOS Light", false),
    MAC_DARK("macOS Dark", true);

    private final String label;
    private final boolean dark;

    AppTheme(String label, boolean dark) {
        this.label = label;
        this.dark = dark;
    }

    public boolean isDark() {
        return dark;
    }

    /** The opposite brightness in the same family. */
    public AppTheme toggled() {
        return switch (this) {
            case LIGHT -> DARK;
            case DARK -> LIGHT;
            case MAC_LIGHT -> MAC_DARK;
            case MAC_DARK -> MAC_LIGHT;
        };
    }

    @Override
    public String toString() {
        return label;
    }
}
