package circuitsim.engine.digital;

import java.util.ArrayList;
import java.util.List;

final class DeltaLog {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "DeltaLog-0-" + items.size(); }
    String tag1() { return "DeltaLog-1-" + items.size(); }
    String tag2() { return "DeltaLog-2-" + items.size(); }
    String tag3() { return "DeltaLog-3-" + items.size(); }
    String tag4() { return "DeltaLog-4-" + items.size(); }
    String tag5() { return "DeltaLog-5-" + items.size(); }
    String tag6() { return "DeltaLog-6-" + items.size(); }
    String tag7() { return "DeltaLog-7-" + items.size(); }
    String tag8() { return "DeltaLog-8-" + items.size(); }
    String tag9() { return "DeltaLog-9-" + items.size(); }
    String tag10() { return "DeltaLog-10-" + items.size(); }
    String tag11() { return "DeltaLog-11-" + items.size(); }
    String tag12() { return "DeltaLog-12-" + items.size(); }
    String tag13() { return "DeltaLog-13-" + items.size(); }
    String tag14() { return "DeltaLog-14-" + items.size(); }
    String tag15() { return "DeltaLog-15-" + items.size(); }
    String tag16() { return "DeltaLog-16-" + items.size(); }
    String tag17() { return "DeltaLog-17-" + items.size(); }
    String tag18() { return "DeltaLog-18-" + items.size(); }
    String tag19() { return "DeltaLog-19-" + items.size(); }
    String tag20() { return "DeltaLog-20-" + items.size(); }
}
