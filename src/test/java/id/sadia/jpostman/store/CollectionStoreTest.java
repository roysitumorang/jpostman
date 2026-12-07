package id.sadia.jpostman.store;

import id.sadia.jpostman.model.CollectionNode;
import id.sadia.jpostman.model.RequestModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CollectionStoreTest {
    @Test
    void savesFindsUpdatesAndPersists(@TempDir Path dir) {
        Path file = dir.resolve("collections.json");
        CollectionStore store = new CollectionStore(file);
        CollectionNode api = store.createCollection("API");
        CollectionNode users = store.addFolder(api, "Users");
        RequestModel r = new RequestModel();
        r.name = "List users";
        r.url = "https://x/users";
        store.addRequest(users, r);

        r.url = "https://x/users?page=2";
        assertTrue(store.updateRequest(r));
        assertFalse(store.updateRequest(new RequestModel()));

        CollectionStore reloaded = new CollectionStore(file);
        CollectionNode found = reloaded.findRequest(r.id).orElseThrow();
        assertEquals("https://x/users?page=2", found.request.url);
        assertEquals("Users", reloaded.parentOf(found).name);
        assertEquals("API", reloaded.collectionOf(found).name);
    }

    @Test
    void movesNodesButNotIntoThemselves(@TempDir Path dir) {
        CollectionStore store = new CollectionStore(dir.resolve("c.json"));
        CollectionNode api = store.createCollection("API");
        CollectionNode a = store.addFolder(api, "A");
        CollectionNode b = store.addFolder(a, "B");
        CollectionNode req = store.addRequest(api, new RequestModel());

        assertFalse(store.move(a, b, -1));
        assertTrue(store.move(req, b, -1));
        assertSame(b, store.parentOf(req));
        assertTrue(store.move(b, api, 0));
        assertEquals("B", api.children.get(0).name);
    }

    @Test
    void duplicateGetsFreshIds(@TempDir Path dir) {
        CollectionStore store = new CollectionStore(dir.resolve("c.json"));
        CollectionNode api = store.createCollection("API");
        CollectionNode req = store.addRequest(api, new RequestModel());
        CollectionNode copy = store.duplicate(req);
        assertFalse(copy.request.id.equals(req.request.id));
        assertEquals(2, api.children.size());
    }
}
