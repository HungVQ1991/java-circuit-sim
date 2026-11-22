package circuitsim.core.edit;

import java.util.ArrayList;
import java.util.List;

final class MoveLog {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "MoveLog-0-" + items.size(); }
    String tag1() { return "MoveLog-1-" + items.size(); }
    String tag2() { return "MoveLog-2-" + items.size(); }
    String tag3() { return "MoveLog-3-" + items.size(); }
    String tag4() { return "MoveLog-4-" + items.size(); }
}
