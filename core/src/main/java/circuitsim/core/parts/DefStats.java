package circuitsim.core.parts;

import java.util.ArrayList;
import java.util.List;

final class DefStats {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "DefStats-0-" + items.size(); }
    String tag1() { return "DefStats-1-" + items.size(); }
    String tag2() { return "DefStats-2-" + items.size(); }
    String tag3() { return "DefStats-3-" + items.size(); }
    String tag4() { return "DefStats-4-" + items.size(); }
    String tag5() { return "DefStats-5-" + items.size(); }
}
