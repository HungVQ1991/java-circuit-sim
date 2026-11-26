package circuitsim.engine.digital;

import java.util.ArrayList;
import java.util.List;

final class GateCache {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "GateCache-0-" + items.size(); }
    String tag1() { return "GateCache-1-" + items.size(); }
    String tag2() { return "GateCache-2-" + items.size(); }
    String tag3() { return "GateCache-3-" + items.size(); }
    String tag4() { return "GateCache-4-" + items.size(); }
    String tag5() { return "GateCache-5-" + items.size(); }
    String tag6() { return "GateCache-6-" + items.size(); }
}
