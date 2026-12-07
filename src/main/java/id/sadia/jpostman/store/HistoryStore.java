package id.sadia.jpostman.store;

import com.fasterxml.jackson.core.type.TypeReference;
import id.sadia.jpostman.model.HistoryEntry;
import id.sadia.jpostman.model.RequestModel;
import id.sadia.jpostman.model.ResponseModel;
import id.sadia.jpostman.util.JsonFiles;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Newest-first list of sent requests, capped and saved to {@code history.json}. */
public class HistoryStore {
    public static final int MAX_ENTRIES = 500;

    private final Path file;
    private final List<HistoryEntry> entries;
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    public HistoryStore(Path file) {
        this.file = file;
        this.entries = new ArrayList<>(JsonFiles.read(file, new TypeReference<List<HistoryEntry>>() {
        }, List.of()));
    }

    public synchronized List<HistoryEntry> entries() {
        return List.copyOf(entries);
    }

    public void record(RequestModel request, ResponseModel response) {
        synchronized (this) {
            entries.add(0, new HistoryEntry(request.copy(), response));
            while (entries.size() > MAX_ENTRIES) {
                entries.remove(entries.size() - 1);
            }
        }
        changed();
    }

    public void remove(HistoryEntry entry) {
        synchronized (this) {
            entries.remove(entry);
        }
        changed();
    }

    public void clear() {
        synchronized (this) {
            entries.clear();
        }
        changed();
    }

    public void onChange(Runnable r) {
        listeners.add(r);
    }

    private void changed() {
        JsonFiles.write(file, entries());
        listeners.forEach(Runnable::run);
    }
}
