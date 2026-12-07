package id.sadia.jpostman.ui;

import id.sadia.jpostman.AppContext;
import id.sadia.jpostman.model.RequestModel;

import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import java.awt.BorderLayout;
import java.awt.Dimension;

/** The main application window. */
public class MainFrame extends JFrame {
    protected final AppContext ctx;

    public MainFrame(AppContext ctx) {
        super("jpostman");
        this.ctx = ctx;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(900, 600));
        setSize(1280, 820);
        setLocationRelativeTo(null);
        setJMenuBar(buildMenuBar());
        getContentPane().add(new RequestPanel(ctx, new RequestModel()), BorderLayout.CENTER);
    }

    private JMenuBar buildMenuBar() {
        JMenuBar bar = new JMenuBar();
        JMenu file = new JMenu("File");
        JMenuItem exit = new JMenuItem("Exit");
        exit.addActionListener(e -> dispose());
        file.add(exit);
        bar.add(file);
        return bar;
    }
}
