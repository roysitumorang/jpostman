package id.sadia.jpostman.io;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import id.sadia.jpostman.model.BodyType;
import id.sadia.jpostman.model.CollectionNode;
import id.sadia.jpostman.model.HttpMethod;
import id.sadia.jpostman.model.RequestModel;
import id.sadia.jpostman.util.Json;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpenApiTest {
    static final String YAML = """
            openapi: 3.0.3
            info:
              title: Pets
              description: Pet store
              version: 1.0.0
            servers:
              - url: https://{env}.pets.io/v1
                variables:
                  env:
                    default: api
            tags:
              - name: pets
            paths:
              /pets:
                get:
                  tags: [pets]
                  summary: List pets
                  parameters:
                    - name: limit
                      in: query
                      schema: {type: integer, default: 20}
                post:
                  tags: [pets]
                  summary: Create pet
                  requestBody:
                    content:
                      application/json:
                        schema:
                          $ref: '#/components/schemas/Pet'
              /pets/{petId}:
                parameters:
                  - name: petId
                    in: path
                    required: true
                    schema: {type: string}
                delete:
                  summary: Delete pet
            components:
              schemas:
                Pet:
                  type: object
                  properties:
                    name: {type: string, example: Rex}
                    age: {type: integer}
                    tags:
                      type: array
                      items: {type: string}
            """;

    @Test
    void importsOpenApi3Yaml() throws Exception {
        JsonNode root = Importer.parse(YAML);
        assertTrue(OpenApiImporter.matches(root));
        CollectionNode c = OpenApiImporter.read(root);
        assertEquals("Pets", c.name);
        assertEquals("https://api.pets.io/v1", c.variables.get(0).value);
        CollectionNode pets = c.children.get(0);
        assertEquals("pets", pets.name);
        RequestModel list = pets.children.get(0).request;
        assertEquals("{{baseUrl}}/pets?limit=20", list.url);
        RequestModel create = pets.children.get(1).request;
        assertEquals(BodyType.RAW, create.body.type);
        JsonNode body = Json.MAPPER.readTree(create.body.raw);
        assertEquals("Rex", body.path("name").asText());
        assertTrue(body.path("tags").isArray());
        RequestModel delete = c.children.get(1).request;
        assertEquals(HttpMethod.DELETE, delete.method);
        assertEquals("{{baseUrl}}/pets/{{petId}}", delete.url);
    }

    @Test
    void importsSwagger2() throws Exception {
        String json = """
                {"swagger":"2.0","info":{"title":"Old"},"host":"old.io","basePath":"/api","schemes":["https"],
                 "paths":{"/login":{"post":{"consumes":["application/x-www-form-urlencoded"],
                   "parameters":[{"name":"user","in":"formData","type":"string"}]}}}}
                """;
        CollectionNode c = OpenApiImporter.read(Importer.parse(json));
        assertEquals("https://old.io/api", c.variables.get(0).value);
        assertEquals(BodyType.URLENCODED, c.children.get(0).request.body.type);
    }

    @Test
    void exportsAndReimports() throws Exception {
        CollectionNode c = OpenApiImporter.read(Importer.parse(YAML));
        ObjectNode doc = OpenApiExporter.write(c);
        assertEquals("https://api.pets.io/v1", doc.path("servers").path(0).path("url").asText());
        assertTrue(doc.path("paths").has("/pets/{petId}"));
        assertEquals("path", doc.path("paths").path("/pets/{petId}").path("delete").path("parameters").path(0).path("in").asText());
        CollectionNode again = OpenApiImporter.read(doc);
        assertEquals(c.children.get(0).children.size(), again.children.get(0).children.size());
    }

    @Test
    void pathConversion() {
        Set<String> params = new LinkedHashSet<>();
        assertEquals("/users/{id}/posts/{postId}", OpenApiExporter.toPath("https://x.io/users/{{id}}/posts/:postId?x=1", params));
        assertEquals(Set.of("id", "postId"), params);
    }
}
