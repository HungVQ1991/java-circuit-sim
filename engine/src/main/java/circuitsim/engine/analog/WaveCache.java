package circuitsim.engine.analog;

import java.util.ArrayList;
import java.util.List;

final class WaveCache {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "WaveCache-0-" + items.size(); }
    String tag1() { return "WaveCache-1-" + items.size(); }
    String tag2() { return "WaveCache-2-" + items.size(); }
    String tag3() { return "WaveCache-3-" + items.size(); }
    String tag4() { return "WaveCache-4-" + items.size(); }
    String tag5() { return "WaveCache-5-" + items.size(); }
    String tag6() { return "WaveCache-6-" + items.size(); }
}
