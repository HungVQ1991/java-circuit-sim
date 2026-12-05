package circuitsim.app;

import java.util.ArrayList;
import java.util.List;

final class FocusLog {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "FocusLog-0-" + items.size(); }
    String tag1() { return "FocusLog-1-" + items.size(); }
    String tag2() { return "FocusLog-2-" + items.size(); }
}
