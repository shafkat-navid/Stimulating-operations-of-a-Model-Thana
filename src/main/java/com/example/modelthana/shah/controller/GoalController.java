package com.example.modelthana.shah.controller;

import com.example.modelthana.shah.model.GoalModel;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

public abstract class GoalController {
    @FXML private Label titleLabel;
    @FXML private GridPane fieldsGrid;
    @FXML private Label messageLabel;
    @FXML private Label detailsLabel;
    @FXML private ListView<String> recordsList;
    @FXML private Button actionButton;
    private final GoalModel model;
    private final Map<String, javafx.scene.control.Control> controls = new LinkedHashMap<>();

    protected GoalController(GoalModel model) {
        this.model = model;
    }

    @FXML
    private void initialize() {
        titleLabel.setText(model.title());
        actionButton.setText(model.actionLabel());
        int row = 0;
        for (GoalModel.Field field : model.fields()) {
            javafx.scene.control.Control control = createControl(field);
            controls.put(field.key(), control);
            if (control instanceof ComboBox<?> combo) {
                combo.valueProperty().addListener((observable, oldValue, newValue) -> refreshRecords());
            }
            Label label = new Label(field.label() + (field.required() ? " *" : ""));
            fieldsGrid.add(label, 0, row);
            fieldsGrid.add(control, 1, row++);
        }
        recordsList.getSelectionModel().selectedItemProperty().addListener((observable, oldValue, newValue) ->
                detailsLabel.setText(newValue == null ? "" : newValue));
        refreshRecords();
    }

    private javafx.scene.control.Control createControl(GoalModel.Field field) {
        return switch (field.type()) {
            case DATE -> {
                DatePicker picker = new DatePicker();
                picker.setMaxWidth(Double.MAX_VALUE);
                yield picker;
            }
            case CHOICE -> {
                ComboBox<String> combo = new ComboBox<>();
                combo.getItems().setAll(field.choices());
                combo.setMaxWidth(Double.MAX_VALUE);
                if (!field.choices().isEmpty()) combo.getSelectionModel().selectFirst();
                yield combo;
            }
            case MULTILINE -> {
                TextArea area = new TextArea();
                area.setPrefRowCount(3);
                area.setWrapText(true);
                yield area;
            }
            case PASSWORD -> new PasswordField();
            case NUMBER -> {
                TextField input = new TextField();
                input.textProperty().addListener((observable, oldValue, newValue) -> {
                    if (!newValue.matches("\\d*")) input.setText(newValue.replaceAll("\\D", ""));
                });
                yield input;
            }
            case TEXT -> new TextField();
        };
    }

    @FXML
    private void onAction() {
        Map<String, String> values = values();
        String message = model.submit(values);
        messageLabel.setText(message);
        refreshRecords();
    }

    @FXML
    private void onRefresh() {
        refreshRecords();
        messageLabel.setText("Records refreshed.");
    }

    private Map<String, String> values() {
        Map<String, String> values = new LinkedHashMap<>();
        controls.forEach((key, control) -> {
            String value;
            if (control instanceof DatePicker picker) {
                LocalDate date = picker.getValue();
                value = date == null ? "" : date.toString();
            } else if (control instanceof ComboBox<?> combo) {
                Object selected = combo.getValue();
                value = selected == null ? "" : selected.toString();
            } else if (control instanceof TextArea area) {
                value = area.getText();
            } else if (control instanceof TextField field) {
                value = field.getText();
            } else {
                value = "";
            }
            values.put(key, value);
        });
        return values;
    }

    private void refreshRecords() {
        recordsList.getItems().setAll(model.records(values()));
        if (!recordsList.getItems().isEmpty()) recordsList.getSelectionModel().selectFirst();
    }
}
