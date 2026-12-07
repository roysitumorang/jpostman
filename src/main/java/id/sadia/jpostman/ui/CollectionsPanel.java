package id.sadia.jpostman.ui;

import id.sadia.jpostman.docs.ApiDocGenerator;
import id.sadia.jpostman.io.Importer;
import id.sadia.jpostman.io.OpenApiExporter;
import id.sadia.jpostman.io.PostmanCollectionIO;
import id.sadia.jpostman.model.AuthModel;
import id.sadia.jpostman.model.AuthType;
import id.sadia.jpostman.model.CollectionNode;
import id.sadia.jpostman.model.RequestModel;
import id.sadia.jpostman.model.ResponseExample;
import id.sadia.jpostman.store.CollectionStore;

import javax.swing.BorderFactory;
import javax.swing.DropMode;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.file.Files;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/** Sidebar tree of collections, folders and saved requests, with drag-and-drop reordering. */
public class CollectionsPanel extends JPanel {
    private final CollectionStore store;
    private final Consumer<RequestModel> opener;
    private final JTextField filter = new JTextField();
    private final DefaultMutableTreeNode root = new DefaultMutableTreeNode();
    private final DefaultTreeModel treeModel = new DefaultTreeModel(root);
    private final JTree tree = new JTree(treeModel);
    private final Set<String> expanded = new HashSet<>();
    private CollectionNode dragged;

    /** Tree entry for a saved response example under its request. */
    private record ExampleRef(CollectionNode owner, ResponseExample example) {
    }

