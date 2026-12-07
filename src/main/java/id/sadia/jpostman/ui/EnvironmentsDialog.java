package id.sadia.jpostman.ui;

import id.sadia.jpostman.model.Environment;
import id.sadia.jpostman.store.EnvironmentStore;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;

/** Manage environments and global variables. */
public class EnvironmentsDialog extends JDialog {
    private static final Object GLOBALS = new Object() {
        @Override
        public String toString() {
            return "Globals";
        }
    };

    private final EnvironmentStore store;
    private final DefaultListModel<Object> listModel = new DefaultListModel<>();
    private final JList<Object> list = new JList<>(listModel);
    private final JTextField name = new JTextField();
    private final KeyValueTable table = new KeyValueTable("Variable", "Value");
    private Object editing;

    public EnvironmentsDialog(Window owner, EnvironmentStore store) {
        super(owner, "Environments", ModalityType.APPLICATION_MODAL);
        this.store = store;

        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                commit();
                show(list.getSelectedValue());
            }
        });
        JButton add = new JButton("Add");
        add.addActionListener(e -> {
            commit();
            Environment env = store.create("New environment");
            reloadList(env);
        });
        JButton dup = new JButton("Duplicate");
        dup.addActionListener(e -> {
            commit();
            if (list.getSelectedValue() instanceof Environment env) {
                Environment copy = env.duplicate();
                store.add(copy);
                reloadList(copy);
            }
        });
        JButton del = new JButton("Delete");
        del.addActionListener(e -> {
            if (list.getSelectedValue() instanceof Environment env && JOptionPane.showConfirmDialog(this,
                    "Delete environment \"" + env.name + "\"?", "Delete", JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
                editing = null;
                store.delete(env);
                reloadList(GLOBALS);
            }
        });
        JPanel listButtons = new JPanel(new GridLayout(1, 3, 4, 0));
        listButtons.add(add);
        listButtons.add(dup);
        listButtons.add(del);
        JPanel left = new JPanel(new BorderLayout(0, 6));
        left.add(new JScrollPane(list), BorderLayout.CENTER);
        left.add(listButtons, BorderLayout.SOUTH);

        JPanel nameRow = new JPanel(new BorderLayout(6, 0));
        nameRow.add(new JLabel("Name"), BorderLayout.WEST);
        nameRow.add(name, BorderLayout.CENTER);
        JLabel hint = new JLabel("Use variables as {{name}} in URLs, params, headers, body and auth. "
                + "Environment overrides collection, which overrides globals.");
        hint.setEnabled(false);
        JPanel right = new JPanel(new BorderLayout(0, 6));
        right.add(nameRow, BorderLayout.NORTH);
        right.add(table, BorderLayout.CENTER);
        right.add(hint, BorderLayout.SOUTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
        split.setDividerLocation(220);
        split.setBorder(null);

        JButton close = new JButton("Close");
        close.addActionListener(e -> dispose());
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.add(close);

        JPanel content = new JPanel(new BorderLayout(0, 8));
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        content.add(split, BorderLayout.CENTER);
        content.add(bottom, BorderLayout.SOUTH);
        setContentPane(content);
        setSize(new Dimension(860, 520));
        setLocationRelativeTo(owner);
        reloadList(store.active().map(Object.class::cast).orElse(GLOBALS));
    }

    @Override
    public void dispose() {
        commit();
        super.dispose();
    }

    private void reloadList(Object select) {
        editing = null;
        listModel.clear();
        listModel.addElement(GLOBALS);
        store.environments().forEach(listModel::addElement);
        list.setSelectedValue(select, true);
    }

    private void show(Object item) {
        editing = item;
        if (item == null) {
            return;
        }
        boolean isGlobals = item == GLOBALS;
        name.setEnabled(!isGlobals);
        name.setText(isGlobals ? "Globals" : ((Environment) item).name);
        table.setRows(isGlobals ? store.globals() : ((Environment) item).variables);
    }

    private void commit() {
        if (editing == null) {
            return;
        }
        table.stopEditing();
        if (editing == GLOBALS) {
            store.setGlobals(table.getRows());
        } else if (editing instanceof Environment env) {
            env.variables = table.getRows();
            if (!name.getText().isBlank()) {
                env.name = name.getText().trim();
            }
            store.changed();
            list.repaint();
        }
    }
}
