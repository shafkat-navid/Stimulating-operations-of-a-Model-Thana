package com.example.modelthana.shah.model;

import java.util.List;
import java.util.Map;

public final class IoAssignedCasesModel extends GoalModel {
    @Override public String title() { return "Assigned cases"; }
    @Override public String actionLabel() { return "Show selected case"; }
    @Override public List<Field> fields() {
        return List.of(choice("status", "Status filter", "All", "Under Investigation", "Pending Court", "Closed"),
                choice("fir", "Select FIR", "FIR-2026-001", "FIR-2026-002", "FIR-2025-041"));
    }

    @Override
    public List<String> records(Map<String, String> values) {
        String filter = value(values, "status");
        return data.assignedCases().stream()
                .filter(item -> filter.isEmpty() || "All".equals(filter) || filter.equals(item.status()))
                .map(item -> "FIR: " + item.fir() + "  |  Type: " + item.type() + "  |  Registered: "
                        + item.registered() + "  |  Status: " + item.status() + "  |  Complainant: "
                        + item.complainant() + "  |  Accused: " + item.accused()
                        + "  |  Evidence: " + data.recordsForCase("Evidence", item.fir()).size()
                        + "  |  Diary entries: " + data.recordsForCase("Case Diary", item.fir()).size())
                .toList();
    }

    @Override
    protected String process(Map<String, String> values) {
        String fir = value(values, "fir");
        ThanaDataStore.CaseFile item = data.findCase(fir);
        if (item == null) return "The selected case is not assigned to this IO.";
        return "Case details loaded: " + item.fir() + " — " + item.type() + "; complainant "
                + item.complainant() + "; accused " + item.accused() + "; "
                + data.recordsForCase("Evidence", fir).size() + " evidence item(s); "
                + data.recordsForCase("Case Diary", fir).size() + " diary entry/entries.";
    }
}
