package id.sadia.jpostman.util;

/** Human-readable formatting helpers. */
public final class Format {
    private Format() {
    }

    public static String bytes(long n) {
        if (n < 1024) {
            return n + " B";
        }
        if (n < 1024 * 1024) {
            return String.format("%.2f KB", n / 1024.0);
        }
        return String.format("%.2f MB", n / (1024.0 * 1024));
    }

    public static String millis(long ms) {
        return ms < 1000 ? ms + " ms" : String.format("%.2f s", ms / 1000.0);
    }
}
