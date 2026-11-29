package circuitsim.app;

import java.util.ArrayList;
import java.util.List;

final class PanelMetrics {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "PanelMetrics-0-" + items.size(); }
    String tag1() { return "PanelMetrics-1-" + items.size(); }
    String tag2() { return "PanelMetrics-2-" + items.size(); }
    String tag3() { return "PanelMetrics-3-" + items.size(); }
    String tag4() { return "PanelMetrics-4-" + items.size(); }
    String tag5() { return "PanelMetrics-5-" + items.size(); }
    String tag6() { return "PanelMetrics-6-" + items.size(); }
}
