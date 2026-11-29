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

    private static final Map<String, Vehicle> VEHICLES = new LinkedHashMap<>();
    private static final Map<String, FineRule> FINE_TABLE = new LinkedHashMap<>();
    private static final List<String> CONSTABLES = new ArrayList<>();
    private static final List<String> TRAFFIC_POINTS = new ArrayList<>();

    static {
        VEHICLES.put("DHK-1234", new Vehicle("DHK-1234", "A. Rahman"));
        VEHICLES.put("CTG-5678", new Vehicle("CTG-5678", "S. Chowdhury"));
        VEHICLES.put("KHL-9012", new Vehicle("KHL-9012", "M. Islam"));

        FINE_TABLE.put("Speeding", new FineRule(new BigDecimal("1500.00"), 3));
        FINE_TABLE.put("Illegal parking", new FineRule(new BigDecimal("500.00"), 1));
        FINE_TABLE.put("Signal violation", new FineRule(new BigDecimal("1000.00"), 3));
        FINE_TABLE.put("No helmet", new FineRule(new BigDecimal("500.00"), 2));
        FINE_TABLE.put("Other", new FineRule(new BigDecimal("1000.00"), 1));

        CONSTABLES.add("TC-104");
        CONSTABLES.add("TC-108");
        CONSTABLES.add("TC-115");
        TRAFFIC_POINTS.add("Central Crossing");
        TRAFFIC_POINTS.add("Station Road");
        TRAFFIC_POINTS.add("Riverside Bridge");
    }

    private final ObservableList<RecordRow> records;
    private final String file;

    public TrafficSergeantModel() {
        this(FILE);
    }

    public TrafficSergeantModel(String file) {
        this.file = file;
        records = DashboardStore.load(file);
        restoreTicketPaymentStatus();
    }

    public ObservableList<RecordRow> getRecords() {
        return records;
    }

    public List<String> getOnDutyConstables() {
        return CONSTABLES;
    }

    public List<String> getTrafficPoints() {
        return TRAFFIC_POINTS;
    }

    public String issueTicket(Map<String, String> data) throws IOException {
        data = new LinkedHashMap<>(data);
        String vehicle = normalizeVehicle(data.get("vehicle"));
        Vehicle owner = VEHICLES.get(vehicle);
        if (owner == null) {
            throw new IllegalArgumentException("The vehicle registration is not in the vehicle registry.");
        }
        required(data.get("driver"), "Enter the driver's name.");
        required(data.get("license"), "Enter the driver's license number.");

        String violation = required(data.get("violation"), "Select a violation type.");
        FineRule fine = FINE_TABLE.get(violation);
        if (fine == null) throw new IllegalArgumentException("Select a valid violation type.");

        String location = required(data.get("location"), "Enter the violation location.");
        LocalDate date = readDate(data.get("date"), "Ticket date");
        if (date.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Ticket date cannot be in the future.");
        }
        LocalTime time = readTime(data.get("time"), "Ticket time");

        data.put("vehicle", vehicle);
        data.put("fine", fine.amount().toPlainString());
        data.put("demeritPoints", Integer.toString(fine.demeritPoints()));
        data.put("ticketTime", time.toString());

        RecordRow ticket = save(TICKET, vehicle + " · " + data.get("driver"),
                location, date, "Unpaid · " + fine.amount().toPlainString(), data);
        return "Ticket issued successfully. Ticket number: " + ticket.getId()
                + "; fine: " + fine.amount().toPlainString()
                + "; demerit points: " + fine.demeritPoints() + ".";
    }

    public String saveAccidentReport(Map<String, String> data) throws IOException {
        data = new LinkedHashMap<>(data);
        String location = required(data.get("location"), "Enter the accident location.");
        LocalDate date = readDate(data.get("date"), "Accident date");
        if (date.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Accident date cannot be in the future.");
        }
        LocalTime time = readTime(data.get("time"), "Accident time");
        required(data.get("vehicles"), "Enter the vehicles involved.");

        String severity = required(data.get("severity"), "Select accident severity.");
        if (!severity.equals("Minor") && !severity.equals("Major") && !severity.equals("Fatal")) {
            throw new IllegalArgumentException("Choose Minor, Major or Fatal severity.");
        }
        required(data.get("injuries"), "Enter injuries (use 'None' if there are none).");
        required(data.get("description"), "Enter an accident description.");

        int accidentCount = 0;
        for (RecordRow row : records) {
            if (row.getOperation().equals(ACCIDENT)) accidentCount++;
        }
        String reportNumber = "GD-" + (accidentCount + 1);
        data.put("reportNumber", reportNumber);
        data.put("accidentTime", time.toString());
        data.put("hotspotUpdated", "true");
        data.put("ocNotified", "true");

        String status = "GD recorded · OC notified";
        if (severity.equals("Fatal")) {
            data.put("firRequest", "Duty Officer");
            status = "FIR requested · Duty Officer notified";
        }

        save(ACCIDENT, reportNumber, location, date, status, data);
        if (severity.equals("Fatal")) {
            return "Accident report " + reportNumber
                    + " saved. Hotspot updated; OC notified; FIR registration requested from the Duty Officer.";
        }
        return "Accident report " + reportNumber
                + " saved. Hotspot updated and OC notified.";
    }

    public String assignDeployment(Map<String, String> data) throws IOException {
        data = new LinkedHashMap<>(data);
        String point = required(data.get("point"), "Select a traffic point.");
        String constable = required(data.get("constable"), "Select a traffic constable.");
        String shift = required(data.get("shift"), "Select a shift.");
        LocalDate date = readDate(data.get("date"), "Deployment date");

        if (!TRAFFIC_POINTS.contains(point)) {
            throw new IllegalArgumentException("Choose a valid traffic point.");
        }
        if (!CONSTABLES.contains(constable)) {
            throw new IllegalArgumentException("The constable is not on duty.");
        }
        if (date.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Deployment date cannot be in the past.");
        }

        for (RecordRow row : records) {
            if (!row.getOperation().equals(DEPLOYMENT)) continue;
            if (!row.getDate().equals(date.toString())) continue;
            Map<String, String> oldData = DashboardStore.decode(row.getDetails());
            if (shift.equals(oldData.get("shift"))
                    && constable.equals(oldData.get("constable"))) {
                throw new IllegalArgumentException(
                        "This constable is already assigned to another point in this shift.");
            }
        }

        save(DEPLOYMENT, constable, point, date, shift, data);
        return "Traffic deployment assigned. Deployment table updated.";
    }

    public VehicleLookup lookupVehicle(String registration) {
        String vehicleNumber = normalizeVehicle(registration);
        Vehicle vehicle = VEHICLES.get(vehicleNumber);
        if (vehicle == null) {
            throw new IllegalArgumentException("Vehicle not found in the vehicle registry.");
        }

        List<RecordRow> lookupRows = new ArrayList<>();
        lookupRows.add(new RecordRow("", "Vehicle Registry", vehicleNumber, vehicle.owner(),
                "", "Owner details", "Registered vehicle owner"));

        for (RecordRow row : records) {
            if (!row.getOperation().equals(TICKET)) continue;
            Map<String, String> ticket = DashboardStore.decode(row.getDetails());
            if (!vehicleNumber.equals(ticket.get("vehicle"))) continue;

            String status = "Unpaid";
            if (isPaid(row.getId())) status = "Paid";
            String details = ticket.get("violation") + " · Fine "
                    + ticket.get("fine") + " · License "
                    + ticket.get("license");
            lookupRows.add(new RecordRow(row.getId(), "Violation",
                    ticket.get("driver"), row.getLocation(), row.getDate(), status, details));
        }
        return new VehicleLookup(vehicleNumber, vehicle.owner(), lookupRows,
                lookupRows.size() == 1);
    }

    public TicketPaymentDetails viewUnpaidTicket(String id) {
        String ticketId = required(id, "Enter the ticket number.");
        RecordRow found = null;
        for (RecordRow row : records) {
            if (row.getOperation().equals(TICKET)
                    && row.getId().equalsIgnoreCase(ticketId)) {
                found = row;
                break;
            }
        }
        if (found == null) throw new IllegalArgumentException("Ticket number not found.");
        if (isPaid(found.getId())) {
            throw new IllegalArgumentException("This ticket is already paid.");
        }

        Map<String, String> ticket = DashboardStore.decode(found.getDetails());
        return new TicketPaymentDetails(found.getId(), ticket.get("vehicle"),
                ticket.get("violation"), readMoney(ticket.get("fine"), "Ticket fine"));
    }

    public String recordPayment(Map<String, String> data) throws IOException {
        data = new LinkedHashMap<>(data);
        String ticketId = required(data.get("ticketId"), "Enter the ticket number.");
        RecordRow found = null;
        for (RecordRow row : records) {
            if (row.getOperation().equals(TICKET)
                    && row.getId().equalsIgnoreCase(ticketId)) {
                found = row;
                break;
            }
        }
        if (found == null) throw new IllegalArgumentException("Ticket number not found.");
        if (isPaid(found.getId())) {
            throw new IllegalArgumentException("This ticket is already paid.");
        }

        Map<String, String> ticket = DashboardStore.decode(found.getDetails());
        BigDecimal fine = readMoney(ticket.get("fine"), "Ticket fine");
        BigDecimal received = readMoney(data.get("amount"), "Amount received");
        if (received.compareTo(fine) != 0) {
            throw new IllegalArgumentException(
                    "Amount received must match the fine exactly: " + fine.toPlainString() + ".");
        }

        String method = required(data.get("method"), "Select a payment method.");
        if (!method.equals("Cash") && !method.equals("Card")
                && !method.equals("Online transfer")) {
            throw new IllegalArgumentException("Select a valid payment method.");
        }

        String receipt = nextReceiptId();
        data.put("ticketId", found.getId());
        data.put("amount", fine.toPlainString());
        data.put("receipt", receipt);
        data.put("paymentTime", LocalDateTime.now().toString());
        save(PAYMENT, found.getId(), method, LocalDate.now(),
                "Paid · " + receipt, data);
        found.setStatus("Paid · " + receipt);
        return "Payment recorded. Receipt " + receipt + " for ticket " + found.getId()
                + " · " + fine.toPlainString() + " · " + method + ".";
    }

    public String publishRoadStatus(Map<String, String> data) throws IOException {
        data = new LinkedHashMap<>(data);
        String road = required(data.get("road"), "Enter the road name.");
        String cause = required(data.get("cause"), "Enter the cause.");
        String status = required(data.get("status"), "Select a road status.");
        if (!status.equals("Closed") && !status.equals("Congested")
                && !status.equals("Diverted")) {
            throw new IllegalArgumentException("Choose Closed, Congested or Diverted.");
        }

        LocalDate clearanceDate = readDate(data.get("clearanceDate"),
                "Expected clearance date");
        LocalTime clearanceTime = readTime(data.get("clearanceTime"),
                "Expected clearance time");
        String diversion = data.get("diversion");
        if (diversion == null) diversion = "";
        diversion = diversion.trim();
        if (status.equals("Diverted") && diversion.isEmpty()) {
            throw new IllegalArgumentException("Enter the diversion route.");
        }

        data.put("expectedClearance",
                LocalDateTime.of(clearanceDate, clearanceTime).toString());
        save(ROAD_STATUS, status, road, LocalDate.now(), "Published", data);
        return "Road status published for " + road + " · " + status + ".";
    }

    public String impoundVehicle(Map<String, String> data) throws IOException {
        data = new LinkedHashMap<>(data);
        String vehicle = normalizeVehicle(data.get("vehicle"));
        if (!VEHICLES.containsKey(vehicle)) {
            throw new IllegalArgumentException("Vehicle not found in the vehicle registry.");
        }
        for (RecordRow row : records) {
            if (row.getOperation().equals(IMPOUND)) {
                Map<String, String> oldData = DashboardStore.decode(row.getDetails());
                if (vehicle.equals(oldData.get("vehicle"))) {
                    throw new IllegalArgumentException("This vehicle is already impounded.");
                }
            }
        }

        String reason = required(data.get("reason"), "Enter the impound reason.");
        String yard = required(data.get("yard"), "Enter the impound yard location.");
        LocalDateTime impoundTime = LocalDateTime.now();
        data.put("vehicle", vehicle);
        data.put("impoundedAt", impoundTime.toString());
        save(IMPOUND, vehicle, yard, impoundTime.toLocalDate(), "Impounded", data);
        return "Vehicle " + vehicle + " impounded at " + yard
                + " on " + impoundTime + ".";
    }

    public ReportSummary generateReport(LocalDate from, LocalDate to, String violation) {
        if (from == null || to == null || violation == null || violation.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Select a start date, end date and violation type.");
        }
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("Start date must not be after end date.");
        }

        int paid = 0;
        int unpaid = 0;
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal paidTotal = BigDecimal.ZERO;
        BigDecimal unpaidTotal = BigDecimal.ZERO;
        List<RecordRow> matching = new ArrayList<>();

        for (RecordRow row : records) {
            if (!row.getOperation().equals(TICKET)) continue;
            LocalDate ticketDate = LocalDate.parse(row.getDate());
            Map<String, String> ticket = DashboardStore.decode(row.getDetails());
            String ticketViolation = ticket.get("violation");

            if (ticketDate.isBefore(from) || ticketDate.isAfter(to)) continue;
            if (!violation.equals("All") && !violation.equals(ticketViolation)) continue;

            BigDecimal fine = readMoney(ticket.get("fine"), "Ticket fine");
            matching.add(row);
            total = total.add(fine);
            if (isPaid(row.getId())) {
                paid++;
                paidTotal = paidTotal.add(fine);
            } else {
                unpaid++;
                unpaidTotal = unpaidTotal.add(fine);
            }
        }
        return new ReportSummary(matching, matching.size(), paid, unpaid,
                total, paidTotal, unpaidTotal);
    }

    public List<String> getViolationTypes() {
        return new ArrayList<>(FINE_TABLE.keySet());
    }

    public List<RecordRow> getDeployments() {
        List<RecordRow> result = new ArrayList<>();
        for (RecordRow row : records) {
            if (row.getOperation().equals(DEPLOYMENT)) result.add(row);
        }
        return result;
    }

    public List<RecordRow> getCurrentRoadStatuses() {
        Map<String, RecordRow> latest = new LinkedHashMap<>();
        for (RecordRow row : records) {
            if (row.getOperation().equals(ROAD_STATUS)) {
                latest.put(row.getLocation(), row);
            }
        }
        return new ArrayList<>(latest.values());
    }

    public static BigDecimal getFineAmount(String violation) {
        FineRule fine = FINE_TABLE.get(violation);
        if (fine == null) throw new IllegalArgumentException("Unknown violation type.");
        return fine.amount();
    }

    private RecordRow save(String operation, String subject, String location,
                           LocalDate date, String status, Map<String, String> data)
            throws IOException {
        return DashboardStore.record(records, PREFIX, operation, subject, location,
                date, status, data, file);
    }

    private boolean isPaid(String ticketId) {
        for (RecordRow row : records) {
            if (!row.getOperation().equals(PAYMENT)) continue;
            Map<String, String> data = DashboardStore.decode(row.getDetails());
            String paidTicketId = data.get("ticketId");
            if (ticketId.equalsIgnoreCase(paidTicketId)) return true;
        }
        return false;
    }

    private String nextReceiptId() {
        int number = 1;
        for (RecordRow row : records) {
            if (!row.getOperation().equals(PAYMENT)) continue;
            Map<String, String> data = DashboardStore.decode(row.getDetails());
            String receipt = data.get("receipt");
            if (receipt != null && receipt.startsWith("RCT-")) {
                try {
                    int oldNumber = Integer.parseInt(receipt.substring(4));
                    if (oldNumber >= number) number = oldNumber + 1;
                } catch (NumberFormatException ignored) {
                    // Ignore malformed old receipt numbers.
                }
            }
        }
        return "RCT-" + number;
    }

    private void restoreTicketPaymentStatus() {
        for (RecordRow ticket : records) {
            if (!ticket.getOperation().equals(TICKET)) continue;
            if (!isPaid(ticket.getId())) continue;

            String receipt = "";
            for (RecordRow payment : records) {
                if (!payment.getOperation().equals(PAYMENT)) continue;
                Map<String, String> data = DashboardStore.decode(payment.getDetails());
                if (ticket.getId().equalsIgnoreCase(data.get("ticketId"))) {
                    receipt = data.get("receipt");
                    break;
                }
            }
            if (receipt == null) receipt = "";
            if (receipt.isEmpty()) ticket.setStatus("Paid");
            else ticket.setStatus("Paid · " + receipt);
        }
    }

    private static String normalizeVehicle(String value) {
        String vehicle = required(value, "Enter a vehicle registration number.");
        vehicle = vehicle.toUpperCase(Locale.ROOT).replace(" ", "-");
        if (!vehicle.matches("[A-Z]{3}-[0-9]{4}")) {
            throw new IllegalArgumentException(
                    "Vehicle registration must use format ABC-1234.");
        }
        return vehicle;
    }

    private static BigDecimal readMoney(String value, String label) {
        try {
            String text = required(value, label + " is required.");
            BigDecimal amount = new BigDecimal(text);
            if (amount.signum() <= 0 || amount.scale() > 2) {
                throw new IllegalArgumentException(
                        label + " must be positive and have at most two decimal places.");
            }
            return amount.stripTrailingZeros();
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(label + " must be a valid amount.");
        }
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
            throw new IllegalArgumentException(
                    label + " must use 24-hour HH:mm format.");
        }
    }

    public record ReportSummary(List<RecordRow> matchingTickets, int totalTickets,
                                int paidTickets, int unpaidTickets, BigDecimal totalFines,
                                BigDecimal paidFines, BigDecimal unpaidFines) {
        public String message() {
            return "Tickets: " + totalTickets
                    + " · Total fines: " + totalFines.toPlainString()
                    + " · Paid: " + paidTickets + " (" + paidFines.toPlainString() + ")"
                    + " · Unpaid: " + unpaidTickets + " (" + unpaidFines.toPlainString() + ")";
        }
    }

    public record VehicleLookup(String registration, String owner,
                                List<RecordRow> rows, boolean noViolations) {
        public String message() {
            return "Vehicle " + registration + " · owner: " + owner
                    + " · violation history: "
                    + (noViolations ? "none" : (rows.size() - 1) + " ticket(s)");
        }
    }

    public record TicketPaymentDetails(String ticketId, String vehicle,
                                       String violation, BigDecimal fine) {
    }

    private record Vehicle(String registration, String owner) {
    }

    private record FineRule(BigDecimal amount, int demeritPoints) {
    }
}
