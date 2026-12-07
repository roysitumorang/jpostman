package id.sadia.jpostman.io;

import com.fasterxml.jackson.databind.JsonNode;
import id.sadia.jpostman.model.AuthModel;
import id.sadia.jpostman.model.AuthType;
import id.sadia.jpostman.model.BodyType;
import id.sadia.jpostman.model.CollectionNode;
import id.sadia.jpostman.model.Environment;
import id.sadia.jpostman.model.HttpMethod;
import id.sadia.jpostman.model.KeyValue;
import id.sadia.jpostman.model.RequestModel;
import id.sadia.jpostman.model.ResponseExample;
import id.sadia.jpostman.util.Json;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PostmanCollectionIOTest {
    static final String SAMPLE = """
            {
              "info": {"_postman_id": "1", "name": "Shop", "description": "Shop API",
                       "schema": "https://schema.getpostman.com/json/collection/v2.1.0/collection.json"},
              "variable": [{"key": "baseUrl", "value": "https://shop.io"}],
              "item": [
                {"name": "Products", "item": [
                  {"name": "List", "request": {"method": "GET", "header": [{"key": "Accept", "value": "application/json"}],
                    "url": {"raw": "{{baseUrl}}/products?page=1", "host": ["{{baseUrl}}"], "path": ["products"],
                            "query": [{"key": "page", "value": "1"}, {"key": "off", "value": "x", "disabled": true}]}}},
                  {"name": "Create", "request": {"method": "POST",
                    "body": {"mode": "raw", "raw": "{\\"n\\":1}", "options": {"raw": {"language": "json"}}},
                    "url": "{{baseUrl}}/products"}}
                ]},
                {"name": "Upload", "request": {"method": "POST", "url": "{{baseUrl}}/up",
                  "body": {"mode": "formdata", "formdata": [{"key": "f", "type": "file", "src": "/tmp/x"}, {"key": "t", "value": "v", "type": "text"}]}}}
              ]
            }
            """;

    @Test
    void readsFoldersRequestsAndBodies() throws Exception {
        JsonNode root = Json.MAPPER.readTree(SAMPLE);
        assertTrue(PostmanCollectionIO.matches(root));
        CollectionNode c = PostmanCollectionIO.read(root);
        assertEquals("Shop", c.name);
        assertEquals("baseUrl", c.variables.get(0).key);
        CollectionNode folder = c.children.get(0);
        assertEquals(CollectionNode.Kind.FOLDER, folder.kind);
        CollectionNode list = folder.children.get(0);
        assertEquals("{{baseUrl}}/products?page=1", list.request.url);
        assertEquals(2, list.request.params.size());
        assertFalse(list.request.params.get(1).enabled);
        assertEquals(BodyType.RAW, folder.children.get(1).request.body.type);
        CollectionNode upload = c.children.get(1);
        assertEquals(HttpMethod.POST, upload.request.method);
        assertTrue(upload.request.body.formData.get(0).file);
    }

    @Test
    void roundTrips() throws Exception {
        CollectionNode c = PostmanCollectionIO.read(Json.MAPPER.readTree(SAMPLE));
        CollectionNode back = PostmanCollectionIO.read(PostmanCollectionIO.write(c));
        assertEquals(c.name, back.name);
        assertEquals(c.children.size(), back.children.size());
        CollectionNode list = back.children.get(0).children.get(0);
        assertEquals("{{baseUrl}}/products?page=1", list.request.url);
        assertFalse(list.request.params.get(1).enabled);
        assertEquals("{\"n\":1}", back.children.get(0).children.get(1).request.body.raw);
    }

    @Test
    void readsAndWritesAuth() throws Exception {
        String json = """
                {"info": {"name": "A", "schema": "https://schema.getpostman.com/json/collection/v2.1.0/collection.json"},
                 "auth": {"type": "bearer", "bearer": [{"key": "token", "value": "{{tok}}"}]},
                 "item": [{"name": "r", "request": {"method": "GET", "url": "x",
                   "auth": {"type": "apikey", "apikey": [{"key": "key", "value": "K"}, {"key": "value", "value": "V"}, {"key": "in", "value": "query"}]}}},
                   {"name": "inherit", "request": {"method": "GET", "url": "y"}}]}
                """;
        CollectionNode c = PostmanCollectionIO.read(Json.MAPPER.readTree(json));
        assertEquals(AuthType.BEARER, c.auth.type);
        assertEquals("{{tok}}", c.auth.token);
        assertEquals(AuthType.API_KEY, c.children.get(0).request.auth.type);
        assertEquals(AuthModel.KeyLocation.QUERY, c.children.get(0).request.auth.keyIn);
        assertEquals(AuthType.INHERIT, c.children.get(1).request.auth.type);
        CollectionNode back = PostmanCollectionIO.read(PostmanCollectionIO.write(c));
        assertEquals("{{tok}}", back.auth.token);
        assertEquals("V", back.children.get(0).request.auth.keyValue);
        assertEquals(AuthType.INHERIT, back.children.get(1).request.auth.type);
    }

    @Test
    void environmentRoundTrip() {
        Environment e = new Environment("Prod");
        e.variables.add(new KeyValue("host", "x"));
        Environment back = PostmanEnvironmentIO.read(PostmanEnvironmentIO.write(e));
        assertTrue(PostmanEnvironmentIO.matches(PostmanEnvironmentIO.write(e)));
        assertEquals("Prod", back.name);
        assertEquals("x", back.variables.get(0).value);
    }

    @Test
    void readsPostmanExamples() throws Exception {
        String json = """
                {"info": {"name": "Ex", "schema": "https://schema.getpostman.com/json/collection/v2.1.0/collection.json"},
                 "item": [{"name": "Get user", "request": {"method": "GET", "url": "{{base}}/users/1"},
                   "response": [
                     {"name": "Found", "originalRequest": {"method": "GET", "url": {"raw": "{{base}}/users/1?v=2"}},
                      "status": "OK", "code": 200, "_postman_previewlanguage": "json",
                      "header": [{"key": "Content-Type", "value": "application/json"}], "cookie": [],
                      "body": "{\\"id\\":1}"},
                     {"name": "Missing", "status": "Not Found", "code": 404, "header": [], "body": null}
                   ]}]}
                """;
        CollectionNode c = PostmanCollectionIO.read(Json.MAPPER.readTree(json));
        CollectionNode req = c.children.get(0);
        assertEquals(2, req.examples.size());
        ResponseExample found = req.examples.get(0);
        assertEquals("Found", found.name);
        assertEquals(200, found.status);
        assertEquals("OK", found.statusText);
        assertEquals("{\"id\":1}", found.body);
        assertEquals("{{base}}/users/1?v=2", found.request.url);
        assertEquals(req.request.id, found.request.id);
        ResponseExample missing = req.examples.get(1);
        assertEquals(404, missing.status);
        assertEquals("", missing.body);
        assertEquals("{{base}}/users/1", missing.request.url);
    }

    @Test
    void roundTripsExamples() throws Exception {
        RequestModel r = new RequestModel();
        r.name = "Get user";
        r.url = "https://x/users/1";
        CollectionNode col = CollectionNode.collection("C");
        CollectionNode n = CollectionNode.request(r);
        ResponseExample ex = new ResponseExample();
        ex.name = "200 OK";
        ex.status = 200;
        ex.statusText = "OK";
        ex.request = r.copy();
        ex.headers.add(new KeyValue("Content-Type", "application/json; charset=utf-8"));
        ex.body = "{\"ok\":true}";
        n.examples.add(ex);
        col.children.add(n);

        JsonNode out = PostmanCollectionIO.write(col);
        JsonNode resp = out.path("item").get(0).path("response").get(0);
        assertEquals(200, resp.path("code").asInt());
        assertEquals("OK", resp.path("status").asText());
        assertEquals("json", resp.path("_postman_previewlanguage").asText());
        assertEquals("https://x/users/1", resp.path("originalRequest").path("url").path("raw").asText());

        CollectionNode back = PostmanCollectionIO.read(Json.MAPPER.readTree(Json.MAPPER.writeValueAsString(out)));
        ResponseExample b = back.children.get(0).examples.get(0);
        assertEquals("200 OK", b.name);
        assertEquals("{\"ok\":true}", b.body);
        assertEquals("application/json; charset=utf-8", b.headers.get(0).value);
        assertEquals("https://x/users/1", b.request.url);
    }
}
