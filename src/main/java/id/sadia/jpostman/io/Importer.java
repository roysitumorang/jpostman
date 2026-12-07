package id.sadia.jpostman.io;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import id.sadia.jpostman.AppContext;
import id.sadia.jpostman.model.CollectionNode;
import id.sadia.jpostman.model.Environment;
import id.sadia.jpostman.util.Json;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Detects the format of an imported file and adds its content to the app. */
public final class Importer {
    private static final ObjectMapper YAML = new YAMLMapper();

    private Importer() {
    }

    /** Imports a Postman collection, Postman environment or OpenAPI/Swagger file. Returns a summary. */
    public static String importFile(Path file, AppContext ctx) throws IOException {
        return importText(Files.readString(file), ctx);
    }

    public static String importText(String text, AppContext ctx) throws IOException {
        JsonNode root = parse(text);
        if (PostmanCollectionIO.matches(root)) {
            CollectionNode c = PostmanCollectionIO.read(root);
            ctx.collections().addCollection(c);
            return "Imported Postman collection \"" + c.name + "\"";
        }
        if (OpenApiImporter.matches(root)) {
            CollectionNode c = OpenApiImporter.read(root);
            ctx.collections().addCollection(c);
            return "Imported OpenAPI definition \"" + c.name + "\" as a collection";
        }
        if (PostmanEnvironmentIO.matches(root)) {
            Environment e = PostmanEnvironmentIO.read(root);
            ctx.environments().add(e);
            return "Imported environment \"" + e.name + "\"";
        }
        throw new IOException("Unrecognized file: expected a Postman collection, Postman environment or OpenAPI document");
    }

    static JsonNode parse(String text) throws IOException {
        String t = text.trim();
        if (t.startsWith("{") || t.startsWith("[")) {
            return Json.MAPPER.readTree(t);
        }
        return YAML.readTree(t);
    }

    public static void writeJson(Path file, JsonNode node) throws IOException {
        Files.writeString(file, Json.MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(node));
    }

    /** Writes YAML when the file name ends in .yaml/.yml, JSON otherwise. */
    public static void writeJsonOrYaml(Path file, JsonNode node) throws IOException {
        String name = file.getFileName().toString().toLowerCase();
        if (name.endsWith(".yaml") || name.endsWith(".yml")) {
            Files.writeString(file, YAML.writeValueAsString(node));
        } else {
            writeJson(file, node);
        }
    }
}
