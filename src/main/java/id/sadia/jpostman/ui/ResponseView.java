package id.sadia.jpostman.ui;

import id.sadia.jpostman.http.Cookies;
import id.sadia.jpostman.model.ResponseModel;
import id.sadia.jpostman.util.Format;
import id.sadia.jpostman.util.Json;
import id.sadia.jpostman.util.XmlFormat;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JEditorPane;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;

/** Response viewer: status line, body (pretty/raw/preview), headers and cookies. */
public class ResponseView extends JPanel {
    private static final String EMPTY = "empty";
    private static final String RESULT = "result";

    private final CardLayout outer = new CardLayout();
    private final JPanel outerPanel = new JPanel(outer);
    private final JLabel emptyLabel = new JLabel("Send a request to see the response here.", SwingConstants.CENTER);

    private final JLabel statusLabel = new JLabel();
    private final JLabel timeLabel = new JLabel();
    private final JLabel sizeLabel = new JLabel();
    private final JTabbedPane tabs = new JTabbedPane();

    private final JToggleButton prettyBtn = new JToggleButton("Pretty", true);
    private final JToggleButton rawBtn = new JToggleButton("Raw");
    private final JToggleButton previewBtn = new JToggleButton("Preview");
    private final CardLayout bodyCards = new CardLayout();
    private final JPanel bodyPanel = new JPanel(bodyCards);
    private final CodeEditor pretty = new CodeEditor(CodeEditor.PLAIN, false);
    private final CodeEditor raw = new CodeEditor(CodeEditor.PLAIN, false);
    private final JEditorPane htmlPreview = new JEditorPane();
    private final JLabel imagePreview = new JLabel("", SwingConstants.CENTER);
    private final CardLayout previewCards = new CardLayout();
    private final JPanel previewPanel = new JPanel(previewCards);

    private final DefaultTableModel headersModel = readOnlyModel("Name", "Value");
    private final DefaultTableModel cookiesModel = readOnlyModel("Name", "Value", "Domain", "Path", "Expires", "HttpOnly", "Secure");

    private final JToggleButton wrapBtn = new JToggleButton("Wrap lines", true);
    /** Wrapping a very large body makes scrolling slow, so it starts unwrapped above this size. */
    private static final int AUTO_WRAP_LIMIT = 2 * 1024 * 1024;
    private final JButton saveExample = new JButton("Save response");
    private Runnable saveExampleAction;
    private ResponseModel current;

    public ResponseView() {
        super(new BorderLayout());
        emptyLabel.setEnabled(false);
        outerPanel.add(emptyLabel, EMPTY);
        outerPanel.add(buildResult(), RESULT);
        add(outerPanel, BorderLayout.CENTER);
        outer.show(outerPanel, EMPTY);
    }

    private JPanel buildResult() {
        JPanel status = new JPanel();
        status.setLayout(new BoxLayout(status, BoxLayout.X_AXIS));
        status.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        status.add(new JLabel("Response"));
        status.add(Box.createHorizontalGlue());
        status.add(statusLabel);
        status.add(Box.createHorizontalStrut(16));
        status.add(timeLabel);
        status.add(Box.createHorizontalStrut(16));
        status.add(sizeLabel);

        ButtonGroup mode = new ButtonGroup();
        JPanel modeBar = new JPanel();
        modeBar.setLayout(new BoxLayout(modeBar, BoxLayout.X_AXIS));
        modeBar.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        for (JToggleButton b : List.of(prettyBtn, rawBtn, previewBtn)) {
            mode.add(b);
            modeBar.add(b);
            b.addActionListener(_ -> showBodyMode());
        }
        wrapBtn.setToolTipText("Wrap long lines to fit the width");
        wrapBtn.addActionListener(_ -> applyWrap());
        modeBar.add(Box.createHorizontalStrut(8));
        modeBar.add(wrapBtn);
        modeBar.add(Box.createHorizontalGlue());
        JButton copy = new JButton("Copy");
        copy.addActionListener(_ -> copyBody());
        JButton save = new JButton("Save to file…");
        save.setToolTipText("Save the response body to a file");
        save.addActionListener(_ -> saveBody());
        saveExample.setToolTipText("Save this response as an example under the request in its collection");
        saveExample.setVisible(false);
        saveExample.addActionListener(_ -> {
            if (saveExampleAction != null && current != null && !current.isError()) {
                saveExampleAction.run();
            }
        });
        modeBar.add(saveExample);
        modeBar.add(Box.createHorizontalStrut(4));
        modeBar.add(copy);
        modeBar.add(Box.createHorizontalStrut(4));
        modeBar.add(save);

        htmlPreview.setEditable(false);
        htmlPreview.setContentType("text/html");
        htmlPreview.getDocument().putProperty("IgnoreCharsetDirective", Boolean.TRUE);
        previewPanel.add(new JScrollPane(htmlPreview), "html");
        previewPanel.add(new JScrollPane(imagePreview), "image");

        bodyPanel.add(pretty, "pretty");
        bodyPanel.add(raw, "raw");
        bodyPanel.add(previewPanel, "preview");

        JPanel bodyTab = new JPanel(new BorderLayout());
        bodyTab.add(modeBar, BorderLayout.NORTH);
        bodyTab.add(bodyPanel, BorderLayout.CENTER);

        tabs.addTab("Body", bodyTab);
        tabs.addTab("Headers", new JScrollPane(table(headersModel)));
        tabs.addTab("Cookies", new JScrollPane(table(cookiesModel)));

        JPanel p = new JPanel(new BorderLayout());
        p.add(status, BorderLayout.NORTH);
        p.add(tabs, BorderLayout.CENTER);
        return p;
    }

