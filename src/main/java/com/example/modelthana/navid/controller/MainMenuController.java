package com.example.modelthana.navid.controller;

import com.example.modelthana.jobayar.JobayarDashboardController;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;

public class MainMenuController {
    @FXML
    private void openUser3(ActionEvent event) throws IOException {
        openPage(event, "/com/example/modelthana/navid/User3Dashboard.fxml",
                "User 3 - Patrol Constable", 1050, 720);
    }

    @FXML
    private void openUser4(ActionEvent event) throws IOException {
        openPage(event, "/com/example/modelthana/navid/User4Dashboard.fxml",
                "User 4 - Traffic Sergeant", 1050, 720);
    }

    @FXML
    private void openIo(ActionEvent event) throws IOException {
        openPage(event, "/com/example/modelthana/shah/io/IoDashboard.fxml",
                "User 5 - Investigation Officer", 1100, 760);
    }

    @FXML
    private void openClo(ActionEvent event) throws IOException {
        openPage(event, "/com/example/modelthana/shah/clo/CloDashboard.fxml",
                "User 6 - Court Liaison Officer", 1100, 760);
    }

    @FXML
    private void openSystemAdministrator(ActionEvent event) throws IOException {
        openJobayarDashboard(event, "User 8 - System Administrator");
    }

    @FXML
    private void openCustodian(ActionEvent event) throws IOException {
        openJobayarDashboard(event, "User 7 - Evidence & Lockup Custodian");
    }

    private void openJobayarDashboard(ActionEvent event, String role) throws IOException {
        URL location = getClass().getResource("/com/example/modelthana/jobayar/dashboard.fxml");
        if (location == null) {
            throw new IOException("Dashboard resource not found: /com/example/modelthana/jobayar/dashboard.fxml");
        }

        FXMLLoader loader = new FXMLLoader(location);
        loader.setController(new JobayarDashboardController(role));
        Scene scene = new Scene(loader.load(), 1150, 800);
        Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        stage.setTitle(role);
        stage.setScene(scene);
    }

    private void openPage(ActionEvent event, String resource, String title, int width, int height)
            throws IOException {
        URL location = getClass().getResource(resource);
        if (location == null) {
            throw new IOException("Dashboard resource not found: " + resource);
        }

        FXMLLoader loader = new FXMLLoader(location);
        Scene scene = new Scene(loader.load(), width, height);
        Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        stage.setTitle(title);
        stage.setScene(scene);
    }
}
