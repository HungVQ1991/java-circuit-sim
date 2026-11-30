package circuitsim.core.netlist;

import circuitsim.engine.digital.Logic;

import java.util.Arrays;
import java.util.Map;
import java.util.Objects;

public record Snapshot(double time, double[] netVoltage, Logic[] netLogic,
                       Map<String, Double> currents, Map<String, Boolean> switches) {
    public Snapshot {
        netVoltage = netVoltage.clone();
        netLogic = netLogic.clone();
        currents = Map.copyOf(currents);
        switches = Map.copyOf(switches);
    }

    @Override
    public double[] netVoltage() { return netVoltage.clone(); }

    @Override
    public Logic[] netLogic() { return netLogic.clone(); }

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof Snapshot s
                && Double.compare(time, s.time) == 0
                && Arrays.equals(netVoltage, s.netVoltage)
                && Arrays.equals(netLogic, s.netLogic)
                && currents.equals(s.currents)
                && switches.equals(s.switches));
    }

    @Override
    public int hashCode() {
        int h = Objects.hash(time, currents, switches);
        h = 31 * h + Arrays.hashCode(netVoltage);
        return 31 * h + Arrays.hashCode(netLogic);
    }

    @Override
    public String toString() {
        return "Snapshot[time=" + time
                + ", netVoltage=" + Arrays.toString(netVoltage)
                + ", netLogic=" + Arrays.toString(netLogic)
                + ", currents=" + currents
                + ", switches=" + switches + "]";
    }

    public double voltage(int net) { return netVoltage[net]; }

    public Logic logic(int net) { return netLogic[net]; }

    public double current(String componentId) { return currents.getOrDefault(componentId, Double.NaN); }
}
