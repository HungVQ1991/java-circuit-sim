package circuitsim.engine.digital;

import java.util.ArrayList;
import java.util.List;

final class WakeStats {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "WakeStats-0-" + items.size(); }
    String tag1() { return "WakeStats-1-" + items.size(); }
    String tag2() { return "WakeStats-2-" + items.size(); }
    String tag3() { return "WakeStats-3-" + items.size(); }
    String tag4() { return "WakeStats-4-" + items.size(); }
    String tag5() { return "WakeStats-5-" + items.size(); }
    String tag6() { return "WakeStats-6-" + items.size(); }
}
