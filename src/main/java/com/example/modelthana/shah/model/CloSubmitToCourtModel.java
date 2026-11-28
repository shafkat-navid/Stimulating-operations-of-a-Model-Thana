package com.example.modelthana.shah.model;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class CloSubmitToCourtModel extends GoalModel {
    @Override public String title() { return "Forward case documents and charge sheet to court"; }
    @Override public List<Field> fields() {
        return List.of(text("fir", "FIR number"), text("court", "Court name"),
                date("date", "Submission date"));
    }
    @Override protected String process(Map<String, String> values) {
        String fir = value(values, "fir");
        ThanaDataStore.CaseFile item = data.findCase(fir);
        if (item == null) return "The selected case does not exist.";
        if (!"Pending Court".equals(item.status())) return "Only cases with status Pending Court can be submitted.";
        if (!data.hasRecords("Charge Sheets", fir)) return "The case must have a complete charge sheet.";
        if (LocalDate.parse(value(values, "date")).isBefore(LocalDate.now()))
            return "Submission date cannot be in the past.";
        data.add("Court Submissions", Map.of("FIR", fir, "Court", value(values, "court"),
                "Date", value(values, "date"), "Status", "Submitted to Court"));
        data.updateStatus(fir, "Submitted to Court");
        return "Submission recorded; case status changed to Submitted to Court.";
    }
    @Override public List<String> records(Map<String, String> values) {
        return data.assignedCases().stream().filter(item -> "Pending Court".equals(item.status()))
                .map(item -> item.fir() + "  |  " + item.type() + "  |  " + item.status()).toList();
    }
}
