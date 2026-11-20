package circuitsim.core.netlist;

import circuitsim.core.model.Circuit;
import circuitsim.core.model.Component;
import circuitsim.core.parts.Binding;
import circuitsim.core.parts.BuildContext;
import circuitsim.core.parts.PartDef;
import circuitsim.core.parts.PinDef;
import circuitsim.core.parts.Parts;
import circuitsim.core.parts.PropertyDef;
import circuitsim.core.parts.Values;
import circuitsim.engine.Simulator;
import circuitsim.engine.analog.AnalogElement;
import circuitsim.engine.analog.AnalogSolver;
import circuitsim.engine.digital.DigitalElement;
import circuitsim.engine.digital.DigitalSimulator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class CircuitCompiler {
    public record Result(List<Problem> problems, CompiledCircuit compiled) {
        public Result {
            problems = List.copyOf(problems);
        }

        public boolean ok() { return compiled != null; }
    }

    private CircuitCompiler() {}

    static String validateCrossProperties(PartDef def, Component c) {
        PropertyReader pr = new PropertyReader(def, c);
        return switch (c.type()) {
            case "opamp" -> pr.number("vPos") > pr.number("vNeg") ? null : "Positive rail must be above negative rail.";
            default -> null;
        };
    }

    public static List<Problem> check(Circuit circuit) {
        return new Run(circuit).analyse();
    }

    public static Result compile(Circuit circuit) {
        Run run = new Run(circuit);
        List<Problem> problems = run.analyse();
        if (problems.stream().anyMatch(Problem::isError)) return new Result(problems, null);
        List<Problem> all = new ArrayList<>(problems);
        CompiledCircuit compiled = run.build(all);
        return new Result(all, compiled);
    }

    static class PropertyReader implements BuildContext {
        private final PartDef def;
        private final Component component;

        PropertyReader(PartDef def, Component component) {
            this.def = def;
            this.component = component;
        }

        @Override public String name() { return component.id(); }

        @Override public String text(String key) {
            String v = component.property(key);
            if (v == null) {
                PropertyDef p = def.property(key);
                if (p == null) throw new IllegalArgumentException("No property " + key);
                v = p.defaultValue();
            }
            return v.strip();
        }

        @Override public double number(String key) { return Values.parse(text(key)); }

        @Override public boolean flag(String key) { return Boolean.parseBoolean(text(key)); }

        @Override public int node(int pin) { throw new UnsupportedOperationException(); }

        @Override public int net(int pin) { throw new UnsupportedOperationException(); }

        @Override public void add(AnalogElement e) { throw new UnsupportedOperationException(); }

        @Override public void add(DigitalElement e) { throw new UnsupportedOperationException(); }
    }

    private static final class Run {
        private final Circuit circuit;
        private final List<Component> parts = new ArrayList<>();
        private Connectivity con;
        private int[] analogNode;
        private int[] digitalNet;
        private int analogCount;
        private int digitalCount;

        Run(Circuit circuit) { this.circuit = circuit; }

        List<Problem> analyse() {
            List<Problem> problems = new ArrayList<>();
            if (circuit.components().isEmpty()) {
                problems.add(Problem.error("The circuit is empty.",
                        "Add parts from the list on the left before running.", List.of()));
                return problems;
            }
            Set<String> ids = new LinkedHashSet<>();
            for (Component c : circuit.components()) {
                if (!ids.add(c.id())) {
                    problems.add(Problem.error("Two parts have the same name " + c.id() + ".",
                            "Delete one of them, or open the file in a newer version.", List.of(c.id())));
                }
                Optional<PartDef> def = Parts.find(c.type());
                if (def.isEmpty()) {
                    problems.add(Problem.error("Unknown part type '" + c.type() + "' (" + c.id() + ").",
                            "Delete the part.", List.of(c.id())));
                    continue;
