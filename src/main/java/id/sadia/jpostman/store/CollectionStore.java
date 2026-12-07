package id.sadia.jpostman.store;

import com.fasterxml.jackson.core.type.TypeReference;
import id.sadia.jpostman.model.CollectionNode;
import id.sadia.jpostman.model.RequestModel;
import id.sadia.jpostman.model.ResponseExample;
import id.sadia.jpostman.util.JsonFiles;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/** Collections (each a tree of folders and requests), saved to {@code collections.json}. Use on the EDT. */
public class CollectionStore {
    private final Path file;
    private final List<CollectionNode> collections;
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();
    private final List<java.util.function.Consumer<CollectionNode>> exampleListeners = new CopyOnWriteArrayList<>();

    public CollectionStore(Path file) {
        this.file = file;
        this.collections = new ArrayList<>(JsonFiles.read(file, new TypeReference<List<CollectionNode>>() {
        }, List.of()));
    }

    public List<CollectionNode> collections() {
        return collections;
    }

    public CollectionNode createCollection(String name) {
        CollectionNode c = CollectionNode.collection(name);
        collections.add(c);
        changed();
        return c;
    }

    /** Adds an existing tree (e.g. an import) as a new collection. */
    public void addCollection(CollectionNode collection) {
        collections.add(collection);
        changed();
    }

    public CollectionNode addFolder(CollectionNode parent, String name) {
        CollectionNode f = CollectionNode.folder(name);
        parent.children.add(f);
        changed();
        return f;
    }

    /** Saves a copy of {@code request} under {@code parent}. */
    public CollectionNode addRequest(CollectionNode parent, RequestModel request) {
        CollectionNode n = CollectionNode.request(request.copy());
        parent.children.add(n);
        changed();
        return n;
    }

    public void rename(CollectionNode node, String name) {
        node.name = name;
        if (node.request != null) {
            node.request.name = name;
        }
        changed();
    }

    public void setDescription(CollectionNode node, String description) {
        node.description = description;
        if (node.request != null) {
            node.request.description = description;
        }
        changed();
    }

    public void delete(CollectionNode node) {
        if (!collections.remove(node)) {
            CollectionNode parent = parentOf(node);
            if (parent != null) {
                parent.children.remove(node);
            }
        }
        changed();
    }

    public CollectionNode duplicate(CollectionNode node) {
        CollectionNode copy = node.duplicate();
        copy.name = node.name + " copy";
        if (copy.request != null) {
            copy.request.name = copy.name;
        }
        if (node.kind == CollectionNode.Kind.COLLECTION) {
            collections.add(collections.indexOf(node) + 1, copy);
        } else {
            CollectionNode parent = parentOf(node);
            parent.children.add(parent.children.indexOf(node) + 1, copy);
        }
        changed();
        return copy;
    }

    /** Moves {@code node} into {@code target} (a collection or folder) at {@code index}, or the end if -1. */
    public boolean move(CollectionNode node, CollectionNode target, int index) {
        if (node.kind == CollectionNode.Kind.COLLECTION || !target.isContainer() || node == target
                || contains(node, target)) {
            return false;
        }
        CollectionNode parent = parentOf(node);
        int old = parent.children.indexOf(node);
        parent.children.remove(node);
        if (parent == target && index > old) {
            index--;
        }
        if (index < 0 || index > target.children.size()) {
            target.children.add(node);
        } else {
            target.children.add(index, node);
        }
        changed();
        return true;
    }

    private static boolean contains(CollectionNode tree, CollectionNode node) {
        for (CollectionNode c : tree.children) {
            if (c == node || contains(c, node)) {
                return true;
            }
        }
        return false;
    }

    public CollectionNode parentOf(CollectionNode node) {
        for (CollectionNode c : collections) {
            CollectionNode p = parentOf(c, node);
            if (p != null) {
                return p;
            }
        }
        return null;
    }

    private static CollectionNode parentOf(CollectionNode tree, CollectionNode node) {
        for (CollectionNode c : tree.children) {
            if (c == node) {
                return tree;
            }
            CollectionNode p = parentOf(c, node);
            if (p != null) {
                return p;
            }
        }
        return null;
    }

    /** The collection containing {@code node} (or the node itself if it is a collection). */
    public CollectionNode collectionOf(CollectionNode node) {
        CollectionNode cur = node;
        CollectionNode p;
        while ((p = parentOf(cur)) != null) {
            cur = p;
        }
        return cur;
    }

    public Optional<CollectionNode> findRequest(String requestId) {
        for (CollectionNode c : collections) {
            CollectionNode n = find(c, requestId);
            if (n != null) {
                return Optional.of(n);
            }
        }
        return Optional.empty();
    }

    private static CollectionNode find(CollectionNode tree, String requestId) {
        if (tree.request != null && tree.request.id.equals(requestId)) {
            return tree;
        }
        for (CollectionNode c : tree.children) {
            CollectionNode n = find(c, requestId);
            if (n != null) {
                return n;
            }
        }
        return null;
    }

    /** Replaces the saved copy of a request with the same id. Returns false if it is not saved anywhere. */
    public boolean updateRequest(RequestModel request) {
        Optional<CollectionNode> node = findRequest(request.id);
        if (node.isEmpty()) {
            return false;
        }
        node.get().request = request.copy();
        node.get().name = request.name;
        node.get().description = request.description;
        changed();
        return true;
    }

    /** Saves {@code example} under the saved request {@code node}. */
    public void addExample(CollectionNode node, ResponseExample example) {
        node.examples.add(example);
        exampleListeners.forEach(l -> l.accept(node));
        changed();
    }

    public void renameExample(ResponseExample example, String name) {
        example.name = name;
        changed();
    }

    public void deleteExample(CollectionNode node, ResponseExample example) {
        node.examples.remove(example);
        changed();
    }

    /** Called with the request node each time an example is added, before the change listeners. */
    public void onExampleAdded(java.util.function.Consumer<CollectionNode> listener) {
        exampleListeners.add(listener);
    }

    public void onChange(Runnable r) {
        listeners.add(r);
    }

    public void changed() {
        JsonFiles.write(file, collections);
        listeners.forEach(Runnable::run);
    }
}
