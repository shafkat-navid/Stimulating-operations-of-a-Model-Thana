package com.example.modelthana.navid.model;

import javafx.collections.ObservableList;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public final class TrafficSergeantModel {
    public static final String TICKET = "Issue Ticket";
    public static final String ACCIDENT = "Accident Report";
    public static final String DEPLOYMENT = "Traffic Deployment";
    public static final String VEHICLE_LOOKUP = "Vehicle Lookup";
    public static final String PAYMENT = "Fine Payment";
    public static final String ROAD_STATUS = "Road Status";
    public static final String IMPOUND = "Impound Vehicle";
    public static final String REPORT = "Traffic Violation Report";

    private static final String FILE = "user4_records.bin";
    private static final String PREFIX = "TS";
    private static final Map<String, Vehicle> VEHICLES = Map.of(
            "DHK-1234", new Vehicle("DHK-1234", "A. Rahman"),
            "CTG-5678", new Vehicle("CTG-5678", "S. Chowdhury"),
            "KHL-9012", new Vehicle("KHL-9012", "M. Islam"));
    private static final Map<String, FineRule> FINE_TABLE = Map.of(
            "Speeding", new FineRule(new BigDecimal("1500.00"), 3),
            "Illegal parking", new FineRule(new BigDecimal("500.00"), 1),
            "Signal violation", new FineRule(new BigDecimal("1000.00"), 3),
            "No helmet", new FineRule(new BigDecimal("500.00"), 2),
            "Other", new FineRule(new BigDecimal("1000.00"), 1));
    private static final List<String> ON_DUTY_CONSTABLES = List.of("TC-104", "TC-108", "TC-115");
    private static final List<String> TRAFFIC_POINTS = List.of("Central Crossing", "Station Road", "Riverside Bridge");

    private final ObservableList<RecordRow> records;
    private final String file;

    public TrafficSergeantModel() {
        this(FILE);
    }

    public TrafficSergeantModel(String file) {
        this.file = file;
        this.records = DashboardStore.load(file);
        restoreTicketPaymentStatus();
    }

    public ObservableList<RecordRow> getRecords() {
        return records;
    }

    public List<String> getOnDutyConstables() {
        return ON_DUTY_CONSTABLES;
    }

    public List<String> getTrafficPoints() {
        return TRAFFIC_POINTS;
    }

    public String issueTicket(Map<String, String> data) throws IOException {
        data = new LinkedHashMap<>(data);
        String vehicle = normalizeVehicle(data.get("vehicle"));
        Vehicle registered = VEHICLES.get(vehicle);
        if (registered == null) throw new IllegalArgumentException("The vehicle registration is not in the vehicle registry.");
        String driver = required(data.get("driver"), "Enter the driver's name.");
        required(data.get("license"), "Enter the driver's license number.");
        String violation = required(data.get("violation"), "Select a violation type.");
        FineRule rule = FINE_TABLE.get(violation);
        if (rule == null) throw new IllegalArgumentException("Select a valid violation type.");
        String location = required(data.get("location"), "Enter the violation location.");
        LocalDate date = date(data.get("date"), "Ticket date");
        if (date.isAfter(LocalDate.now())) throw new IllegalArgumentException("Ticket date cannot be in the future.");
        LocalTime time = time(data.get("time"), "Ticket time");

        data.put("vehicle", vehicle);
        data.put("driver", driver);
        data.put("fine", rule.amount().toPlainString());
        data.put("demeritPoints", Integer.toString(rule.demeritPoints()));
        data.put("ticketTime", time.toString());
        RecordRow ticket = save(TICKET, vehicle + " · " + driver, location, date,
                "Unpaid · " + rule.amount().toPlainString(), data);
        return "Ticket issued successfully. Ticket number: " + ticket.getId()
                + "; fine: " + rule.amount().toPlainString() + "; demerit points: " + rule.demeritPoints() + ".";
    }

    public String saveAccidentReport(Map<String, String> data) throws IOException {
        data = new LinkedHashMap<>(data);
        String location = required(data.get("location"), "Enter the accident location.");
        LocalDate date = date(data.get("date"), "Accident date");
        if (date.isAfter(LocalDate.now())) throw new IllegalArgumentException("Accident date cannot be in the future.");
        LocalTime time = time(data.get("time"), "Accident time");
        required(data.get("vehicles"), "Enter the vehicles involved.");
        String severity = required(data.get("severity"), "Select accident severity.");
        if (!List.of("Minor", "Major", "Fatal").contains(severity))
            throw new IllegalArgumentException("Choose Minor, Major or Fatal severity.");
        required(data.get("injuries"), "Enter injuries (use 'None' if there are none).");
        required(data.get("description"), "Enter an accident description.");

        long priorReports = records.stream().filter(row -> row.getOperation().equals(ACCIDENT)).count();
        String reportNumber = "GD-" + (priorReports + 1);
        boolean fatal = severity.equals("Fatal");
        data.put("reportNumber", reportNumber);
        data.put("accidentTime", time.toString());
        data.put("hotspotUpdated", "true");
        data.put("ocNotified", "true");
        if (fatal) data.put("firRequest", "Duty Officer");
        save(ACCIDENT, reportNumber, location, date,
                fatal ? "FIR requested · Duty Officer notified" : "GD recorded · OC notified", data);
        return fatal
                ? "Accident report " + reportNumber + " saved. Hotspot updated; OC notified; FIR registration requested from the Duty Officer."
                : "Accident report " + reportNumber + " saved. Hotspot updated and OC notified.";
    }

    public String assignDeployment(Map<String, String> data) throws IOException {
        data = new LinkedHashMap<>(data);
        String point = required(data.get("point"), "Select a traffic point.");
        String constable = required(data.get("constable"), "Select a traffic constable.");
        if (!TRAFFIC_POINTS.contains(point)) throw new IllegalArgumentException("Choose a valid traffic point.");
        if (!ON_DUTY_CONSTABLES.contains(constable)) throw new IllegalArgumentException("The constable is not on duty.");
        String shift = required(data.get("shift"), "Select a shift.");
        LocalDate date = date(data.get("date"), "Deployment date");
        if (date.isBefore(LocalDate.now())) throw new IllegalArgumentException("Deployment date cannot be in the past.");

        for (RecordRow row : records) {
            if (!row.getOperation().equals(DEPLOYMENT) || !row.getDate().equals(date.toString())) continue;
            Map<String, String> old = DashboardStore.decode(row.getDetails());
            if (shift.equals(old.get("shift")) && constable.equals(old.get("constable")))
                throw new IllegalArgumentException("This constable is already assigned to another point in this shift.");
        }
        data.put("point", point);
        data.put("constable", constable);
        save(DEPLOYMENT, constable, point, date, shift, data);
        return "Traffic deployment assigned. Deployment table updated.";
    }

    public VehicleLookup lookupVehicle(String registration) {
        String vehicle = normalizeVehicle(registration);
        Vehicle registered = VEHICLES.get(vehicle);
        if (registered == null) throw new IllegalArgumentException("Vehicle not found in the vehicle registry.");
        List<RecordRow> lookupRows = new ArrayList<>();
        lookupRows.add(new RecordRow("", "Vehicle Registry", vehicle, registered.owner(),
                "", "Owner details", "Registered vehicle owner"));
        for (RecordRow row : records) {
            if (!row.getOperation().equals(TICKET)) continue;
            Map<String, String> ticket = DashboardStore.decode(row.getDetails());
            if (!vehicle.equals(ticket.get("vehicle"))) continue;
            lookupRows.add(new RecordRow(row.getId(), "Violation",
                    ticket.getOrDefault("driver", "Driver not recorded"), row.getLocation(), row.getDate(),
                    isPaid(row.getId()) ? "Paid" : "Unpaid",
                    ticket.getOrDefault("violation", "Violation") + " · Fine "
                            + ticket.getOrDefault("fine", "unknown") + " · License "
                            + ticket.getOrDefault("license", "not recorded")));
        }
        return new VehicleLookup(vehicle, registered.owner(), lookupRows, lookupRows.size() == 1);
    }

    public TicketPaymentDetails viewUnpaidTicket(String id) {
        String ticketId = required(id, "Enter the ticket number.");
        RecordRow ticket = records.stream().filter(row -> row.getOperation().equals(TICKET)
                && row.getId().equalsIgnoreCase(ticketId)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Ticket number not found."));
        if (isPaid(ticket.getId())) throw new IllegalArgumentException("This ticket is already paid.");
        Map<String, String> ticketData = DashboardStore.decode(ticket.getDetails());
        return new TicketPaymentDetails(ticket.getId(), ticketData.getOrDefault("vehicle", ""),
                ticketData.getOrDefault("violation", ""), money(ticketData.get("fine"), "Ticket fine"));
    }

    public String recordPayment(Map<String, String> data) throws IOException {
        data = new LinkedHashMap<>(data);
        String ticketId = required(data.get("ticketId"), "Enter the ticket number.");
        RecordRow ticket = records.stream().filter(row -> row.getOperation().equals(TICKET)
                && row.getId().equalsIgnoreCase(ticketId)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Ticket number not found."));
        if (isPaid(ticket.getId())) throw new IllegalArgumentException("This ticket is already paid.");
        Map<String, String> ticketData = DashboardStore.decode(ticket.getDetails());
        BigDecimal due = money(ticketData.get("fine"), "Ticket fine");
        BigDecimal received = money(data.get("amount"), "Amount received");
        if (received.compareTo(due) != 0)
            throw new IllegalArgumentException("Amount received must match the fine exactly: " + due.toPlainString() + ".");
        String method = required(data.get("method"), "Select a payment method.");
        if (!List.of("Cash", "Card", "Online transfer").contains(method))
            throw new IllegalArgumentException("Select a valid payment method.");

        String receipt = nextReceiptId();
        data.put("ticketId", ticket.getId());
        data.put("amount", due.toPlainString());
        data.put("receipt", receipt);
        data.put("paymentTime", LocalDateTime.now().toString());
        save(PAYMENT, ticket.getId(), method, LocalDate.now(), "Paid · " + receipt, data);
        ticket.setStatus("Paid · " + receipt);
        return "Payment recorded. Receipt " + receipt + " for ticket " + ticket.getId()
                + " · " + due.toPlainString() + " · " + method + ".";
    }

    public String publishRoadStatus(Map<String, String> data) throws IOException {
        data = new LinkedHashMap<>(data);
        String road = required(data.get("road"), "Enter the road name.");
        String cause = required(data.get("cause"), "Enter the cause.");
        String status = required(data.get("status"), "Select a road status.");
        if (!List.of("Closed", "Congested", "Diverted").contains(status))
            throw new IllegalArgumentException("Choose Closed, Congested or Diverted.");
        LocalDate clearanceDate = date(data.get("clearanceDate"), "Expected clearance date");
        LocalTime clearanceTime = time(data.get("clearanceTime"), "Expected clearance time");
        String diversion = data.getOrDefault("diversion", "").trim();
        if (status.equals("Diverted") && diversion.isEmpty())
            throw new IllegalArgumentException("Enter the diversion route.");
        data.put("expectedClearance", LocalDateTime.of(clearanceDate, clearanceTime).toString());
        save(ROAD_STATUS, status, road, LocalDate.now(), "Published", data);
        return "Road status published for " + road + " · " + status + ".";
    }

    public String impoundVehicle(Map<String, String> data) throws IOException {
        data = new LinkedHashMap<>(data);
        String vehicle = normalizeVehicle(data.get("vehicle"));
        if (!VEHICLES.containsKey(vehicle)) throw new IllegalArgumentException("Vehicle not found in the vehicle registry.");
        boolean alreadyImpounded = records.stream().filter(row -> row.getOperation().equals(IMPOUND))
                .map(row -> DashboardStore.decode(row.getDetails()).get("vehicle"))
                .anyMatch(vehicle::equals);
        if (alreadyImpounded) throw new IllegalArgumentException("This vehicle is already impounded.");
        String reason = required(data.get("reason"), "Enter the impound reason.");
        String yard = required(data.get("yard"), "Enter the impound yard location.");
        LocalDateTime impoundedAt = LocalDateTime.now();
        data.put("vehicle", vehicle);
        data.put("impoundedAt", impoundedAt.toString());
        save(IMPOUND, vehicle, yard, impoundedAt.toLocalDate(), "Impounded", data);
        return "Vehicle " + vehicle + " impounded at " + yard + " on " + impoundedAt + ".";
    }

    public ReportSummary generateReport(LocalDate from, LocalDate to, String violation) {
        if (from == null || to == null || violation == null || violation.isBlank())
            throw new IllegalArgumentException("Select a start date, end date and violation type.");
        if (from.isAfter(to)) throw new IllegalArgumentException("Start date must not be after end date.");
        int paid = 0;
        int unpaid = 0;
        BigDecimal totalFines = BigDecimal.ZERO;
        BigDecimal paidFines = BigDecimal.ZERO;
        BigDecimal unpaidFines = BigDecimal.ZERO;
        List<RecordRow> matching = new ArrayList<>();
        for (RecordRow row : records) {
            if (!row.getOperation().equals(TICKET)) continue;
            LocalDate ticketDate = LocalDate.parse(row.getDate());
            Map<String, String> ticket = DashboardStore.decode(row.getDetails());
            if (ticketDate.isBefore(from) || ticketDate.isAfter(to)
                    || (!violation.equals("All") && !violation.equals(ticket.get("violation")))) continue;
            BigDecimal fine = money(ticket.get("fine"), "Ticket fine");
            matching.add(row);
            totalFines = totalFines.add(fine);
            if (isPaid(row.getId())) {
                paid++;
                paidFines = paidFines.add(fine);
            } else {
                unpaid++;
                unpaidFines = unpaidFines.add(fine);
            }
        }
        return new ReportSummary(matching, matching.size(), paid, unpaid, totalFines, paidFines, unpaidFines);
    }

    public List<String> getViolationTypes() {
        return List.copyOf(FINE_TABLE.keySet());
    }

    public List<RecordRow> getDeployments() {
        return records.stream().filter(row -> row.getOperation().equals(DEPLOYMENT)).toList();
    }

    public List<RecordRow> getCurrentRoadStatuses() {
        Map<String, RecordRow> latestByRoad = new LinkedHashMap<>();
        for (RecordRow row : records) {
            if (row.getOperation().equals(ROAD_STATUS)) latestByRoad.put(row.getLocation(), row);
        }
        return List.copyOf(latestByRoad.values());
    }

    public static BigDecimal getFineAmount(String violation) {
        FineRule rule = FINE_TABLE.get(violation);
        if (rule == null) throw new IllegalArgumentException("Unknown violation type.");
        return rule.amount();
    }

    private RecordRow save(String operation, String subject, String location, LocalDate date,
                           String status, Map<String, String> data) throws IOException {
        return DashboardStore.record(records, PREFIX, operation, subject, location, date, status, data, file);
    }

    private boolean isPaid(String ticketId) {
        return records.stream().filter(row -> row.getOperation().equals(PAYMENT))
                .map(row -> DashboardStore.decode(row.getDetails()).get("ticketId"))
                .filter(Objects::nonNull).anyMatch(ticketId::equalsIgnoreCase);
    }

    private String nextReceiptId() {
        int next = 1;
        for (RecordRow row : records) {
            if (!row.getOperation().equals(PAYMENT)) continue;
            String receipt = DashboardStore.decode(row.getDetails()).get("receipt");
            if (receipt == null || !receipt.startsWith("RCT-")) continue;
            try {
                next = Math.max(next, Integer.parseInt(receipt.substring(4)) + 1);
            } catch (NumberFormatException ignored) {
                // Ignore older malformed receipt IDs while keeping payment history available.
            }
        }
        return "RCT-" + next;
    }

    private void restoreTicketPaymentStatus() {
        for (RecordRow row : records) {
            if (!row.getOperation().equals(TICKET) || !isPaid(row.getId())) continue;
            String receipt = records.stream().filter(payment -> payment.getOperation().equals(PAYMENT))
                    .map(payment -> DashboardStore.decode(payment.getDetails()))
                    .filter(data -> row.getId().equalsIgnoreCase(data.get("ticketId")))
                    .map(data -> data.get("receipt")).filter(Objects::nonNull).findFirst().orElse("");
            row.setStatus("Paid" + (receipt.isBlank() ? "" : " · " + receipt));
        }
    }

    private static String normalizeVehicle(String value) {
        String vehicle = required(value, "Enter a vehicle registration number.")
                .toUpperCase(Locale.ROOT).replace(' ', '-');
        if (!vehicle.matches("[A-Z]{3}-\\d{4}"))
            throw new IllegalArgumentException("Vehicle registration must use format ABC-1234.");
        return vehicle;
    }

    private static BigDecimal money(String value, String label) {
        try {
            BigDecimal amount = new BigDecimal(required(value, label + " is required."));
            if (amount.signum() <= 0 || amount.scale() > 2)
                throw new IllegalArgumentException(label + " must be positive and have at most two decimal places.");
            return amount.stripTrailingZeros();
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(label + " must be a valid amount.");
        }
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

    public record ReportSummary(List<RecordRow> matchingTickets, int totalTickets, int paidTickets,
                                int unpaidTickets, BigDecimal totalFines, BigDecimal paidFines,
                                BigDecimal unpaidFines) {
        public ReportSummary {
            matchingTickets = List.copyOf(matchingTickets);
        }

        public String message() {
            return "Tickets: " + totalTickets + " · Total fines: " + totalFines.toPlainString()
                    + " · Paid: " + paidTickets + " (" + paidFines.toPlainString() + ")"
                    + " · Unpaid: " + unpaidTickets + " (" + unpaidFines.toPlainString() + ")";
        }
    }

    public record VehicleLookup(String registration, String owner, List<RecordRow> rows, boolean noViolations) {
        public VehicleLookup {
            rows = List.copyOf(rows);
        }

        public String message() {
            return "Vehicle " + registration + " · owner: " + owner
                    + " · violation history: " + (noViolations ? "none" : rows.size() - 1 + " ticket(s)");
        }
    }

    public record TicketPaymentDetails(String ticketId, String vehicle, String violation, BigDecimal fine) {
    }

    private record Vehicle(String registration, String owner) {
    }

    private record FineRule(BigDecimal amount, int demeritPoints) {
    }
}
