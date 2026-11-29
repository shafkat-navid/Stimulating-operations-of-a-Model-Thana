package com.example.modelthana.navid.model;

import javafx.collections.ObservableList;

import java.io.IOException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class PatrolConstableModel {
    public static final String DUTY = "My Patrol Duty";
    public static final String PATROL_LOG = "Patrol Log";
    public static final String DISPATCH = "Dispatch Alert";
    public static final String INCIDENT = "Incident Report";
    public static final String ARREST = "Arrest / Detention";
    public static final String BACKUP = "Request Backup";
    public static final String ATTENDANCE = "Shift Attendance";
    public static final String STOP_SEARCH = "Stop & Search";

    private static final String FILE = "user3_records.bin";
    private static final String PREFIX = "PC";
    private static final String ASSIGNED_SHIFT = "Day";
    private static final Set<String> EXISTING_FIRS = Set.of("FIR-1001");

    private final ObservableList<RecordRow> records;
    private final List<DutyAssignment> duties;
    private final Map<String, DispatchAlert> dispatches;
    private final String file;

    public PatrolConstableModel() {
        this(FILE, defaultDuties(), List.of(new DispatchAlert(
                "DSP-1001", "Central Zone", "Public disturbance",
                "Reports of a disturbance near the central market entrance.")));
    }

    public PatrolConstableModel(String file, List<DutyAssignment> duties, List<DispatchAlert> dispatches) {
        this.file = file;
        this.records = DashboardStore.load(file);
        this.duties = List.copyOf(duties);
        this.dispatches = new LinkedHashMap<>();
        for (DispatchAlert dispatch : dispatches) this.dispatches.put(dispatch.id(), dispatch);
    }

    public ObservableList<RecordRow> getRecords() {
        return records;
    }

    public String getNextPatrolLogId() {
        int next = 1;
        for (RecordRow row : records) {
            if (!row.getOperation().equals(PATROL_LOG)) continue;
            String id = DashboardStore.decode(row.getDetails()).get("logId");
            if (id == null || !id.startsWith("PL-")) continue;
            try {
                next = Math.max(next, Integer.parseInt(id.substring(3)) + 1);
            } catch (NumberFormatException ignored) {
                // Ignore older malformed IDs while keeping valid history available.
            }
        }
        return "PL-" + next;
    }

    public List<String> getAssignedZones(LocalDate date) {
        return duties.stream().filter(duty -> duty.date().equals(date))
                .map(DutyAssignment::zone).distinct().toList();
    }

    public List<RecordRow> getDutyRows(LocalDate date) {
        List<RecordRow> rows = new ArrayList<>();
        for (DutyAssignment duty : duties) {
            if (!duty.date().equals(date)) continue;
            String key = duty.id();
            String status = isAcknowledged(key) ? "Acknowledged" : "Pending";
            Map<String, String> details = new LinkedHashMap<>();
            details.put("dutyId", duty.id());
            details.put("date", duty.date().toString());
            details.put("shift", duty.shift());
            details.put("zone", duty.zone());
            details.put("partner", duty.partner());
            details.put("vehicle", duty.vehicle());
            details.put("checkpoints", duty.checkpoints());
            details.put("instructions", duty.instructions());
            rows.add(new RecordRow(duty.date().toString(), duty.shift(), duty.zone(), duty.partner(),
                    duty.vehicle(), status, encode(details)));
        }
        return rows;
    }

    public String getRouteDetails(RecordRow row) {
        Map<String, String> details = DashboardStore.decode(row.getDetails());
        return "Route checkpoints: " + details.getOrDefault("checkpoints", "Not specified")
                + "\nSpecial instructions: " + details.getOrDefault("instructions", "None");
    }

    public String acknowledgeDuty(RecordRow row) throws IOException {
        Map<String, String> duty = DashboardStore.decode(row.getDetails());
        String id = required(duty.get("dutyId"), "Select an assigned duty.");
        DutyAssignment assignment = duties.stream().filter(item -> item.id().equals(id))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("The selected duty is no longer assigned."));
        if (isAcknowledged(id)) throw new IllegalArgumentException("This duty has already been acknowledged.");
        LocalDateTime acknowledgedAt = LocalDateTime.now();
        Map<String, String> data = new LinkedHashMap<>();
        data.put("dutyId", id);
        data.put("date", assignment.date().toString());
        data.put("zone", assignment.zone());
        data.put("acknowledgedAt", acknowledgedAt.toString());
        save("Duty Acknowledgement", id, assignment.zone(), assignment.date(), "Acknowledged", data);
        return "Duty acknowledged";
    }

    public List<String> getPendingDispatchIds() {
        return dispatches.values().stream().filter(this::isPending)
                .map(DispatchAlert::id).toList();
    }

    public String viewDispatch(String id) {
        DispatchAlert dispatch = findPendingDispatch(id);
        return "Dispatch " + dispatch.id() + "\nLocation: " + dispatch.location()
                + "\nIncident type: " + dispatch.type() + "\nDetails: " + dispatch.details();
    }

    public String acceptDispatch(String id) throws IOException {
        DispatchAlert dispatch = findPendingDispatch(id);
        LocalDateTime acceptedAt = LocalDateTime.now();
        Map<String, String> data = new LinkedHashMap<>();
        data.put("dispatchId", dispatch.id());
        data.put("acceptedAt", acceptedAt.toString());
        data.put("location", dispatch.location());
        data.put("type", dispatch.type());
        save("Dispatch Response", dispatch.id(), dispatch.location(), acceptedAt.toLocalDate(), "En Route", data);
        return "Dispatch accepted. Status: En Route. Duty Officer notified.";
    }

    public String submit(String operation, Map<String, String> data) throws IOException {
        data = new LinkedHashMap<>(data);
        return switch (operation) {
            case PATROL_LOG -> submitPatrolLog(data);
            case INCIDENT -> submitIncident(data);
            case ARREST -> submitArrest(data);
            case BACKUP -> submitBackup(data);
            case ATTENDANCE -> submitAttendance(data);
            case STOP_SEARCH -> submitStopSearch(data);
            default -> throw new IllegalArgumentException("Select a valid patrol workflow.");
        };
    }

    private String submitPatrolLog(Map<String, String> data) throws IOException {
        LocalDate date = date(data.get("date"), "Patrol date");
        String zone = required(data.get("zone"), "Select a patrol zone.");
        if (!getAssignedZones(date).contains(zone))
            throw new IllegalArgumentException("The selected zone is not assigned to you on that date.");
        LocalTime start = time(data.get("start"), "Start time");
        LocalTime end = time(data.get("end"), "End time");
        if (!end.isAfter(start)) throw new IllegalArgumentException("End time must be after start time.");
        required(data.get("observations"), "Enter patrol observations.");
        required(data.get("incidents"), "Enter incidents noted (use 'None' if there are none).");
        String logId = getNextPatrolLogId();
        data.put("logId", logId);
        save(PATROL_LOG, logId, zone, date, "Submitted", data);
        return "Patrol log submitted";
    }

    private String submitIncident(Map<String, String> data) throws IOException {
        String type = required(data.get("type"), "Select an incident type.");
        String severity = required(data.get("severity"), "Select the incident severity.");
        String location = required(data.get("location"), "Enter the incident location.");
        required(data.get("description"), "Enter the incident description.");
        LocalDate date = date(data.get("date"), "Incident date");
        data.put("forwardedTo", "Duty Officer");
        save(INCIDENT, type + " · " + severity, location, date, "Forwarded to Duty Officer", data);
        return "Incident report saved and forwarded to the Duty Officer.";
    }

    private String submitArrest(Map<String, String> data) throws IOException {
        String name = required(data.get("name"), "Enter the suspect name.");
        int age;
        try {
            age = Integer.parseInt(required(data.get("age"), "Enter the suspect age."));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Age must be numeric.");
        }
        if (age <= 0) throw new IllegalArgumentException("Age must be a positive number.");
        required(data.get("address"), "Enter the suspect address.");
        String location = required(data.get("location"), "Enter the arrest location.");
        required(data.get("reason"), "Enter the reason for arrest or detention.");
        String fir = data.getOrDefault("fir", "").trim();
        if (!fir.isEmpty() && !EXISTING_FIRS.contains(fir)
                && records.stream().noneMatch(row -> fir.equals(row.getId())
                && (row.getOperation().equals("FIR") || row.getStatus().contains("FIR registered")))) {
            throw new IllegalArgumentException("The FIR number does not exist.");
        }
        data.put("age", Integer.toString(age));
        save(ARREST, name, location, LocalDate.now(), "Saved · Duty Officer notified", data);
        return "Arrest / detention record saved. Duty Officer notified.";
    }

    private String submitBackup(Map<String, String> data) throws IOException {
        String location = required(data.get("location"), "Enter the backup location.");
        String urgency = required(data.get("urgency"), "Select an urgency level.");
        if (!List.of("Low", "Medium", "High").contains(urgency))
            throw new IllegalArgumentException("Urgency must be Low, Medium or High.");
        int count;
        try {
            count = Integer.parseInt(required(data.get("count"), "Enter the number of officers needed."));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Officer count must be a positive whole number.");
        }
        if (count <= 0) throw new IllegalArgumentException("Officer count must be positive.");
        data.put("count", Integer.toString(count));
        save(BACKUP, count + " officer(s) · " + urgency, location, LocalDate.now(), "Duty Officer alerted", data);
        return "Backup request sent";
    }

    private String submitAttendance(Map<String, String> data) throws IOException {
        String action = required(data.get("action"), "Choose Check In or Check Out.");
        LocalDate date = LocalDate.now();
        String shift = required(data.get("shift"), "Select your shift.");
        if (!shift.equals(ASSIGNED_SHIFT) || duties.stream().noneMatch(duty ->
                duty.date().equals(date) && duty.shift().equals(shift)))
            throw new IllegalArgumentException("No duty is assigned to you for the current shift.");
        boolean checkIn = action.equals("Check In");
        if (!checkIn && !action.equals("Check Out"))
            throw new IllegalArgumentException("Choose Check In or Check Out.");
        RecordRow checkInRow = records.stream().filter(row -> row.getOperation().equals(ATTENDANCE)
                && row.getDate().equals(date.toString())
                && row.getStatus().startsWith("Checked in")
                && shift.equals(DashboardStore.decode(row.getDetails()).get("shift")))
                .findFirst().orElse(null);
        boolean checkedOut = records.stream().anyMatch(row -> row.getOperation().equals(ATTENDANCE)
                && row.getDate().equals(date.toString()) && row.getStatus().startsWith("Checked out")
                && shift.equals(DashboardStore.decode(row.getDetails()).get("shift")));
        if (checkIn && checkInRow != null) throw new IllegalArgumentException("You have already checked in for this shift.");
        if (!checkIn && (checkInRow == null || checkedOut))
            throw new IllegalArgumentException("Check in first; check-out can be recorded only once.");

        LocalDateTime now = LocalDateTime.now();
        data.put("shift", shift);
        data.put("time", now.toString());
        String status = "Checked in · " + now;
        String confirmation = "Check-in time recorded: " + now + ".";
        if (!checkIn) {
            LocalDateTime checkedInAt = LocalDateTime.parse(DashboardStore.decode(checkInRow.getDetails()).get("time"));
            long minutes = Duration.between(checkedInAt, now).toMinutes();
            if (minutes <= 0) throw new IllegalArgumentException("Check-out must be after check-in.");
            status = "Checked out · " + now + " · " + (minutes / 60) + "h " + (minutes % 60) + "m";
            data.put("hoursOnDuty", String.format(Locale.ROOT, "%.2f", minutes / 60.0));
            confirmation = "Check-out recorded. Hours on duty: " + (minutes / 60) + "h " + (minutes % 60) + "m.";
        }
        save(ATTENDANCE, action, shift, date, status, data);
        return confirmation;
    }

    private String submitStopSearch(Map<String, String> data) throws IOException {
        required(data.get("person"), "Enter the person or vehicle details.");
        String location = required(data.get("location"), "Enter the search location.");
        required(data.get("reason"), "Enter the reason for the search.");
        String outcome = required(data.get("outcome"), "Select the search outcome.");
        if (!List.of("Clear", "Item Seized", "Detained").contains(outcome))
            throw new IllegalArgumentException("Choose Clear, Item Seized or Detained.");
        LocalDate date = date(data.get("date"), "Search date");
        save(STOP_SEARCH, data.get("person"), location, date, outcome, data);
        return "Stop-and-search record saved.";
    }

    private boolean isAcknowledged(String dutyId) {
        return records.stream().filter(row -> row.getOperation().equals("Duty Acknowledgement"))
                .map(row -> DashboardStore.decode(row.getDetails()).get("dutyId"))
                .anyMatch(dutyId::equals);
    }

    private boolean isPending(DispatchAlert dispatch) {
        return records.stream().noneMatch(row -> row.getOperation().equals("Dispatch Response")
                && dispatch.id().equals(DashboardStore.decode(row.getDetails()).get("dispatchId")));
    }

    private DispatchAlert findPendingDispatch(String id) {
        DispatchAlert dispatch = dispatches.get(required(id, "Select a dispatch alert."));
        if (dispatch == null || !isPending(dispatch))
            throw new IllegalArgumentException("This dispatch is no longer pending or assigned.");
        return dispatch;
    }

    private RecordRow save(String operation, String subject, String location, LocalDate date,
                           String status, Map<String, String> data) throws IOException {
        return DashboardStore.record(records, PREFIX, operation, subject, location, date,
                status, data, file);
    }

    private static List<DutyAssignment> defaultDuties() {
        LocalDate today = LocalDate.now();
        return List.of(
                new DutyAssignment("DUT-1001", today, "Day", "Central Zone", "PC-204", "PAT-12",
                        "Central Market, Main Street, Station Road", "Check the market entrance and report crowding."),
                new DutyAssignment("DUT-1002", today, "Day", "Riverside Zone", "PC-219", "PAT-18",
                        "Riverside Park, East Bridge", "Coordinate with the partner constable at each checkpoint."));
    }

    private static String required(String value, String message) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(message);
        return value.trim();
    }

    private static LocalDate date(String value, String label) {
        try {
            return LocalDate.parse(required(value, label + " is required."));
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException(label + " must be a valid date.");
        }
    }

    private static LocalTime time(String value, String label) {
        try {
            return LocalTime.parse(required(value, label + " is required."));
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException(label + " must use 24-hour HH:mm format.");
        }
    }

    private static String encode(Map<String, String> values) {
        StringBuilder text = new StringBuilder();
        values.forEach((key, value) -> {
            if (!text.isEmpty()) text.append('\n');
            text.append(key).append('=').append(value == null ? "" : value.replace("\n", " "));
        });
        return text.toString();
    }

    public record DutyAssignment(String id, LocalDate date, String shift, String zone, String partner,
                                 String vehicle, String checkpoints, String instructions) {
    }

    public record DispatchAlert(String id, String location, String type, String details) {
    }
}
