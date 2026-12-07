package id.sadia.jpostman.ui;

import id.sadia.jpostman.model.HttpMethod;

import java.awt.Color;

/** Colors used to tag HTTP methods in lists and trees. */
public final class MethodStyle {
    private MethodStyle() {
    }

    public static Color color(HttpMethod m) {
        return switch (m) {
            case GET -> new Color(0x2E9D57);
            case POST -> new Color(0xC98A00);
            case PUT -> new Color(0x2F7BD8);
            case PATCH -> new Color(0x8E5BD6);
            case DELETE -> new Color(0xD64545);
            case HEAD, OPTIONS -> new Color(0x7A7A7A);
        };
    }

    public static String hex(HttpMethod m) {
        return String.format("#%06X", color(m).getRGB() & 0xFFFFFF);
    }

    /** HTML snippet such as a colored, bold "GET". */
    public static String badge(HttpMethod m) {
        String short_ = m == HttpMethod.DELETE ? "DEL" : m == HttpMethod.OPTIONS ? "OPT" : m.name();
        return "<b><font color='" + hex(m) + "'>" + short_ + "</font></b>";
    }
}
