package circuitsim.app;

import circuitsim.core.model.Component;
import circuitsim.core.netlist.CompiledCircuit;
import circuitsim.core.netlist.Snapshot;
import circuitsim.core.parts.PartDef;
import circuitsim.core.parts.Parts;
import circuitsim.core.parts.PinDef;
import circuitsim.core.parts.PropertyDef;
import circuitsim.core.parts.Values;
import circuitsim.engine.digital.Logic;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public final class PropertiesPane {
    @FXML
    private VBox container;
    private Document doc;
    private SimulationController sim;
    private final List<Runnable> readingUpdaters = new ArrayList<>();
    private final List<Runnable> valueRefreshers = new ArrayList<>();

    void init(Document doc, SimulationController sim) {
        this.doc = doc;
        this.sim = sim;
        rebuild();
    }

    void rebuild() {
        container.getChildren().clear();
        readingUpdaters.clear();
        valueRefreshers.clear();
        Component c = doc.singleSelectedPart();
        if (c != null) {
            showComponent(c);
        } else if (doc.hasSelection()) {
            Label t = title("Selection");
            int n = doc.selectedParts().size(), w = doc.selectedWires().size();
            container.getChildren().addAll(t, new Label(n + " part(s) and " + w + " wire(s) selected."),
                    muted("Delete removes them; R rotates parts; arrow keys or dragging move them."));
        } else {
            container.getChildren().addAll(title("Properties"),
                    muted("Select a part to edit its values. Values accept suffixes: 4.7k, 10u, 2M."));
        }
    }

    private static Label title(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("pane-title");
        l.setWrapText(true);
        return l;
    }

    private static Label muted(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("muted");
        l.setWrapText(true);
        return l;
    }

    private static Label error() {
        Label l = new Label();
        l.getStyleClass().add("error-text");
        l.setWrapText(true);
        l.setManaged(false);
        l.setVisible(false);
        return l;
    }

    private static void showError(Label l, Node field, String message) {
        boolean show = message != null;
        l.setText(message);
        l.setManaged(show);
        l.setVisible(show);
        if (show) {
            if (!field.getStyleClass().contains("invalid")) field.getStyleClass().add("invalid");
        } else {
            field.getStyleClass().remove("invalid");
        }
    }

    private void showComponent(Component c) {
        PartDef def = Parts.get(c.type());
        container.getChildren().add(title(c.id() + " — " + def.name()));
        GridPane grid = new GridPane();
        grid.setHgap(6);
        grid.setVgap(4);
        int row = 0;
        for (PropertyDef p : def.properties()) {
            String value = c.properties().getOrDefault(p.key(), p.defaultValue());
            Label label = new Label(p.label());
            Label err = error();
            Node editor;
            switch (p.kind()) {
                case BOOLEAN -> {
                    CheckBox box = new CheckBox();
                    box.setSelected(Boolean.parseBoolean(value));
                    box.setOnAction(e -> commit(c, p.key(), Boolean.toString(box.isSelected())));
                    valueRefreshers.add(() -> box.setSelected(Boolean.parseBoolean(currentProp(c, p, value))));
                    editor = box;
                }
                case CHOICE -> {
                    ComboBox<String> combo = new ComboBox<>();
                    combo.getItems().setAll(p.choices());
