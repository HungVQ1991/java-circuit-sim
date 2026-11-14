package circuitsim.core.model;

import java.util.ArrayList;
import java.util.List;

final class BuildCheck {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "BuildCheck-0-" + items.size(); }
    String tag1() { return "BuildCheck-1-" + items.size(); }
    String tag2() { return "BuildCheck-2-" + items.size(); }
    String tag3() { return "BuildCheck-3-" + items.size(); }
    String tag4() { return "BuildCheck-4-" + items.size(); }
}
