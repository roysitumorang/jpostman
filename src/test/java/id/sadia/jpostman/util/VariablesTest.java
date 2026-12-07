package id.sadia.jpostman.util;

import id.sadia.jpostman.AppContext;
import id.sadia.jpostman.model.BodyModel;
import id.sadia.jpostman.model.CollectionNode;
import id.sadia.jpostman.model.Environment;
import id.sadia.jpostman.model.KeyValue;
import id.sadia.jpostman.model.RawLanguage;
import id.sadia.jpostman.model.RequestModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VariablesTest {
    @Test
    void resolvesNestedAndLeavesUnknown() {
        Map<String, String> vars = Map.of("host", "api.example.com", "base", "https://{{host}}/v1");
        assertEquals("https://api.example.com/v1/users/{{id}}", Variables.resolve("{{base}}/users/{{id}}", vars));
        assertEquals(Set.of("id"), Variables.unresolved("{{base}}/users/{{ id }}", vars));
    }

    @Test
    void dynamicVariables() {
        String guid = Variables.resolve("{{$guid}}", Map.of());
        assertEquals(36, guid.length());
        assertTrue(Variables.resolve("{{$timestamp}}", Map.of()).matches("\\d+"));
    }

    @Test
    void doesNotLoopOnSelfReference() {
        assertEquals("{{a}}", Variables.resolve("{{a}}", Map.of("a", "{{a}}")));
    }

    @Test
    void resolvesWholeRequest() {
        RequestModel r = new RequestModel();
        r.url = "{{u}}/x";
        r.headers = List.of(new KeyValue("X-{{k}}", "{{v}}"));
        r.body = BodyModel.raw(RawLanguage.JSON, "{\"a\":\"{{v}}\"}");
        RequestModel out = Variables.resolveRequest(r, Map.of("u", "http://h", "k", "Key", "v", "val"));
        assertEquals("http://h/x", out.url);
        assertEquals("X-Key", out.headers.get(0).key);
        assertEquals("val", out.headers.get(0).value);
        assertEquals("{\"a\":\"val\"}", out.body.raw);
        assertEquals("{{u}}/x", r.url, "original untouched");
    }

    @Test
    void scopePrecedenceEnvironmentOverCollectionOverGlobals(@TempDir Path dir) {
        AppContext ctx = new AppContext(dir);
        ctx.environments().setGlobals(List.of(new KeyValue("a", "global"), new KeyValue("b", "global"), new KeyValue("c", "global")));
        CollectionNode col = ctx.collections().createCollection("C");
        col.variables = List.of(new KeyValue("b", "collection"), new KeyValue("c", "collection"));
        RequestModel req = new RequestModel();
        ctx.collections().addRequest(col, req);
        Environment env = ctx.environments().create("E");
        env.variables = List.of(new KeyValue("c", "env"));
        ctx.environments().setActive(env);

        Map<String, String> vars = ctx.variablesFor(req);
        assertEquals("global", vars.get("a"));
        assertEquals("collection", vars.get("b"));
        assertEquals("env", vars.get("c"));
    }
}
