package com.example.modelthana.shah.model;

import java.util.List;
import java.util.Map;

public final class IoRecordStatementModel extends GoalModel {
    @Override public String title() { return "Record witness, suspect or victim statement"; }
    @Override public List<Field> fields() {
        return List.of(text("fir", "FIR number"), text("person", "Person name"),
                choice("role", "Role", "Witness", "Suspect", "Victim"),
                text("contact", "Contact"), date("date", "Statement date"), note("statement", "Statement text"));
    }
    @Override protected String process(Map<String, String> values) {
        String fir = value(values, "fir");
        String error = requireCase(data, fir);
        if (error != null) return error;
        if (java.time.LocalDate.parse(value(values, "date")).isAfter(java.time.LocalDate.now()))
            return "Statement date cannot be in the future.";
        data.add("Statements", Map.of("FIR", fir, "Person", value(values, "person"),
                "Role", value(values, "role"), "Contact", value(values, "contact"),
                "Date", value(values, "date"), "Statement", value(values, "statement")));
        return "Statement saved under " + fir + ".";
    }
    @Override public List<String> records(Map<String, String> values) {
        String fir = value(values, "fir");
        return fir.isBlank() ? lines(data.records("Statements")) : lines(data.recordsForCase("Statements", fir));
    }
}
