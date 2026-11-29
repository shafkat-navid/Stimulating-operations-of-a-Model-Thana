package com.example.modelthana.jobayar;

import com.example.modelthana.shah.model.GoalModel;
import com.example.modelthana.shah.model.ThanaDataStore;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public abstract class CustodianGoalModel extends GoalModel {
    protected enum Goal { REGISTER, ADMIT, RELEASE, CUSTODY, HEADCOUNT, PROPERTY, DISPOSE, REPORT }
    private final Goal goal;

    protected CustodianGoalModel(Goal goal) { this.goal = goal; }

    @Override public final String title() {
        return switch (goal) {
            case REGISTER -> "Register evidence";
            case ADMIT -> "Lockup admission";
            case RELEASE -> "Release or transfer a detainee";
            case CUSTODY -> "Issue or return evidence";
            case HEADCOUNT -> "Conduct daily lockup headcount";
            case PROPERTY -> "Record detainee property";
            case DISPOSE -> "Dispose or return evidence";
            case REPORT -> "Evidence and lockup inventory report";
        };
    }

    @Override public final String actionLabel() {
        return switch (goal) {
            case REGISTER -> "Register"; case ADMIT -> "Admit"; case RELEASE -> "Release";
            case CUSTODY, PROPERTY -> "Save"; case HEADCOUNT -> "Submit Count";
            case DISPOSE -> "Confirm"; case REPORT -> "Generate Report";
        };
    }

    @Override public final List<Field> fields() {
        return switch (goal) {
            case REGISTER -> {
                String[] requests = data.records("Evidence Requests").stream()
                        .filter(r -> !"Registered".equalsIgnoreCase(r.getOrDefault("Status", "")))
                        .map(CustodianGoalModel::requestLabel).toArray(String[]::new);
                if (requests.length == 0) requests = new String[]{"No pending submissions"};
                yield List.of(choice("request", "Pending IO Submission", requests),
                        text("fir", "FIR No"), text("evidenceId", "Evidence ID"),
                        text("description", "Item Description"),
                        choice("category", "Category", "Weapon", "Document", "Digital", "Biological", "Other"),
                        number("quantity", "Quantity"), text("receivedFrom", "Received From"),
                        date("receivedDate", "Received Date"), text("location", "Storage Location"));
            }
            case ADMIT -> {
                String[] cells = data.records("Lockup Cells").stream()
                        .map(row -> row.getOrDefault("Cell No", "")).filter(s -> !s.isBlank()).toArray(String[]::new);
                if (cells.length == 0) cells = new String[]{"No cells configured"};
                yield List.of(text("name", "Detainee Name"), number("age", "Age"),
                        choice("gender", "Gender", "Female", "Male", "Other"), text("fir", "FIR No"),
                        text("reason", "Reason"), text("time", "Admission Date and Time (yyyy-MM-ddTHH:mm)"),
                        choice("cell", "Cell No", cells));
            }
            case RELEASE -> List.of(text("name", "Detainee Name"), text("fir", "FIR No"),
                    choice("type", "Release Type", "Bail", "Court Transfer", "Released by Order"),
                    text("reference", "Order / Transfer Reference"));
            case CUSTODY -> List.of(text("evidenceId", "Evidence ID"),
                    choice("action", "Action", "Issue", "Return"), text("person", "Person"), text("purpose", "Purpose"));
            case HEADCOUNT -> {
                List<Field> list = new ArrayList<>();
                List<Map<String, String>> cells = data.records("Lockup Cells");
                for (int i = 0; i < cells.size(); i++) list.add(number("cell" + i,
                        cells.get(i).getOrDefault("Cell No", "") + " counted"));
                yield list;
            }
            case PROPERTY -> List.of(text("name", "Detainee Name"), text("fir", "FIR No"),
                    note("items", "Item List"), number("quantity", "Quantity"));
            case DISPOSE -> List.of(text("evidenceId", "Evidence ID"),
                    choice("type", "Disposal Type", "Return to Owner", "Destroy", "Transfer to Court"),
                    note("remarks", "Remarks"));
            case REPORT -> List.of(choice("type", "Report Type", "Evidence", "Lockup"),
                    date("from", "From Date"), date("to", "To Date"));
        };
    }

    @Override protected final String process(Map<String, String> v) {
        return switch (goal) {
            case REGISTER -> register(v); case ADMIT -> admit(v); case RELEASE -> release(v);
            case CUSTODY -> custody(v); case HEADCOUNT -> headcount(v);
            case PROPERTY -> property(v); case DISPOSE -> dispose(v); case REPORT -> report(v);
        };
    }

    @Override public final List<String> records(Map<String, String> v) {
        return switch (goal) {
            case REGISTER -> {
                List<Map<String, String>> pending = data.records("Evidence Requests").stream()
                        .filter(r -> !"Registered".equalsIgnoreCase(r.getOrDefault("Status", ""))).toList();
                yield pending.isEmpty() ? List.of("No pending evidence submissions from IOs.") : lines(pending);
            }
            case ADMIT, RELEASE -> lines(currentDetainees());
            case CUSTODY -> lines(data.records("Custody Log").stream().filter(r -> value(v, "evidenceId").isBlank()
                    || value(v, "evidenceId").equalsIgnoreCase(r.getOrDefault("Evidence ID", ""))).toList());
            case HEADCOUNT -> lines(data.records("Lockup Headcounts"));
            case PROPERTY -> lines(data.recordsForCase("Detainee Property", value(v, "fir")));
            case DISPOSE -> lines(data.records("Evidence").stream().filter(r -> value(v, "evidenceId").isBlank()
                    || value(v, "evidenceId").equalsIgnoreCase(r.getOrDefault("Evidence ID", ""))).toList());
            case REPORT -> inventory(v);
        };
    }

    @Override public final Map<String, Number> chartData(Map<String, String> values) {
        if (goal != Goal.REPORT) return Map.of();
        Map<String, Number> result = new LinkedHashMap<>();
        List<String> rows = inventory(values);
        for (int i = 1; i < rows.size(); i++) {
            String row = rows.get(i);
            int split = row.indexOf(": ");
            if (split < 0) continue;
            try { result.put(row.substring(0, split), Integer.parseInt(row.substring(split + 2))); }
            catch (NumberFormatException ignored) { /* Record details are not totals. */ }
        }
        return result;
    }

    private String register(Map<String, String> v) {
        String fir = value(v, "fir"), id = value(v, "evidenceId");
        String selection = value(v, "request");
        Map<String, String> request = data.records("Evidence Requests").stream()
                .filter(r -> !"Registered".equalsIgnoreCase(r.getOrDefault("Status", "")))
                .filter(r -> requestLabel(r).equals(selection)).findFirst().orElse(null);
        if (request == null) return "Select a pending evidence submission from an IO.";
        if (!fir.equalsIgnoreCase(request.getOrDefault("FIR", ""))
                || !value(v, "description").equalsIgnoreCase(request.getOrDefault("Description", ""))) {
            return "The FIR and description must match the selected IO submission.";
        }
        if (data.findCase(fir) == null) return "The FIR does not exist.";
        if (data.exists("Evidence", "Evidence ID", id)) return "That Evidence ID is already registered.";
        int quantity = positive(v, "quantity");
        if (quantity < 1) return "Quantity must be a positive whole number.";
        data.add("Evidence", Map.ofEntries(Map.entry("FIR", fir), Map.entry("Evidence ID", id),
                Map.entry("Description", value(v, "description")), Map.entry("Type", value(v, "category")),
                Map.entry("Quantity", Integer.toString(quantity)), Map.entry("Received From", value(v, "receivedFrom")),
                Map.entry("Received Date", value(v, "receivedDate")), Map.entry("Storage Location", value(v, "location")),
                Map.entry("Custody", "Registered and in custody"), Map.entry("Status", "In Custody")));
        data.add("Custody Log", Map.of("Evidence ID", id, "Action", "Registered",
                "Person", value(v, "receivedFrom"), "Purpose", "Initial evidence registration",
                "Time", LocalDateTime.now().toString()));
        data.updateFirstMatchingRecord("Evidence Requests", Map.of("FIR", fir,
                "Description", value(v, "description")), Map.of("Status", "Registered", "Evidence ID", id));
        audit("Register evidence", id);
        return "Evidence registered successfully.";
    }

    private String admit(Map<String, String> v) {
        String fir = value(v, "fir"), cell = value(v, "cell");
        if (data.findCase(fir) == null) return "The FIR does not exist.";
        int age = positive(v, "age");
        if (age < 1) return "Age must be a positive whole number.";
        try { LocalDateTime.parse(value(v, "time")); }
        catch (RuntimeException e) { return "Enter admission date and time in yyyy-MM-ddTHH:mm format."; }
        Map<String, String> cellRow = data.records("Lockup Cells").stream()
                .filter(r -> cell.equalsIgnoreCase(r.getOrDefault("Cell No", ""))).findFirst().orElse(null);
        if (cellRow == null) return "The selected cell does not exist.";
        if (occupancy(cell) >= Integer.parseInt(cellRow.getOrDefault("Capacity", "0"))) {
            return "The selected cell has no free capacity.";
        }
        data.add("Lockup Detainees", Map.of("Detainee Name", value(v, "name"), "Age", Integer.toString(age),
                "Gender", value(v, "gender"), "FIR", fir, "Reason", value(v, "reason"),
                "Admission Date and Time", value(v, "time"), "Cell No", cell, "Status", "In Lockup"));
        audit("Lockup admission", value(v, "name") + " / " + fir);
        return "Detainee admitted successfully.";
    }

    private String release(Map<String, String> v) {
        String fir = value(v, "fir"), name = value(v, "name"), type = value(v, "type"), ref = value(v, "reference");
        if (!isCurrentDetainee(name, fir)) return "The selected detainee is not currently in lockup.";
        boolean order = data.records("Court Orders").stream().anyMatch(r -> fir.equalsIgnoreCase(r.getOrDefault("FIR", ""))
                && ref.equalsIgnoreCase(r.getOrDefault("Reference", ""))
                && ("Released by Order".equals(type) || ("Bail".equals(type) && "Bail".equalsIgnoreCase(r.get("Type")))));
        boolean transfer = "Court Transfer".equals(type) && data.records("Prisoner Transfers").stream()
                .anyMatch(r -> fir.equalsIgnoreCase(r.getOrDefault("FIR", ""))
                        && ref.equalsIgnoreCase(r.getOrDefault("Reference", ""))
                        && "Approved".equalsIgnoreCase(r.getOrDefault("Status", "")));
        if (!order && !transfer) return "A matching valid court order or approved transfer must exist before release.";
        data.updateFirstMatchingRecord("Lockup Detainees", Map.of("FIR", fir, "Detainee Name", name),
                Map.of("Status", "Released", "Release Type", type, "Order Reference", ref,
                        "Release Time", LocalDateTime.now().toString()));
        audit("Lockup release", name + " / " + fir + " / " + type);
        return "Detainee release recorded and cell occupancy updated.";
    }

    private String custody(Map<String, String> v) {
        String id = value(v, "evidenceId");
        Map<String, String> evidence = data.records("Evidence").stream()
                .filter(r -> id.equalsIgnoreCase(r.getOrDefault("Evidence ID", ""))).findFirst().orElse(null);
        if (evidence == null) return "The Evidence ID does not exist.";
        if (!"In Custody".equals(evidence.getOrDefault("Status", "In Custody"))) return "This evidence item has been disposed of.";
        String latest = data.records("Custody Log").stream()
                .filter(r -> id.equalsIgnoreCase(r.getOrDefault("Evidence ID", "")))
                .max(Comparator.comparing(r -> r.getOrDefault("Time", "")))
                .map(r -> r.getOrDefault("Action", "Registered")).orElse("Registered");
        String action = value(v, "action");
        if ("Issue".equals(action) && "Issue".equals(latest)) return "An issued item cannot be issued again before return.";
        if ("Return".equals(action) && !"Issue".equals(latest)) return "The evidence item must be issued before return.";
        data.add("Custody Log", Map.of("Evidence ID", id, "Action", action, "Person", value(v, "person"),
                "Purpose", value(v, "purpose"), "Time", LocalDateTime.now().toString()));
        data.updateFirstRecord("Evidence", "Evidence ID", id,
                Map.of("Custody", "Issue".equals(action) ? "Issued" : "Registered and in custody"));
        audit("Evidence " + action.toLowerCase(), id);
        return action + " entry saved to the chain of custody log.";
    }

    private String headcount(Map<String, String> v) {
        List<Map<String, String>> cells = data.records("Lockup Cells");
        StringBuilder summary = new StringBuilder();
        boolean mismatch = false;
        for (int i = 0; i < cells.size(); i++) {
            String cell = cells.get(i).getOrDefault("Cell No", "");
            int count = nonnegative(v, "cell" + i);
            if (count < 0) return "Count for " + cell + " must be a non-negative whole number.";
            int recorded = occupancy(cell), differs = count == recorded ? 0 : 1;
            mismatch |= differs != 0;
            data.add("Lockup Headcounts", Map.of("Cell No", cell, "Counted", "" + count, "Recorded", "" + recorded,
                    "Mismatch", Boolean.toString(differs != 0), "Time", LocalDateTime.now().toString()));
            summary.append(cell).append(": counted ").append(count).append(", recorded ").append(recorded)
                    .append(differs != 0 ? " — MISMATCH. " : " — matched. ");
        }
        audit("Daily headcount", mismatch ? "Mismatch flagged" : "All cells matched");
        return summary.toString().trim();
    }

    private String property(Map<String, String> v) {
        String name = value(v, "name"), fir = value(v, "fir");
        if (!isCurrentDetainee(name, fir)) return "The detainee is not currently in lockup.";
        int quantity = positive(v, "quantity");
        if (quantity < 1) return "Quantity must be a positive whole number.";
        data.add("Detainee Property", Map.of("Detainee Name", name, "FIR", fir, "Items", value(v, "items"),
                "Quantity", "" + quantity, "Receipt Time", LocalDateTime.now().toString()));
        audit("Record detainee property", name + " / " + fir);
        return "Property record saved. Receipt: " + name + " / " + fir + " / " + quantity + " item(s).";
    }

    private String dispose(Map<String, String> v) {
        String id = value(v, "evidenceId");
        Map<String, String> item = data.records("Evidence").stream()
                .filter(r -> id.equalsIgnoreCase(r.getOrDefault("Evidence ID", ""))).findFirst().orElse(null);
        if (item == null) return "The Evidence ID does not exist.";
        String fir = item.getOrDefault("FIR", "");
        ThanaDataStore.CaseFile caseFile = data.findCase(fir);
        boolean closed = caseFile != null && List.of("Closed", "Disposed").contains(caseFile.status());
        boolean order = data.records("Court Orders").stream().anyMatch(r ->
                fir.equalsIgnoreCase(r.getOrDefault("FIR", ""))
                        && r.getOrDefault("Type", "").toLowerCase().contains("disposal"));
        if (!closed && !order) return "The linked case must be closed or have a court disposal order.";
        if (!"In Custody".equals(item.getOrDefault("Status", "In Custody"))) return "This evidence item is not available for disposal.";
        String type = value(v, "type");
        data.updateFirstRecord("Evidence", "Evidence ID", id, Map.of("Status", type, "Custody", type));
        data.add("Custody Log", Map.of("Evidence ID", id, "Action", "Disposed", "Disposal Type", type,
                "Person", "Evidence & Lockup Custodian", "Purpose", value(v, "remarks"),
                "Time", LocalDateTime.now().toString()));
        audit("Evidence disposal", id + " / " + type);
        return "Evidence status and custody log updated: " + type + ".";
    }

    private String report(Map<String, String> v) {
        LocalDate from = LocalDate.parse(value(v, "from")), to = LocalDate.parse(value(v, "to"));
        if (to.isBefore(from)) return "The end date must be on or after the start date.";
        return "Inventory report generated.";
    }

    private List<String> inventory(Map<String, String> v) {
        if (value(v, "from").isBlank() || value(v, "to").isBlank()) return List.of("Select a report type and date range.");
        LocalDate from, to;
        try { from = LocalDate.parse(value(v, "from")); to = LocalDate.parse(value(v, "to")); }
        catch (RuntimeException e) { return List.of("Enter a valid date range."); }
        if (to.isBefore(from)) return List.of("The end date must be on or after the start date.");
        boolean evidence = "Evidence".equals(value(v, "type"));
        String category = evidence ? "Evidence" : "Lockup Detainees";
        String dateField = evidence ? "Received Date" : "Admission Date and Time";
        String groupField = evidence ? "Type" : "Cell No";
        List<Map<String, String>> matches = data.records(category).stream().filter(r -> {
            try {
                LocalDate date = LocalDate.parse(r.getOrDefault(dateField, "").substring(0, 10));
                return !date.isBefore(from) && !date.isAfter(to) && (evidence || "In Lockup".equals(r.get("Status")));
            } catch (RuntimeException e) { return false; }
        }).toList();
        Map<String, Integer> totals = new LinkedHashMap<>();
        for (Map<String, String> row : matches) {
            int count = 1;
            if (evidence) try { count = Integer.parseInt(row.getOrDefault("Quantity", "1")); }
            catch (NumberFormatException ignored) { count = 1; }
            totals.merge(row.getOrDefault(groupField, "Unspecified"), count, Integer::sum);
        }
        List<String> result = new ArrayList<>();
        result.add(evidence ? "Evidence inventory totals by category:" : "Current detainees by cell:");
        if (totals.isEmpty()) result.add("No matching records.");
        totals.forEach((key, count) -> result.add(key + ": " + count));
        result.addAll(lines(matches));
        return result;
    }

    private List<Map<String, String>> currentDetainees() {
        return data.records("Lockup Detainees").stream().filter(r -> "In Lockup".equals(r.get("Status"))).toList();
    }
    private boolean isCurrentDetainee(String name, String fir) {
        return currentDetainees().stream().anyMatch(r -> name.equalsIgnoreCase(r.getOrDefault("Detainee Name", ""))
                && fir.equalsIgnoreCase(r.getOrDefault("FIR", "")));
    }
    private int occupancy(String cell) {
        return (int) currentDetainees().stream().filter(r -> cell.equalsIgnoreCase(r.getOrDefault("Cell No", ""))).count();
    }
    private int positive(Map<String, String> values, String key) {
        try { int result = Integer.parseInt(value(values, key)); return result > 0 ? result : -1; }
        catch (NumberFormatException e) { return -1; }
    }
    private int nonnegative(Map<String, String> values, String key) {
        try { int result = Integer.parseInt(value(values, key)); return result >= 0 ? result : -1; }
        catch (NumberFormatException e) { return -1; }
    }
    private void audit(String action, String record) {
        data.add("Audit Logs", Map.of("Time", LocalDateTime.now().toString(),
                "User", "Evidence & Lockup Custodian", "Action", action, "Record Affected", record));
    }
    private static String requestLabel(Map<String, String> request) {
        return request.getOrDefault("FIR", "") + " — " + request.getOrDefault("Description", "");
    }
}