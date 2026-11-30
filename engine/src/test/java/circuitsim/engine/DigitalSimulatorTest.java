package circuitsim.engine;

import circuitsim.engine.digital.Clock;
import circuitsim.engine.digital.DigitalSimulator;
import circuitsim.engine.digital.FlipFlop;
import circuitsim.engine.digital.Gate;
import circuitsim.engine.digital.Logic;
import circuitsim.engine.digital.LogicInput;
import org.junit.jupiter.api.Test;

import static circuitsim.engine.digital.Logic.HIGH;
import static circuitsim.engine.digital.Logic.LOW;
import static circuitsim.engine.digital.Logic.X;
import static circuitsim.engine.digital.Logic.Z;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class DigitalSimulatorTest {
    private static final double DELAY = 1e-9;

    @Test
    void gateTruthTables() {
        Logic[][] inputs = {{LOW, LOW}, {LOW, HIGH}, {HIGH, LOW}, {HIGH, HIGH}};
        String and = "0001", or = "0111", xor = "0110";
        for (int i = 0; i < 4; i++) {
            Logic a = inputs[i][0], b = inputs[i][1];
            assertEquals(and.charAt(i), Gate.compute(Gate.Type.AND, a, b).symbol());
            assertEquals(or.charAt(i), Gate.compute(Gate.Type.OR, a, b).symbol());
            assertEquals(xor.charAt(i), Gate.compute(Gate.Type.XOR, a, b).symbol());
        }
        assertEquals(HIGH, Gate.compute(Gate.Type.NOT, LOW));
    }

    @Test
    void unknownsPropagateUnlessControlled() {
        assertEquals(LOW, Gate.compute(Gate.Type.AND, LOW, X));
        assertEquals(X, Gate.compute(Gate.Type.AND, HIGH, X));
        assertEquals(HIGH, Gate.compute(Gate.Type.OR, HIGH, Z));
        assertEquals(X, Gate.compute(Gate.Type.XOR, HIGH, Z));
        assertEquals(X, Gate.compute(Gate.Type.NOT, Z));
    }

    @Test
    void floatingInputGivesUnknownOutput() throws Exception {
        DigitalSimulator sim = new DigitalSimulator(3);
        sim.add(new LogicInput("S1", 0, true));
        sim.add(new Gate("G1", Gate.Type.AND, new int[] {0, 1}, 2, DELAY));
        sim.reset();
        sim.runUntil(1e-6);
        assertEquals(Z, sim.value(1));
        assertEquals(X, sim.value(2));
    }

    @Test
    void fullAdderTruthTable() throws Exception {
        DigitalSimulator sim = new DigitalSimulator(8);
        LogicInput a = new LogicInput("A", 0, false), b = new LogicInput("B", 1, false), c = new LogicInput("C", 2, false);
        sim.add(a);
        sim.add(b);
        sim.add(c);
        sim.add(new Gate("X1", Gate.Type.XOR, new int[] {0, 1}, 3, DELAY));
        sim.add(new Gate("X2", Gate.Type.XOR, new int[] {3, 2}, 4, DELAY));
        sim.add(new Gate("A1", Gate.Type.AND, new int[] {0, 1}, 5, DELAY));
        sim.add(new Gate("A2", Gate.Type.AND, new int[] {3, 2}, 6, DELAY));
        sim.add(new Gate("O1", Gate.Type.OR, new int[] {5, 6}, 7, DELAY));
        sim.reset();
        double t = 0;
        for (int v = 0; v < 8; v++) {
            a.set(sim, (v & 1) != 0);
            b.set(sim, (v & 2) != 0);
            c.set(sim, (v & 4) != 0);
            t += 1e-6;
            sim.runUntil(t);
            int sum = Integer.bitCount(v);
            assertEquals(Logic.of((sum & 1) == 1), sim.value(4), "sum for " + v);
            assertEquals(Logic.of(sum >= 2), sim.value(7), "carry for " + v);
        }
    }

    @Test
    void dFlipFlopCapturesOnRisingEdge() throws Exception {
        DigitalSimulator sim = new DigitalSimulator(4);
        LogicInput d = new LogicInput("D", 0, true);
        LogicInput clk = new LogicInput("CLK", 1, false);
        sim.add(d);
        sim.add(clk);
        sim.add(new FlipFlop("FF", FlipFlop.Type.D, new int[] {0, 1}, 2, 3, DELAY));
        sim.reset();
        sim.runUntil(1e-6);
        assertEquals(LOW, sim.value(2));
        clk.set(sim, true);
        sim.runUntil(2e-6);
        assertEquals(HIGH, sim.value(2));
        assertEquals(LOW, sim.value(3));
        d.set(sim, false);
        sim.runUntil(3e-6);
        assertEquals(HIGH, sim.value(2), "no edge, Q holds");
    }

    @Test
    void jkFlipFlopToggles() throws Exception {
        DigitalSimulator sim = new DigitalSimulator(5);
        sim.add(new LogicInput("J", 0, true));
        sim.add(new LogicInput("K", 2, true));
        sim.add(new Clock("CLK", 1, 1000));
        sim.add(new FlipFlop("FF", FlipFlop.Type.JK, new int[] {0, 1, 2}, 3, 4, DELAY));
        sim.reset();
        sim.runUntil(0.6e-3);
        assertEquals(HIGH, sim.value(3));
