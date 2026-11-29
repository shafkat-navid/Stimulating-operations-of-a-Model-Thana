package com.example.modelthana.navid;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.net.URL;
import java.util.Objects;

public class ModelThanaApplication extends Application {
    @Override
    public void start(Stage stage) throws Exception {
        URL login = Objects.requireNonNull(
                ModelThanaApplication.class.getResource("Login.fxml"),
                "Login FXML not found at /com/example/modelthana/navid/Login.fxml");
        FXMLLoader loader = new FXMLLoader(login);
        Scene scene = new Scene(loader.load(), 1050, 720);
        stage.setTitle("Model Thana - Sign In");
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
