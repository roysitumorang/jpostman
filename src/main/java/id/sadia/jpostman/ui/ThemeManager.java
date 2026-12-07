package id.sadia.jpostman.ui;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.themes.FlatMacDarkLaf;
import com.formdev.flatlaf.themes.FlatMacLightLaf;
import id.sadia.jpostman.model.AppTheme;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.Theme;
import org.fife.ui.rtextarea.RTextScrollPane;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Font;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/** Applies the Swing look and feel and the matching editor color scheme everywhere. */
public final class ThemeManager {
    private static final Set<CodeEditor> EDITORS = Collections.newSetFromMap(new WeakHashMap<>());
    private static AppTheme current = AppTheme.LIGHT;
    private static int fontSize = 13;

    private ThemeManager() {
    }

    public static AppTheme current() {
        return current;
    }

    /** Sets up the look and feel before any window exists. */
    public static void install(AppTheme theme, int editorFontSize) {
        current = theme;
        fontSize = editorFontSize;
        setupLaf(theme);
    }

    /** Switches theme at runtime and refreshes all windows and editors. */
    public static void apply(AppTheme theme) {
        current = theme;
        setupLaf(theme);
        FlatLaf.updateUI();
        synchronized (EDITORS) {
            EDITORS.forEach(ThemeManager::style);
        }
    }

    private static void setupLaf(AppTheme theme) {
        switch (theme) {
            case LIGHT -> FlatLightLaf.setup();
            case DARK -> FlatDarkLaf.setup();
            case MAC_LIGHT -> FlatMacLightLaf.setup();
            case MAC_DARK -> FlatMacDarkLaf.setup();
        }
    }

    static void register(CodeEditor editor) {
        synchronized (EDITORS) {
            EDITORS.add(editor);
        }
        style(editor);
    }

    private static void style(CodeEditor editor) {
        RSyntaxTextArea area = editor.textArea();
        String file = current.isDark() ? "dark.xml" : "idea.xml";
        try (InputStream in = RSyntaxTextArea.class.getResourceAsStream("/org/fife/ui/rsyntaxtextarea/themes/" + file)) {
            Theme.load(in).apply(area);
        } catch (IOException | RuntimeException e) {
            System.err.println("Could not load editor theme: " + e.getMessage());
        }
        // Blend the editor into the surrounding look and feel.
        Color bg = UIManager.getColor("TextArea.background");
        Color fg = UIManager.getColor("TextArea.foreground");
        if (bg != null) {
            area.setBackground(bg);
        }
        Color line = mix(bg, fg, current.isDark() ? 0.06 : 0.04);
        if (line != null) {
            area.setCurrentLineHighlightColor(line);
        }
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, fontSize));
        RTextScrollPane scroll = (RTextScrollPane) SwingUtilities.getAncestorOfClass(RTextScrollPane.class, area);
        if (scroll != null && bg != null) {
            scroll.getGutter().setBackground(bg);
            scroll.getGutter().setLineNumberFont(new Font(Font.MONOSPACED, Font.PLAIN, fontSize - 1));
        }
    }

    private static Color mix(Color a, Color b, double t) {
        if (a == null || b == null) {
            return null;
        }
        return new Color(
                (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }
}
