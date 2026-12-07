package id.sadia.jpostman.ui;

import id.sadia.jpostman.model.RequestModel;
import id.sadia.jpostman.model.ResponseExample;
import id.sadia.jpostman.util.Format;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.text.DateFormat;
import java.util.Date;
import java.util.Objects;
import java.util.function.Consumer;

/** Read-only window showing a saved response example, with a button to open its request in a tab. */
public class ExampleDialog extends JDialog {

    public ExampleDialog(Window owner, String requestName, ResponseExample example, Consumer<RequestModel> opener) {
        Objects.requireNonNull(example, "example");
        String exampleName = example.name == null || example.name.isBlank() ? "Untitled example" : example.name;
        String title = requestName == null || requestName.isBlank()
                ? "Example: " + exampleName
                : "Example: " + exampleName + " (" + requestName + ")";
        super(owner, title, ModalityType.MODELESS);

        RequestModel rq = example.request;
        String line = rq == null ? "" : MethodStyle.badge(rq.method) + "&nbsp; " + escape(rq.url);
        String saved = example.savedAt > 0
                ? "Saved " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(example.savedAt))
                : "Imported";
        JLabel request = new JLabel("<html>" + line + "</html>");
        JLabel meta = new JLabel(saved + (example.timeMillis > 0 ? " · took " + Format.millis(example.timeMillis) : ""));
        meta.setEnabled(false);
        JPanel top = new JPanel(new BorderLayout(12, 0));
        top.setBorder(BorderFactory.createEmptyBorder(10, 12, 4, 12));
        top.add(request, BorderLayout.CENTER);
        top.add(meta, BorderLayout.EAST);

        ResponseView view = new ResponseView();
        view.show(example.toResponse());

        JButton openRequest = new JButton("Open request");
        openRequest.setToolTipText("Open the request this example was saved from in a new tab");
        openRequest.setEnabled(rq != null);
        openRequest.addActionListener(_ -> opener.accept(rq.duplicate()));
        JButton close = new JButton("Close");
        close.addActionListener(_ -> dispose());
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.add(openRequest);
        bottom.add(close);

        JPanel content = new JPanel(new BorderLayout());
        content.add(top, BorderLayout.NORTH);
        content.add(view, BorderLayout.CENTER);
        content.add(bottom, BorderLayout.SOUTH);
        setContentPane(content);
        setSize(new Dimension(820, 600));
        setLocationRelativeTo(owner);
    }

    private static String escape(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
