package id.sadia.jpostman.ui;

import id.sadia.jpostman.model.CollectionNode;
import id.sadia.jpostman.store.CollectionStore;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;

/** Asks for a request name and a collection or folder to save it in. */
public final class SaveRequestDialog {
    public record Result(CollectionNode target, String name) {
    }

    private SaveRequestDialog() {
    }

    public static Result show(Component parent, CollectionStore store, String initialName) {
        Window owner = SwingUtilities.getWindowAncestor(parent);
        JDialog d = new JDialog(owner, "Save request", JDialog.ModalityType.APPLICATION_MODAL);
        JTextField name = new JTextField(initialName == null ? "" : initialName);
        DefaultMutableTreeNode root = new DefaultMutableTreeNode();
        DefaultTreeModel model = new DefaultTreeModel(root);
        JTree tree = new JTree(model);
        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        Runnable reload = () -> {
            root.removeAllChildren();
            for (CollectionNode c : store.collections()) {
                root.add(containers(c));
            }
            model.reload();
            for (int i = 0; i < tree.getRowCount(); i++) {
                tree.expandRow(i);
            }
        };
        reload.run();
        if (tree.getRowCount() > 0) {
            tree.setSelectionRow(0);
        }

        Result[] result = new Result[1];
        JButton newCollection = new JButton("New collection…");
        newCollection.addActionListener(_ -> {
            String n = JOptionPane.showInputDialog(d, "Collection name", "New collection");
            if (n != null && !n.isBlank()) {
                CollectionNode c = store.createCollection(n.trim());
                reload.run();
                select(tree, root, c);
            }
        });
        JButton save = new JButton("Save");
        save.putClientProperty("JButton.buttonType", "default");
        save.addActionListener(_ -> {
            TreePath p = tree.getSelectionPath();
            if (p == null || name.getText().isBlank()) {
                JOptionPane.showMessageDialog(d, "Enter a name and pick a collection or folder.");
                return;
            }
            CollectionNode target = (CollectionNode) ((DefaultMutableTreeNode) p.getLastPathComponent()).getUserObject();
            result[0] = new Result(target, name.getText().trim());
            d.dispose();
        });
        JButton cancel = new JButton("Cancel");
        cancel.addActionListener(_ -> d.dispose());

        JPanel top = new JPanel(new BorderLayout(0, 4));
        top.add(new JLabel("Request name"), BorderLayout.NORTH);
        top.add(name, BorderLayout.CENTER);
        top.add(new JLabel("Save to"), BorderLayout.SOUTH);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(newCollection);
        buttons.add(cancel);
        buttons.add(save);
        JPanel content = new JPanel(new BorderLayout(0, 8));
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        content.add(top, BorderLayout.NORTH);
        JScrollPane sp = new JScrollPane(tree);
        sp.setPreferredSize(new Dimension(420, 280));
        content.add(sp, BorderLayout.CENTER);
        content.add(buttons, BorderLayout.SOUTH);
        d.setContentPane(content);
        d.getRootPane().setDefaultButton(save);
        d.pack();
        d.setLocationRelativeTo(owner);
        d.setVisible(true);
        return result[0];
    }

    private static DefaultMutableTreeNode containers(CollectionNode n) {
        DefaultMutableTreeNode t = new DefaultMutableTreeNode(n);
        for (CollectionNode c : n.children) {
            if (c.isContainer()) {
                t.add(containers(c));
            }
        }
        return t;
    }

    private static void select(JTree tree, DefaultMutableTreeNode root, CollectionNode target) {
        for (int i = 0; i < root.getChildCount(); i++) {
            DefaultMutableTreeNode t = (DefaultMutableTreeNode) root.getChildAt(i);
            if (t.getUserObject() == target) {
                tree.setSelectionPath(new TreePath(t.getPath()));
            }
        }
    }
}
