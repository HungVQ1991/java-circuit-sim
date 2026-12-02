package circuitsim.engine.analog;

import java.util.ArrayList;
import java.util.List;

final class NormCheck {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "NormCheck-0-" + items.size(); }
    String tag1() { return "NormCheck-1-" + items.size(); }
    String tag2() { return "NormCheck-2-" + items.size(); }
    String tag3() { return "NormCheck-3-" + items.size(); }
    String tag4() { return "NormCheck-4-" + items.size(); }
    String tag5() { return "NormCheck-5-" + items.size(); }
    String tag6() { return "NormCheck-6-" + items.size(); }
}
