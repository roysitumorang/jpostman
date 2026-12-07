package id.sadia.jpostman.ui;

import id.sadia.jpostman.model.HistoryEntry;
import id.sadia.jpostman.store.HistoryStore;
import id.sadia.jpostman.util.MoreGatherers;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.Consumer;

/** Sidebar list of sent requests grouped by day; double-click opens one in a new tab. */
public class HistoryPanel extends JPanel {
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final HistoryStore store;
    private final Consumer<HistoryEntry> opener;
    private final JTextField filter = new JTextField();
    private final DefaultMutableTreeNode root = new DefaultMutableTreeNode("History");
    private final DefaultTreeModel treeModel = new DefaultTreeModel(root);
    private final JTree tree = new JTree(treeModel);

    public HistoryPanel(HistoryStore store, Consumer<HistoryEntry> opener) {
        super(new BorderLayout());
        this.store = store;
        this.opener = opener;
        filter.putClientProperty("JTextField.placeholderText", "Filter history");
        filter.putClientProperty("JTextField.showClearButton", true);
        filter.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                reload();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                reload();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                reload();
            }
        });
        JButton clear = new JButton("Clear");
        clear.putClientProperty("JButton.buttonType", "toolBarButton");
        clear.addActionListener(_ -> {
            if (JOptionPane.showConfirmDialog(this, "Clear all history?", "Clear history",
                    JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
                store.clear();
            }
        });
        JPanel top = new JPanel(new BorderLayout(4, 0));
        top.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        top.add(filter, BorderLayout.CENTER);
        top.add(clear, BorderLayout.EAST);

        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        tree.setCellRenderer(new Renderer());
        tree.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) {
                    HistoryEntry h = entryAt(e);
                    if (h != null) {
                        opener.accept(h);
                    }
                }
            }

            @Override
            public void mousePressed(MouseEvent e) {
                popup(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                popup(e);
            }
        });

        add(top, BorderLayout.NORTH);
        add(new JScrollPane(tree), BorderLayout.CENTER);
        store.onChange(() -> SwingUtilities.invokeLater(this::reload));
        reload();
    }

    private HistoryEntry entryAt(MouseEvent e) {
        TreePath path = tree.getPathForLocation(e.getX(), e.getY());
        if (path == null) {
            return null;
        }
        tree.setSelectionPath(path);
        Object o = ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
        return o instanceof HistoryEntry h ? h : null;
    }

    private void popup(MouseEvent e) {
        if (!e.isPopupTrigger()) {
            return;
        }
        HistoryEntry h = entryAt(e);
        if (h == null) {
            return;
        }
        JPopupMenu menu = new JPopupMenu();
        JMenuItem open = new JMenuItem("Open in new tab");
        open.addActionListener(_ -> opener.accept(h));
        JMenuItem delete = new JMenuItem("Delete");
        delete.addActionListener(_ -> store.remove(h));
        menu.add(open);
        menu.add(delete);
        menu.show(tree, e.getX(), e.getY());
    }

    private void reload() {
        String q = filter.getText().trim().toLowerCase(Locale.ROOT);
        root.removeAllChildren();
        LocalDate today = LocalDate.now();
        // Entries are newest first, so each day is one run of consecutive entries.
        store.entries().stream()
                .filter(h -> q.isEmpty() || (h.request.method + " " + h.request.url + " " + h.request.name)
                        .toLowerCase(Locale.ROOT).contains(q))
                .gather(MoreGatherers.groupConsecutiveBy(
                        (HistoryEntry h) -> Instant.ofEpochMilli(h.timestamp).atZone(ZoneId.systemDefault()).toLocalDate()))
                .forEach(run -> {
                    LocalDate d = run.key();
                    String label = d.equals(today) ? "Today" : d.equals(today.minusDays(1)) ? "Yesterday" : DAY.format(d);
                    DefaultMutableTreeNode day = new DefaultMutableTreeNode(label);
                    run.items().forEach(h -> day.add(new DefaultMutableTreeNode(h)));
                    root.add(day);
                });
        treeModel.reload();
        for (int i = 0; i < tree.getRowCount(); i++) {
            tree.expandRow(i);
        }
    }

    private static final class Renderer extends DefaultTreeCellRenderer {
        @Override
        public Component getTreeCellRendererComponent(JTree tree, Object value, boolean sel, boolean expanded,
                                                      boolean leaf, int row, boolean hasFocus) {
            super.getTreeCellRendererComponent(tree, value, sel, expanded, leaf, row, hasFocus);
            Object o = ((DefaultMutableTreeNode) value).getUserObject();
            setIcon(null);
            if (o instanceof HistoryEntry h) {
                String time = TIME.format(Instant.ofEpochMilli(h.timestamp).atZone(ZoneId.systemDefault()));
                String result = h.error != null ? "error" : String.valueOf(h.status);
                setText("<html>" + MethodStyle.badge(h.request.method) + "&nbsp; " + escape(h.request.url)
                        + " <font color='gray'>" + result + " · " + time + "</font></html>");
                setToolTipText(h.request.url);
            } else {
                setText("<html><b>" + o + "</b></html>");
            }
            return this;
        }

        private static String escape(String s) {
            return s.replace("&", "&amp;").replace("<", "&lt;");
        }
    }
}
