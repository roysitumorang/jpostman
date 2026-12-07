package id.sadia.jpostman.store;

import id.sadia.jpostman.model.Settings;
import id.sadia.jpostman.util.JsonFiles;

import java.nio.file.Path;

/** Loads and saves {@link Settings}. */
public class SettingsStore {
    private final Path file;
    private final Settings settings;

    public SettingsStore(Path file) {
        this.file = file;
        this.settings = JsonFiles.read(file, Settings.class, new Settings());
    }

    public Settings get() {
        return settings;
    }

    public void save() {
        JsonFiles.write(file, settings);
    }
}
