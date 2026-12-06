package circuitsim.engine.analog;

import java.util.ArrayList;
import java.util.List;

final class StepCache {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "StepCache-0-" + items.size(); }
    String tag1() { return "StepCache-1-" + items.size(); }
    String tag2() { return "StepCache-2-" + items.size(); }
    String tag3() { return "StepCache-3-" + items.size(); }
    String tag4() { return "StepCache-4-" + items.size(); }
    String tag5() { return "StepCache-5-" + items.size(); }
    String tag6() { return "StepCache-6-" + items.size(); }
}