    private static DefaultTableModel readOnlyModel(String... cols) {
        return new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private static JTable table(DefaultTableModel m) {
        JTable t = new JTable(m);
        t.setRowHeight(t.getRowHeight() + 6);
        t.setFillsViewportHeight(true);
        t.setAutoCreateRowSorter(true);
        return t;
    }

    /** Shows a "Save response" button that runs {@code action} for the response on screen. */
    public void setSaveExampleAction(Runnable action) {
        saveExampleAction = action;
        saveExample.setVisible(action != null);
    }

    /** Briefly confirms on the "Save response" button that the response was saved. */
    public void flashSaved() {
        saveExample.setText("Saved");
        saveExample.setEnabled(false);
        javax.swing.Timer t = new javax.swing.Timer(1500, _ -> {
            saveExample.setText("Save response");
            saveExample.setEnabled(true);
        });
        t.setRepeats(false);
        t.start();
    }

    public ResponseModel current() {
        return current;
    }

    public void showLoading() {
        emptyLabel.setText("Sending request…");
        outer.show(outerPanel, EMPTY);
    }

    public void show(ResponseModel r) {
        current = r;
        if (r.isError()) {
            emptyLabel.setText("<html><div style='text-align:center'>Could not get a response<br><br>"
                    + escape(r.error) + "</div></html>");
            outer.show(outerPanel, EMPTY);
            return;
        }
        statusLabel.setText(r.status + " " + r.statusText);
        statusLabel.setForeground(statusColor(r.status));
        timeLabel.setText(Format.millis(r.timeMillis));
        long headerBytes = r.headers.entrySet().stream()
                .mapToLong(e -> e.getValue().stream().mapToLong(v -> e.getKey().length() + v.length() + 4).sum())
                .sum();
        sizeLabel.setText(Format.bytes(r.body.length + headerBytes));
        sizeLabel.setToolTipText("Body " + Format.bytes(r.body.length) + ", headers " + Format.bytes(headerBytes));

        String text = r.bodyText();
        String ct = r.contentType();
        if (text.length() > AUTO_WRAP_LIMIT) {
            wrapBtn.setSelected(false);
        }
        applyWrap();
        raw.setText(text);
        if (ct.contains("json") || Json.isJson(text)) {
            pretty.setSyntax(CodeEditor.JSON);
            pretty.setText(Json.prettyOrSame(text));
        } else if (ct.contains("xml")) {
            pretty.setSyntax(CodeEditor.XML);
            pretty.setText(XmlFormat.prettyOrSame(text));
        } else if (ct.contains("html")) {
            pretty.setSyntax(CodeEditor.HTML);
            pretty.setText(text);
        } else if (ct.contains("javascript")) {
            pretty.setSyntax(CodeEditor.JAVASCRIPT);
            pretty.setText(text);
        } else {
            pretty.setSyntax(CodeEditor.PLAIN);
            pretty.setText(ct.startsWith("image/") ? "(binary image, see Preview)" : text);
        }

        if (ct.startsWith("image/")) {
            imagePreview.setIcon(new ImageIcon(r.body));
            previewCards.show(previewPanel, "image");
        } else {
            try {
                htmlPreview.setText(ct.contains("html") ? text : "<html><body><pre>" + escape(text) + "</pre></body></html>");
            } catch (RuntimeException _) {
                htmlPreview.setText("<html><body>Preview not available</body></html>");
            }
            htmlPreview.setCaretPosition(0);
            previewCards.show(previewPanel, "html");
        }
        if (ct.startsWith("image/") || ct.contains("html")) {
            previewBtn.setSelected(previewBtn.isSelected() || ct.startsWith("image/"));
        }
        showBodyMode();

        headersModel.setRowCount(0);
        for (Map.Entry<String, List<String>> e : r.headers.entrySet()) {
            for (String v : e.getValue()) {
                headersModel.addRow(new Object[]{e.getKey(), v});
            }
        }
        cookiesModel.setRowCount(0);
        for (Cookies.Cookie c : Cookies.fromResponse(r)) {
            cookiesModel.addRow(new Object[]{c.name(), c.value(), c.domain(), c.path(), c.expires(), c.httpOnly(), c.secure()});
        }
        tabs.setTitleAt(1, "Headers (" + headersModel.getRowCount() + ")");
        tabs.setTitleAt(2, "Cookies (" + cookiesModel.getRowCount() + ")");
        outer.show(outerPanel, RESULT);
    }

    private void applyWrap() {
        pretty.setLineWrap(wrapBtn.isSelected());
        raw.setLineWrap(wrapBtn.isSelected());
    }

    private void showBodyMode() {
        bodyCards.show(bodyPanel, prettyBtn.isSelected() ? "pretty" : rawBtn.isSelected() ? "raw" : "preview");
    }

    private static Color statusColor(int status) {
        if (status >= 200 && status < 300) {
            return new Color(0x2E9D57);
        }
        if (status >= 300 && status < 400) {
            return new Color(0x2F7BD8);
        }
        if (status >= 400) {
            return new Color(0xD64545);
        }
        return UIManager.getColor("Label.foreground");
    }

    private void copyBody() {
        if (current != null && !current.isError()) {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(current.bodyText()), null);
        }
    }

    private void saveBody() {
        if (current == null || current.isError()) {
            return;
        }
        JFileChooser chooser = new JFileChooser();
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                Files.write(chooser.getSelectedFile().toPath(), current.body);
            } catch (Exception e) {
                javax.swing.JOptionPane.showMessageDialog(this, "Could not save: " + e.getMessage());
            }
        }
    }

    private static String escape(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
