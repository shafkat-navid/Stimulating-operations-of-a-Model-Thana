package com.example.modelthana.shah.controller;

import javafx.fxml.FXML;
import com.example.modelthana.shah.model.*;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

import java.io.IOException;

public class ShahDashboardController {
    @FXML private VBox navigation;
    @FXML private VBox content;
    @FXML private Label activeRole;

    @FXML
    private void initialize() {
        String lastGroup = "";
        for (GoalModules.Module module : GoalModules.all()) {
            if (!module.group().equals(lastGroup)) {
                Label heading = new Label(module.group());
                heading.getStyleClass().add("nav-heading");
                navigation.getChildren().add(heading);
                lastGroup = module.group();
            }
            Button button = new Button(module.title());
            button.setMaxWidth(Double.MAX_VALUE);
            button.setOnAction(event -> show(module));
            navigation.getChildren().add(button);
        }
        show(GoalModules.all().getFirst());
    }

    private void show(GoalModules.Module module) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    ShahDashboardController.class.getResource("/com/example/modelthana/shah/goal-view.fxml"));
            loader.setController(module.controller().get());
            content.getChildren().clear();
            content.getChildren().add(loader.load());
            activeRole.setText(module.group() + "  /  " + module.title());
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to load goal screen: " + module.title(), exception);
        }
    }
}
