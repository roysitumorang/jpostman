package id.sadia.jpostman.codegen;

/** Quoting helpers for generated code. */
public final class Shell {
    private Shell() {
    }

    /** POSIX single-quoted string. */
    public static String sq(String s) {
        return "'" + (s == null ? "" : s.replace("'", "'\\''")) + "'";
    }

    /** Double-quoted string literal with C-style escapes (Java, JS, Go, Python). */
    public static String dq(String s) {
        return dq(s, false);
    }

    /** Rust string literal (uses {@code \\u{..}} for control characters). */
    public static String rust(String s) {
        return dq(s, true);
    }

    private static String dq(String s, boolean rust) {
        if (s == null) {
            return "\"\"";
        }
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(rust ? String.format("\\u{%x}", (int) c) : String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }
}
