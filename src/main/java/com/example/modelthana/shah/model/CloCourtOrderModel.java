package com.example.modelthana.shah.model;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class CloCourtOrderModel extends GoalModel {
    @Override public String title() { return "Record bail or court order"; }
    @Override public List<Field> fields() {
        return List.of(text("fir", "Case reference (FIR)"),
                choice("type", "Order type", "Bail", "Remand", "Dismissal", "Other"),
                date("date", "Order date"), note("details", "Order details"));
    }
    @Override protected String process(Map<String, String> values) {
        String fir = value(values, "fir");
        if (data.findCase(fir) == null) return "The case reference does not exist.";
        LocalDate orderDate = LocalDate.parse(value(values, "date"));
        if (orderDate.isAfter(LocalDate.now())) return "Order date cannot be in the future.";
        String type = value(values, "type");
        data.add("Court Orders", Map.of("FIR", fir, "Type", type, "Date", orderDate.toString(),
                "Details", value(values, "details")));
        if ("Bail".equals(type)) {
            data.updateStatus(fir, "Bail Granted");
            data.notify("Lockup Custodian", "Release order recorded for " + fir, fir);
            return "Bail order saved; case status updated and Lockup Custodian notified.";
        }
        data.updateStatus(fir, "Remand".equals(type) ? "Under Remand"
                : "Dismissal".equals(type) ? "Disposed" : "Court Order Recorded");
        return "Court order saved and case status updated.";
    }
    @Override public List<String> records(Map<String, String> values) {
        return lines(data.recordsForCase("Court Orders", value(values, "fir")));
    }
}
