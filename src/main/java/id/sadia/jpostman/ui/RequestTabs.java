package id.sadia.jpostman.ui;

import id.sadia.jpostman.AppContext;
import id.sadia.jpostman.codegen.CurlGenerator;
import id.sadia.jpostman.model.RequestModel;
import id.sadia.jpostman.model.TabsState;

import javax.swing.JButton;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import java.awt.FlowLayout;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/// Closable tabs, one [RequestPanel] per tab, with a dirty marker and a context menu.
public class RequestTabs extends JTabbedPane {
    private final AppContext ctx;
    private final List<Boolean> dirty = new ArrayList<>();

    public RequestTabs(AppContext ctx) {
        this.ctx = ctx;
        setTabLayoutPolicy(SCROLL_TAB_LAYOUT);
        putClientProperty("JTabbedPane.tabClosable", true);
        putClientProperty("JTabbedPane.tabCloseToolTipText", "Close");
        putClientProperty("JTabbedPane.tabCloseCallback", (BiConsumer<JTabbedPane, Integer>) (_, i) -> closeTab(i));
        putClientProperty("JTabbedPane.tabWidthMode", "preferred");
        JButton add = new JButton("+");
        add.setToolTipText("New tab");
        add.putClientProperty("JButton.buttonType", "toolBarButton");
        add.addActionListener(_ -> newTab());
        JPanel trailing = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        trailing.setOpaque(false);
        trailing.add(add);
        putClientProperty("JTabbedPane.trailingComponent", trailing);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                maybeMenu(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                maybeMenu(e);
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                int i = indexAtLocation(e.getX(), e.getY());
                if (i >= 0 && SwingUtilities.isMiddleMouseButton(e)) {
                    closeTab(i);
                }
            }
        });
    }

    public RequestPanel newTab() {
        return open(new RequestModel());
    }

    /// Opens `model` in a new tab, or selects the tab already showing a request with its id.
    public RequestPanel open(RequestModel model) {
        for (int i = 0; i < getTabCount(); i++) {
            if (panelAt(i).getModel().id.equals(model.id)) {
                setSelectedIndex(i);
                return panelAt(i);
            }
        }
        RequestPanel panel = createPanel(model);
        addTab(panel.title(), panel);
        dirty.add(false);
        int index = getTabCount() - 1;
        setSelectedIndex(index);
        panel.onChange(() -> markDirty(panel, true));
        panel.focusUrl();
        return panel;
    }

    /// Factory hook so later features can use a richer panel.
    protected RequestPanel createPanel(RequestModel model) {
        return new RequestPanel(ctx, model);
    }

    public RequestPanel panelAt(int i) {
        return (RequestPanel) getComponentAt(i);
    }

    public RequestPanel current() {
        int i = getSelectedIndex();
        return i < 0 ? null : panelAt(i);
    }

    public List<RequestPanel> panels() {
        List<RequestPanel> out = new ArrayList<>();
        for (int i = 0; i < getTabCount(); i++) {
            out.add(panelAt(i));
        }
        return out;
    }

    public void markDirty(RequestPanel panel, boolean isDirty) {
        int i = indexOfComponent(panel);
        if (i < 0) {
            return;
        }
        dirty.set(i, isDirty);
        refreshTitle(i);
    }

    public void refreshTitle(int i) {
        RequestPanel p = panelAt(i);
        setTitleAt(i, (dirty.get(i) ? "● " : "") + p.title());
        // Read the URL field directly: getModel() commits open table edits, and this runs while a
        // table cell edit is being saved, which made the edit restart itself until the stack overflowed.
        setToolTipTextAt(i, p.currentUrl());
    }

    public void closeTab(int i) {
        if (i < 0 || i >= getTabCount()) {
            return;
        }
        removeTabAt(i);
        dirty.remove(i);
        if (getTabCount() == 0) {
            newTab();
        }
    }

    public void closeCurrent() {
        closeTab(getSelectedIndex());
    }

    private void closeOthers(int keep) {
        for (int i = getTabCount() - 1; i >= 0; i--) {
            if (i != keep) {
                removeTabAt(i);
                dirty.remove(i);
            }
        }
    }

    /// Closes every tab and leaves one empty tab. Asks first when any tab has unsaved changes.
    public void closeAll() {
        long unsaved = dirty.stream().filter(d -> d).count();
        if (unsaved > 0 && !confirmDiscard(unsaved)) {
            return;
        }
        removeAll();
        dirty.clear();
        newTab();
    }

    /// Asks whether to drop the unsaved changes in `unsaved` tabs.
    protected boolean confirmDiscard(long unsaved) {
        String message = (unsaved == 1 ? "1 tab has" : unsaved + " tabs have")
                + " unsaved changes. Close all tabs anyway?";
        Object[] options = {"Close all", "Cancel"};
        return JOptionPane.showOptionDialog(this, message, "Close all tabs", JOptionPane.DEFAULT_OPTION,
                JOptionPane.WARNING_MESSAGE, null, options, options[1]) == 0;
    }

    private void maybeMenu(MouseEvent e) {
        if (!e.isPopupTrigger()) {
            return;
        }
        int i = indexAtLocation(e.getX(), e.getY());
        if (i < 0) {
            return;
        }
        JPopupMenu menu = new JPopupMenu();
        menu.add(item("Rename…", () -> rename(i)));
        menu.add(item("Duplicate", () -> open(panelAt(i).getModel().duplicate())));
        menu.add(item("Copy as cURL", () -> Toolkit.getDefaultToolkit().getSystemClipboard()
                .setContents(new StringSelection(CurlGenerator.command(panelAt(i).resolvedRequest())), null)));
        menu.addSeparator();
        menu.add(item("Close", () -> closeTab(i)));
        menu.add(item("Close others", () -> closeOthers(i)));
        menu.add(item("Close all", this::closeAll));
        menu.show(this, e.getX(), e.getY());
    }

    private void rename(int i) {
        RequestModel m = panelAt(i).getModel();
        String name = JOptionPane.showInputDialog(this, "Request name", m.name);
        if (name != null && !name.isBlank()) {
            m.name = name.trim();
            markDirty(panelAt(i), true);
        }
    }

    private static JMenuItem item(String text, Runnable action) {
        JMenuItem it = new JMenuItem(text);
        it.addActionListener(_ -> action.run());
        return it;
    }

    public TabsState saveState() {
        TabsState s = new TabsState();
        for (RequestPanel p : panels()) {
            s.tabs.add(p.getModel().copy());
        }
        s.selected = Math.max(0, getSelectedIndex());
        return s;
    }

    public void restoreState(TabsState s) {
        removeAll();
        dirty.clear();
        for (RequestModel m : s.tabs) {
            open(m);
            markDirty(panelAt(getTabCount() - 1), false);
        }
        if (getTabCount() == 0) {
            newTab();
        } else {
            setSelectedIndex(Math.min(s.selected, getTabCount() - 1));
        }
    }
}
