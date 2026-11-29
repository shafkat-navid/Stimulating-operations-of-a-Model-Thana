package com.example.modelthana.navid.controller;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;

public class LoginController {
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label messageLabel;

    @FXML
    private void signIn(ActionEvent event) throws IOException {
        if (usernameField.getText().isBlank() || passwordField.getText().isBlank()) {
            messageLabel.setText("Enter a username and password to continue.");
            return;
        }

        URL location = getClass().getResource("/com/example/modelthana/navid/MainMenu.fxml");
        if (location == null) {
            throw new IOException("Dashboard chooser not found: /com/example/modelthana/navid/MainMenu.fxml");
        }

        FXMLLoader loader = new FXMLLoader(location);
        Scene scene = new Scene(loader.load(), 1050, 720);
        Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        stage.setTitle("Model Thana - Choose Dashboard");
        stage.setScene(scene);
    }
}
