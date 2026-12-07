package id.sadia.jpostman.ui;

import id.sadia.jpostman.AppContext;
import id.sadia.jpostman.http.AuthApplier;
import id.sadia.jpostman.http.HttpExecutor;
import id.sadia.jpostman.io.CurlParser;
import id.sadia.jpostman.model.HttpMethod;
import id.sadia.jpostman.model.KeyValue;
import id.sadia.jpostman.model.RequestModel;
import id.sadia.jpostman.model.ResponseModel;
import id.sadia.jpostman.util.UrlUtil;
import id.sadia.jpostman.util.Variables;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Editor for one request (method, URL, params, headers, body) plus its response. */
public class RequestPanel extends JPanel {
    private final AppContext ctx;
    private RequestModel model;

    private final JComboBox<HttpMethod> methodBox = new JComboBox<>(HttpMethod.values());
    private final JTextField urlField = new JTextField() {
        @Override
        public String getToolTipText(java.awt.event.MouseEvent event) {
            return resolvedUrlTip();
        }
    };
    private final JButton sendButton = new JButton("Send");
    private final JTabbedPane requestTabs = new JTabbedPane();
    private final KeyValueTable paramsTable = new KeyValueTable("Key", "Value");
    private final KeyValueTable headersTable = new KeyValueTable("Header", "Value");
    private final BodyEditor bodyEditor = new BodyEditor();
    private final AuthEditor authEditor = new AuthEditor(true);
    private final ResponseView responseView = new ResponseView();
    private final List<Runnable> changeListeners = new ArrayList<>();

    private HttpExecutor.Call inFlight;
    /** The request as edited when the response on screen was received. */
    private RequestModel lastSent;
    private boolean syncing;

    public RequestPanel(AppContext ctx, RequestModel model) {
        // Java 25 flexible constructor body: check and store the arguments before JPanel's constructor runs.
        this.ctx = Objects.requireNonNull(ctx, "ctx");
        this.model = Objects.requireNonNull(model, "model");
        super(new BorderLayout());

        urlField.putClientProperty("JTextField.placeholderText", "Enter a URL, e.g. https://httpbin.org/get");
        urlField.setToolTipText("");
        sendButton.putClientProperty("JButton.buttonType", "default");
        sendButton.addActionListener(_ -> sendOrCancel());
        responseView.setSaveExampleAction(this::saveResponseAsExample);
        urlField.addActionListener(_ -> sendOrCancel());

        JPanel bar = new JPanel(new BorderLayout(6, 0));
        bar.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        bar.add(methodBox, BorderLayout.WEST);
        bar.add(urlField, BorderLayout.CENTER);
        JButton codeButton = new JButton("</>");
        codeButton.setToolTipText("Code snippet");
        codeButton.addActionListener(_ -> showCode());
        JButton saveButton = new JButton("Save");
        saveButton.setToolTipText("Save this request to its collection, or choose where to save it");
        saveButton.addActionListener(_ -> {
            MainFrame frame = (MainFrame) SwingUtilities.getAncestorOfClass(MainFrame.class, this);
            if (frame != null) {
                frame.save(this);
            }
        });
        JPanel actions = new JPanel(new GridLayout(1, 3, 6, 0));
        actions.add(sendButton);
        actions.add(saveButton);
        actions.add(codeButton);
        bar.add(actions, BorderLayout.EAST);

        requestTabs.addTab("Params", paramsTable);
        requestTabs.addTab("Auth", authEditor);
        requestTabs.addTab("Headers", headersTable);
        requestTabs.addTab("Body", bodyEditor);

        JPanel top = new JPanel(new BorderLayout());
        top.add(bar, BorderLayout.NORTH);
        top.add(requestTabs, BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, top, responseView);
        split.setResizeWeight(0.45);
        split.setBorder(null);
        add(split, BorderLayout.CENTER);

        wireSync();
        registerShortcuts();
        load(model);
    }

