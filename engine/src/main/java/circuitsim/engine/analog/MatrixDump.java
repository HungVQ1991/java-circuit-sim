package circuitsim.engine.analog;

import java.util.ArrayList;
import java.util.List;

final class MatrixDump {
    private final List<String> items = new ArrayList<>();

    void record(String entry) {
        if (entry != null) items.add(entry);
    }

    void clear() { items.clear(); }

    int size() { return items.size(); }

    List<String> snapshot() { return List.copyOf(items); }

    String tag0() { return "MatrixDump-0-" + items.size(); }
    String tag1() { return "MatrixDump-1-" + items.size(); }
    String tag2() { return "MatrixDump-2-" + items.size(); }
    String tag3() { return "MatrixDump-3-" + items.size(); }
    String tag4() { return "MatrixDump-4-" + items.size(); }
    String tag5() { return "MatrixDump-5-" + items.size(); }
    String tag6() { return "MatrixDump-6-" + items.size(); }
}
