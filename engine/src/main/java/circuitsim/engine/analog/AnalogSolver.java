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
        this.elements = List.copyOf(elements);
        this.nodeNames = nodeNames.clone();
        int nodes = nodeNames.length - 1;
        int branches = 0;
        boolean nl = false;
        for (AnalogElement e : this.elements) {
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
        st.dc = true;
        st.dt = 0;
        st.x = st.prev.clone();
        st.sourceScale = 1;
        if (!newton(false)) {
            st.x = new double[mna.size];
            boolean ok = true;
            for (int k = 1; k <= 10 && ok; k++) {
                st.sourceScale = k / 10.0;
                ok = newton(true);
            }
            st.sourceScale = 1;
            if (!ok) throw lastFailure != null ? lastFailure : convergenceError("the DC operating point");
        }
        accept();
    }

    public void advance(double dt) throws SimulationException {
        if (!(dt > 0) || !Double.isFinite(dt)) throw new IllegalArgumentException("Time step must be positive");
        advanceSegment(dt, 0);
    }

    private void advanceSegment(double dt, int depth) throws SimulationException {
        if (tryStep(dt)) return;
        if (depth >= MAX_HALVINGS) {
            throw lastFailure != null ? lastFailure : convergenceError("time " + String.format(Locale.ROOT, "%.4g s", st.time + dt));
        }
        advanceSegment(dt / 2, depth + 1);
        advanceSegment(dt / 2, depth + 1);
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
