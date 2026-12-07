package id.sadia.jpostman.ui;

import id.sadia.jpostman.model.AuthModel;
import id.sadia.jpostman.model.AuthType;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Auth tab: choose a scheme and fill in its credentials. */
public class AuthEditor extends JPanel {
    private final JComboBox<AuthType> typeBox;
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final JTextField username = new JTextField(24);
    private final JPasswordField password = new JPasswordField(24);
    private final JTextField token = new JTextField(40);
    private final JTextField keyName = new JTextField(24);
    private final JTextField keyValue = new JTextField(24);
    private final JComboBox<String> keyIn = new JComboBox<>(new String[]{"Header", "Query params"});
    private final List<Runnable> listeners = new ArrayList<>();
    private boolean silent;

    public AuthEditor(boolean allowInherit) {
        super(new BorderLayout());
        AuthType[] types = allowInherit ? AuthType.values()
                : Arrays.stream(AuthType.values()).filter(t -> t != AuthType.INHERIT).toArray(AuthType[]::new);
        typeBox = new JComboBox<>(types);
        password.putClientProperty("JPasswordField.showRevealButton", true);
        token.putClientProperty("JTextField.placeholderText", "Token or {{variable}}");

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Type"));
        top.add(typeBox);

        content.add(note("This request uses the auth of its folder or collection."), AuthType.INHERIT.name());
        content.add(note("No Authorization header is added."), AuthType.NONE.name());
        content.add(form(new String[]{"Username", "Password"}, new JComponent[]{username, password},
                "Basic sends credentials Base64-encoded; Digest answers the server's challenge."), "CREDENTIALS");
        content.add(form(new String[]{"Token"}, new JComponent[]{token}, "Sent as \"Authorization: Bearer <token>\"."),
                AuthType.BEARER.name());
        content.add(form(new String[]{"Key", "Value", "Add to"}, new JComponent[]{keyName, keyValue, keyIn}, null),
                AuthType.API_KEY.name());

        typeBox.addActionListener(e -> {
            showCard();
            fire();
        });
        for (JTextComponent f : List.of(username, password, token, keyName, keyValue)) {
            f.getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) {
                    fire();
                }

                @Override
                public void removeUpdate(DocumentEvent e) {
                    fire();
                }

                @Override
                public void changedUpdate(DocumentEvent e) {
                    fire();
                }
            });
        }
        keyIn.addActionListener(e -> fire());

        add(top, BorderLayout.NORTH);
        add(content, BorderLayout.CENTER);
        load(new AuthModel(allowInherit ? AuthType.INHERIT : AuthType.NONE));
    }

    private static JComponent note(String text) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JLabel l = new JLabel(text);
        l.setEnabled(false);
        p.add(l);
        return p;
    }

    private static JComponent form(String[] labels, JComponent[] fields, String hint) {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.anchor = GridBagConstraints.WEST;
        for (int i = 0; i < labels.length; i++) {
            c.gridx = 0;
            c.gridy = i;
            c.weightx = 0;
            c.fill = GridBagConstraints.NONE;
            p.add(new JLabel(labels[i]), c);
            c.gridx = 1;
            c.weightx = 1;
            c.fill = GridBagConstraints.HORIZONTAL;
            p.add(fields[i], c);
        }
        if (hint != null) {
            JLabel h = new JLabel(hint);
            h.setEnabled(false);
            c.gridx = 1;
            c.gridy = labels.length;
            p.add(h, c);
        }
        c.gridy = labels.length + 1;
        c.weighty = 1;
        p.add(new JPanel(), c);
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.add(p, BorderLayout.NORTH);
        return wrap;
    }

    private void showCard() {
        AuthType t = (AuthType) typeBox.getSelectedItem();
        cards.show(content, t == AuthType.BASIC || t == AuthType.DIGEST ? "CREDENTIALS" : t.name());
    }

    public void onChange(Runnable r) {
        listeners.add(r);
    }

    private void fire() {
        if (!silent) {
            listeners.forEach(Runnable::run);
        }
    }

    public void load(AuthModel auth) {
        AuthModel a = auth == null ? new AuthModel() : auth;
        silent = true;
        try {
            AuthType type = a.type;
            if (((DefaultComboBoxModel<AuthType>) typeBox.getModel()).getIndexOf(type) < 0) {
                type = AuthType.NONE;
            }
            typeBox.setSelectedItem(type);
            username.setText(a.username);
            password.setText(a.password);
            token.setText(a.token);
            keyName.setText(a.keyName);
            keyValue.setText(a.keyValue);
            keyIn.setSelectedIndex(a.keyIn == AuthModel.KeyLocation.QUERY ? 1 : 0);
            showCard();
        } finally {
            silent = false;
        }
    }

    public AuthModel getAuth() {
        AuthModel a = new AuthModel((AuthType) typeBox.getSelectedItem());
        a.username = username.getText();
        a.password = new String(password.getPassword());
        a.token = token.getText().trim();
        a.keyName = keyName.getText().trim();
        a.keyValue = keyValue.getText();
        a.keyIn = keyIn.getSelectedIndex() == 1 ? AuthModel.KeyLocation.QUERY : AuthModel.KeyLocation.HEADER;
        return a;
    }
}
