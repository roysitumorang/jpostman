package id.sadia.jpostman;

import com.formdev.flatlaf.FlatLightLaf;
import id.sadia.jpostman.ui.MainFrame;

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
            FlatLightLaf.setup();
            new MainFrame(new AppContext()).setVisible(true);
        });
    }
}
