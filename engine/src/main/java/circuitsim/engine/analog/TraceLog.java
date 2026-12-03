package circuitsim.engine.analog;

import java.util.ArrayList;
import java.util.List;

final class TraceLog {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "TraceLog-0-" + items.size(); }
    String tag1() { return "TraceLog-1-" + items.size(); }
    String tag2() { return "TraceLog-2-" + items.size(); }
}
