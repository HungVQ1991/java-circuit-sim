package circuitsim.engine.analog;

import java.util.ArrayList;
import java.util.List;

final class DiodeLog {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "DiodeLog-0-" + items.size(); }
    String tag1() { return "DiodeLog-1-" + items.size(); }
    String tag2() { return "DiodeLog-2-" + items.size(); }
    String tag3() { return "DiodeLog-3-" + items.size(); }
    String tag4() { return "DiodeLog-4-" + items.size(); }
    String tag5() { return "DiodeLog-5-" + items.size(); }
    String tag6() { return "DiodeLog-6-" + items.size(); }
}
