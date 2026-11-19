package circuitsim.core.parts;

import circuitsim.engine.Simulator;
import circuitsim.engine.analog.AnalogElement;
import circuitsim.engine.analog.Capacitor;
import circuitsim.engine.analog.Diode;
import circuitsim.engine.analog.Inductor;
import circuitsim.engine.analog.OpAmp;
import circuitsim.engine.analog.Resistor;
import circuitsim.engine.analog.Switch;
import circuitsim.engine.analog.VoltageSource;
import circuitsim.engine.analog.Waveform;
import circuitsim.engine.digital.Clock;
import circuitsim.engine.digital.FlipFlop;
import circuitsim.engine.digital.Gate;
import circuitsim.engine.digital.LogicInput;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import static circuitsim.core.parts.PinDef.analog;
import static circuitsim.core.parts.PinDef.in;
import static circuitsim.core.parts.PinDef.out;
import static circuitsim.core.parts.PropertyDef.choice;
import static circuitsim.core.parts.PropertyDef.flag;
import static circuitsim.core.parts.PropertyDef.number;
import static circuitsim.core.parts.PropertyDef.positive;

public final class Parts {
    public static final String GROUND = "ground";
    public static final String VOLTAGE_PROBE = "voltage-probe";
    public static final String AMMETER = "ammeter";
    public static final String LAMP = "lamp";
    public static final String LED = "led";

    public static final Map<String, Double> LED_COLORS = Map.of(
            "red", 1.8, "yellow", 2.0, "green", 2.1, "blue", 3.0, "white", 3.0);

    private static final Map<String, PartDef> BY_ID = new LinkedHashMap<>();
    private static final int[][] TWO_PIN_PATH = {{0, 1}};
    private static final int[][] NO_PATH = {};
    private static final int[] TWO_PIN_BOUNDS = {0, -1, 4, 1};

    private Parts() {}

    public static Collection<PartDef> all() { return Collections.unmodifiableCollection(BY_ID.values()); }

    public static Optional<PartDef> find(String id) { return Optional.ofNullable(BY_ID.get(id)); }

    public static PartDef get(String id) {
        PartDef d = BY_ID.get(id);
        if (d == null) throw new IllegalArgumentException("Unknown part type '" + id + "'");
        return d;
    }

    private static void register(PartDef d) {
        if (BY_ID.put(d.id(), d) != null) throw new IllegalStateException("Duplicate part " + d.id());
    }

    private static Binding fixed(AnalogElement e) {
        return new Binding() {
            @Override public AnalogElement measured() { return e; }
        };
    }

    private static Binding twoPinSource(BuildContext ctx, Function<BuildContext, Waveform> waveform) {
        VoltageSource s = new VoltageSource(ctx.name(), ctx.node(0), ctx.node(1), waveform.apply(ctx));
        ctx.add(s);
        return fixed(s);
    }

    private static Binding gate(BuildContext ctx, Gate.Type type, int inputs) {
        int[] in = new int[inputs];
        for (int i = 0; i < inputs; i++) in[i] = ctx.net(i);
        ctx.add(new Gate(ctx.name(), type, in, ctx.net(inputs), ctx.number("delay")));
        return Binding.NONE;
    }

    private static final double LED_CURRENT_AT_VF = 0.01;
    private static final double LED_EXP_ARG_AT_VF = 30;

    private static double ledEmission(String color) {
        double vf = LED_COLORS.getOrDefault(color, 1.8);
        return vf / (LED_EXP_ARG_AT_VF * 0.025852);
    }

    private static double ledSaturationCurrent() {
        return LED_CURRENT_AT_VF / Math.exp(LED_EXP_ARG_AT_VF);
    }

    static {
        PropertyDef delay = positive("delay", "Delay", "10n", "s");

        register(new PartDef("resistor", "Resistor", "Analog", "R",
                List.of(analog("a", 0, 0), analog("b", 4, 0)),
                List.of(positive("resistance", "Resistance", "1k", "Ω")),
                TWO_PIN_BOUNDS, TWO_PIN_PATH, false, "resistance", ctx -> {
                    Resistor r = new Resistor(ctx.name(), ctx.node(0), ctx.node(1), ctx.number("resistance"));
                    ctx.add(r);
                    return fixed(r);
                }));
        register(new PartDef("capacitor", "Capacitor", "Analog", "C",
                List.of(analog("a", 0, 0), analog("b", 4, 0)),
                List.of(positive("capacitance", "Capacitance", "1u", "F"),
                        number("initialVoltage", "Initial voltage", "0", "V")),
                TWO_PIN_BOUNDS, NO_PATH, false, "capacitance", ctx -> {
                    Capacitor c = new Capacitor(ctx.name(), ctx.node(0), ctx.node(1),
                            ctx.number("capacitance"), ctx.number("initialVoltage"));
                    ctx.add(c);
                    return fixed(c);
                }));
        register(new PartDef("inductor", "Inductor", "Analog", "L",
                List.of(analog("a", 0, 0), analog("b", 4, 0)),
                List.of(positive("inductance", "Inductance", "1m", "H"),
