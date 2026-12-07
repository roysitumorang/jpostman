package id.sadia.jpostman.store;

import id.sadia.jpostman.model.CollectionNode;
import id.sadia.jpostman.model.RequestModel;
import id.sadia.jpostman.model.ResponseExample;
import id.sadia.jpostman.model.ResponseModel;

import java.nio.charset.StandardCharsets;
import java.util.List;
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
    void keepsExamplesThroughSavesReloadsAndDuplicates(@TempDir Path dir) {
        Path file = dir.resolve("collections.json");
        CollectionStore store = new CollectionStore(file);
        CollectionNode api = store.createCollection("API");
        RequestModel r = new RequestModel();
        r.name = "Get user";
        r.url = "{{base}}/users/1";
        CollectionNode node = store.addRequest(api, r);

        ResponseModel resp = new ResponseModel();
        resp.status = 200;
        resp.statusText = "OK";
        resp.headers.put("Content-Type", List.of("application/json"));
        resp.body = "{\"id\":1}".getBytes(StandardCharsets.UTF_8);
        resp.timeMillis = 42;
        CollectionNode[] added = new CollectionNode[1];
        store.onExampleAdded(n -> added[0] = n);
        store.addExample(node, ResponseExample.of(r, resp));
        assertSame(node, added[0]);

        r.url = "{{base}}/users/2";
        assertTrue(store.updateRequest(r));

        CollectionStore reloaded = new CollectionStore(file);
        CollectionNode found = reloaded.findRequest(r.id).orElseThrow();
        assertEquals("{{base}}/users/2", found.request.url);
        assertEquals(1, found.examples.size());
        ResponseExample ex = found.examples.get(0);
        assertEquals("200 OK", ex.name);
        assertEquals("{{base}}/users/1", ex.request.url);
        assertEquals("{\"id\":1}", ex.toResponse().bodyText());
        assertEquals("application/json", ex.toResponse().header("content-type"));

        CollectionNode copy = reloaded.duplicate(found);
        assertEquals(1, copy.examples.size());
        assertFalse(copy.examples.get(0).id.equals(ex.id));

        reloaded.deleteExample(found, ex);
        assertTrue(new CollectionStore(file).findRequest(r.id).orElseThrow().examples.isEmpty());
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
