package com.example.modelthana.shah.model;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class CloSummonsWarrantsModel extends GoalModel {
    @Override public String title() { return "Record a court summons or warrant"; }
    @Override public List<Field> fields() {
        return List.of(text("documentNo", "Document number"),
                choice("type", "Document type", "Summons", "Warrant"), text("court", "Court name"),
                text("fir", "Case reference (FIR)"), text("person", "Person named"),
                date("issueDate", "Issue date"), date("dueDate", "Due date"));
    }
    @Override protected String process(Map<String, String> values) {
        String fir = value(values, "fir");
        if (data.findCase(fir) == null) return "The case reference does not exist.";
        String documentNo = value(values, "documentNo");
        if (data.exists("Summons & Warrants", "Document No", documentNo))
            return "This document number has already been recorded.";
        LocalDate issue = LocalDate.parse(value(values, "issueDate"));
        LocalDate due = LocalDate.parse(value(values, "dueDate"));
        if (due.isBefore(issue)) return "Due date cannot be before issue date.";
        data.add("Summons & Warrants", Map.of("Document No", documentNo, "Type", value(values, "type"),
                "Court", value(values, "court"), "FIR", fir, "Person", value(values, "person"),
                "Issue Date", issue.toString(), "Due Date", due.toString(), "Status", "Received"));
        return "Document recorded successfully.";
    }
    @Override public List<String> records(Map<String, String> values) {
        return lines(data.records("Summons & Warrants"));
    }
}
