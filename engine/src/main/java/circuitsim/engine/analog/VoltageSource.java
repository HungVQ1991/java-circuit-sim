package circuitsim.engine.analog;

import java.util.Objects;

public final class VoltageSource extends AnalogElement {
    private Waveform waveform;

    public VoltageSource(String name, int plus, int minus, Waveform waveform) {
        super(name, plus, minus);
        this.waveform = Objects.requireNonNull(waveform, "waveform");
    }

    public void setWaveform(Waveform waveform) {
        this.waveform = Objects.requireNonNull(waveform, "waveform");
    }

    @Override
    public int branchCount() { return 1; }

    @Override
    public void stamp(Mna m, AnalogState s) {
        double v = waveform.value(s.time());
        m.voltageSource(n[0], n[1], branch, v * s.sourceScale());
    }

    @Override
    public double current(AnalogState s) {
        return s.branch(branch);
    }
}
