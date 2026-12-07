package id.sadia.jpostman.store;

import id.sadia.jpostman.model.RequestModel;
import id.sadia.jpostman.model.ResponseModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HistoryStoreTest {
    @Test
    void recordsNewestFirstCapsAndPersists(@TempDir Path dir) {
        Path file = dir.resolve("history.json");
        HistoryStore store = new HistoryStore(file);
        for (int i = 0; i < HistoryStore.MAX_ENTRIES + 5; i++) {
            RequestModel r = new RequestModel();
            r.url = "http://x/" + i;
            ResponseModel resp = new ResponseModel();
            resp.status = 200;
            store.record(r, resp);
        }
        assertEquals(HistoryStore.MAX_ENTRIES, store.entries().size());
        assertEquals("http://x/" + (HistoryStore.MAX_ENTRIES + 4), store.entries().get(0).request.url);
        HistoryStore reloaded = new HistoryStore(file);
        assertEquals(HistoryStore.MAX_ENTRIES, reloaded.entries().size());
        assertEquals(200, reloaded.entries().get(0).status);
    }
}
