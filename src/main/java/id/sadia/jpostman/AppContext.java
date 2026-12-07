package id.sadia.jpostman;

import id.sadia.jpostman.http.HttpExecutor;
import id.sadia.jpostman.store.CollectionStore;
import id.sadia.jpostman.store.HistoryStore;

import java.nio.file.Files;
import java.nio.file.Path;

/** Application-wide services shared by all windows and panels. */
public class AppContext {
    private final Path dataDir;
    private final HttpExecutor executor = new HttpExecutor();
    private final HistoryStore history;
    private final CollectionStore collections;

    public AppContext() {
        this(defaultDataDir());
    }

    public AppContext(Path dataDir) {
        this.dataDir = dataDir;
        try {
            Files.createDirectories(dataDir);
        } catch (Exception e) {
            System.err.println("Cannot create data directory " + dataDir + ": " + e.getMessage());
        }
        this.history = new HistoryStore(dataDir.resolve("history.json"));
        this.collections = new CollectionStore(dataDir.resolve("collections.json"));
    }

    private static Path defaultDataDir() {
        String override = System.getProperty("jpostman.home");
        return override != null ? Path.of(override) : Path.of(System.getProperty("user.home"), ".jpostman");
    }

    public Path dataDir() {
        return dataDir;
    }

    public HttpExecutor executor() {
        return executor;
    }

    public HistoryStore history() {
        return history;
    }

    public CollectionStore collections() {
        return collections;
    }
}
