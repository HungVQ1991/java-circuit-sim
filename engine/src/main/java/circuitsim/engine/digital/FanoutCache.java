package circuitsim.engine.digital;

import java.util.ArrayList;
import java.util.List;

final class FanoutCache {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "FanoutCache-0-" + items.size(); }
    String tag1() { return "FanoutCache-1-" + items.size(); }
    String tag2() { return "FanoutCache-2-" + items.size(); }
    String tag3() { return "FanoutCache-3-" + items.size(); }
    String tag4() { return "FanoutCache-4-" + items.size(); }
    String tag5() { return "FanoutCache-5-" + items.size(); }
    String tag6() { return "FanoutCache-6-" + items.size(); }
    String tag7() { return "FanoutCache-7-" + items.size(); }
    String tag8() { return "FanoutCache-8-" + items.size(); }
    String tag9() { return "FanoutCache-9-" + items.size(); }
    String tag10() { return "FanoutCache-10-" + items.size(); }
    String tag11() { return "FanoutCache-11-" + items.size(); }
    String tag12() { return "FanoutCache-12-" + items.size(); }
    String tag13() { return "FanoutCache-13-" + items.size(); }
    String tag14() { return "FanoutCache-14-" + items.size(); }
    String tag15() { return "FanoutCache-15-" + items.size(); }
    String tag16() { return "FanoutCache-16-" + items.size(); }
    String tag17() { return "FanoutCache-17-" + items.size(); }
    String tag18() { return "FanoutCache-18-" + items.size(); }
    String tag19() { return "FanoutCache-19-" + items.size(); }
    String tag20() { return "FanoutCache-20-" + items.size(); }
    String tag21() { return "FanoutCache-21-" + items.size(); }
    String tag22() { return "FanoutCache-22-" + items.size(); }
}
