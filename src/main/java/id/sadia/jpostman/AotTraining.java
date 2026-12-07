package id.sadia.jpostman;

import id.sadia.jpostman.codegen.CodeGenerator;
import id.sadia.jpostman.codegen.CodeGenerators;
import id.sadia.jpostman.io.CurlParser;
import id.sadia.jpostman.io.PostmanCollectionIO;
import id.sadia.jpostman.model.AppTheme;
import id.sadia.jpostman.model.CollectionNode;
import id.sadia.jpostman.model.RequestModel;
import id.sadia.jpostman.ui.CodeSnippetDialog;
import id.sadia.jpostman.ui.MainFrame;
import id.sadia.jpostman.ui.ThemeManager;
import id.sadia.jpostman.util.Json;

import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Training run for the JDK's AOT cache (JEP 483/514). Started with {@code -Djpostman.aotTraining=true}
 * and {@code -XX:AOTCacheOutput=...}, it opens the main window with a throw-away data directory,
 * exercises the common code paths, and exits. The JVM then writes the cache, and later starts with
 * {@code -XX:AOTCache=...} load those classes already parsed and linked.
 */
final class AotTraining {
    private AotTraining() {
    }

    static boolean requested() {
        return Boolean.getBoolean("jpostman.aotTraining");
    }

    static void run() throws Exception {
        Path home = Files.createTempDirectory("jpostman-aot");
        SwingUtilities.invokeLater(() -> {
            AppContext ctx = new AppContext(home);
            ThemeManager.install(AppTheme.LIGHT);
            MainFrame frame = new MainFrame(ctx);
            frame.setVisible(true);

            RequestModel request = CurlParser.parse("curl -X POST 'https://example.com/api/items?page=1' "
                    + "-H 'Content-Type: application/json' -d '{\"name\":\"jpostman\",\"tags\":[\"a\",\"b\"]}'");
            for (CodeGenerator g : CodeGenerators.all()) {
                g.generate(request);
            }
            Json.prettyOrSame(request.body.raw);
            CollectionNode col = CollectionNode.collection("Training");
            col.children.add(CollectionNode.request(request));
            PostmanCollectionIO.write(col);
            CodeSnippetDialog snippets = new CodeSnippetDialog(frame, request);
            snippets.setVisible(true);

            // Let the windows lay out and paint, then exit so the JVM writes the cache.
            Timer done = new Timer(1500, _ -> {
                snippets.dispose();
                frame.dispose();
                System.exit(0);
            });
            done.setRepeats(false);
            done.start();
        });
    }
}
