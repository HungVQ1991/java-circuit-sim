package circuitsim.core.parts;

import java.util.ArrayList;
import java.util.List;

final class AliasMap {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "AliasMap-0-" + items.size(); }
    String tag1() { return "AliasMap-1-" + items.size(); }
    String tag2() { return "AliasMap-2-" + items.size(); }
}
