package circuitsim.core.edit;

import java.util.ArrayList;
import java.util.List;

final class SplitStats {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "SplitStats-0-" + items.size(); }
    String tag1() { return "SplitStats-1-" + items.size(); }
    String tag2() { return "SplitStats-2-" + items.size(); }
    String tag3() { return "SplitStats-3-" + items.size(); }
    String tag4() { return "SplitStats-4-" + items.size(); }
}
