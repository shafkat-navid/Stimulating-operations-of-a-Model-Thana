package com.example.modelthana.shah.model;

import java.util.List;
import java.util.Map;

public final class IoForensicRequestModel extends GoalModel {
    @Override public String title() { return "Request forensic analysis"; }
    @Override public List<Field> fields() {
        return List.of(text("fir", "FIR number"), text("evidenceId", "Evidence item ID"),
                choice("analysis", "Analysis type", "Fingerprint", "DNA", "Digital", "Ballistics"));
    }
    @Override protected String process(Map<String, String> values) {
        String fir = value(values, "fir");
        String error = requireCase(data, fir);
        if (error != null) return error;
        String evidenceId = value(values, "evidenceId");
        if (!data.hasEvidenceInCustody(fir, evidenceId))
            return "Evidence item must be registered and in custody for the selected case.";
        data.add("Forensic Requests", Map.of("FIR", fir, "Evidence ID", evidenceId,
                "Analysis", value(values, "analysis"), "Status", "Submitted"));
        return "Forensic analysis request saved.";
    }
    @Override public List<String> records(Map<String, String> values) {
        return lines(data.recordsForCase("Forensic Requests", value(values, "fir")));
    }
}
