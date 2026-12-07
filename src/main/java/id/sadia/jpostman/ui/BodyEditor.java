package id.sadia.jpostman.ui;

import id.sadia.jpostman.model.BodyModel;
import id.sadia.jpostman.model.BodyType;
import id.sadia.jpostman.model.RawLanguage;
import id.sadia.jpostman.util.Json;
import id.sadia.jpostman.util.XmlFormat;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.io.File;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Body tab: picks the body type and edits the matching content. */
public class BodyEditor extends JPanel {
    private final Map<BodyType, JRadioButton> typeButtons = new EnumMap<>(BodyType.class);
    private final JComboBox<RawLanguage> languageBox = new JComboBox<>(RawLanguage.values());
    private final JButton beautify = new JButton("Beautify");
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final KeyValueTable formData = new KeyValueTable("Key", "Value", true);
    private final KeyValueTable urlencoded = new KeyValueTable("Key", "Value");
    private final CodeEditor raw = new CodeEditor(CodeEditor.JSON, true);
    private final JTextField binaryPath = new JTextField();
    private final List<Runnable> listeners = new ArrayList<>();
    private BodyType type = BodyType.NONE;
    private boolean silent;

    public BodyEditor() {
        super(new BorderLayout());
        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.X_AXIS));
        header.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        ButtonGroup group = new ButtonGroup();
        for (BodyType t : BodyType.values()) {
            JRadioButton rb = new JRadioButton(t.label());
            rb.addActionListener(e -> setType(t, true));
            group.add(rb);
            typeButtons.put(t, rb);
            header.add(rb);
            header.add(Box.createHorizontalStrut(6));
        }
        header.add(languageBox);
        header.add(Box.createHorizontalStrut(6));
        header.add(beautify);
        header.add(Box.createHorizontalGlue());
        languageBox.setMaximumSize(languageBox.getPreferredSize());
        languageBox.addActionListener(e -> {
            applyLanguage();
            fire();
        });
        beautify.addActionListener(e -> beautify());

        JLabel none = new JLabel("This request does not have a body", SwingConstants.CENTER);
        none.setEnabled(false);
        content.add(none, BodyType.NONE.name());
        content.add(formData, BodyType.FORM_DATA.name());
        content.add(urlencoded, BodyType.URLENCODED.name());
        content.add(raw, BodyType.RAW.name());
        content.add(binaryPanel(), BodyType.BINARY.name());

        formData.onChange(this::fire);
        urlencoded.onChange(this::fire);
        raw.onChange(this::fire);

        add(header, BorderLayout.NORTH);
        add(content, BorderLayout.CENTER);
        setType(BodyType.NONE, false);
    }

    private JPanel binaryPanel() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT));
        binaryPath.setColumns(40);
        binaryPath.setEditable(false);
        binaryPath.putClientProperty("JTextField.placeholderText", "No file selected");
        JButton browse = new JButton("Select file…");
        browse.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            if (!binaryPath.getText().isBlank()) {
                chooser.setSelectedFile(new File(binaryPath.getText()));
            }
            if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                binaryPath.setText(chooser.getSelectedFile().getAbsolutePath());
                fire();
            }
        });
        p.add(binaryPath);
        p.add(browse);
        return p;
    }

    private void setType(BodyType t, boolean notify) {
        type = t;
        typeButtons.get(t).setSelected(true);
        boolean isRaw = t == BodyType.RAW;
        languageBox.setVisible(isRaw);
        beautify.setVisible(isRaw);
        cards.show(content, t.name());
        if (notify) {
            fire();
        }
    }

    private void applyLanguage() {
        RawLanguage lang = (RawLanguage) languageBox.getSelectedItem();
        raw.setSyntax(switch (lang) {
            case JSON -> CodeEditor.JSON;
            case XML -> CodeEditor.XML;
            case HTML -> CodeEditor.HTML;
            case JAVASCRIPT -> CodeEditor.JAVASCRIPT;
            case TEXT -> CodeEditor.PLAIN;
        });
    }

    private void beautify() {
        RawLanguage lang = (RawLanguage) languageBox.getSelectedItem();
        if (lang == RawLanguage.JSON) {
            raw.setText(Json.prettyOrSame(raw.getText()));
        } else if (lang == RawLanguage.XML) {
            raw.setText(XmlFormat.prettyOrSame(raw.getText()));
        }
    }

    public void onChange(Runnable r) {
        listeners.add(r);
    }

    private void fire() {
        if (!silent) {
            listeners.forEach(Runnable::run);
        }
    }

    public void load(BodyModel body) {
        silent = true;
        try {
            languageBox.setSelectedItem(body.rawLanguage);
            applyLanguage();
            raw.setText(body.raw);
            formData.setRows(body.formData);
            urlencoded.setRows(body.urlencoded);
            binaryPath.setText(body.binaryPath == null ? "" : body.binaryPath);
            setType(body.type, false);
        } finally {
            silent = false;
        }
    }

    public BodyModel getBody() {
        formData.stopEditing();
        urlencoded.stopEditing();
        BodyModel b = new BodyModel();
        b.type = type;
        b.rawLanguage = (RawLanguage) languageBox.getSelectedItem();
        b.raw = raw.getText();
        b.formData = formData.getRows();
        b.urlencoded = urlencoded.getRows();
        b.binaryPath = binaryPath.getText();
        return b;
    }
}
