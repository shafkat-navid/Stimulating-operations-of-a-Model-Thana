module com.example.modelthana {
    requires javafx.controls;
    requires javafx.fxml;


    opens com.example.modelthana to javafx.fxml;
    opens com.example.modelthana.shah.controller to javafx.fxml;
    exports com.example.modelthana;
    exports com.example.modelthana.shah.controller;
    exports com.example.modelthana.shah.model;
}