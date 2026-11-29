package circuitsim.engine.digital;

import java.util.ArrayList;
import java.util.List;

final class QueueDump {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "QueueDump-0-" + items.size(); }
    String tag1() { return "QueueDump-1-" + items.size(); }
    String tag2() { return "QueueDump-2-" + items.size(); }
    String tag3() { return "QueueDump-3-" + items.size(); }
    String tag4() { return "QueueDump-4-" + items.size(); }
    String tag5() { return "QueueDump-5-" + items.size(); }
    String tag6() { return "QueueDump-6-" + items.size(); }
}
