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

    private final ObservableList<RecordRow> records;
    private final List<DutyAssignment> duties;
    private final Map<String, DispatchAlert> dispatches;
    private final String file;

    public PatrolConstableModel() {
        this(FILE, makeDefaultDuties(), makeDefaultDispatches());
    }

    public PatrolConstableModel(String file, List<DutyAssignment> duties,
                                List<DispatchAlert> dispatches) {
        this.file = file;
        this.records = DashboardStore.load(file);
        this.duties = duties;
        this.dispatches = new LinkedHashMap<>();
        for (DispatchAlert dispatch : dispatches) {
            this.dispatches.put(dispatch.id(), dispatch);
        }
    }

    public ObservableList<RecordRow> getRecords() {
        return records;
    }

    public String getNextPatrolLogId() {
        int number = 1;
        for (RecordRow row : records) {
            if (row.getOperation().equals(PATROL_LOG)) {
                Map<String, String> data = DashboardStore.decode(row.getDetails());
                String id = data.get("logId");
                if (id != null && id.startsWith("PL-")) {
                    try {
                        int oldNumber = Integer.parseInt(id.substring(3));
                        if (oldNumber >= number) number = oldNumber + 1;
                    } catch (NumberFormatException ignored) {
                        // Ignore old data that is not a valid log number.
                    }
                }
            }
        }
        return "PL-" + number;
    }

    public List<String> getAssignedZones(LocalDate date) {
        List<String> zones = new ArrayList<>();
        for (DutyAssignment duty : duties) {
            if (duty.date().equals(date) && !zones.contains(duty.zone())) {
                zones.add(duty.zone());
            }
        }
        return zones;
    }

    public List<RecordRow> getDutyRows(LocalDate date) {
        List<RecordRow> result = new ArrayList<>();
        for (DutyAssignment duty : duties) {
            if (!duty.date().equals(date)) continue;

            String status = "Pending";
            if (isAcknowledged(duty.id())) status = "Acknowledged";

            Map<String, String> data = new LinkedHashMap<>();
            data.put("dutyId", duty.id());
            data.put("date", duty.date().toString());
            data.put("shift", duty.shift());
            data.put("zone", duty.zone());
            data.put("partner", duty.partner());
            data.put("vehicle", duty.vehicle());
            data.put("checkpoints", duty.checkpoints());
            data.put("instructions", duty.instructions());

            result.add(new RecordRow(duty.date().toString(), duty.shift(), duty.zone(),
                    duty.partner(), duty.vehicle(), status, encode(data)));
        }
        return result;
    }

    public String getRouteDetails(RecordRow row) {
        Map<String, String> data = DashboardStore.decode(row.getDetails());
        String checkpoints = data.get("checkpoints");
        String instructions = data.get("instructions");
        if (checkpoints == null) checkpoints = "Not specified";
        if (instructions == null) instructions = "None";
        return "Route checkpoints: " + checkpoints + "\nSpecial instructions: " + instructions;
    }

    public String acknowledgeDuty(RecordRow row) throws IOException {
        Map<String, String> dutyData = DashboardStore.decode(row.getDetails());
        String dutyId = required(dutyData.get("dutyId"), "Select an assigned duty.");

        DutyAssignment selectedDuty = null;
        for (DutyAssignment duty : duties) {
            if (duty.id().equals(dutyId)) {
                selectedDuty = duty;
                break;
            }
        }
        if (selectedDuty == null) {
            throw new IllegalArgumentException("The selected duty is no longer assigned.");
        }
        if (isAcknowledged(dutyId)) {
            throw new IllegalArgumentException("This duty has already been acknowledged.");
        }

        Map<String, String> data = new LinkedHashMap<>();
        data.put("dutyId", dutyId);
        data.put("date", selectedDuty.date().toString());
        data.put("zone", selectedDuty.zone());
        data.put("acknowledgedAt", LocalDateTime.now().toString());

        save("Duty Acknowledgement", dutyId, selectedDuty.zone(),
                selectedDuty.date(), "Acknowledged", data);
        return "Duty acknowledged";
    }

    public List<String> getPendingDispatchIds() {
        List<String> result = new ArrayList<>();
        for (DispatchAlert dispatch : dispatches.values()) {
            if (isPending(dispatch)) result.add(dispatch.id());
        }
        return result;
    }

    public String viewDispatch(String id) {
        DispatchAlert dispatch = findPendingDispatch(id);
        return "Dispatch " + dispatch.id()
                + "\nLocation: " + dispatch.location()
                + "\nIncident type: " + dispatch.type()
                + "\nDetails: " + dispatch.details();
    }

    public String acceptDispatch(String id) throws IOException {
        DispatchAlert dispatch = findPendingDispatch(id);
        LocalDateTime acceptedTime = LocalDateTime.now();

        Map<String, String> data = new LinkedHashMap<>();
        data.put("dispatchId", dispatch.id());
        data.put("acceptedAt", acceptedTime.toString());
        data.put("location", dispatch.location());
        data.put("type", dispatch.type());

        save("Dispatch Response", dispatch.id(), dispatch.location(),
                acceptedTime.toLocalDate(), "En Route", data);
        return "Dispatch accepted. Status: En Route. Duty Officer notified.";
    }

    public String submit(String operation, Map<String, String> data) throws IOException {
        Map<String, String> safeData = new LinkedHashMap<>(data);
        if (operation.equals(PATROL_LOG)) return submitPatrolLog(safeData);
        if (operation.equals(INCIDENT)) return submitIncident(safeData);
        if (operation.equals(ARREST)) return submitArrest(safeData);
        if (operation.equals(BACKUP)) return submitBackup(safeData);
        if (operation.equals(ATTENDANCE)) return submitAttendance(safeData);
        if (operation.equals(STOP_SEARCH)) return submitStopSearch(safeData);
        throw new IllegalArgumentException("Select a valid patrol workflow.");
    }

    private String submitPatrolLog(Map<String, String> data) throws IOException {
        LocalDate date = readDate(data.get("date"), "Patrol date");
        String zone = required(data.get("zone"), "Select a patrol zone.");
        if (!getAssignedZones(date).contains(zone)) {
            throw new IllegalArgumentException("The selected zone is not assigned to you on that date.");
        }
        LocalTime start = readTime(data.get("start"), "Start time");
        LocalTime end = readTime(data.get("end"), "End time");
        if (!end.isAfter(start)) throw new IllegalArgumentException("End time must be after start time.");
        required(data.get("observations"), "Enter patrol observations.");
        required(data.get("incidents"), "Enter incidents noted (use 'None' if there are none).");
        data.put("logId", getNextPatrolLogId());
        save(PATROL_LOG, data.get("logId"), zone, date, "Submitted", data);
        return "Patrol log submitted";
    }

    private String submitIncident(Map<String, String> data) throws IOException {
        String type = required(data.get("type"), "Select an incident type.");
        String severity = required(data.get("severity"), "Select the incident severity.");
        String location = required(data.get("location"), "Enter the incident location.");
        required(data.get("description"), "Enter the incident description.");
        LocalDate date = readDate(data.get("date"), "Incident date");
        data.put("forwardedTo", "Duty Officer");
        save(INCIDENT, type + " · " + severity, location, date,
                "Forwarded to Duty Officer", data);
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

        String fir = data.get("fir");
        if (fir == null) fir = "";
        fir = fir.trim();
        if (!fir.isEmpty() && !fir.equals("FIR-1001") && !savedFirExists(fir)) {
            throw new IllegalArgumentException("The FIR number does not exist.");
        }

        data.put("age", Integer.toString(age));
        save(ARREST, name, location, LocalDate.now(), "Saved · Duty Officer notified", data);
        return "Arrest / detention record saved. Duty Officer notified.";
    }

    private boolean savedFirExists(String fir) {
        for (RecordRow row : records) {
            if (fir.equals(row.getId())) return true;
            if (row.getStatus().contains("FIR registered")) return true;
        }
        return false;
    }

    private String submitBackup(Map<String, String> data) throws IOException {
        String location = required(data.get("location"), "Enter the backup location.");
        String urgency = required(data.get("urgency"), "Select an urgency level.");
        if (!urgency.equals("Low") && !urgency.equals("Medium") && !urgency.equals("High")) {
            throw new IllegalArgumentException("Urgency must be Low, Medium or High.");
        }

        int count;
        try {
            count = Integer.parseInt(required(data.get("count"),
                    "Enter the number of officers needed."));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Officer count must be a positive whole number.");
        }
        if (count <= 0) throw new IllegalArgumentException("Officer count must be positive.");

        data.put("count", Integer.toString(count));
        save(BACKUP, count + " officer(s) · " + urgency, location,
                LocalDate.now(), "Duty Officer alerted", data);
        return "Backup request sent";
    }

    private String submitAttendance(Map<String, String> data) throws IOException {
        String action = required(data.get("action"), "Choose Check In or Check Out.");
        LocalDate date = LocalDate.now();
        String shift = required(data.get("shift"), "Select your shift.");

        if (!shift.equals("Day")) {
            throw new IllegalArgumentException("No duty is assigned to you for the current shift.");
        }
        if (!action.equals("Check In") && !action.equals("Check Out")) {
            throw new IllegalArgumentException("Choose Check In or Check Out.");
        }

        RecordRow checkInRow = null;
        boolean checkedOut = false;
        for (RecordRow row : records) {
            if (!row.getOperation().equals(ATTENDANCE)) continue;
            if (!row.getDate().equals(date.toString())) continue;
            Map<String, String> oldData = DashboardStore.decode(row.getDetails());
            if (!shift.equals(oldData.get("shift"))) continue;
            if (row.getStatus().startsWith("Checked in")) checkInRow = row;
            if (row.getStatus().startsWith("Checked out")) checkedOut = true;
        }

        if (action.equals("Check In") && checkInRow != null) {
            throw new IllegalArgumentException("You have already checked in for this shift.");
        }
        if (action.equals("Check Out") && (checkInRow == null || checkedOut)) {
            throw new IllegalArgumentException("Check in first; check-out can be recorded only once.");
        }

        LocalDateTime now = LocalDateTime.now();
        data.put("shift", shift);
        data.put("time", now.toString());
        String status = "Checked in · " + now;
        String message = "Check-in time recorded: " + now + ".";

        if (action.equals("Check Out")) {
            Map<String, String> checkInData = DashboardStore.decode(checkInRow.getDetails());
            LocalDateTime checkInTime = LocalDateTime.parse(checkInData.get("time"));
            long minutes = Duration.between(checkInTime, now).toMinutes();
            if (minutes <= 0) {
                throw new IllegalArgumentException("Check-out must be after check-in.");
            }
            status = "Checked out · " + now + " · " + (minutes / 60) + "h "
                    + (minutes % 60) + "m";
            data.put("hoursOnDuty", String.format(Locale.ROOT, "%.2f", minutes / 60.0));
            message = "Check-out recorded. Hours on duty: " + (minutes / 60) + "h "
                    + (minutes % 60) + "m.";
        }

        save(ATTENDANCE, action, shift, date, status, data);
        return message;
    }

    private String submitStopSearch(Map<String, String> data) throws IOException {
        required(data.get("person"), "Enter the person or vehicle details.");
        String location = required(data.get("location"), "Enter the search location.");
        required(data.get("reason"), "Enter the reason for the search.");
        String outcome = required(data.get("outcome"), "Select the search outcome.");
        if (!outcome.equals("Clear") && !outcome.equals("Item Seized")
                && !outcome.equals("Detained")) {
            throw new IllegalArgumentException("Choose Clear, Item Seized or Detained.");
        }
        LocalDate date = readDate(data.get("date"), "Search date");
        save(STOP_SEARCH, data.get("person"), location, date, outcome, data);
        return "Stop-and-search record saved.";
    }

    private boolean isAcknowledged(String dutyId) {
        for (RecordRow row : records) {
            if (row.getOperation().equals("Duty Acknowledgement")) {
                Map<String, String> data = DashboardStore.decode(row.getDetails());
                if (dutyId.equals(data.get("dutyId"))) return true;
            }
        }
        return false;
    }

    private boolean isPending(DispatchAlert dispatch) {
        for (RecordRow row : records) {
            if (row.getOperation().equals("Dispatch Response")) {
                Map<String, String> data = DashboardStore.decode(row.getDetails());
                if (dispatch.id().equals(data.get("dispatchId"))) return false;
            }
        }
        return true;
    }

    private DispatchAlert findPendingDispatch(String id) {
        String dispatchId = required(id, "Select a dispatch alert.");
        DispatchAlert dispatch = dispatches.get(dispatchId);
        if (dispatch == null || !isPending(dispatch)) {
            throw new IllegalArgumentException("This dispatch is no longer pending or assigned.");
        }
        return dispatch;
    }

    private RecordRow save(String operation, String subject, String location,
                           LocalDate date, String status, Map<String, String> data)
            throws IOException {
        return DashboardStore.record(records, PREFIX, operation, subject, location,
                date, status, data, file);
    }

    private static List<DutyAssignment> makeDefaultDuties() {
        LocalDate today = LocalDate.now();
        List<DutyAssignment> result = new ArrayList<>();
        result.add(new DutyAssignment("DUT-1001", today, "Day", "Central Zone",
                "PC-204", "PAT-12", "Central Market, Main Street, Station Road",
                "Check the market entrance and report crowding."));
        result.add(new DutyAssignment("DUT-1002", today, "Day", "Riverside Zone",
                "PC-219", "PAT-18", "Riverside Park, East Bridge",
                "Coordinate with the partner constable at each checkpoint."));
        return result;
    }

    private static List<DispatchAlert> makeDefaultDispatches() {
        List<DispatchAlert> result = new ArrayList<>();
        result.add(new DispatchAlert("DSP-1001", "Central Zone", "Public disturbance",
                "Reports of a disturbance near the central market entrance."));
        return result;
    }

    private static String required(String value, String message) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }

    private static LocalDate readDate(String value, String label) {
        try {
            return LocalDate.parse(required(value, label + " is required."));
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException(label + " must be a valid date.");
        }
    }

    private static LocalTime readTime(String value, String label) {
        try {
            return LocalTime.parse(required(value, label + " is required."));
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException(label + " must use 24-hour HH:mm format.");
        }
    }

    private static String encode(Map<String, String> values) {
        String text = "";
        for (String key : values.keySet()) {
            if (!text.isEmpty()) text = text + "\n";
            String value = values.get(key);
            if (value == null) value = "";
            text = text + key + "=" + value.replace("\n", " ");
        }
        return text;
    }

    public record DutyAssignment(String id, LocalDate date, String shift, String zone,
                                 String partner, String vehicle, String checkpoints,
                                 String instructions) {
    }

    public record DispatchAlert(String id, String location, String type, String details) {
    }
}
