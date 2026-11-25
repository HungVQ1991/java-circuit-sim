package circuitsim.app;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.Objects;

public final class CircuitSimApp extends Application {
    private MainController controller;

    @Override
    public void start(Stage stage) throws IOException {
        FXMLLoader loader = new FXMLLoader(Objects.requireNonNull(getClass().getResource("main.fxml")));
        Parent root = loader.load();
        controller = loader.getController();

        Scene scene = new Scene(root, 1280, 800);
        controller.attachScene(stage, scene);

        stage.setTitle("CircuitSim");
        stage.setScene(scene);
        stage.setOnCloseRequest(e -> controller.shutdown());
        stage.show();
    }

    @Override
    public void stop() {
        if (controller != null) controller.shutdown();
    }
}
