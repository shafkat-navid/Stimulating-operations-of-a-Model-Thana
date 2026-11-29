package com.example.modelthana.navid.model;

import javafx.collections.ObservableList;

public final class DashboardStore {
    private DashboardStore() {}

    public static String nextId(ObservableList<RecordRow> rows, String prefix) {
        int next = rows.stream()
                .map(RecordRow::getId)
                .filter(id -> id.startsWith(prefix + "-"))
                .map(id -> id.substring(prefix.length() + 1))
                .mapToInt(value -> {
                    try {
                        return Integer.parseInt(value);
                    } catch (NumberFormatException exception) {
                        return 0;
                    }
                })
                .max()
                .orElse(0) + 1;
        return String.format("%04d", next);
    }
}
