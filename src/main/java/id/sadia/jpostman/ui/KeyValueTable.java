package id.sadia.jpostman.ui;

import id.sadia.jpostman.model.KeyValue;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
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
import java.io.File;
import java.util.ArrayList;
import java.util.EventObject;
import java.util.List;

/**
 * Editable table of {@link KeyValue} rows with an enable checkbox. A blank row is always kept at
 * the bottom so users can type a new entry directly. With {@code allowFiles}, a "File" column turns a
 * row's value into a file path picked from disk (used for multipart form-data).
 */
public class KeyValueTable extends JPanel {
    private final Model model = new Model();
    private final JTable table;
    private final List<Runnable> listeners = new ArrayList<>();
    private boolean silent;
    private boolean stopping;

    public KeyValueTable(String keyLabel, String valueLabel) {
        this(keyLabel, valueLabel, false);
    }

    public KeyValueTable(String keyLabel, String valueLabel, boolean allowFiles) {
        super(new BorderLayout());
        model.keyLabel = keyLabel;
        model.valueLabel = valueLabel;
        model.cols = allowFiles ? List.of(Col.ENABLED, Col.KEY, Col.FILE, Col.VALUE, Col.DESCRIPTION)
                : List.of(Col.ENABLED, Col.KEY, Col.VALUE, Col.DESCRIPTION);
        table = new JTable(model) {
            @Override
            public boolean editCellAt(int row, int column, EventObject e) {
                if (model.cols.get(column) == Col.VALUE && model.rows.get(row).file) {
                    chooseFile(row);
                    return false;
                }
                return super.editCellAt(row, column, e);
            }

            @Override
            public void editingStopped(javax.swing.event.ChangeEvent e) {
                // Also covers edits the table stops itself, e.g. when the user clicks another cell.
                boolean was = stopping;
                stopping = true;
                try {
                    super.editingStopped(e);
                } finally {
                    stopping = was;
                }
            }
        };
        table.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        table.setRowHeight(table.getRowHeight() + 6);
        table.setFillsViewportHeight(true);
        table.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        table.setSurrendersFocusOnKeystroke(true);
        table.getColumnModel().getColumn(0).setMaxWidth(36);
        if (allowFiles) {
            table.getColumnModel().getColumn(2).setMaxWidth(48);
            table.getColumnModel().getColumn(2).setHeaderValue("File");
        }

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
        // Saving a cell notifies change listeners while the edit is still open; if one of them
        // calls back here, stopping the same edit again would recurse without end.
        if (stopping || !table.isEditing()) {
            return;
        }
        stopping = true;
        try {
            table.getCellEditor().stopCellEditing();
        } finally {
            stopping = false;
        }
    }

    private void chooseFile(int row) {
        JFileChooser chooser = new JFileChooser();
        KeyValue kv = model.rows.get(row);
        if (kv.value != null && !kv.value.isBlank()) {
            chooser.setSelectedFile(new File(kv.value));
        }
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            model.setValueAt(chooser.getSelectedFile().getAbsolutePath(), row, model.cols.indexOf(Col.VALUE));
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

    private enum Col { ENABLED, KEY, FILE, VALUE, DESCRIPTION }

    private static final class Model extends AbstractTableModel {
        List<KeyValue> rows = new ArrayList<>();
        List<Col> cols = List.of();
        String keyLabel = "Key";
        String valueLabel = "Value";

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return cols.size();
        }

        @Override
        public String getColumnName(int c) {
            return switch (cols.get(c)) {
                case ENABLED -> "";
                case KEY -> keyLabel;
                case FILE -> "File";
                case VALUE -> valueLabel;
                case DESCRIPTION -> "Description";
            };
        }

        @Override
        public Class<?> getColumnClass(int c) {
            Col col = cols.get(c);
            return col == Col.ENABLED || col == Col.FILE ? Boolean.class : String.class;
        }

        @Override
        public boolean isCellEditable(int r, int c) {
            return true;
        }

        @Override
        public Object getValueAt(int r, int c) {
            KeyValue kv = rows.get(r);
            return switch (cols.get(c)) {
                case ENABLED -> kv.enabled;
                case KEY -> kv.key;
                case FILE -> kv.file;
                case VALUE -> kv.value;
                case DESCRIPTION -> kv.description;
            };
        }

        @Override
        public void setValueAt(Object v, int r, int c) {
            KeyValue kv = rows.get(r);
            switch (cols.get(c)) {
                case ENABLED -> kv.enabled = Boolean.TRUE.equals(v);
                case KEY -> kv.key = String.valueOf(v);
                case FILE -> {
                    kv.file = Boolean.TRUE.equals(v);
                    kv.value = "";
                    fireTableRowsUpdated(r, r);
                }
                case VALUE -> kv.value = String.valueOf(v);
                case DESCRIPTION -> kv.description = String.valueOf(v);
            }
            if (r == rows.size() - 1 && !kv.isBlank()) {
                rows.add(new KeyValue());
                fireTableRowsInserted(rows.size() - 1, rows.size() - 1);
            }
            fireTableCellUpdated(r, c);
        }
    }
}
