package com.example.modelthana.shah.model;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class IoScheduleInterviewModel extends GoalModel {
    @Override public String title() { return "Schedule an interview"; }
    @Override public List<Field> fields() {
        return List.of(text("fir", "FIR number"), text("person", "Person name"),
                date("date", "Interview date"), text("time", "Time (HH:mm)"), text("venue", "Venue"));
    }
    @Override protected String process(Map<String, String> values) {
        String fir = value(values, "fir");
        String error = requireCase(data, fir);
        if (error != null) return error;
        LocalDate date = LocalDate.parse(value(values, "date"));
        if (date.isBefore(LocalDate.now())) return "Interview date cannot be in the past.";
        String time = value(values, "time");
        try {
            java.time.LocalTime.parse(time);
        } catch (RuntimeException exception) {
            return "Enter interview time in 24-hour HH:mm format.";
        }
        boolean clash = data.records("Interviews").stream().anyMatch(record ->
                date.toString().equals(record.get("Date")) && time.equals(record.get("Time")));
        if (clash) return "This time already has an interview scheduled for the IO.";
        data.add("Interviews", Map.of("FIR", fir, "Person", value(values, "person"),
                "Date", date.toString(), "Time", time, "Venue", value(values, "venue")));
        return "Interview scheduled.";
    }
    @Override public List<String> records(Map<String, String> values) {
        return lines(data.recordsForCase("Interviews", value(values, "fir")));
    }
}