    public CollectionsPanel(CollectionStore store, Consumer<RequestModel> opener) {
        this.store = Objects.requireNonNull(store, "store");
        this.opener = Objects.requireNonNull(opener, "opener");
        super(new BorderLayout());

        filter.putClientProperty("JTextField.placeholderText", "Filter collections");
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
        JButton add = new JButton("New");
        add.setToolTipText("New collection");
        add.putClientProperty("JButton.buttonType", "toolBarButton");
        add.addActionListener(_ -> {
            String name = ask("New collection", "Collection name", "New collection");
            if (name != null) {
                expanded.add(store.createCollection(name).id);
            }
        });
        JPanel top = new JPanel(new BorderLayout(4, 0));
        top.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        top.add(filter, BorderLayout.CENTER);
        top.add(add, BorderLayout.EAST);

        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        tree.setCellRenderer(new Renderer());
        tree.setDragEnabled(true);
        tree.setDropMode(DropMode.ON_OR_INSERT);
        tree.setTransferHandler(new DndHandler());
        tree.addTreeExpansionListener(new javax.swing.event.TreeExpansionListener() {
            @Override
            public void treeExpanded(javax.swing.event.TreeExpansionEvent e) {
                CollectionNode n = nodeOf(e.getPath());
                if (n != null) {
                    expanded.add(n.id);
                }
            }

            @Override
            public void treeCollapsed(javax.swing.event.TreeExpansionEvent e) {
                CollectionNode n = nodeOf(e.getPath());
                if (n != null) {
                    expanded.remove(n.id);
                }
            }
        });
        tree.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) {
                    ExampleRef ex = exampleAt(e);
                    if (ex != null) {
                        openExample(ex);
                        return;
                    }
                    CollectionNode n = nodeAt(e);
                    if (n != null && n.request != null) {
                        opener.accept(n.request.copy());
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
        store.collections().forEach(c -> expanded.add(c.id));
        store.onChange(this::reload);
        store.onExampleAdded(n -> expanded.add(n.id));
        reload();
    }

    private static CollectionNode nodeOf(TreePath path) {
        Object o = ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
        return o instanceof CollectionNode n ? n : null;
    }

    private CollectionNode nodeAt(MouseEvent e) {
        TreePath path = tree.getPathForLocation(e.getX(), e.getY());
        if (path == null) {
            return null;
        }
        tree.setSelectionPath(path);
        return nodeOf(path);
    }

    private ExampleRef exampleAt(MouseEvent e) {
        TreePath path = tree.getPathForLocation(e.getX(), e.getY());
        if (path == null) {
            return null;
        }
        Object o = ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
        if (o instanceof ExampleRef ref) {
            tree.setSelectionPath(path);
            return ref;
        }
        return null;
    }

    private void openExample(ExampleRef ref) {
        new ExampleDialog(SwingUtilities.getWindowAncestor(this), ref.owner().name, ref.example(), opener).setVisible(true);
    }

    private void examplePopup(MouseEvent e, ExampleRef ref) {
        JPopupMenu menu = new JPopupMenu();
        menu.add(item("Open", () -> openExample(ref)));
        menu.add(item("Rename…", () -> {
            String name = ask("Rename example", "Name", ref.example().name);
            if (name != null) {
                store.renameExample(ref.example(), name);
            }
        }));
        menu.addSeparator();
        menu.add(item("Delete", () -> {
            if (JOptionPane.showConfirmDialog(this, "Delete example \"" + ref.example().name + "\"?", "Delete example",
                    JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
                store.deleteExample(ref.owner(), ref.example());
            }
        }));
        menu.show(tree, e.getX(), e.getY());
    }

    private void popup(MouseEvent e) {
        if (!e.isPopupTrigger()) {
            return;
        }
        ExampleRef ref = exampleAt(e);
        if (ref != null) {
            examplePopup(e, ref);
            return;
        }
        CollectionNode n = nodeAt(e);
        if (n == null) {
            return;
        }
        JPopupMenu menu = new JPopupMenu();
        if (n.isContainer()) {
            menu.add(item("Add request", () -> {
                String name = ask("Add request", "Request name", "New request");
                if (name != null) {
                    RequestModel r = new RequestModel();
                    r.name = name;
                    expanded.add(n.id);
                    store.addRequest(n, r);
                    opener.accept(r.copy());
                }
            }));
            menu.add(item("Add folder", () -> {
                String name = ask("Add folder", "Folder name", "New folder");
                if (name != null) {
                    expanded.add(n.id);
                    store.addFolder(n, name);
                }
            }));
            menu.addSeparator();
        } else {
            menu.add(item("Open", () -> opener.accept(n.request.copy())));
        }
        menu.add(item("Rename…", () -> {
            String name = ask("Rename", "Name", n.name);
            if (name != null) {
                store.rename(n, name);
            }
        }));
        menu.add(item("Edit description…", () -> editDescription(n)));
        if (n.isContainer()) {
            menu.add(item("Edit auth…", () -> editAuth(n)));
        }
        if (n.kind == CollectionNode.Kind.COLLECTION) {
            menu.add(item("Edit variables…", () -> editVariables(n)));
            menu.addSeparator();
            menu.add(item("Export as Postman collection…", () -> export(n, false)));
            menu.add(item("Export as OpenAPI…", () -> export(n, true)));
            menu.add(item("Generate API docs…", () -> generateDocs(n)));
        }
        menu.add(item("Duplicate", () -> store.duplicate(n)));
        menu.addSeparator();
        menu.add(item("Delete", () -> {
            if (JOptionPane.showConfirmDialog(this, "Delete \"" + n.name + "\"?", "Delete",
                    JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
                store.delete(n);
            }
        }));
        extendMenu(menu, n);
        menu.show(tree, e.getX(), e.getY());
    }

    /** Hook for later features to add items to a node's context menu. */
    protected void extendMenu(JPopupMenu menu, CollectionNode node) {
    }

    private void editDescription(CollectionNode n) {
        JTextArea area = new JTextArea(n.description, 10, 50);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        JScrollPane sp = new JScrollPane(area);
        sp.setPreferredSize(new Dimension(520, 240));
        if (JOptionPane.showConfirmDialog(this, sp, "Description (Markdown) of " + n.name,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            store.setDescription(n, area.getText());
        }
    }

    private void export(CollectionNode n, boolean openApi) {
        String base = n.name.replaceAll("[^A-Za-z0-9._-]+", "_");
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File(openApi ? base + ".openapi.yaml" : base + ".postman_collection.json"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        try {
            if (openApi) {
                Importer.writeJsonOrYaml(chooser.getSelectedFile().toPath(), OpenApiExporter.write(n));
            } else {
                Importer.writeJson(chooser.getSelectedFile().toPath(), PostmanCollectionIO.write(n));
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Export failed: " + ex.getMessage(), "Export", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void generateDocs(CollectionNode n) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Save API docs (.html or .md)");
        chooser.setSelectedFile(new File(n.name.replaceAll("[^A-Za-z0-9._-]+", "_") + "-api-docs.html"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File file = chooser.getSelectedFile();
        boolean markdown = file.getName().toLowerCase().endsWith(".md");
        try {
            Files.writeString(file.toPath(), markdown ? ApiDocGenerator.markdown(n) : ApiDocGenerator.html(n));
            if (!markdown && Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)
                    && JOptionPane.showConfirmDialog(this, "Docs saved. Open them in your browser?", "API docs",
                    JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
                Desktop.getDesktop().browse(file.toURI());
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Could not generate docs: " + ex.getMessage(), "API docs",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private void editAuth(CollectionNode n) {
        AuthEditor editor = new AuthEditor(n.kind == CollectionNode.Kind.FOLDER);
        editor.load(n.auth == null ? new AuthModel(n.kind == CollectionNode.Kind.FOLDER ? AuthType.INHERIT : AuthType.NONE) : n.auth);
        editor.setPreferredSize(new Dimension(520, 220));
        if (JOptionPane.showConfirmDialog(this, editor, "Auth for " + n.name + " (requests set to inherit use it)",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            n.auth = editor.getAuth();
            store.changed();
        }
    }

    private void editVariables(CollectionNode n) {
        KeyValueTable table = new KeyValueTable("Variable", "Value");
        table.setRows(n.variables);
        table.setPreferredSize(new Dimension(560, 300));
        if (JOptionPane.showConfirmDialog(this, table, "Variables of " + n.name,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            table.stopEditing();
            n.variables = table.getRows();
            store.changed();
        }
    }

    private String ask(String title, String label, String initial) {
        Object v = JOptionPane.showInputDialog(this, label, title, JOptionPane.PLAIN_MESSAGE, null, null, initial);
        return v == null || v.toString().isBlank() ? null : v.toString().trim();
    }

    protected static JMenuItem item(String text, Runnable action) {
        JMenuItem it = new JMenuItem(text);
        it.addActionListener(_ -> action.run());
        return it;
    }

    private void reload() {
        String q = filter.getText().trim().toLowerCase(Locale.ROOT);
        root.removeAllChildren();
        for (CollectionNode c : store.collections()) {
            DefaultMutableTreeNode t = build(c, q);
            if (t != null) {
                root.add(t);
            }
        }
        treeModel.reload();
        restoreExpansion(root, !q.isEmpty());
    }

    /** Builds the subtree; with a filter, keeps only matching requests and their ancestors. */
    private DefaultMutableTreeNode build(CollectionNode n, String q) {
        DefaultMutableTreeNode t = new DefaultMutableTreeNode(n);
        for (CollectionNode c : n.children) {
            DefaultMutableTreeNode child = build(c, q);
            if (child != null) {
                t.add(child);
            }
        }
        boolean matches = q.isEmpty() || n.name.toLowerCase(Locale.ROOT).contains(q)
                || (n.request != null && n.request.url.toLowerCase(Locale.ROOT).contains(q));
        for (ResponseExample ex : n.examples) {
            if (matches || ex.name.toLowerCase(Locale.ROOT).contains(q)) {
                t.add(new DefaultMutableTreeNode(new ExampleRef(n, ex), false));
            }
        }
        return matches || t.getChildCount() > 0 ? t : null;
    }

    private void restoreExpansion(DefaultMutableTreeNode node, boolean all) {
        Enumeration<?> e = node.children();
        while (e.hasMoreElements()) {
            DefaultMutableTreeNode child = (DefaultMutableTreeNode) e.nextElement();
            if (!(child.getUserObject() instanceof CollectionNode n)) {
                continue;
            }
            // Containers follow the filter; a request (whose children are examples) only when the user opened it.
            if ((n.isContainer() && all) || expanded.contains(n.id)) {
                tree.expandPath(new TreePath(child.getPath()));
            }
            restoreExpansion(child, all);
        }
    }

    private final class DndHandler extends TransferHandler {
        @Override
        public int getSourceActions(JComponent c) {
            return MOVE;
        }

        @Override
        protected Transferable createTransferable(JComponent c) {
            TreePath p = tree.getSelectionPath();
            dragged = p == null ? null : nodeOf(p);
            return dragged == null ? null : new StringSelection(dragged.id);
        }

        @Override
        public boolean canImport(TransferSupport support) {
            if (!support.isDrop() || dragged == null || dragged.kind == CollectionNode.Kind.COLLECTION) {
                return false;
            }
            JTree.DropLocation loc = (JTree.DropLocation) support.getDropLocation();
            if (loc.getPath() == null) {
                return false;
            }
            CollectionNode target = nodeOf(loc.getPath());
            return target != null && target.isContainer() && target != dragged;
        }

        @Override
        public boolean importData(TransferSupport support) {
            if (!canImport(support)) {
                return false;
            }
            JTree.DropLocation loc = (JTree.DropLocation) support.getDropLocation();
            CollectionNode target = nodeOf(loc.getPath());
            expanded.add(target.id);
            return store.move(dragged, target, loc.getChildIndex());
        }

        @Override
        protected void exportDone(JComponent source, Transferable data, int action) {
            dragged = null;
        }
    }

    private static final class Renderer extends DefaultTreeCellRenderer {
        @Override
        public Component getTreeCellRendererComponent(JTree tree, Object value, boolean sel, boolean expanded,
                                                      boolean leaf, int row, boolean hasFocus) {
            super.getTreeCellRendererComponent(tree, value, sel, expanded, leaf, row, hasFocus);
            Object o = ((DefaultMutableTreeNode) value).getUserObject();
            if (o instanceof ExampleRef ref) {
                setIcon(null);
                setText("<html><font color='#8a8a8a'>Example</font>&nbsp; "
                        + ref.example().name.replace("&", "&amp;").replace("<", "&lt;") + "</html>");
                setToolTipText("Saved response. Double-click to open.");
            } else if (o instanceof CollectionNode n) {
                String name = n.name.replace("&", "&amp;").replace("<", "&lt;");
                if (n.kind == CollectionNode.Kind.REQUEST) {
                    setIcon(null);
                    setText("<html>" + MethodStyle.badge(n.request.method) + "&nbsp; " + name + "</html>");
                    setToolTipText(n.examples.isEmpty() ? n.request.url
                            : n.request.url + " (" + n.examples.size() + (n.examples.size() == 1 ? " example)" : " examples)"));
                } else {
                    setText(n.kind == CollectionNode.Kind.COLLECTION ? "<html><b>" + name + "</b></html>" : name);
                    setIcon(expanded ? getOpenIcon() : getClosedIcon());
                    setToolTipText(n.description == null || n.description.isBlank() ? null : n.description);
                }
            }
            return this;
        }
    }
}
