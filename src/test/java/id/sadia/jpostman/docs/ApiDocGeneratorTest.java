package id.sadia.jpostman.docs;

import id.sadia.jpostman.io.OpenApiImporter;
import id.sadia.jpostman.model.AuthModel;
import id.sadia.jpostman.model.CollectionNode;
import id.sadia.jpostman.model.RequestModel;
import id.sadia.jpostman.util.Json;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApiDocGeneratorTest {
    private static CollectionNode sample() throws Exception {
        String json = """
                {"openapi":"3.0.3","info":{"title":"Pets <API>","description":"The **pet** API.\\n\\n<script>alert(1)</script>"},
                 "servers":[{"url":"https://pets.io"}],
                 "components":{"securitySchemes":{"b":{"type":"http","scheme":"bearer"}}},
                 "tags":[{"name":"pets","description":"Pet operations"}],
                 "paths":{"/pets/{id}":{"get":{"tags":["pets"],"summary":"Get pet","description":"Returns one pet.",
                   "parameters":[{"name":"id","in":"path","required":true},{"name":"fields","in":"query","schema":{"type":"string"}}]}},
                  "/pets":{"post":{"tags":["pets"],"summary":"Create pet","requestBody":{"content":{"application/json":
                   {"schema":{"type":"object","properties":{"name":{"type":"string"}}}}}}}}}}
                """;
        return OpenApiImporter.read(Json.MAPPER.readTree(json));
    }

    @Test
    void htmlContainsEndpointsAndEscapesInput() throws Exception {
        String html = ApiDocGenerator.html(sample());
        assertTrue(html.startsWith("<!DOCTYPE html>"));
        assertTrue(html.contains("Pets &lt;API&gt;"));
        assertTrue(html.contains("<strong>pet</strong>"), "markdown rendered");
        assertFalse(html.contains("<script>alert(1)</script>"), "raw HTML in descriptions is escaped");
        assertTrue(html.contains("{{baseUrl}}/pets/{{id}}"));
        assertTrue(html.contains("Bearer token"));
        assertTrue(html.contains("Pet operations"));
        assertTrue(html.contains("curl -X POST"));
    }

    @Test
    void markdownListsEndpoints() throws Exception {
        CollectionNode c = sample();
        RequestModel own = c.children.get(0).children.get(0).request;
        own.auth = AuthModel.basic("u", "p");
        String md = ApiDocGenerator.markdown(c);
        assertTrue(md.startsWith("# Pets <API>"));
        assertTrue(md.contains("## pets"));
        assertTrue(md.contains("### GET Get pet"));
        assertTrue(md.contains("**Auth:** Basic"));
        assertTrue(md.contains("| `baseUrl` | `https://pets.io` |"));
        assertTrue(md.contains("```json"));
    }
}
