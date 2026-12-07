package id.sadia.jpostman.ui;

import id.sadia.jpostman.BuildInfo;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.UIManager;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.datatransfer.StringSelection;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.net.URI;
import java.util.Objects;

/** Help > About: app name, version, build commit and time, and a link to the repository. */
public class AboutDialog extends JDialog {

    public AboutDialog(Window owner, BuildInfo info) {
        Objects.requireNonNull(info, "info");
        super(owner, "About " + BuildInfo.NAME, ModalityType.APPLICATION_MODAL);

        JLabel name = new JLabel(BuildInfo.NAME);
        Font base = UIManager.getFont("Label.font");
        name.setFont(base.deriveFont(Font.BOLD, base.getSize2D() * 1.8f));
        JLabel tagline = new JLabel("Desktop API client");
        tagline.setEnabled(false);

        JPanel grid = new JPanel(new GridBagLayout());
        int row = 0;
        addRow(grid, row++, "Version", readOnly(info.version()));
        String commit = info.commit() + (info.dirty() ? " (with uncommitted changes)" : "");
        addRow(grid, row++, "Commit", readOnly(commit));
        addRow(grid, row++, "Built", readOnly(info.buildTime()));
        addRow(grid, row, "Source", link(BuildInfo.REPOSITORY_URL));

        JPanel header = new JPanel(new BorderLayout(0, 2));
        header.add(name, BorderLayout.NORTH);
        header.add(tagline, BorderLayout.SOUTH);

        JButton copy = new JButton("Copy details");
        copy.setToolTipText("Copy the version, commit and build time, e.g. for a bug report");
        copy.addActionListener(_ -> Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(
                BuildInfo.NAME + " " + info.version() + "\nCommit: " + commit + "\nBuilt: " + info.buildTime()), null));
        JButton close = new JButton("Close");
        close.addActionListener(_ -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        buttons.add(copy);
        buttons.add(close);

        JPanel content = new JPanel(new BorderLayout(0, 14));
        content.setBorder(BorderFactory.createEmptyBorder(18, 20, 14, 20));
        content.add(header, BorderLayout.NORTH);
        content.add(grid, BorderLayout.CENTER);
        content.add(buttons, BorderLayout.SOUTH);
        setContentPane(content);
        getRootPane().setDefaultButton(close);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowOpened(java.awt.event.WindowEvent e) {
                close.requestFocusInWindow();
            }
        });
        getRootPane().registerKeyboardAction(_ -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    private static void addRow(JPanel grid, int row, String label, JComponent value) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = row;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(3, 0, 3, 12);
        JLabel l = new JLabel(label);
        l.setEnabled(false);
        grid.add(l, c);
        c.gridx = 1;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(3, 0, 3, 0);
        grid.add(value, c);
    }

    /** Selectable text, so the commit hash can be copied. */
    private static JTextField readOnly(String text) {
        JTextField f = new JTextField(text);
        f.setEditable(false);
        f.setBorder(BorderFactory.createEmptyBorder());
        f.setOpaque(false);
        f.setColumns(Math.max(28, text.length()));
        return f;
    }

    private JLabel link(String url) {
        JLabel l = new JLabel("<html><a href=''>" + url.replace("https://", "") + "</a></html>");
        l.setToolTipText(url);
        l.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        l.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                try {
                    Desktop.getDesktop().browse(URI.create(url));
                } catch (Exception _) {
                    // No browser available: copy the link instead so the user can paste it.
                    Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(url), null);
                    l.setToolTipText("Link copied to the clipboard");
                }
            }
        });
        return l;
    }
}
