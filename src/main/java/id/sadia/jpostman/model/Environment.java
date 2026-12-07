package id.sadia.jpostman.model;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A named set of variables, e.g. "Local" or "Production". */
public class Environment {
    public String id = UUID.randomUUID().toString();
    public String name = "New environment";
    public List<KeyValue> variables = new ArrayList<>();

    public Environment() {
    }

    public Environment(String name) {
        this.name = name;
    }

    public Environment duplicate() {
        Environment e = new Environment(name + " copy");
        e.variables = KeyValue.copyAll(variables);
        return e;
    }

    @Override
    public String toString() {
        return name;
    }
}
