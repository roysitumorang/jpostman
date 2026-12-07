package id.sadia.jpostman.ui;

import id.sadia.jpostman.AppContext;
import id.sadia.jpostman.model.Environment;
import id.sadia.jpostman.model.RequestModel;
import id.sadia.jpostman.model.TabsState;
import id.sadia.jpostman.util.JsonFiles;

import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.KeyStroke;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;

/** The main application window. */
public class MainFrame extends JFrame {
    protected final AppContext ctx;
    protected final RequestTabs tabs;
    protected final JTabbedPane sidebar = new JTabbedPane();
    private final JComboBox<Object> envBox = new JComboBox<>();
    private boolean envReloading;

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

    /** Persists state; called once when the window closes. */
    protected void onExit() {
        JsonFiles.write(tabsFile(), tabs.saveState());
    }

    /** Saves the current tab to its collection, or asks where to save it. */
    public void saveCurrent() {
        RequestPanel panel = tabs.current();
        if (panel == null) {
            return;
        }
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
        newTab.addActionListener(e -> tabs.newTab());
        JMenuItem closeTab = new JMenuItem("Close tab");
        closeTab.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_W, mod));
        closeTab.addActionListener(e -> tabs.closeCurrent());
        JMenuItem save = new JMenuItem("Save request");
        save.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_S, mod));
        save.addActionListener(e -> saveCurrent());
        JMenuItem exit = new JMenuItem("Exit");
        exit.addActionListener(e -> dispose());
        file.add(newTab);
        file.add(closeTab);
        file.add(save);
        file.addSeparator();
        file.add(exit);
        bar.add(file);

        bar.add(Box.createHorizontalGlue());
        JLabel envLabel = new JLabel("Environment ");
        envLabel.setEnabled(false);
        bar.add(envLabel);
        envBox.setMaximumSize(new Dimension(220, 28));
        envBox.setPreferredSize(new Dimension(200, 26));
        envBox.addActionListener(e -> {
            if (!envReloading) {
                Object sel = envBox.getSelectedItem();
                ctx.environments().setActive(sel instanceof Environment env ? env : null);
            }
        });
        bar.add(envBox);
        JButton manage = new JButton("Manage");
        manage.putClientProperty("JButton.buttonType", "toolBarButton");
        manage.setToolTipText("Edit environments and globals");
        manage.addActionListener(e -> new EnvironmentsDialog(this, ctx.environments()).setVisible(true));
        bar.add(manage);
        ctx.environments().onChange(this::reloadEnvironments);
        reloadEnvironments();
        return bar;
    }
}
