package com.example.modelthana.shah.model;

import java.util.List;
import java.util.Map;

public final class IoCaseEvidenceModel extends GoalModel {
    @Override public String title() { return "Send case evidence to custodian"; }
    @Override public String actionLabel() { return "Send to Custodian"; }
    @Override public List<Field> fields() {
        return List.of(text("fir", "FIR number"), text("description", "Evidence description"),
                choice("type", "Evidence type", "Physical", "Digital", "Document", "Biological", "Other"),
                text("location", "Where it was found"));
    }
    @Override protected String process(Map<String, String> values) {
        String fir = value(values, "fir");
        String error = requireCase(data, fir);
        if (error != null) return error;
        Map<String, String> request = Map.of("FIR", fir, "Description", value(values, "description"),
                "Type", value(values, "type"), "Found at", value(values, "location"),
                "Status", "Awaiting custodian");
        data.add("Evidence Requests", request);
        data.notify("Evidence Custodian", "New evidence submission request: " + value(values, "description"), fir);
        return "Evidence submission request created; Evidence Custodian notified.";
    }
    @Override public List<String> records(Map<String, String> values) {
        return lines(data.recordsForCase("Evidence Requests", value(values, "fir")));
    }
}
