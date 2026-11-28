package com.example.modelthana;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;
import java.util.Objects;

public class HelloApplication extends Application {
    @Override
    public void start(Stage stage) throws IOException {
        URL dashboard = Objects.requireNonNull(
                HelloApplication.class.getResource("/com/example/modelthana/shah/dashboard.fxml"),
                "Dashboard FXML not found at /com/example/modelthana/shah/dashboard.fxml");
        FXMLLoader fxmlLoader = new FXMLLoader(dashboard);
        Scene scene = new Scene(fxmlLoader.load(), 1180, 780);
        stage.setTitle("Model Thana - IO & Court Liaison");
        stage.setScene(scene);
        stage.show();
    }
}
