package com.example.modelthana;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

public class HelloApplication extends Application {
    @Override
    public void start(Stage stage) throws IOException {
        FXMLLoader fxmlLoader = new FXMLLoader(
                HelloApplication.class.getResource("shah/dashboard.fxml"));
        Scene scene = new Scene(fxmlLoader.load(), 1180, 780);
        stage.setTitle("Model Thana - IO & Court Liaison");
        stage.setScene(scene);
        stage.show();
    }
}
