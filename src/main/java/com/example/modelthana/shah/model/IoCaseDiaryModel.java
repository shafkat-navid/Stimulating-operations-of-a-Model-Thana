package com.example.modelthana.shah.model;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class IoCaseDiaryModel extends GoalModel {
    @Override public String title() { return "Update investigation progress (case diary)"; }
    @Override public List<Field> fields() {
        return List.of(text("fir", "FIR number"), date("date", "Diary date"), note("notes", "Progress notes"));
    }
    @Override protected String process(Map<String, String> values) {
        String fir = value(values, "fir");
        String error = requireCase(data, fir);
        if (error != null) return error;
        if (LocalDate.parse(value(values, "date")).isAfter(LocalDate.now()))
            return "Diary date cannot be in the future.";
        data.add("Case Diary", Map.of("FIR", fir, "Date", value(values, "date"),
                "Notes", value(values, "notes")));
        return "Diary entry added to " + fir + ".";
    }
    @Override public List<String> records(Map<String, String> values) {
        return lines(data.recordsForCase("Case Diary", value(values, "fir")));
    }
}
