package id.sadia.jpostman.util;

import com.fasterxml.jackson.core.type.TypeReference;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Reads and atomically writes JSON files in the data directory. */
public final class JsonFiles {
    private JsonFiles() {
    }

    public static <T> T read(Path file, Class<T> type, T fallback) {
        try {
            return Files.exists(file) ? Json.MAPPER.readValue(file.toFile(), type) : fallback;
        } catch (IOException e) {
            System.err.println("Could not read " + file + ": " + e.getMessage());
            return fallback;
        }
    }

    public static <T> T read(Path file, TypeReference<T> type, T fallback) {
        try {
            return Files.exists(file) ? Json.MAPPER.readValue(file.toFile(), type) : fallback;
        } catch (IOException e) {
            System.err.println("Could not read " + file + ": " + e.getMessage());
            return fallback;
        }
    }

    public static void write(Path file, Object value) {
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Json.MAPPER.writeValue(tmp.toFile(), value);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            System.err.println("Could not write " + file + ": " + e.getMessage());
        }
    }
}
