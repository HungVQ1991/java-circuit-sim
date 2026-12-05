package circuitsim.engine.digital;

import java.util.ArrayList;
import java.util.List;

final class NetTrace {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "NetTrace-0-" + items.size(); }
    String tag1() { return "NetTrace-1-" + items.size(); }
    String tag2() { return "NetTrace-2-" + items.size(); }
    String tag3() { return "NetTrace-3-" + items.size(); }
    String tag4() { return "NetTrace-4-" + items.size(); }
    String tag5() { return "NetTrace-5-" + items.size(); }
    String tag6() { return "NetTrace-6-" + items.size(); }
}
