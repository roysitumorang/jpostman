package id.sadia.jpostman.store;

import id.sadia.jpostman.model.Environment;
import id.sadia.jpostman.model.EnvironmentState;
import id.sadia.jpostman.model.KeyValue;
import id.sadia.jpostman.util.JsonFiles;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/** Environments and globals, saved to {@code environments.json}. Use on the EDT. */
public class EnvironmentStore {
    private final Path file;
    private final EnvironmentState state;
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    public EnvironmentStore(Path file) {
        this.file = file;
        this.state = JsonFiles.read(file, EnvironmentState.class, new EnvironmentState());
    }

    public List<Environment> environments() {
        return state.environments;
    }

    public List<KeyValue> globals() {
        return state.globals;
    }

    public void setGlobals(List<KeyValue> globals) {
        state.globals = KeyValue.copyAll(globals);
        changed();
    }

    public Optional<Environment> active() {
        return state.environments.stream().filter(e -> e.id.equals(state.activeId)).findFirst();
    }

    public void setActive(Environment env) {
        state.activeId = env == null ? null : env.id;
        changed();
    }

    public Environment create(String name) {
        Environment e = new Environment(name);
        state.environments.add(e);
        changed();
        return e;
    }

    public void add(Environment e) {
        state.environments.add(e);
        changed();
    }

    public void delete(Environment e) {
        state.environments.remove(e);
        if (e.id.equals(state.activeId)) {
            state.activeId = null;
        }
        changed();
    }

    /** Enabled variables of {@code rows} as a map (later rows win). */
    public static Map<String, String> toMap(List<KeyValue> rows) {
        Map<String, String> m = new LinkedHashMap<>();
        for (KeyValue kv : KeyValue.active(rows)) {
            m.put(kv.key, kv.value);
        }
        return m;
    }

    public void onChange(Runnable r) {
        listeners.add(r);
    }

    public void changed() {
        JsonFiles.write(file, state);
        listeners.forEach(Runnable::run);
    }
}
