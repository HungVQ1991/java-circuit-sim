package circuitsim.engine;

import circuitsim.engine.analog.AnalogElement;
import circuitsim.engine.analog.AnalogSolver;
import circuitsim.engine.analog.Capacitor;
import circuitsim.engine.analog.Diode;
import circuitsim.engine.analog.Inductor;
import circuitsim.engine.analog.OpAmp;
import circuitsim.engine.analog.Resistor;
import circuitsim.engine.analog.Switch;
import circuitsim.engine.analog.VoltageSource;
import circuitsim.engine.analog.Waveform;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class AnalogSolverTest {
    private static String[] names(int n) {
        String[] s = new String[n];
        for (int i = 0; i < n; i++) s[i] = i == 0 ? "GND" : "N" + i;
        return s;
    }

    private static AnalogSolver solver(int nodes, AnalogElement... e) {
        return new AnalogSolver(List.of(e), names(nodes));
    }

    private static void assertWithin1Percent(double expected, double actual) {
        assertEquals(expected, actual, Math.abs(expected) * 0.01 + 1e-9, "expected " + expected + " got " + actual);
    }

    @Test
    void voltageDivider() throws Exception {
        var v = new VoltageSource("V1", 1, 0, new Waveform.Dc(10));
        var r1 = new Resistor("R1", 1, 2, 4700);
        var r2 = new Resistor("R2", 2, 0, 10_000);
        AnalogSolver s = solver(3, v, r1, r2);
        s.solveDc();
        assertWithin1Percent(10 * 10_000 / 14_700.0, s.voltage(2));
        assertWithin1Percent(10 / 14_700.0, s.current(r1));
        assertWithin1Percent(-10 / 14_700.0, s.current(v));
    }

    @Test
    void rcChargeMatchesExponential() throws Exception {
        double r = 1000, c = 1e-6, tau = r * c;
        var v = new VoltageSource("V1", 1, 0, new Waveform.Dc(5));
        AnalogSolver s = solver(3, v, new Resistor("R1", 1, 2, r), new Capacitor("C1", 2, 0, c, 0));
        double dt = tau / 100;
        for (int k = 1; k <= 300; k++) {
            s.advance(dt);
            if (k % 50 == 0) assertWithin1Percent(5 * (1 - Math.exp(-k * dt / tau)), s.voltage(2));
        }
    }

    @Test
    void capacitorInitialVoltageDischarges() throws Exception {
        var c = new Capacitor("C1", 1, 0, 1e-6, 5);
        AnalogSolver s = solver(2, c, new Resistor("R1", 1, 0, 1000));
        for (int k = 0; k < 100; k++) s.advance(1e-5);
        assertWithin1Percent(5 * Math.exp(-1), s.voltage(1));
    }

    @Test
    void rlCurrentRise() throws Exception {
        double r = 100, l = 10e-3, tau = l / r;
        var v = new VoltageSource("V1", 1, 0, new Waveform.Dc(1));
        var ind = new Inductor("L1", 2, 0, l, 0);
        AnalogSolver s = solver(3, v, new Resistor("R1", 1, 2, r), ind);
        for (int k = 0; k < 200; k++) s.advance(tau / 100);
        assertWithin1Percent(0.01 * (1 - Math.exp(-2)), s.current(ind));
    }

    @Test
    void seriesRlcStepResponse() throws Exception {
        double r = 10, l = 1e-3, c = 1e-6;
        var v = new VoltageSource("V1", 1, 0, new Waveform.Dc(1));
        AnalogSolver s = solver(4, v, new Resistor("R1", 1, 2, r), new Inductor("L1", 2, 3, l, 0),
                new Capacitor("C1", 3, 0, c, 0));
        double alpha = r / (2 * l), w0 = 1 / Math.sqrt(l * c), wd = Math.sqrt(w0 * w0 - alpha * alpha);
        double dt = 1e-7;
        for (int k = 1; k <= 3000; k++) {
            s.advance(dt);
            if (k % 250 == 0) {
                double t = k * dt;
                double expected = 1 - Math.exp(-alpha * t) * (Math.cos(wd * t) + alpha / wd * Math.sin(wd * t));
                assertEquals(expected, s.voltage(3), 0.01, "at t=" + t);
            }
        }
    }

    @Test
    void inductorIsShortInDc() throws Exception {
        var v = new VoltageSource("V1", 1, 0, new Waveform.Dc(2));
        var ind = new Inductor("L1", 1, 2, 1e-3, 0);
        AnalogSolver s = solver(3, v, ind, new Resistor("R1", 2, 0, 100));
        s.solveDc();
        assertWithin1Percent(0.02, s.current(ind));
    }

    @Test
    void diodeForwardBiasSatisfiesKvl() throws Exception {
        var v = new VoltageSource("V1", 1, 0, new Waveform.Dc(5));
        var d = new Diode("D1", 1, 2, 1e-14, 1);
        AnalogSolver s = solver(3, v, d, new Resistor("R1", 2, 0, 1000));
        s.solveDc();
        double vOut = s.voltage(2);
        double vd = 5 - vOut;
        double expectedVd = 0.025852 * Math.log(vOut / 1000 / 1e-14 + 1);
        assertWithin1Percent(expectedVd, vd);
        assertTrue(vd > 0.6 && vd < 0.75);
    }

    @Test
    void halfWaveRectifierBlocksNegativeHalf() throws Exception {
        var v = new VoltageSource("V1", 1, 0, new Waveform.Sine(5, 50, 0));
