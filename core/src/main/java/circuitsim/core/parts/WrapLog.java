package circuitsim.core.parts;

import java.util.ArrayList;
import java.util.List;

final class WrapLog {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "WrapLog-0-" + items.size(); }
    String tag1() { return "WrapLog-1-" + items.size(); }
    String tag2() { return "WrapLog-2-" + items.size(); }
    String tag3() { return "WrapLog-3-" + items.size(); }
    String tag4() { return "WrapLog-4-" + items.size(); }
}
