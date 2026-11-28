package com.example.modelthana.shah.model;

import java.util.List;
import java.util.Map;

public final class IoWarrantRequestModel extends GoalModel {
    @Override public String title() { return "Request arrest warrant or remand"; }
    @Override public List<Field> fields() {
        return List.of(text("fir", "FIR number"), text("person", "Accused / person"),
                choice("type", "Request type", "Arrest Warrant", "Remand"),
                date("date", "Request date"), note("reason", "Reason and supporting details"));
    }
    @Override protected String process(Map<String, String> values) {
        String fir = value(values, "fir");
        String error = requireCase(data, fir);
        if (error != null) return error;
        if (!"Under Investigation".equals(data.findCase(fir).status()))
            return "A warrant or remand can only be requested for a case Under Investigation.";
        if (java.time.LocalDate.parse(value(values, "date")).isAfter(java.time.LocalDate.now()))
            return "Request date cannot be in the future.";
        data.add("Warrant / Remand Requests", Map.of("FIR", fir, "Person", value(values, "person"),
                "Type", value(values, "type"), "Date", value(values, "date"),
                "Reason", value(values, "reason"), "Status", "Requested"));
        data.notify("Court Liaison Officer", value(values, "type") + " request received for " + fir, fir);
        return "Request stored; Court Liaison Officer notified.";
    }
    @Override public List<String> records(Map<String, String> values) {
        return lines(data.recordsForCase("Warrant / Remand Requests", value(values, "fir")));
    }
}
