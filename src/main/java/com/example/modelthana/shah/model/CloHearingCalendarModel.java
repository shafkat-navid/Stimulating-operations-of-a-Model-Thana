package com.example.modelthana.shah.model;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class CloHearingCalendarModel extends GoalModel {
    @Override public String title() { return "Track court hearing dates"; }
    @Override public String actionLabel() { return "Show hearings in range"; }
    @Override public List<Field> fields() {
        return List.of(date("from", "Date range start"), date("to", "Date range end"));
    }
    @Override protected String process(Map<String, String> values) {
        LocalDate from = LocalDate.parse(value(values, "from"));
        LocalDate to = LocalDate.parse(value(values, "to"));
        if (to.isBefore(from)) return "End date must be on or after the start date.";
        return "Hearing range applied.";
    }
    @Override public List<String> records(Map<String, String> values) {
        String fromValue = value(values, "from");
        String toValue = value(values, "to");
        LocalDate from = fromValue.isBlank() ? LocalDate.now().minusYears(1) : LocalDate.parse(fromValue);
        LocalDate to = toValue.isBlank() ? LocalDate.now().plusYears(1) : LocalDate.parse(toValue);
        if (to.isBefore(from)) return List.of("Invalid range: end date precedes start date.");
        LocalDate soon = LocalDate.now().plusDays(3);
        return data.records("Hearings").stream().filter(record -> {
            LocalDate date = LocalDate.parse(record.get("Date"));
            return !date.isBefore(from) && !date.isAfter(to);
        }).map(record -> {
            LocalDate date = LocalDate.parse(record.get("Date"));
            return record.get("FIR") + "  |  " + record.get("Court") + "  |  " + date
                    + "  |  " + record.getOrDefault("Status", "Scheduled")
                    + (date.isBefore(LocalDate.now()) || date.isAfter(soon) ? "" : "  |  UPCOMING (within 3 days)");
        }).toList();
    }
}
