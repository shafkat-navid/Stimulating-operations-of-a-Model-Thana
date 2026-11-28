package com.example.modelthana.shah.model;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class CloPrisonerTransferModel extends GoalModel {
    @Override public String title() { return "Arrange transfer of an accused to court"; }
    @Override public List<Field> fields() {
        return List.of(text("fir", "FIR / next-day hearing reference"),
                text("escort", "Escort constable"), text("transport", "Transport details"));
    }
    @Override protected String process(Map<String, String> values) {
        String fir = value(values, "fir");
        ThanaDataStore.CaseFile item = data.findCase(fir);
        if (item == null) return "The case does not exist.";
        if (!item.accusedInLockup()) return "The accused is not currently in lockup.";
        String tomorrow = LocalDate.now().plusDays(1).toString();
        boolean hearingTomorrow = data.recordsForCase("Hearings", fir).stream()
                .anyMatch(record -> tomorrow.equals(record.get("Date")));
        if (!hearingTomorrow) return "Select a case with a hearing scheduled for tomorrow.";
        data.add("Prisoner Transfers", Map.of("FIR", fir, "Accused", item.accused(),
                "Escort", value(values, "escort"), "Transport", value(values, "transport"),
                "Hearing", tomorrow));
        data.notify("Lockup Custodian", "Court transfer arranged for " + item.accused(), fir);
        return "Transfer saved; Lockup Custodian notified.";
    }
    @Override public List<String> records(Map<String, String> values) {
        return lines(data.recordsForCase("Prisoner Transfers", value(values, "fir")));
    }
}
