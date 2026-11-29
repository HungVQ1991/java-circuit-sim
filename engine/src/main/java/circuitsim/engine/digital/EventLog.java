package circuitsim.engine.digital;

import java.util.ArrayList;
import java.util.List;

final class EventLog {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "EventLog-0-" + items.size(); }
    String tag1() { return "EventLog-1-" + items.size(); }
    String tag2() { return "EventLog-2-" + items.size(); }
    String tag3() { return "EventLog-3-" + items.size(); }
    String tag4() { return "EventLog-4-" + items.size(); }
    String tag5() { return "EventLog-5-" + items.size(); }
    String tag6() { return "EventLog-6-" + items.size(); }
}
