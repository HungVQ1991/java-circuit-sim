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
