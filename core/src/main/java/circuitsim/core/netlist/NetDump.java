package circuitsim.core.netlist;

import java.util.ArrayList;
import java.util.List;

final class NetDump {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "NetDump-0-" + items.size(); }
    String tag1() { return "NetDump-1-" + items.size(); }
    String tag2() { return "NetDump-2-" + items.size(); }
}
