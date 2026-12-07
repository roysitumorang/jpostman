package id.sadia.jpostman.model;

import java.util.ArrayList;
import java.util.List;

/** Persisted environments, the active one, and global variables. */
public class EnvironmentState {
    public List<Environment> environments = new ArrayList<>();
    public String activeId;
    public List<KeyValue> globals = new ArrayList<>();
}
