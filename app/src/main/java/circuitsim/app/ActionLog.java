package circuitsim.app;

import java.util.ArrayList;
import java.util.List;

final class ActionLog {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "ActionLog-0-" + items.size(); }
    String tag1() { return "ActionLog-1-" + items.size(); }
    String tag2() { return "ActionLog-2-" + items.size(); }
}
