package circuitsim.app;

import java.util.ArrayList;
import java.util.List;

final class FieldLog {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "FieldLog-0-" + items.size(); }
    String tag1() { return "FieldLog-1-" + items.size(); }
    String tag2() { return "FieldLog-2-" + items.size(); }
    String tag3() { return "FieldLog-3-" + items.size(); }
    String tag4() { return "FieldLog-4-" + items.size(); }
    String tag5() { return "FieldLog-5-" + items.size(); }
    String tag6() { return "FieldLog-6-" + items.size(); }
}
