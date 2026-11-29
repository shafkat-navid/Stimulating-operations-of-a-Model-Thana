package com.example.modelthana.jobayar;

import com.example.modelthana.navid.DashboardNavigation;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import java.io.IOException;
import java.util.List;

public final class JobayarDashboardController {
    @FXML private VBox navigation;
    @FXML private VBox content;
    @FXML private Label activeRole;
    private final String role;
    private final List<JobayarModules.Module> modules;

    public JobayarDashboardController(String role) {
        this.role = role;
        this.modules = JobayarModules.forRole(role);
    }

    @FXML private void initialize() {
        for (JobayarModules.Module module : modules) {
            Button button = new Button(module.title());
            button.setMaxWidth(Double.MAX_VALUE);
            button.setOnAction(event -> show(module));
            navigation.getChildren().add(button);
        }
        show(modules.getFirst());
    }

    private void show(JobayarModules.Module module) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(
                    "/com/example/modelthana/jobayar/goal-view.fxml"));
            loader.setController(module.controller().get());
            content.getChildren().clear();
            content.getChildren().add(loader.load());
            activeRole.setText(role + "  /  " + module.title());
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to load goal screen: " + module.title(), exception);
        }
    }

    @FXML
    private void logout(ActionEvent event) {
        try {
            DashboardNavigation.showMainDashboard(event);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to return to the sign-in screen.", exception);
        }
    }
}