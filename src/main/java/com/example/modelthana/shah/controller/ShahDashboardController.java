package com.example.modelthana.shah.controller;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.util.List;

public abstract class ShahDashboardController {
    @FXML protected ComboBox<String> workflowSelector;
    @FXML protected VBox content;
    @FXML protected Label roleTitle;
    @FXML protected Label messageLabel;

    private String roleGroup;
    private List<GoalModules.Module> modules;

    protected final void initializeDashboard(String group) {
        roleGroup = group;
        roleTitle.setText(group);
        modules = GoalModules.all().stream()
                .filter(module -> module.group().equals(group))
                .toList();
        workflowSelector.getItems().setAll(modules.stream().map(GoalModules.Module::title).toList());
        if (!modules.isEmpty()) workflowSelector.getSelectionModel().selectFirst();
        showSelectedWorkflow();
    }

    @FXML
    protected final void selectWorkflow() {
        showSelectedWorkflow();
    }

    @FXML
    protected final void backToMainMenu(ActionEvent event) throws IOException {
        com.example.modelthana.navid.DashboardNavigation.showMainDashboard(event);
    }

    private void showSelectedWorkflow() {
        if (modules == null || workflowSelector.getValue() == null) return;
        modules.stream()
                .filter(module -> module.title().equals(workflowSelector.getValue()))
                .findFirst()
                .ifPresent(this::show);
    }

    private void show(GoalModules.Module module) {
        try {
            String roleFolder = roleGroup.equals("Investigation Officer") ? "io" : "clo";
            String resource = "/com/example/modelthana/shah/" + roleFolder + "/goal-view.fxml";
            FXMLLoader loader = new FXMLLoader(ShahDashboardController.class.getResource(resource));
            loader.setController(module.controller().get());
            content.getChildren().clear();
            content.getChildren().add(loader.load());
            messageLabel.setText("");
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to load goal screen: " + module.title(), exception);
        }
    }
}
