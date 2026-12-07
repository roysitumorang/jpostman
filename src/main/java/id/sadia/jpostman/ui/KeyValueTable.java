package id.sadia.jpostman.ui;

import id.sadia.jpostman.model.KeyValue;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * Editable table of {@link KeyValue} rows with an enable checkbox. A blank row is always kept at
 * the bottom so users can type a new entry directly.
 */
public class KeyValueTable extends JPanel {
    private final Model model = new Model();
    private final JTable table = new JTable(model);
    private final List<Runnable> listeners = new ArrayList<>();
    private boolean silent;

    public KeyValueTable(String keyLabel, String valueLabel) {
        super(new BorderLayout());
        model.keyLabel = keyLabel;
        model.valueLabel = valueLabel;
        table.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        table.setRowHeight(table.getRowHeight() + 6);
        table.setFillsViewportHeight(true);
        table.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        table.setSurrendersFocusOnKeystroke(true);
        table.getColumnModel().getColumn(0).setMaxWidth(36);
        table.getColumnModel().getColumn(3).setPreferredWidth(120);

        JPopupMenu menu = new JPopupMenu();
        JMenuItem delete = new JMenuItem(new AbstractAction("Delete row") {
            @Override
            public void actionPerformed(ActionEvent e) {
                deleteSelected();
            }
        });
        menu.add(delete);
        table.setComponentPopupMenu(menu);
        table.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "deleteRows");
        table.getActionMap().put("deleteRows", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (!table.isEditing()) {
                    deleteSelected();
                }
            }
        });
        model.addTableModelListener(e -> {
            if (!silent) {
                listeners.forEach(Runnable::run);
            }
        });
        add(new JScrollPane(table), BorderLayout.CENTER);
        setRows(List.of());
    }

    public JTable table() {
        return table;
    }

    public void onChange(Runnable r) {
        listeners.add(r);
    }

    /** Replaces the rows without firing change listeners. */
    public void setRows(List<KeyValue> rows) {
        if (table.isEditing()) {
            table.getCellEditor().cancelCellEditing();
        }
        silent = true;
        try {
            model.rows = KeyValue.copyAll(rows);
            model.rows.removeIf(KeyValue::isBlank);
            model.rows.add(new KeyValue());
            model.fireTableDataChanged();
        } finally {
            silent = false;
        }
    }

    /** Non-blank rows (copies). */
    public List<KeyValue> getRows() {
        List<KeyValue> out = new ArrayList<>();
        for (KeyValue kv : model.rows) {
            if (!kv.isBlank()) {
                out.add(kv.copy());
            }
        }
        return out;
    }

    public void stopEditing() {
        if (table.isEditing()) {
            table.getCellEditor().stopCellEditing();
        }
    }

    private void deleteSelected() {
        int[] selected = table.getSelectedRows();
        for (int i = selected.length - 1; i >= 0; i--) {
            int row = table.convertRowIndexToModel(selected[i]);
            if (row < model.rows.size() - 1) {
                model.rows.remove(row);
            }
        }
        model.fireTableDataChanged();
    }

    private static final class Model extends AbstractTableModel {
        List<KeyValue> rows = new ArrayList<>();
        String keyLabel = "Key";
        String valueLabel = "Value";

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return 4;
        }

        @Override
        public String getColumnName(int c) {
            return switch (c) {
                case 0 -> "";
                case 1 -> keyLabel;
                case 2 -> valueLabel;
                default -> "Description";
            };
        }

        @Override
        public Class<?> getColumnClass(int c) {
            return c == 0 ? Boolean.class : String.class;
        }

        @Override
        public boolean isCellEditable(int r, int c) {
            return true;
        }

        @Override
        public Object getValueAt(int r, int c) {
            KeyValue kv = rows.get(r);
            return switch (c) {
                case 0 -> kv.enabled;
                case 1 -> kv.key;
                case 2 -> kv.value;
                default -> kv.description;
            };
        }

        @Override
        public void setValueAt(Object v, int r, int c) {
            KeyValue kv = rows.get(r);
            switch (c) {
                case 0 -> kv.enabled = Boolean.TRUE.equals(v);
                case 1 -> kv.key = String.valueOf(v);
                case 2 -> kv.value = String.valueOf(v);
                default -> kv.description = String.valueOf(v);
            }
            if (r == rows.size() - 1 && !kv.isBlank()) {
                rows.add(new KeyValue());
                fireTableRowsInserted(rows.size() - 1, rows.size() - 1);
            }
            fireTableCellUpdated(r, c);
        }
    }
}