    private void wireSync() {
        urlField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                urlEdited();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                urlEdited();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                urlEdited();
            }
        });
        paramsTable.onChange(this::paramsEdited);
        headersTable.onChange(this::fireChanged);
        bodyEditor.onChange(this::fireChanged);
        authEditor.onChange(this::fireChanged);
        methodBox.addActionListener(_ -> fireChanged());
    }

    private void registerShortcuts() {
        KeyStroke ctrlEnter = KeyStroke.getKeyStroke(KeyEvent.VK_ENTER,
                java.awt.Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx());
        getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(ctrlEnter, "send");
        getActionMap().put("send", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                sendOrCancel();
            }
        });
    }

    /** URL changed: rebuild the params table, keeping disabled rows. A pasted cURL command is imported. */
    private void urlEdited() {
        if (syncing) {
            return;
        }
        if (CurlParser.looksLikeCurl(urlField.getText())) {
            String command = urlField.getText();
            SwingUtilities.invokeLater(() -> importCurl(command));
            return;
        }
        syncing = true;
        try {
            List<KeyValue> rows = UrlUtil.parseQuery(urlField.getText());
            for (KeyValue kv : paramsTable.getRows()) {
                if (!kv.enabled) {
                    rows.add(kv);
                }
            }
            paramsTable.setRows(rows);
        } finally {
            syncing = false;
        }
        fireChanged();
    }

    /** Params changed: rebuild the query part of the URL. */
    private void paramsEdited() {
        if (syncing) {
            return;
        }
        syncing = true;
        try {
            urlField.setText(UrlUtil.withQuery(urlField.getText(), paramsTable.getRows()));
        } finally {
            syncing = false;
        }
        fireChanged();
    }

    /** Tab title for the current editor state, without committing it. */
    /** The URL as typed, without committing other editors. */
    public String currentUrl() {
        return urlField.getText().trim();
    }

    public String title() {
        String name = model.name;
        boolean named = name != null && !name.isBlank() && !"Untitled request".equals(name);
        String url = urlField.getText().trim();
        String label = named ? name : url.isEmpty() ? "Untitled request" : url;
        if (label.length() > 40) {
            label = label.substring(0, 37) + "…";
        }
        return methodBox.getSelectedItem() + "  " + label;
    }

    public void focusUrl() {
        urlField.requestFocusInWindow();
    }

    private void importCurl(String command) {
        try {
            RequestModel parsed = CurlParser.parse(command);
            parsed.id = model.id;
            parsed.name = model.name;
            parsed.description = model.description;
            load(parsed);
            fireChanged();
        } catch (IllegalArgumentException _) {
            // Not a complete command yet; leave the text as typed.
        }
    }

    private void showCode() {
        new CodeSnippetDialog(SwingUtilities.getWindowAncestor(this), resolvedRequest()).setVisible(true);
    }

    /** The current request with variables resolved, as it would be sent. */
    public RequestModel resolvedRequest() {
        return prepare(getModel().copy());
    }

    public void onChange(Runnable r) {
        changeListeners.add(r);
    }

    protected void fireChanged() {
        if (!syncing) {
            changeListeners.forEach(Runnable::run);
        }
    }

    public void load(RequestModel m) {
        this.model = m;
        syncing = true;
        try {
            methodBox.setSelectedItem(m.method);
            urlField.setText(m.url);
            paramsTable.setRows(m.params.isEmpty() ? UrlUtil.parseQuery(m.url) : m.params);
            headersTable.setRows(m.headers);
            bodyEditor.load(m.body);
            authEditor.load(m.auth);
        } finally {
            syncing = false;
        }
    }

    /** Writes the editor state into the model and returns it. */
    public RequestModel getModel() {
        commit();
        return model;
    }

    protected void commit() {
        paramsTable.stopEditing();
        headersTable.stopEditing();
        model.method = (HttpMethod) methodBox.getSelectedItem();
        model.url = urlField.getText().trim();
        model.params = paramsTable.getRows();
        model.headers = headersTable.getRows();
        model.body = bodyEditor.getBody();
        model.auth = authEditor.getAuth();
    }

    public void sendOrCancel() {
        if (inFlight != null) {
            inFlight.cancel();
            return;
        }
        commit();
        if (model.url.isBlank()) {
            urlField.requestFocusInWindow();
            return;
        }
        RequestModel edited = model.copy();
        RequestModel prepared = prepare(model.copy());
        responseView.showLoading();
        sendButton.setText("Cancel");
        inFlight = ctx.executor().send(prepared);
        inFlight.result().whenComplete((resp, ex) -> SwingUtilities.invokeLater(() -> {
            inFlight = null;
            sendButton.setText("Send");
            ResponseModel r = resp;
            if (r == null) {
                r = new ResponseModel();
                r.error = ex == null ? "Unknown error" : HttpExecutor.CANCELLED;
            }
            lastSent = edited;
            responseView.show(r);
            onResponse(edited, prepared, r);
        }));
    }

    /**
     * Saves the response on screen as an example under this request's saved collection item. If the
     * request is not in a collection yet, offers to save it first.
     */
    void saveResponseAsExample() {
        ResponseModel r = responseView.current();
        if (r == null || r.isError()) {
            return;
        }
        commit();
        var node = ctx.collections().findRequest(model.id);
        if (node.isEmpty()) {
            int answer = javax.swing.JOptionPane.showConfirmDialog(this,
                    "Responses are saved under the request in its collection, and this request isn't saved yet.\n"
                            + "Save the request to a collection now?",
                    "Save response", javax.swing.JOptionPane.OK_CANCEL_OPTION, javax.swing.JOptionPane.QUESTION_MESSAGE);
            MainFrame frame = (MainFrame) SwingUtilities.getAncestorOfClass(MainFrame.class, this);
            if (answer != javax.swing.JOptionPane.OK_OPTION || frame == null) {
                return;
            }
            frame.save(this);
            node = ctx.collections().findRequest(model.id);
            if (node.isEmpty()) {
                return;
            }
        }
        ctx.collections().addExample(node.get(),
                id.sadia.jpostman.model.ResponseExample.of(lastSent != null ? lastSent : model, r));
        responseView.flashSaved();
    }

    /** Turns the edited request into the request that is actually sent: resolves {{variables}} and auth. */
    protected RequestModel prepare(RequestModel request) {
        Map<String, String> vars = ctx.variablesFor(request);
        RequestModel resolved = Variables.resolveRequest(request, vars);
        return AuthApplier.apply(resolved, Variables.resolveAuth(ctx.effectiveAuth(request), vars));
    }

    private String resolvedUrlTip() {
        String url = urlField.getText();
        if (!url.contains("{{")) {
            return null;
        }
        Map<String, String> vars = ctx.variablesFor(model);
        String resolved = Variables.resolve(url, vars);
        Set<String> missing = Variables.unresolved(url, vars);
        String tip = "<html>" + escape(resolved);
        if (!missing.isEmpty()) {
            tip += "<br><font color='#D64545'>Undefined: " + escape(String.join(", ", missing)) + "</font>";
        }
        return tip + "</html>";
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;");
    }

    /** Called on the EDT after a response (or error) arrives. */
    protected void onResponse(RequestModel edited, RequestModel sent, ResponseModel response) {
        if (!response.isError() || !HttpExecutor.CANCELLED.equals(response.error)) {
            ctx.history().record(edited, response);
        }
    }

    protected AppContext ctx() {
        return ctx;
    }

    protected JTabbedPane requestTabs() {
        return requestTabs;
    }
}
