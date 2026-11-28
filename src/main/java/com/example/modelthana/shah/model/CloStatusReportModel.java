package com.example.modelthana.shah.model;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

public final class CloStatusReportModel extends GoalModel {
    private static final List<String> MONTHS = IntStream.rangeClosed(1, 12)
            .mapToObj(month -> String.format("%02d", month)).toList();

    @Override public String title() { return "Generate court case status report"; }
    @Override public String actionLabel() { return "Generate report"; }
    @Override public List<Field> fields() {
        return List.of(choice("month", "Month", MONTHS.toArray(String[]::new)),
                number("year", "Year"));
    }
    @Override protected String process(Map<String, String> values) {
        try {
            YearMonth.of(Integer.parseInt(value(values, "year")), Integer.parseInt(value(values, "month")));
        } catch (RuntimeException exception) {
            return "Select a valid month and year.";
        }
        return "Court status report generated.";
    }
    @Override public List<String> records(Map<String, String> values) {
        String year = value(values, "year");
        String month = value(values, "month");
        if (year.isBlank() || month.isBlank()) return List.of("Select a month and year, then generate the report.");
        YearMonth selectedMonth;
        try {
            selectedMonth = YearMonth.of(Integer.parseInt(year), Integer.parseInt(month));
        } catch (RuntimeException exception) {
            return List.of("Select a valid month and year.");
        }
        List<String> statuses = List.of("Submitted to Court", "Under Trial", "Bail Granted", "Disposed");
        return statuses.stream().map(status -> {
            long count = data.countByStatus(status, selectedMonth);
            return status + ": " + count + "  " + "|".repeat((int) Math.min(count, 20));
        }).toList();
    }
}
