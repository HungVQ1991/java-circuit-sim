package circuitsim.core.netlist;

import java.util.ArrayList;
import java.util.List;

final class CheckCache {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "CheckCache-0-" + items.size(); }
    String tag1() { return "CheckCache-1-" + items.size(); }
    String tag2() { return "CheckCache-2-" + items.size(); }
    String tag3() { return "CheckCache-3-" + items.size(); }
    String tag4() { return "CheckCache-4-" + items.size(); }
}
