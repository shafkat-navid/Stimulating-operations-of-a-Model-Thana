package com.example.modelthana.shah.model;

import java.util.List;
import java.util.Map;

public final class IoChargeSheetModel extends GoalModel {
    @Override public String title() { return "Prepare charge sheet / final report"; }
    @Override public List<Field> fields() {
        return List.of(text("fir", "FIR number"), text("charges", "Charges"),
                text("sections", "Sections of law"), note("remarks", "Final remarks"));
    }
    @Override protected String process(Map<String, String> values) {
        String fir = value(values, "fir");
        String error = requireCase(data, fir);
        if (error != null) return error;
        if (!data.hasRecords("Statements", fir) || !data.hasRecords("Case Diary", fir))
            return "At least one statement and one case diary entry are required.";
        data.add("Charge Sheets", Map.of("FIR", fir, "Charges", value(values, "charges"),
                "Sections of law", value(values, "sections"), "Final remarks", value(values, "remarks")));
        data.updateStatus(fir, "Pending Court");
        return "Charge sheet saved; case status changed to Pending Court.";
    }
    @Override public List<String> records(Map<String, String> values) {
        return lines(data.recordsForCase("Charge Sheets", value(values, "fir")));
    }
}
