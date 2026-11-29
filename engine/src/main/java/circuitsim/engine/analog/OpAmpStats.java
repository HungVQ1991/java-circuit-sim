package circuitsim.engine.analog;

import java.util.ArrayList;
import java.util.List;

final class OpAmpStats {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "OpAmpStats-0-" + items.size(); }
    String tag1() { return "OpAmpStats-1-" + items.size(); }
    String tag2() { return "OpAmpStats-2-" + items.size(); }
    String tag3() { return "OpAmpStats-3-" + items.size(); }
    String tag4() { return "OpAmpStats-4-" + items.size(); }
    String tag5() { return "OpAmpStats-5-" + items.size(); }
    String tag6() { return "OpAmpStats-6-" + items.size(); }
}
