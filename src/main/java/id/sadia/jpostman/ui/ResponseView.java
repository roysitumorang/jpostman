package id.sadia.jpostman.ui;

import id.sadia.jpostman.model.ResponseModel;
import id.sadia.jpostman.util.Json;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;

/** Shows the status line and body of a response. */
public class ResponseView extends JPanel {
    private final JLabel status = new JLabel("Send a request to see the response here.");
    private final CodeEditor body = new CodeEditor(CodeEditor.PLAIN, false);

    public ResponseView() {
        super(new BorderLayout());
        status.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        add(status, BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);
    }

    public void showLoading() {
        status.setText("Sending…");
        body.setText("");
    }

    public void show(ResponseModel r) {
        if (r.isError()) {
            status.setText("Error");
            body.setSyntax(CodeEditor.PLAIN);
            body.setText(r.error);
            return;
        }
        status.setText(r.status + " " + r.statusText + "   ·   " + r.timeMillis + " ms   ·   " + r.body.length + " B");
        String text = r.bodyText();
        if (r.contentType().contains("json") || Json.isJson(text)) {
            body.setSyntax(CodeEditor.JSON);
            body.setText(Json.prettyOrSame(text));
        } else {
            body.setSyntax(r.contentType().contains("xml") ? CodeEditor.XML
                    : r.contentType().contains("html") ? CodeEditor.HTML : CodeEditor.PLAIN);
            body.setText(text);
        }
    }
}
