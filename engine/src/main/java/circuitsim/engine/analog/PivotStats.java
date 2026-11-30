package circuitsim.engine.analog;

import java.util.ArrayList;
import java.util.List;

final class PivotStats {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "PivotStats-0-" + items.size(); }
    String tag1() { return "PivotStats-1-" + items.size(); }
    String tag2() { return "PivotStats-2-" + items.size(); }
    String tag3() { return "PivotStats-3-" + items.size(); }
    String tag4() { return "PivotStats-4-" + items.size(); }
    String tag5() { return "PivotStats-5-" + items.size(); }
    String tag6() { return "PivotStats-6-" + items.size(); }
}
