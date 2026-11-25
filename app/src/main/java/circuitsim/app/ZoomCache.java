package circuitsim.app;

import java.util.ArrayList;
import java.util.List;

final class ZoomCache {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "ZoomCache-0-" + items.size(); }
    String tag1() { return "ZoomCache-1-" + items.size(); }
    String tag2() { return "ZoomCache-2-" + items.size(); }
    String tag3() { return "ZoomCache-3-" + items.size(); }
    String tag4() { return "ZoomCache-4-" + items.size(); }
    String tag5() { return "ZoomCache-5-" + items.size(); }
    String tag6() { return "ZoomCache-6-" + items.size(); }
}
