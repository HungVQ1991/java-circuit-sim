package circuitsim.app;

import circuitsim.core.parts.PartDef;
import circuitsim.core.parts.Parts;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Tooltip;
import javafx.scene.control.TreeCell;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public final class PalettePane {
    private record Folder(String category, int count) {}

    private final TreeItem<Object> root = new TreeItem<>();
    @FXML
    private TreeView<Object> tree;
    private Consumer<String> onPick = id -> {};

    @FXML
    private void initialize() {
        tree.setRoot(root);
        tree.setShowRoot(false);
        tree.setCellFactory(v -> new PartCell());
        tree.setOnKeyPressed(e -> {
            TreeItem<Object> item = tree.getSelectionModel().getSelectedItem();
            if (e.getCode() != KeyCode.ENTER || item == null) return;
            if (item.getValue() instanceof PartDef d) onPick.accept(d.id());
            else item.setExpanded(!item.isExpanded());
            e.consume();
        });

        Map<String, List<PartDef>> groups = new LinkedHashMap<>();
        for (PartDef d : Parts.all()) groups.computeIfAbsent(d.category(), k -> new ArrayList<>()).add(d);
        for (Map.Entry<String, List<PartDef>> g : groups.entrySet()) {
            TreeItem<Object> folder = new TreeItem<>(new Folder(g.getKey(), g.getValue().size()));
            for (PartDef d : g.getValue()) folder.getChildren().add(new TreeItem<>(d));
            folder.setExpanded(true);
            root.getChildren().add(folder);
        }
    }

    void setOnPick(Consumer<String> onPick) {
        this.onPick = onPick != null ? onPick : id -> {};
    }

    private static boolean isInside(Node node, Node container) {
        for (Node n = node; n != null; n = n.getParent()) if (n == container) return true;
        return false;
    }

    private final class PartCell extends TreeCell<Object> {
        PartCell() {
            setOnMouseClicked(e -> {
                if (isEmpty() || e.getButton() != MouseButton.PRIMARY || !e.isStillSincePress()) return;
                if (getItem() instanceof PartDef d) {
                    onPick.accept(d.id());
                } else if (getTreeItem() != null && !isInside(e.getPickResult().getIntersectedNode(), getDisclosureNode())) {
                    getTreeItem().setExpanded(!getTreeItem().isExpanded());
                }
            });
        }

        @Override
        protected void updateItem(Object item, boolean empty) {
            super.updateItem(item, empty);
            setGraphic(null);
            setTooltip(null);
            getStyleClass().remove("palette-folder");
            if (empty || item == null) {
                setText(null);
            } else if (item instanceof Folder f) {
                setText(f.category() + " (" + f.count() + ")");
                getStyleClass().add("palette-folder");
            } else {
                PartDef d = (PartDef) item;
                setText(d.name());
                setTooltip(new Tooltip(d.name() + " — click, then click on the schematic."));
            }
        }
    }
}
