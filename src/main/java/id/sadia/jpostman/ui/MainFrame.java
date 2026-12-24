package id.sadia.jpostman.ui;

import id.sadia.jpostman.AppContext;
import id.sadia.jpostman.io.CurlParser;
import id.sadia.jpostman.io.Importer;
import id.sadia.jpostman.io.PostmanEnvironmentIO;
import id.sadia.jpostman.model.AppTheme;
import id.sadia.jpostman.model.Environment;
import id.sadia.jpostman.model.RequestModel;
import id.sadia.jpostman.model.TabsState;
import id.sadia.jpostman.util.JsonFiles;

import javax.swing.Box;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JOptionPane;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Toolkit;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/// The main application window.
public class MainFrame extends JFrame {
    protected final AppContext ctx;
    protected final RequestTabs tabs;
    protected final JTabbedPane sidebar = new JTabbedPane();
    private final JComboBox<Object> envBox = new JComboBox<>();
    private boolean envReloading;
    private JButton themeToggle;
    private final Map<AppTheme, JRadioButtonMenuItem> themeItems = new EnumMap<>(AppTheme.class);

    public MainFrame(AppContext ctx) {
        super("jpostman");
        this.ctx = ctx;
        this.tabs = new RequestTabs(ctx);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(900, 600));
        setSize(1280, 820);
        setLocationRelativeTo(null);
        setJMenuBar(buildMenuBar());
        sidebar.addTab("Collections", new CollectionsPanel(ctx.collections(), tabs::open));
        sidebar.addTab("History", new HistoryPanel(ctx.history(), h -> tabs.open(h.request.duplicate())));
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, sidebar, tabs);
        split.setDividerLocation(320);
        split.setBorder(null);
        getContentPane().add(split, BorderLayout.CENTER);
        tabs.restoreState(JsonFiles.read(tabsFile(), TabsState.class, new TabsState()));
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                onExit();
                System.exit(0);
            }
        });
    }

    private Path tabsFile() {
        return ctx.dataDir().resolve("tabs.json");
    }

    /// Persists state; called once when the window closes.
    protected void onExit() {
        JsonFiles.write(tabsFile(), tabs.saveState());
    }

    /// Saves `panel`'s request to its collection, or asks where to save it.
    public void save(RequestPanel panel) {
        RequestModel m = panel.getModel();
        if (!ctx.collections().updateRequest(m)) {
            SaveRequestDialog.Result r = SaveRequestDialog.show(this, ctx.collections(), m.name);
            if (r == null) {
                return;
            }
            m.name = r.name();
            ctx.collections().addRequest(r.target(), m);
        }
        tabs.markDirty(panel, false);
    }

    private void importFile() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Import Postman collection, Postman environment or OpenAPI file");
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        try {
            String summary = Importer.importFile(chooser.getSelectedFile().toPath(), ctx);
            sidebar.setSelectedIndex(0);
            JOptionPane.showMessageDialog(this, summary, "Import", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Import failed: " + ex.getMessage(), "Import", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void importCurl() {
        JTextArea area = new JTextArea(12, 70);
        area.setLineWrap(true);
        if (JOptionPane.showConfirmDialog(this, new JScrollPane(area), "Paste a cURL command",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return;
        }
        try {
            tabs.open(CurlParser.parse(area.getText()));
        } catch (IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(this, "Could not parse: " + ex.getMessage(), "Import cURL", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void exportEnvironment() {
        List<Environment> envs = ctx.environments().environments();
        if (envs.isEmpty()) {
            JOptionPane.showMessageDialog(this, "There are no environments to export.");
            return;
        }
        Environment env = (Environment) JOptionPane.showInputDialog(this, "Environment", "Export environment",
                JOptionPane.PLAIN_MESSAGE, null, envs.toArray(), ctx.environments().active().orElse(envs.get(0)));
        if (env == null) {
            return;
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File(env.name.replaceAll("[^A-Za-z0-9._-]+", "_") + ".postman_environment.json"));
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                Importer.writeJson(chooser.getSelectedFile().toPath(), PostmanEnvironmentIO.write(env));
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Export failed: " + ex.getMessage(), "Export", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private JMenu buildViewMenu(int mod) {
        JMenu view = new JMenu("View");
        JMenu theme = new JMenu("Theme");
        ButtonGroup group = new ButtonGroup();
        for (AppTheme t : AppTheme.values()) {
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(t.toString(), t == ThemeManager.current());
            item.addActionListener(_ -> setTheme(t));
            group.add(item);
            theme.add(item);
            themeItems.put(t, item);
        }
        JMenuItem toggle = new JMenuItem("Toggle light/dark");
        toggle.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_L, mod | InputEvent.SHIFT_DOWN_MASK));
        toggle.addActionListener(_ -> setTheme(ThemeManager.current().toggled()));
        view.add(theme);
        view.add(toggle);
        return view;
    }

    private static String themeButtonText(AppTheme current) {
        return current.isDark() ? "Light theme" : "Dark theme";
    }

    /// Switches the theme for the whole app and remembers it.
    public void setTheme(AppTheme theme) {
        ThemeManager.apply(theme);
        themeItems.get(theme).setSelected(true);
        themeToggle.setText(themeButtonText(theme));
        ctx.settings().get().theme = theme;
        ctx.settings().save();
    }

    private void reloadEnvironments() {
        envReloading = true;
        try {
            envBox.removeAllItems();
            envBox.addItem("No environment");
            ctx.environments().environments().forEach(envBox::addItem);
            envBox.setSelectedItem(ctx.environments().active().map(Object.class::cast).orElse("No environment"));
        } finally {
            envReloading = false;
        }
    }

    protected JMenuBar buildMenuBar() {
        int mod = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        JMenuBar bar = new JMenuBar();
        JMenu file = new JMenu("File");
        JMenuItem newTab = new JMenuItem("New tab");
        newTab.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_T, mod));
        newTab.addActionListener(_ -> tabs.newTab());
        JMenuItem closeTab = new JMenuItem("Close tab");
        closeTab.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_W, mod));
        closeTab.addActionListener(_ -> tabs.closeCurrent());
        JMenuItem closeAllTabs = new JMenuItem("Close all tabs");
        closeAllTabs.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_W, mod | InputEvent.SHIFT_DOWN_MASK));
        closeAllTabs.addActionListener(_ -> tabs.closeAll());
        JMenuItem importFile = new JMenuItem("Import…");
        importFile.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_O, mod));
        importFile.addActionListener(_ -> importFile());
        JMenuItem importCurl = new JMenuItem("Import cURL…");
        importCurl.addActionListener(_ -> importCurl());
        JMenuItem exportEnv = new JMenuItem("Export environment…");
        exportEnv.addActionListener(_ -> exportEnvironment());
        JMenuItem exit = new JMenuItem("Exit");
        exit.addActionListener(_ -> dispose());
        file.add(newTab);
        file.add(closeTab);
        file.add(closeAllTabs);
        file.addSeparator();
        file.add(importFile);
        file.add(importCurl);
        file.add(exportEnv);
        file.addSeparator();
        file.add(exit);
        bar.add(file);
        bar.add(buildViewMenu(mod));
        JMenu help = new JMenu("Help");
        JMenuItem about = new JMenuItem("About");
        about.addActionListener(_ -> new AboutDialog(this, id.sadia.jpostman.BuildInfo.load()).setVisible(true));
        help.add(about);
        bar.add(help);

        bar.add(Box.createHorizontalGlue());
        JLabel envLabel = new JLabel("Environment ");
        envLabel.setEnabled(false);
        bar.add(envLabel);
        envBox.setMaximumSize(new Dimension(220, 28));
        envBox.setPreferredSize(new Dimension(200, 26));
        envBox.addActionListener(_ -> {
            if (!envReloading) {
                Object sel = envBox.getSelectedItem();
                ctx.environments().setActive(sel instanceof Environment env ? env : null);
            }
        });
        bar.add(envBox);
        JButton toggle = new JButton(themeButtonText(ThemeManager.current()));
        toggle.putClientProperty("JButton.buttonType", "toolBarButton");
        toggle.setToolTipText("Toggle light/dark theme");
        toggle.addActionListener(_ -> setTheme(ThemeManager.current().toggled()));
        themeToggle = toggle;
        JButton manage = new JButton("Manage");
        manage.putClientProperty("JButton.buttonType", "toolBarButton");
        manage.setToolTipText("Edit environments and globals");
        manage.addActionListener(_ -> new EnvironmentsDialog(this, ctx.environments()).setVisible(true));
        bar.add(manage);
        bar.add(Box.createHorizontalStrut(6));
        bar.add(toggle);
        ctx.environments().onChange(this::reloadEnvironments);
        reloadEnvironments();
        return bar;
    }
}
