package id.sadia.jpostman;

import id.sadia.jpostman.model.AppTheme;
import id.sadia.jpostman.model.Settings;
import id.sadia.jpostman.ui.MainFrame;
import id.sadia.jpostman.ui.ThemeManager;

import javax.swing.SwingUtilities;

/** Entry point. */
public final class App {
    private App() {
    }

    public static void main(String[] args) {
        // Let users override the Host header like other API clients do.
        System.setProperty("jdk.httpclient.allowRestrictedHeaders", "host");
        System.setProperty("flatlaf.uiScale.allowScaleDown", "true");
        SwingUtilities.invokeLater(() -> {
            AppContext ctx = new AppContext();
            Settings s = ctx.settings().get();
            ThemeManager.install(s.theme == null ? AppTheme.LIGHT : s.theme, s.editorFontSize);
            new MainFrame(ctx).setVisible(true);
        });
    }
}
