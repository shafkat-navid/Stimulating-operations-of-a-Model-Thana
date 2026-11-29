package com.example.modelthana.navid.model;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class TrafficSergeantModel {
    public static final String TICKET = "Issue Traffic Ticket";
    public static final String ACCIDENT = "Accident Report";
    public static final String DEPLOYMENT = "Assign Deployment";
    public static final String VEHICLE_LOOKUP = "Vehicle Lookup";
    public static final String PAYMENT = "Ticket Payment";
    public static final String ROAD_STATUS = "Publish Road Status";
    public static final String IMPOUND = "Impound Vehicle";
    public static final String REPORT = "Traffic Report";

    private static final ObservableList<RecordRow> RECORDS = FXCollections.observableArrayList();
    private static final List<String> VIOLATIONS = List.of("Speeding", "Illegal parking", "Signal violation",
            "No helmet", "No seat belt");
    private static final List<String> POINTS = List.of("Central Junction", "North Circle", "Station Road");
    private static final List<String> CONSTABLES = List.of("PC-101", "PC-102", "PC-103");
    private static final Map<String, String> VEHICLES = Map.of("DHK-1234", "A. Rahman",
            "CTG-5678", "M. Karim", "KHL-9012", "S. Akter");
    private static final Map<String, BigDecimal> FINES = Map.of(
            "Speeding", new BigDecimal("2000"), "Illegal parking", new BigDecimal("1000"),
            "Signal violation", new BigDecimal("1500"), "No helmet", new BigDecimal("800"),
            "No seat belt", new BigDecimal("1200"));

    public record VehicleLookup(List<RecordRow> rows, String message) {
        public VehicleLookup { rows = List.copyOf(rows); }
    }

    public record TicketPaymentDetails(String ticketId, String vehicle, String violation, BigDecimal fine) {}

    public record ReportSummary(List<RecordRow> matchingTickets, int paidTickets,
                                int unpaidTickets, String message) {
        public ReportSummary { matchingTickets = List.copyOf(matchingTickets); }
    }

    public ObservableList<RecordRow> getRecords() {
        return RECORDS;
    }

    public List<String> getViolationTypes() { return VIOLATIONS; }
    public List<String> getTrafficPoints() { return POINTS; }
    public List<String> getOnDutyConstables() { return CONSTABLES; }

    public List<RecordRow> getDeployments() {
        return RECORDS.stream().filter(row -> row.getOperation().equals(DEPLOYMENT)).toList();
    }

    public List<RecordRow> getCurrentRoadStatuses() {
        return RECORDS.stream().filter(row -> row.getOperation().equals(ROAD_STATUS)).toList();
    }

    public String issueTicket(Map<String, String> form) {
        require(form, "vehicle", "driver", "license", "violation", "location", "date", "time");
        String vehicle = normalizedVehicle(form.get("vehicle"));
        if (!VEHICLES.containsKey(vehicle)) throw new IllegalArgumentException("Vehicle is not in the registry.");
        String violation = form.get("violation");
        BigDecimal fine = FINES.get(violation);
        if (fine == null) throw new IllegalArgumentException("Select a supported violation.");
        checkDateTime(form.get("date"), form.get("time"), false);
        String id = "TS-" + DashboardStore.nextId(RECORDS, "TS");
        RECORDS.add(new RecordRow(id, TICKET, form.get("driver"), form.get("location"),
                form.get("date"), "Unpaid", "Vehicle " + vehicle + " | " + violation
                + " | Fine " + fine.toPlainString() + " | License " + form.get("license")));
        return "Ticket " + id + " issued. Fine: " + fine.toPlainString() + ".";
    }

    public String saveAccidentReport(Map<String, String> form) {
        require(form, "location", "date", "time", "vehicles", "severity", "injuries", "description");
        checkDateTime(form.get("date"), form.get("time"), false);
        String id = "TS-" + DashboardStore.nextId(RECORDS, "TS");
        RECORDS.add(new RecordRow(id, ACCIDENT, form.get("vehicles"), form.get("location"),
                form.get("date"), "Recorded", form.get("severity") + " | " + form.get("description")
                + " | Injuries: " + form.get("injuries")));
        return "Accident report " + id + " saved."
                + ("Fatal".equals(form.get("severity")) ? " FIR request sent to the Duty Officer." : "");
    }

    public String assignDeployment(Map<String, String> form) {
        require(form, "point", "constable", "shift", "date");
        checkDateTime(form.get("date"), null, false);
        boolean conflict = getDeployments().stream().anyMatch(row -> row.getLocation().equals(form.get("point"))
                && row.getDate().equals(form.get("date"))
                && row.getDetails().contains("Shift: " + form.get("shift"))
                && row.getDetails().contains("Constable: " + form.get("constable")));
        if (conflict) throw new IllegalArgumentException("This constable already has this shift assignment.");
        String id = "TS-" + DashboardStore.nextId(RECORDS, "TS");
        RECORDS.add(new RecordRow(id, DEPLOYMENT, form.get("constable"), form.get("point"),
                form.get("date"), "Assigned", "Shift: " + form.get("shift") + " | Constable: " + form.get("constable")));
        return "Traffic deployment assigned as " + id + ".";
    }

    public String recordPayment(Map<String, String> form) {
        require(form, "ticketId", "amount", "method");
        RecordRow ticket = findTicket(form.get("ticketId"));
        if (!"Unpaid".equals(ticket.getStatus())) throw new IllegalArgumentException("Ticket is not unpaid.");
        BigDecimal fine = fineFor(ticket);
        BigDecimal amount;
        try {
            amount = new BigDecimal(form.get("amount"));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Enter a valid payment amount.");
        }
        if (amount.compareTo(fine) != 0) throw new IllegalArgumentException("Payment must match the ticket fine.");
        ticket.setStatus("Paid");
        ticket.setDetails(ticket.getDetails() + " | Paid " + amount.toPlainString() + " by " + form.get("method"));
        return "Payment recorded for ticket " + ticket.getId() + ".";
    }

    public String publishRoadStatus(Map<String, String> form) {
        require(form, "road", "cause", "status", "clearanceDate", "clearanceTime");
        if ("Diverted".equals(form.get("status")) && isBlank(form.get("diversion")))
            throw new IllegalArgumentException("Enter a diversion route for a diverted road.");
        checkDateTime(form.get("clearanceDate"), form.get("clearanceTime"), true);
        String id = "TS-" + DashboardStore.nextId(RECORDS, "TS");
        RECORDS.add(new RecordRow(id, ROAD_STATUS, form.get("road"), form.get("cause"),
                form.get("clearanceDate"), form.get("status"), "Expected clearance "
                + form.get("clearanceDate") + " " + form.get("clearanceTime")
                + (isBlank(form.get("diversion")) ? "" : " | Diversion: " + form.get("diversion"))));
        return "Road status published for " + form.get("road") + ".";
    }

    public String impoundVehicle(Map<String, String> form) {
        require(form, "vehicle", "reason", "yard");
        String vehicle = normalizedVehicle(form.get("vehicle"));
        if (!VEHICLES.containsKey(vehicle)) throw new IllegalArgumentException("Vehicle is not in the registry.");
        boolean impounded = RECORDS.stream().anyMatch(row -> row.getOperation().equals(IMPOUND)
                && row.getSubject().equals(vehicle) && "Impounded".equals(row.getStatus()));
        if (impounded) throw new IllegalArgumentException("Vehicle is already impounded.");
        String id = "TS-" + DashboardStore.nextId(RECORDS, "TS");
        RECORDS.add(new RecordRow(id, IMPOUND, vehicle, form.get("yard"),
                LocalDate.now().toString(), "Impounded", form.get("reason")));
        return "Vehicle " + vehicle + " recorded as impounded.";
    }

    public VehicleLookup lookupVehicle(String registration) {
        String vehicle = normalizedVehicle(registration);
        String owner = VEHICLES.get(vehicle);
        if (owner == null) throw new IllegalArgumentException("Vehicle registration was not found.");
        List<RecordRow> history = RECORDS.stream()
                .filter(row -> row.getOperation().equals(TICKET) && row.getDetails().contains("Vehicle " + vehicle))
                .toList();
        RecordRow ownerRow = new RecordRow(vehicle, VEHICLE_LOOKUP, owner, "Registry", LocalDate.now().toString(),
                "Registered", "Registered owner: " + owner);
        List<RecordRow> rows = new java.util.ArrayList<>();
        rows.add(ownerRow);
        rows.addAll(history);
        return new VehicleLookup(rows, "Vehicle found. Registered owner: " + owner
                + "; " + history.size() + " ticket(s) in local history.");
    }

    public TicketPaymentDetails viewUnpaidTicket(String ticketId) {
        RecordRow ticket = findTicket(ticketId);
        if (!"Unpaid".equals(ticket.getStatus())) throw new IllegalArgumentException("Ticket is not unpaid.");
        String vehicle = extract(ticket.getDetails(), "Vehicle ", " |");
        String violation = extract(ticket.getDetails(), " | ", " | Fine");
        return new TicketPaymentDetails(ticket.getId(), vehicle, violation, fineFor(ticket));
    }

    public ReportSummary generateReport(LocalDate from, LocalDate to, String violation) {
        if (from == null || to == null || to.isBefore(from))
            throw new IllegalArgumentException("Report end date must be on or after the start date.");
        List<RecordRow> matches = RECORDS.stream()
                .filter(row -> row.getOperation().equals(TICKET))
                .filter(row -> {
                    LocalDate date = LocalDate.parse(row.getDate());
                    return !date.isBefore(from) && !date.isAfter(to);
                })
                .filter(row -> "All".equals(violation) || row.getDetails().contains(" | " + violation + " |"))
                .toList();
        int paid = (int) matches.stream().filter(row -> "Paid".equals(row.getStatus())).count();
        int unpaid = matches.size() - paid;
        return new ReportSummary(matches, paid, unpaid, "Report: " + matches.size() + " ticket(s), "
                + paid + " paid and " + unpaid + " unpaid.");
    }

    private static RecordRow findTicket(String id) {
        return RECORDS.stream().filter(row -> row.getOperation().equals(TICKET)
                        && row.getId().equalsIgnoreCase(id))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Ticket was not found."));
    }

    private static BigDecimal fineFor(RecordRow row) {
        for (Map.Entry<String, BigDecimal> entry : FINES.entrySet()) {
            if (row.getDetails().contains(" | " + entry.getKey() + " |"))
                return entry.getValue();
        }
        throw new IllegalArgumentException("Ticket fine could not be determined.");
    }

    private static String extract(String source, String start, String end) {
        int begin = source.indexOf(start);
        if (begin < 0) return "";
        begin += start.length();
        int finish = source.indexOf(end, begin);
        return finish < 0 ? source.substring(begin) : source.substring(begin, finish);
    }

    private static void checkDateTime(String dateValue, String timeValue, boolean allowFuture) {
        LocalDate date;
        try {
            date = LocalDate.parse(dateValue);
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("Enter a valid date.");
        }
        if (!allowFuture && date.isAfter(LocalDate.now()))
            throw new IllegalArgumentException("Date cannot be in the future.");
        if (timeValue != null) {
            try {
                LocalTime.parse(timeValue);
            } catch (DateTimeParseException exception) {
                throw new IllegalArgumentException("Time must use HH:mm format.");
            }
        }
    }

    private static void require(Map<String, String> values, String... keys) {
        for (String key : keys) {
            if (isBlank(values.get(key))) throw new IllegalArgumentException(key + " is required.");
        }
    }

    private static String normalizedVehicle(String value) {
        return Objects.toString(value, "").trim().toUpperCase();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
