package com.example.modelthana.shah.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public abstract class GoalModel {
    public enum InputType { TEXT, PASSWORD, MULTILINE, DATE, CHOICE, NUMBER }

    public record Field(String key, String label, InputType type, boolean required,
                        List<String> choices) {
        public Field {
            choices = choices == null ? List.of() : List.copyOf(choices);
        }
    }

    protected final ThanaDataStore data = ThanaDataStore.getInstance();

    public abstract String title();
    public abstract List<Field> fields();
    protected abstract String process(Map<String, String> values);

    public String actionLabel() {
        return "Save";
    }

    public List<String> records(Map<String, String> values) {
        return List.of("No records to display.");
    }

    public Map<String, Number> chartData(Map<String, String> values) {
        return Map.of();
    }

    public String submit(Map<String, String> values) {
        for (Field field : fields()) {
            String value = values.getOrDefault(field.key(), "").trim();
            if (field.required() && value.isEmpty()) {
                return field.label() + " is required.";
            }
            if (!value.isEmpty() && field.type() == InputType.DATE) {
                try {
                    LocalDate.parse(value);
                } catch (RuntimeException exception) {
                    return "Enter a valid date for " + field.label() + ".";
                }
            }
        }
        return process(values);
    }

    protected static Field text(String key, String label) {
        return field(key, label, InputType.TEXT, true);
    }

    protected static Field optionalText(String key, String label) {
        return field(key, label, InputType.TEXT, false);
    }

    protected static Field password(String key, String label) {
        return field(key, label, InputType.PASSWORD, true);
    }

    protected static Field note(String key, String label) {
        return field(key, label, InputType.MULTILINE, true);
    }

    protected static Field date(String key, String label) {
        return field(key, label, InputType.DATE, true);
    }

    protected static Field optionalDate(String key, String label) {
        return field(key, label, InputType.DATE, false);
    }

    protected static Field number(String key, String label) {
        return field(key, label, InputType.NUMBER, true);
    }

    protected static Field choice(String key, String label, String... choices) {
        return new Field(key, label, InputType.CHOICE, true, List.of(choices));
    }

    private static Field field(String key, String label, InputType type, boolean required) {
        return new Field(key, label, type, required, List.of());
    }

    protected static String value(Map<String, String> values, String key) {
        return values.getOrDefault(key, "").trim();
    }

    protected static String requireCase(ThanaDataStore store, String fir) {
        return store.findCase(fir) == null ? "The FIR does not exist or is not assigned to this IO." : null;
    }

    protected static List<String> lines(List<Map<String, String>> records) {
        if (records.isEmpty()) return List.of("No records yet.");
        List<String> result = new ArrayList<>();
        for (Map<String, String> record : records) {
            result.add(record.entrySet().stream()
                    .map(entry -> entry.getKey() + ": " + entry.getValue())
                    .reduce((left, right) -> left + "  |  " + right).orElse(""));
        }
        return result;
    }
}
