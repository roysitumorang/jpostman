package id.sadia.jpostman.ui;

import id.sadia.jpostman.codegen.CodeGenerator;
import id.sadia.jpostman.codegen.CodeGenerators;
import id.sadia.jpostman.model.RequestModel;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.datatransfer.StringSelection;
import java.util.Objects;

/** Shows the current request as code in several languages. */
public class CodeSnippetDialog extends JDialog {
    private static CodeGenerator lastUsed = CodeGenerators.all().get(0);
    private static boolean wrapLines = true;

    private final RequestModel request;
    private final JComboBox<CodeGenerator> language = new JComboBox<>(CodeGenerators.all().toArray(CodeGenerator[]::new));
    private final CodeEditor editor = new CodeEditor(CodeEditor.PLAIN, false);

    public CodeSnippetDialog(Window owner, RequestModel resolvedRequest) {
        this.request = Objects.requireNonNull(resolvedRequest, "resolvedRequest");
        super(owner, "Code snippet", ModalityType.MODELESS);
        language.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean sel, boolean focus) {
                return super.getListCellRendererComponent(list, ((CodeGenerator) value).name(), index, sel, focus);
            }
        });
        language.setSelectedItem(lastUsed);
        language.addActionListener(_ -> render());

        JButton copy = new JButton("Copy");
        copy.addActionListener(_ -> Toolkit.getDefaultToolkit().getSystemClipboard()
                .setContents(new StringSelection(editor.getText()), null));
        // Soft wrap only changes how lines are shown; Copy still copies the original lines.
        JToggleButton wrap = new JToggleButton("Wrap lines", wrapLines);
        wrap.setToolTipText("Wrap long lines to fit the width");
        wrap.addActionListener(_ -> {
            wrapLines = wrap.isSelected();
            editor.setLineWrap(wrapLines);
        });
        editor.setLineWrap(wrapLines);
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Language"));
        top.add(language);
        top.add(copy);
        top.add(wrap);
        JLabel note = new JLabel("Variables are resolved with the active environment.");
        note.setEnabled(false);
        note.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));

        JPanel content = new JPanel(new BorderLayout());
        content.add(top, BorderLayout.NORTH);
        content.add(editor, BorderLayout.CENTER);
        content.add(note, BorderLayout.SOUTH);
        setContentPane(content);
        setSize(760, 560);
        setLocationRelativeTo(owner);
        render();
    }

    private void render() {
        CodeGenerator g = (CodeGenerator) language.getSelectedItem();
        lastUsed = g;
        editor.setSyntax(g.syntax());
        editor.setText(g.generate(request));
    }
}
