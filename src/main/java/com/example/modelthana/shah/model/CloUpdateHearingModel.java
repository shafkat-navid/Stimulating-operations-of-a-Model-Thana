package com.example.modelthana.shah.model;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class CloUpdateHearingModel extends GoalModel {
    @Override public String title() { return "Add or update a hearing date"; }
    @Override public List<Field> fields() {
        return List.of(text("fir", "Case reference (FIR)"), date("date", "Next hearing date"),
                note("remarks", "Court remarks"));
    }
    @Override protected String process(Map<String, String> values) {
        String fir = value(values, "fir");
        ThanaDataStore.CaseFile item = data.findCase(fir);
        if (item == null) return "The case reference does not exist.";
        LocalDate hearingDate = LocalDate.parse(value(values, "date"));
        if (hearingDate.isBefore(LocalDate.now())) return "Hearing date cannot be in the past.";
        data.updateNextHearing(fir, Map.of("FIR", fir, "Court", "District Court",
                "Date", hearingDate.toString(), "Status", "Scheduled", "Remarks", value(values, "remarks")));
        data.notify("Assigned IO", "Hearing scheduled for " + hearingDate, fir);
        return "Hearing date saved; assigned IO notified.";
    }
    @Override public List<String> records(Map<String, String> values) {
        return lines(data.recordsForCase("Hearings", value(values, "fir")));
    }
}
