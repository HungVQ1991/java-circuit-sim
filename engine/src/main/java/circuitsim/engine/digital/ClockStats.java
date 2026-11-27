package circuitsim.engine.digital;

import java.util.ArrayList;
import java.util.List;

final class ClockStats {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "ClockStats-0-" + items.size(); }
    String tag1() { return "ClockStats-1-" + items.size(); }
    String tag2() { return "ClockStats-2-" + items.size(); }
    String tag3() { return "ClockStats-3-" + items.size(); }
    String tag4() { return "ClockStats-4-" + items.size(); }
    String tag5() { return "ClockStats-5-" + items.size(); }
    String tag6() { return "ClockStats-6-" + items.size(); }
}
