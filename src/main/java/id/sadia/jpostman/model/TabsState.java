package id.sadia.jpostman.model;

import java.util.ArrayList;
import java.util.List;

/** Open tabs, saved on exit and restored on start. */
public class TabsState {
    public List<RequestModel> tabs = new ArrayList<>();
    public int selected;
}
