package com.example.modelthana.navid.model;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class PatrolConstableModel {
    public static final String DUTY = "Assigned Duty";
    public static final String PATROL_LOG = "Patrol Log";
    public static final String DISPATCH = "Dispatch";
    public static final String INCIDENT = "Incident";
    public static final String ARREST = "Arrest";
    public static final String BACKUP = "Backup Request";
    public static final String ATTENDANCE = "Attendance";
    public static final String STOP_SEARCH = "Stop & Search";

    private static final ObservableList<RecordRow> RECORDS = FXCollections.observableArrayList();
    private static final List<RecordRow> DUTIES = List.of(
            new RecordRow(LocalDate.now().toString(), "Day", "Central Market", "Constable Karim",
                    LocalDate.now().toString(), "Pending", "Beat 1: Market Road; check in at the station."),
            new RecordRow(LocalDate.now().toString(), "Day", "North Gate", "Constable Rina",
                    LocalDate.now().toString(), "Pending", "Beat 2: North Gate to Riverside Park."));
    private static final List<Map<String, String>> DISPATCHES = List.of(
            Map.of("id", "DSP-001", "location", "Central Market", "description", "Noise complaint"));
    private static final List<String> ZONES = List.of("Central Market", "North Gate", "Riverside Park");
    private final List<String> acknowledgedDutyKeys = new ArrayList<>();
    private final List<String> acceptedDispatchIds = new ArrayList<>();

    public ObservableList<RecordRow> getRecords() {
        return RECORDS;
    }

    public List<String> getAssignedZones(LocalDate date) {
        return date == null || date.isAfter(LocalDate.now().plusDays(30)) ? List.of() : ZONES;
    }

    public List<RecordRow> getDutyRows(LocalDate date) {
        if (date == null || !date.equals(LocalDate.now())) return List.of();
        return DUTIES.stream().map(row -> new RecordRow(row.getId(), row.getOperation(),
                row.getSubject(), row.getLocation(), row.getDate(),
                acknowledgedDutyKeys.contains(dutyKey(row)) ? "Acknowledged" : "Pending",
                row.getDetails())).toList();
    }

    public String getRouteDetails(RecordRow duty) {
        return duty.getDetails();
    }

    public List<String> getPendingDispatchIds() {
        return DISPATCHES.stream().map(dispatch -> dispatch.get("id"))
                .filter(Objects::nonNull)
                .filter(id -> !acceptedDispatchIds.contains(id))
                .toList();
    }

    public String getNextPatrolLogId() {
        return "PL-" + DashboardStore.nextId(RECORDS, "PL");
    }

    public String submit(String operation, Map<String, String> form) throws IOException {
        requireFields(form);
        LocalDate date = LocalDate.parse(form.getOrDefault("date", LocalDate.now().toString()));
        if (date.isAfter(LocalDate.now())) throw new IllegalArgumentException("Date cannot be in the future.");
        String id = operation.equals(PATROL_LOG) ? getNextPatrolLogId()
                : "PC-" + DashboardStore.nextId(RECORDS, "PC");
        String subject = first(form, "name", "person", "type", "zone", "location", "action");
        String location = first(form, "location", "zone", "address");
        String status = operation.equals(BACKUP) ? "Requested" : "Recorded";
        RECORDS.add(new RecordRow(id, operation, subject, location, date.toString(), status, format(form)));
        return operation + " saved as " + id + ".";
    }

    public String acknowledgeDuty(RecordRow duty) throws IOException {
        Objects.requireNonNull(duty, "Select a duty.");
        String key = dutyKey(duty);
        if (!acknowledgedDutyKeys.contains(key)) acknowledgedDutyKeys.add(key);
        return "Duty acknowledged for " + duty.getSubject() + ".";
    }

    public String viewDispatch(String dispatchId) {
        Map<String, String> dispatch = DISPATCHES.stream()
                .filter(item -> item.get("id").equalsIgnoreCase(dispatchId))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Pending dispatch was not found."));
        return "Dispatch " + dispatch.get("id") + " · " + dispatch.get("location")
                + " · " + dispatch.get("description");
    }

    public String acceptDispatch(String dispatchId) throws IOException {
        viewDispatch(dispatchId);
        if (!acceptedDispatchIds.contains(dispatchId)) acceptedDispatchIds.add(dispatchId);
        RECORDS.add(new RecordRow(dispatchId, DISPATCH, "Dispatch accepted", "", LocalDate.now().toString(),
                "Accepted", "Accepted dispatch " + dispatchId));
        return "Dispatch " + dispatchId + " accepted.";
    }

    private static void requireFields(Map<String, String> values) {
        values.forEach((key, value) -> {
            if (value == null || value.isBlank()) throw new IllegalArgumentException(key + " is required.");
        });
        for (String key : List.of("start", "end", "time")) {
            String value = values.get(key);
            if (value != null) {
                try {
                    LocalTime.parse(value);
                } catch (DateTimeParseException exception) {
                    throw new IllegalArgumentException(key + " must use HH:mm format.");
                }
            }
        }
        String age = values.get("age");
        if (age != null && Integer.parseInt(age) < 1) throw new IllegalArgumentException("Age must be positive.");
        String count = values.get("count");
        if (count != null && Integer.parseInt(count) < 1)
            throw new IllegalArgumentException("Officer count must be positive.");
    }

    private static String first(Map<String, String> form, String... keys) {
        for (String key : keys) {
            String value = form.get(key);
            if (value != null && !value.isBlank()) return value;
        }
        return "";
    }

    private static String format(Map<String, String> values) {
        Map<String, String> safeValues = new LinkedHashMap<>(values);
        return safeValues.entrySet().stream()
                .map(entry -> entry.getKey() + ": " + entry.getValue())
                .reduce((left, right) -> left + " | " + right).orElse("");
    }

    private static String dutyKey(RecordRow row) {
        return row.getId() + "|" + row.getSubject();
    }
}
