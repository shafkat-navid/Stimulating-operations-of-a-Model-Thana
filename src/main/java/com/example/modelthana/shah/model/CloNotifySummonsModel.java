package com.example.modelthana.shah.model;

import java.util.List;
import java.util.Map;

public final class CloNotifySummonsModel extends GoalModel {
    @Override public String title() { return "Notify officers and witnesses about summons"; }
    @Override public List<Field> fields() {
        return List.of(text("documentNo", "Summons document number"),
                choice("recipient", "Recipient", "IO", "Constable", "Witness"));
    }
    @Override protected String process(Map<String, String> values) {
        String documentNo = value(values, "documentNo");
        Map<String, String> document = data.records("Summons & Warrants").stream()
                .filter(record -> documentNo.equalsIgnoreCase(record.getOrDefault("Document No", "")))
                .findFirst().orElse(null);
        if (document == null) return "Summons record was not found.";
        String recipient = value(values, "recipient");
        if (!List.of("IO", "Constable", "Witness").contains(recipient))
            return "Recipient does not exist in records.";
        data.notify(recipient, "Summons " + documentNo + " for " + document.get("Person")
                + " (due " + document.get("Due Date") + ")", document.get("FIR"));
        return "Notification sent and saved in the notification log.";
    }
    @Override public List<String> records(Map<String, String> values) {
        return lines(data.records("Notifications"));
    }
}
