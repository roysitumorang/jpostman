package id.sadia.jpostman.model;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A node in the collections tree: a collection, a folder, or a saved request. */
public class CollectionNode {
    public enum Kind { COLLECTION, FOLDER, REQUEST }

    public String id = UUID.randomUUID().toString();
    public Kind kind = Kind.FOLDER;
    public String name = "";
    public String description = "";
    /** Children of a collection or folder. */
    public List<CollectionNode> children = new ArrayList<>();
    /** Collection variables (only used on {@link Kind#COLLECTION} nodes). */
    public List<KeyValue> variables = new ArrayList<>();
    /** Auth for requests inside a collection or folder that inherit it. */
    public AuthModel auth;
    /** Set only for {@link Kind#REQUEST}. */
    public RequestModel request;
    /** Saved responses of a {@link Kind#REQUEST}, oldest first. */
    public List<ResponseExample> examples = new ArrayList<>();

    public static CollectionNode collection(String name) {
        CollectionNode n = new CollectionNode();
        n.kind = Kind.COLLECTION;
        n.name = name;
        return n;
    }

    public static CollectionNode folder(String name) {
        CollectionNode n = new CollectionNode();
        n.kind = Kind.FOLDER;
        n.name = name;
        return n;
    }

    public static CollectionNode request(RequestModel request) {
        CollectionNode n = new CollectionNode();
        n.kind = Kind.REQUEST;
        n.request = request;
        n.name = request.name;
        n.id = request.id;
        return n;
    }

    public boolean isContainer() {
        return kind != Kind.REQUEST;
    }

    /** Deep copy with fresh ids (requests get fresh ids too). */
    public CollectionNode duplicate() {
        CollectionNode n = new CollectionNode();
        n.kind = kind;
        n.name = name;
        n.description = description;
        n.variables = KeyValue.copyAll(variables);
        n.auth = auth == null ? null : auth.copy();
        if (request != null) {
            n.request = request.duplicate();
            n.id = n.request.id;
        }
        for (ResponseExample ex : examples) {
            n.examples.add(ex.duplicate());
        }
        for (CollectionNode c : children) {
            n.children.add(c.duplicate());
        }
        return n;
    }

    @Override
    public String toString() {
        return name;
    }
}
