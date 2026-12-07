package id.sadia.jpostman.ui;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.fife.ui.rtextarea.RTextScrollPane;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;

/** A syntax-highlighting text editor used for request bodies and responses. */
public class CodeEditor extends JPanel {
    public static final String JSON = SyntaxConstants.SYNTAX_STYLE_JSON;
    public static final String XML = SyntaxConstants.SYNTAX_STYLE_XML;
    public static final String HTML = SyntaxConstants.SYNTAX_STYLE_HTML;
    public static final String JAVASCRIPT = SyntaxConstants.SYNTAX_STYLE_JAVASCRIPT;
    public static final String PLAIN = SyntaxConstants.SYNTAX_STYLE_NONE;

    private final RSyntaxTextArea area;

    public CodeEditor(String syntax, boolean editable) {
        super(new BorderLayout());
        area = new RSyntaxTextArea(10, 40);
        area.setSyntaxEditingStyle(syntax);
        area.setCodeFoldingEnabled(true);
        area.setAntiAliasingEnabled(true);
        area.setTabSize(2);
        area.setTabsEmulated(true);
        area.setEditable(editable);
        area.setHighlightCurrentLine(editable);
        RTextScrollPane scroll = new RTextScrollPane(area);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setFoldIndicatorEnabled(true);
        add(scroll, BorderLayout.CENTER);
        ThemeManager.register(this);
    }

    public String getText() {
        return area.getText();
    }

    public void setText(String text) {
        area.setText(text == null ? "" : text);
        area.setCaretPosition(0);
        area.discardAllEdits();
    }

    /** Wraps long lines at word boundaries to fit the width instead of scrolling sideways. */
    public void setLineWrap(boolean wrap) {
        area.setLineWrap(wrap);
        area.setWrapStyleWord(wrap);
    }

    public void setSyntax(String syntax) {
        area.setSyntaxEditingStyle(syntax);
    }

    public RSyntaxTextArea textArea() {
        return area;
    }

    public void onChange(Runnable r) {
        area.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                r.run();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                r.run();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                r.run();
            }
        });
    }
}
