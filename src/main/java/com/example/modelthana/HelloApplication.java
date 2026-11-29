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
        URL login = Objects.requireNonNull(
                HelloApplication.class.getResource("/com/example/modelthana/navid/Login.fxml"),
                "Login FXML not found at /com/example/modelthana/navid/Login.fxml");
        FXMLLoader fxmlLoader = new FXMLLoader(login);
        Scene scene = new Scene(fxmlLoader.load(), 1050, 720);
        stage.setTitle("Model Thana - Sign In");
        stage.setScene(scene);
        stage.show();
    }
}
