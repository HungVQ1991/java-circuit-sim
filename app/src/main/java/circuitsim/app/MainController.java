package circuitsim.app;

import circuitsim.core.model.Circuit;
import circuitsim.core.netlist.CircuitCompiler;
import circuitsim.core.netlist.Problem;
import circuitsim.core.netlist.Snapshot;
import circuitsim.core.parts.Values;
import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.TreeView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class MainController {
    private final Document doc = new Document();
    private SimulationController sim;
    private SchematicCanvas canvas;
    private Snapshot shownSnapshot;
    private boolean spaceDown;
    private boolean stopped;
    private long lastFrameNs;
    private AnimationTimer uiTimer;

    @FXML private Button runButton;
    @FXML private ToggleButton wireButton;
    @FXML private ToggleButton voltagesButton;
    @FXML private Label stateLabel;
    @FXML private Label timeLabel;
    @FXML private Label status;
    @FXML private StackPane canvasHost;
    @FXML private TabPane bottomTabs;
    @FXML private Tab problemsTab;
    @FXML private ListView<Problem> problems;
    @FXML private VBox palette;
    @FXML private PalettePane paletteController;
    @FXML private ScrollPane propsScroll;
    @FXML private PropertiesPane propertiesController;

    @FXML
    private void initialize() {
        SplitPane.setResizableWithParent(palette, false);
        SplitPane.setResizableWithParent(propsScroll, false);

        sim = new SimulationController(this::simulationStateChanged);
        canvas = new SchematicCanvas(doc, sim);
        canvasHost.getChildren().setAll(canvas);

        propertiesController.init(doc, sim);
        paletteController.setOnPick(canvas::beginPlace);

        problems.setCellFactory(v -> new ProblemCell());
        Runnable selectProblem = () -> {
            Problem p = problems.getSelectionModel().getSelectedItem();
            if (p != null && !p.componentIds().isEmpty()) {
                Set<String> ids = new LinkedHashSet<>();
                for (String id : p.componentIds()) if (doc.circuit().find(id).isPresent()) ids.add(id);
                doc.select(ids, Set.of());
            }
        };
        problems.getSelectionModel().selectedItemProperty().addListener((o, a, p) -> selectProblem.run());
        problems.setOnMouseClicked(e -> {
            selectProblem.run();
            canvas.requestFocus();
        });

        canvas.setStatusSink(status::setText);
        canvas.setToolListener(() -> wireButton.setSelected(canvas.tool() == SchematicCanvas.Tool.WIRE));
        doc.addListener(this::documentChanged);
    }

    void attachScene(Stage stage, Scene scene) {
        scene.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            Node focus = scene.getFocusOwner();
            if (e.getCode() == KeyCode.SPACE
                    && !e.isShortcutDown() && !e.isControlDown() && !e.isAltDown() && !e.isMetaDown()
                    && !(focus instanceof TextInputControl)
                    && !(focus instanceof ButtonBase)
                    && !(focus instanceof ComboBoxBase<?>)
                    && !(focus instanceof ListView<?>)
                    && !(focus instanceof TreeView<?>)) {
                if (!spaceDown) {
                    spaceDown = true;
                    canvas.setSpaceHeld(true);
                }
                e.consume();
            }
        });
        scene.addEventFilter(KeyEvent.KEY_RELEASED, e -> {
            if (e.getCode() == KeyCode.SPACE && spaceDown) {
                spaceDown = false;
                if (!canvas.setSpaceHeld(false)) toggleRun();
                e.consume();
            }
        });
        stage.focusedProperty().addListener((o, was, focused) -> {
            if (!focused && spaceDown) {
                spaceDown = false;
                canvas.setSpaceHeld(false);
            }
        });
        startTimers();
        Platform.runLater(() -> {
            canvas.fit();
            canvas.requestFocus();
        });
    }

    @FXML
    private void onToggleRun() {
        toggleRun();
        canvas.requestFocus();
    }

    @FXML
    private void onReset() {
        sim.reset("Stopped — values back to their initial state");
        shownSnapshot = null;
        showProblems(CircuitCompiler.check(doc.circuit()));
        canvas.requestFocus();
    }

    @FXML
    private void onNewCircuit() {
        sim.reset(null);
        shownSnapshot = null;
        canvas.selectTool();
        doc.load(new Circuit());
        canvas.fit();
        canvas.requestFocus();
    }

    @FXML
    private void onWireTool() {
        if (wireButton.isSelected()) canvas.beginWireTool();
        else canvas.selectTool();
        canvas.requestFocus();
    }

    @FXML
    private void onRotate() {
        canvas.rotateSelection();
        canvas.requestFocus();
    }

    @FXML
    private void onDelete() {
        canvas.deleteSelection();
        canvas.requestFocus();
    }

    @FXML
    private void onCheck() {
        showProblems(CircuitCompiler.check(doc.circuit()));
        canvas.requestFocus();
    }

    @FXML
    private void onToggleVoltages() {
        canvas.setShowVoltages(voltagesButton.isSelected());
        canvas.requestFocus();
    }

    @FXML
    private void onZoomOut() {
        canvas.zoomBy(1 / 1.25);
        canvas.requestFocus();
    }

    @FXML
    private void onZoomIn() {
        canvas.zoomBy(1.25);
        canvas.requestFocus();
    }

    @FXML
    private void onFit() {
        canvas.fit();
        canvas.requestFocus();
    }

    private void toggleRun() {
        if (sim.state() == SimulationController.State.RUNNING) {
            sim.pause();
        } else {
            if (!sim.isActive()) shownSnapshot = null;
            sim.run(doc.circuit(), doc.revision());
        }
    }

    private void simulationStateChanged(SimulationController.State state, String message, List<Problem> list) {
        stateLabel.setText(switch (state) {
            case RUNNING -> "● Running";
            case PAUSED -> "❚❚ Paused";
            case FAILED -> "✖ Stopped by an error";
            case STOPPED -> "■ Stopped";
        });
        runButton.setText(state == SimulationController.State.RUNNING ? "❚❚ Pause" : "▶ Run");
        status.setText(message);
        boolean errors = list.stream().anyMatch(Problem::isError);
        if (state == SimulationController.State.FAILED || errors) {
            showProblems(list);
            bottomTabs.getSelectionModel().select(problemsTab);
        } else if (state == SimulationController.State.RUNNING || state == SimulationController.State.PAUSED) {
            showProblems(list);
        }
        if (state == SimulationController.State.STOPPED || state == SimulationController.State.FAILED) {
            timeLabel.setText(state == SimulationController.State.FAILED ? timeLabel.getText() : "t = 0 s");
            canvas.redraw();
            propertiesController.refreshReadings();
        }
    }

    private void startTimers() {
        lastFrameNs = 0;
        uiTimer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                double elapsedSec = lastFrameNs == 0 ? 0.016 : Math.min(0.05, Math.max(0.0, (now - lastFrameNs) / 1e9));
                lastFrameNs = now;
                sim.tick(elapsedSec);
                Snapshot s = sim.latest();
                if (s != shownSnapshot) {
                    shownSnapshot = s;
                    canvas.redraw();
                    propertiesController.refreshReadings();
                    if (s != null) timeLabel.setText("t = " + Values.format(s.time(), "s"));
                }
            }
        };
        uiTimer.start();
    }

    private void documentChanged(Document.Change change, String componentId) {
        switch (change) {
            case STRUCTURE -> {
                if (sim.state() != SimulationController.State.STOPPED) {
                    sim.reset("Circuit changed — simulation reset. Press Run to start again.");
                    shownSnapshot = null;
                }
                showProblems(CircuitCompiler.check(doc.circuit()));
                propertiesController.rebuild();
            }
            case PROPERTY -> {
                if (sim.state() != SimulationController.State.STOPPED) {
                    sim.reset("Circuit changed — simulation reset. Press Run to start again.");
                    shownSnapshot = null;
                }
                propertiesController.refreshValues();
                showProblems(CircuitCompiler.check(doc.circuit()));
            }
            case SELECTION -> propertiesController.rebuild();
        }
        canvas.redraw();
    }

    private void showProblems(List<Problem> list) {
        problems.getSelectionModel().clearSelection();
        problems.getItems().setAll(list);
        long errors = list.stream().filter(Problem::isError).count();
        problemsTab.setText(list.isEmpty() ? "Problems" : "Problems (" + list.size() + ")");
        Set<String> ids = new LinkedHashSet<>();
        for (Problem p : list) ids.addAll(p.componentIds());
        canvas.setHighlighted(ids);
        if (errors > 0) problemsTab.setStyle("-fx-font-weight: bold;");
        else problemsTab.setStyle("");
    }

    void shutdown() {
        if (stopped) return;
        stopped = true;
        if (uiTimer != null) {
            uiTimer.stop();
            uiTimer = null;
        }
        if (sim != null) sim.shutdown();
    }

    private static final class ProblemCell extends ListCell<Problem> {
        @Override
        protected void updateItem(Problem p, boolean empty) {
            super.updateItem(p, empty);
            if (empty || p == null) {
                setGraphic(null);
                setText(null);
                return;
            }
            Label kind = new Label(p.isError() ? "✖ Error" : "⚠ Warning");
            kind.getStyleClass().add(p.isError() ? "problem-error" : "problem-warning");
            kind.setMinWidth(80);
            Label message = new Label(p.message());
            message.setWrapText(true);
            Label hint = new Label(p.hint());
            hint.getStyleClass().add("muted");
            hint.setWrapText(true);
            boolean hasHint = p.hint() != null && !p.hint().isBlank();
            hint.setManaged(hasHint);
            hint.setVisible(hasHint);
            VBox text = new VBox(message, hint);
            text.setMinWidth(0);
            HBox.setHgrow(text, Priority.ALWAYS);
            HBox row = new HBox(8, kind, text);
            row.setPadding(new Insets(2));
            setGraphic(row);
            setText(null);
        }
    }
}
