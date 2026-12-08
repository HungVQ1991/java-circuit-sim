package circuitsim.app;

import circuitsim.core.edit.Edits;
import circuitsim.core.model.Circuit;
import circuitsim.core.model.Point;
import circuitsim.core.model.SimulationSettings;
import circuitsim.core.model.Wire;
import circuitsim.core.netlist.Problem;
import circuitsim.core.parts.Parts;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class SimulationControllerTest {
    private static Circuit simpleDivider() {
        Circuit c = new Circuit();
        var v = Edits.place(c, "dc-voltage", 0, 0, 0);
        var r = Edits.place(c, "resistor", 10, 0, 0);
        var g = Edits.place(c, "ground", 20, 0, 0);
        c.wires().add(Wire.route(List.of(Parts.get("dc-voltage").pinPosition(v, 0), new Point(0, -4), new Point(10, -4), Parts.get("resistor").pinPosition(r, 0))));
        c.wires().add(Wire.route(List.of(Parts.get("resistor").pinPosition(r, 1), Parts.get("ground").pinPosition(g, 0))));
        c.wires().add(Wire.route(List.of(Parts.get("dc-voltage").pinPosition(v, 1), new Point(4, 4), new Point(20, 4), Parts.get("ground").pinPosition(g, 0))));
        return c;
    }

    @Test
    void runPauseTickAndResetTransitionsWork() {
        List<SimulationController.State> states = new ArrayList<>();
        SimulationController sim = new SimulationController((s, msg, p) -> states.add(s));
        Circuit c = simpleDivider();

        sim.run(c, 1);
        assertEquals(SimulationController.State.RUNNING, sim.state());
        assertTrue(sim.isActive());
        assertTrue(sim.matches(1));
        assertNotNull(sim.latest());

        sim.tick(0.016);
        assertTrue(sim.latest().time() > 0);

        sim.pause();
        assertEquals(SimulationController.State.PAUSED, sim.state());
        assertTrue(sim.isActive());

        sim.reset(null);
        assertEquals(SimulationController.State.STOPPED, sim.state());
        assertFalse(sim.isActive());
        assertNull(sim.latest());
        assertTrue(states.contains(SimulationController.State.RUNNING));
        assertTrue(states.contains(SimulationController.State.PAUSED));
    }

    @Test
    void emptyCircuitStaysStoppedWithErrorProblems() {
        List<Problem> lastProblems = new ArrayList<>();
        SimulationController sim = new SimulationController((s, msg, p) -> {
            lastProblems.clear();
            lastProblems.addAll(p);
        });
        sim.run(new Circuit(), 0);
        assertEquals(SimulationController.State.STOPPED, sim.state());
        assertTrue(lastProblems.stream().anyMatch(Problem::isError));
    }

    @Test
    void stopsAtConfiguredStopTime() {
        SimulationController sim = new SimulationController((s, msg, p) -> {});
        Circuit c = simpleDivider();
        c.setSettings(new SimulationSettings(1e-4, 5e-4, 1.0));
        sim.run(c, 2);
        sim.tick(0.02);
        assertEquals(SimulationController.State.PAUSED, sim.state());
        assertTrue(sim.latest().time() >= 5e-4 - 1e-10);
    }
}
