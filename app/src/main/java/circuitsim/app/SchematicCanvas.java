package circuitsim.app;

import circuitsim.core.edit.Edits;
import circuitsim.core.model.Circuit;
import circuitsim.core.model.Component;
import circuitsim.core.model.Point;
import circuitsim.core.model.Wire;
import circuitsim.core.netlist.CompiledCircuit;
import circuitsim.core.netlist.Connectivity;
import circuitsim.core.netlist.Snapshot;
import circuitsim.core.parts.PartDef;
import circuitsim.core.parts.Parts;
import circuitsim.core.parts.Values;
import circuitsim.engine.digital.Logic;
import javafx.geometry.VPos;
import javafx.scene.Cursor;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;
import javafx.scene.transform.Affine;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

final class SchematicCanvas extends Pane {
    static final double GRID = 16;

    enum Tool { SELECT, WIRE, PLACE }

    private static final Color BACKGROUND = Color.WHITE;
    private static final Color GRID_DOT = Color.web("#c8ccd4");
    private static final Color INK = Color.web("#1d2330");
    private static final Color SELECTED = Color.web("#1f6feb");
    private static final Color PROBLEM = Color.web("#d64545");
    private static final Color WIRE = Color.web("#3a4250");

    private final Canvas canvas = new Canvas();
    private final Document doc;
    private final SimulationController sim;
    private double zoom = 1.25;
    private double panX = 60;
    private double panY = 60;

    private Tool tool = Tool.SELECT;
    private boolean stickyWireTool;
    private String placeType;
    private int placeRotation;
    private Point mouseGrid = new Point(0, 0);
    private boolean mouseInside;

    private List<Point> wirePoints;
    private boolean wireByDrag;

    private Circuit dragBase;
    private Point dragStart;
    private int lastDragDx;
    private int lastDragDy;
    private boolean dragging;
    private Set<String> dragParts = Set.of();
    private Set<Wire> dragWires = Set.of();
    private Component pendingToggle;

    private double[] band;
    private double panMouseX;
    private double panMouseY;
    private boolean panning;
    private MouseButton panButton;
    private boolean spaceHeld;
    private boolean spacePanned;

    private Set<String> highlighted = Set.of();
    private boolean showVoltages = true;
    private Consumer<String> status = s -> { };
    private Runnable toolListener = () -> { };

    private long connectivityRevision = -1;
    private Connectivity connectivity;

    SchematicCanvas(Document doc, SimulationController sim) {
        this.doc = doc;
        this.sim = sim;
        getChildren().add(canvas);
        setFocusTraversable(true);
        setMinSize(200, 150);
        setOnMousePressed(this::pressed);
        setOnMouseDragged(this::dragged);
        setOnMouseReleased(this::released);
        setOnMouseMoved(this::moved);
        setOnMouseEntered(e -> mouseInside = true);
        setOnMouseExited(e -> {
            mouseInside = false;
            redraw();
        });
        setOnScroll(this::scrolled);
        setOnKeyPressed(this::keyPressed);
    }

    void setStatusSink(Consumer<String> sink) { this.status = sink; }

    void setToolListener(Runnable r) { this.toolListener = r; }

    Tool tool() { return tool; }

    void setHighlighted(Set<String> ids) {
        highlighted = Set.copyOf(ids);
        redraw();
    }

    void setShowVoltages(boolean show) {
        showVoltages = show;
        redraw();
    }

    double zoom() { return zoom; }

    void beginPlace(String type) {
        cancelOperation();
        tool = Tool.PLACE;
        placeType = type;
        placeRotation = 0;
        setCursor(Cursor.CROSSHAIR);
        toolListener.run();
        requestFocus();
        redraw();
    }

    void beginWireTool() {
        cancelOperation();
        tool = Tool.WIRE;
