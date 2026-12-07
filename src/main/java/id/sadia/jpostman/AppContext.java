package id.sadia.jpostman;

import id.sadia.jpostman.http.HttpExecutor;
import id.sadia.jpostman.model.AuthModel;
import id.sadia.jpostman.model.AuthType;
import id.sadia.jpostman.model.CollectionNode;
import id.sadia.jpostman.model.RequestModel;
import id.sadia.jpostman.store.CollectionStore;
import id.sadia.jpostman.store.EnvironmentStore;
import id.sadia.jpostman.store.HistoryStore;
import id.sadia.jpostman.store.SettingsStore;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** Application-wide services shared by all windows and panels. */
public class AppContext {
    private final Path dataDir;
    private final HttpExecutor executor = new HttpExecutor();
    private final HistoryStore history;
    private final CollectionStore collections;
    private final EnvironmentStore environments;
    private final SettingsStore settings;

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
        this.environments = new EnvironmentStore(dataDir.resolve("environments.json"));
        this.settings = new SettingsStore(dataDir.resolve("settings.json"));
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

    public EnvironmentStore environments() {
        return environments;
    }

    public SettingsStore settings() {
        return settings;
    }

    /**
     * The auth that applies to {@code request}: its own, or (for "inherit") the nearest folder or
     * collection that sets one. Returns a NONE auth if nothing applies.
     */
    public AuthModel effectiveAuth(RequestModel request) {
        AuthModel own = request.auth;
        if (own != null && own.type != AuthType.INHERIT) {
            return own;
        }
        CollectionNode node = collections.findRequest(request.id).orElse(null);
        CollectionNode parent = node == null ? null : collections.parentOf(node);
        while (parent != null) {
            if (parent.auth != null && parent.auth.type != AuthType.INHERIT) {
                return parent.auth;
            }
            parent = collections.parentOf(parent);
        }
        return new AuthModel(AuthType.NONE);
    }

    /**
     * Variables visible to {@code request}: globals, then its collection's variables, then the
     * active environment (later scopes override earlier ones).
     */
    public Map<String, String> variablesFor(RequestModel request) {
        Map<String, String> vars = new LinkedHashMap<>(EnvironmentStore.toMap(environments.globals()));
        collections.findRequest(request.id)
                .map(collections::collectionOf)
                .map((CollectionNode c) -> c.variables)
                .ifPresent(v -> vars.putAll(EnvironmentStore.toMap(v)));
        environments.active().ifPresent(e -> vars.putAll(EnvironmentStore.toMap(e.variables)));
        return vars;
    }
}
