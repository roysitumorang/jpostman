package id.sadia.jpostman.store;

import id.sadia.jpostman.model.AppTheme;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsStoreTest {
    @Test
    void persistsTheme(@TempDir Path dir) {
        SettingsStore store = new SettingsStore(dir.resolve("settings.json"));
        assertEquals(AppTheme.LIGHT, store.get().theme);
        store.get().theme = AppTheme.MAC_DARK;
        store.save();
        assertEquals(AppTheme.MAC_DARK, new SettingsStore(dir.resolve("settings.json")).get().theme);
    }

    @Test
    void toggleKeepsFamily() {
        assertEquals(AppTheme.DARK, AppTheme.LIGHT.toggled());
        assertEquals(AppTheme.MAC_LIGHT, AppTheme.MAC_DARK.toggled());
        assertTrue(AppTheme.DARK.isDark());
    }
}
