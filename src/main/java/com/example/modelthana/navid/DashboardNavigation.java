package com.example.modelthana.navid;

import javafx.event.ActionEvent;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

public final class DashboardNavigation {
    private DashboardNavigation() {
    }

    public static void showMainDashboard(ActionEvent event) throws IOException {
        FXMLLoader loader = new FXMLLoader(DashboardNavigation.class.getResource("MainMenu.fxml"));
        Scene scene = new Scene(loader.load(), 1050, 720);

        Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        stage.setTitle("Model Thana");
        stage.setScene(scene);
    }
}
