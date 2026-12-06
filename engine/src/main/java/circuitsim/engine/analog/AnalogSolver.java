package circuitsim.engine.analog;

import circuitsim.engine.SimulationException;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class AnalogSolver {
    static final double GMIN = 1e-12;
    private static final int MAX_ITERATIONS = 150;
    private static final int MAX_HALVINGS = 12;

    private final List<AnalogElement> elements;
    private final String[] nodeNames;
    private final Mna mna;
    private final AnalogState st;
    private final boolean nonlinear;
    private int worstRow = -1;

    public AnalogSolver(List<AnalogElement> elements, String[] nodeNames) {
        if (nodeNames == null || nodeNames.length < 1) {
            throw new IllegalArgumentException("At least a ground node is required");
        }
        this.elements = List.copyOf(elements);
        this.nodeNames = nodeNames.clone();
        int nodes = nodeNames.length - 1;
        int branches = 0;
        boolean nl = false;
        for (AnalogElement e : this.elements) {
            for (int node : e.n) {
                if (node < 0 || node > nodes) {
                    throw new IllegalArgumentException("Node index out of bounds for " + e.name() + ": " + node);
                }
            }
            if (e.branchCount() > 0) {
                e.assignBranch(branches);
                branches += e.branchCount();
            }
            nl |= e.isNonlinear();
        }
        this.nonlinear = nl;
        this.mna = new Mna(nodes, branches);
        this.st = new AnalogState(nodes, mna.size);
        reset();
    }

    public void reset() {
        Arrays.fill(st.x, 0);
        Arrays.fill(st.prev, 0);
        st.time = 0;
        st.dc = true;
        for (AnalogElement e : elements) e.reset();
    }

    public double time() { return st.time; }

    public int nodeCount() { return mna.nodes + 1; }

    public double voltage(int node) { return node == 0 ? 0 : st.prev[node - 1]; }

    public double current(AnalogElement e) {
        double[] saved = st.x;
        st.x = st.prev;
        try {
            return e.current(st);
        } finally {
            st.x = saved;
        }
    }

    public void solveDc() throws SimulationException {
        boolean prevDc = st.dc;
        double prevDt = st.dt;
        double prevScale = st.sourceScale;
        boolean accepted = false;
        st.dc = true;
        st.dt = 0;
        st.x = st.prev.clone();
        st.sourceScale = 1;
        try {
            if (!newton(false)) {
                st.x = new double[mna.size];
                boolean ok = true;
                for (int k = 1; k <= 10 && ok; k++) {
                    st.sourceScale = k / 10.0;
                    ok = newton(true);
                }
                if (!ok) throw lastFailure != null ? lastFailure : convergenceError("the DC operating point");
            }
            accept();
            accepted = true;
        } finally {
            st.sourceScale = prevScale;
            if (!accepted) {
                st.dc = prevDc;
                st.dt = prevDt;
            }
        }
    }

    public void advance(double dt) throws SimulationException {
        if (!(dt > 0) || !Double.isFinite(dt)) throw new IllegalArgumentException("Time step must be positive");
        advanceSegment(dt, 0);
    }

    private void advanceSegment(double dt, int depth) throws SimulationException {
        if (tryStep(dt)) return;
        double half = dt / 2;
        if (depth >= MAX_HALVINGS || !(half > 0) || st.time + half == st.time) {
            throw lastFailure != null ? lastFailure : convergenceError("time " + String.format(Locale.ROOT, "%.4g s", st.time + dt));
        }
        advanceSegment(half, depth + 1);
        advanceSegment(half, depth + 1);
    }

    private boolean tryStep(double dt) throws SimulationException {
        double t0 = st.time, prevDt = st.dt;
        boolean prevDc = st.dc;
        st.dc = false;
        st.dt = dt;
        st.time = t0 + dt;
        st.x = st.prev.clone();
        boolean accepted = false;
        try {
            if (newton(true)) {
                accept();
                accepted = true;
                return true;
            }
            return false;
        } finally {
            if (!accepted) {
                st.time = t0;
                st.dt = prevDt;
                st.dc = prevDc;
            }
        }
    }

    private void accept() {
        st.prev = st.x.clone();
        for (AnalogElement e : elements) e.accept(st);
    }

    private SimulationException lastFailure;

    private boolean newton(boolean allowRetry) throws SimulationException {
        lastFailure = null;
        int iterations = nonlinear ? MAX_ITERATIONS : 1;
        for (int iter = 0; iter < iterations; iter++) {
            st.iteration = iter;
            mna.clear();
            for (int i = 0; i < mna.nodes; i++) mna.a[i][i] += GMIN;
            st.limited = false;
            for (AnalogElement e : elements) e.stamp(mna, st);
            double[] rhs = mna.b.clone();
            try {
                LuSolver.solve(mna.a, rhs);
            } catch (LuSolver.SingularException ex) {
                String who = unknownName(ex.column);
                SimulationException err = new SimulationException(
                        "The circuit cannot be solved near " + who + ".",
                        "Look for voltage sources or inductors connected in a loop, or a source shorted by a wire.",
                        who);
                if (!nonlinear || (!allowRetry && iter == 0)) throw err;
                lastFailure = err;
                return false;
            }
            double maxErr = 0;
            int worst = -1;
            for (int i = 0; i < rhs.length; i++) {
                if (!Double.isFinite(rhs[i])) {
                    SimulationException err = new SimulationException(
                            "The simulation produced an invalid value near " + unknownName(i) + ".",
                            "Check for extreme component values, or reduce the time step.",
                            unknownName(i));
                    if (!nonlinear || (!allowRetry && iter == 0)) throw err;
                    lastFailure = err;
                    return false;
                }
                double tol = 1e-6 * Math.max(Math.abs(rhs[i]), Math.abs(st.x[i])) + (i < mna.nodes ? 1e-9 : 1e-12);
                double err = Math.abs(rhs[i] - st.x[i]) / tol;
                if (err > maxErr) {
                    maxErr = err;
                    worst = i;
                }
            }
            st.x = rhs;
            if (!nonlinear) return true;
            if (iter > 0 && maxErr <= 1 && !st.limited) return true;
            worstRow = worst;
        }
        return false;
    }

    private SimulationException convergenceError(String where) {
        String who = worstRow >= 0 ? unknownName(worstRow) : "the circuit";
        return new SimulationException(
                "The simulation did not converge at " + where + " (problem near " + who + ").",
                "Try a smaller time step, add a series resistor to diodes and LEDs, or check op-amp feedback.",
                who);
    }

    private String unknownName(int row) {
        if (row < mna.nodes) return "node " + nodeNames[row + 1];
        int b = row - mna.nodes;
        for (AnalogElement e : elements) {
            if (e.branch >= 0 && b >= e.branch && b < e.branch + e.branchCount()) return e.name();
        }
        return "branch " + b;
    }
}
