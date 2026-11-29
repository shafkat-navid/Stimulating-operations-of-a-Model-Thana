package com.example.modelthana.jobayar;

import com.example.modelthana.shah.model.GoalModel;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public abstract class AdministratorGoalModel extends GoalModel {
    protected enum Goal { CREATE, PERMISSIONS, RESET, ACCOUNT, AUDIT, BACKUP, SETTINGS, REPORT }
    private static final SecureRandom RANDOM = new SecureRandom();
    private final Goal goal;

    protected AdministratorGoalModel(Goal goal) { this.goal = goal; }

    @Override public final String title() {
        return switch (goal) {
            case CREATE -> "Create a user account";
            case PERMISSIONS -> "Manage roles and permissions";
            case RESET -> "Reset a user password";
            case ACCOUNT -> "Deactivate or reactivate an account";
            case AUDIT -> "View audit logs";
            case BACKUP -> "Back up and restore system data";
            case SETTINGS -> "Configure station settings";
            case REPORT -> "Generate system usage report";
        };
    }

    @Override public final String actionLabel() {
        return switch (goal) {
            case CREATE -> "Create";
            case PERMISSIONS -> "Save Permissions";
            case RESET -> "Reset Password";
            case ACCOUNT -> "Update Account";
            case AUDIT -> "Apply Filters";
            case BACKUP -> "Run Backup / Restore";
            case SETTINGS -> "Save Setting";
            case REPORT -> "Generate / Export Report";
        };
    }

    @Override public final List<Field> fields() {
        return switch (goal) {
            case CREATE -> List.of(text("name", "Full Name"), text("username", "Username (4 digits)"),
                    choice("role", "Role", "Administrator", "Investigation Officer", "Evidence & Lockup Custodian",
                            "Court Liaison Officer", "Patrol Constable", "Traffic Sergeant"),
                    text("badge", "Badge No"), text("email", "Email"), password("password", "Temporary Password"));
            case PERMISSIONS -> List.of(choice("role", "Role", "Administrator", "Investigation Officer",
                            "Evidence & Lockup Custodian", "Court Liaison Officer", "Patrol Constable", "Traffic Sergeant"),
                    note("permissions", "Permissions (one per line)"));
            case RESET -> List.of(text("username", "Username"), password("password", "New Temporary Password"));
            case ACCOUNT -> List.of(text("query", "Username or Badge No"),
                    choice("action", "Account Action", "Deactivate", "Activate"));
            case AUDIT -> List.of(optionalDate("from", "From Date"), optionalDate("to", "To Date"),
                    optionalText("user", "User (optional)"), optionalText("action", "Action Type (optional)"));
            case BACKUP -> List.of(choice("action", "Operation", "Create Backup", "Restore Backup"),
                    optionalText("path", "Backup file path (optional for create)"));
            case SETTINGS -> List.of(choice("group", "Setting Group", "Complaint Categories", "Violation Types",
                            "Fine Amounts", "Patrol Zones", "Lockup Cells"),
                    text("name", "Entry Name"), text("value", "Entry Value / Fine Amount / Capacity"));
            case REPORT -> List.of(choice("month", "Month", "1", "2", "3", "4", "5", "6",
                            "7", "8", "9", "10", "11", "12"),
                    number("year", "Year"), optionalText("path", "Export CSV path (optional)"));
        };
    }

    @Override protected final String process(Map<String, String> values) {
        return switch (goal) {
            case CREATE -> create(values); case PERMISSIONS -> permissions(values);
            case RESET -> reset(values); case ACCOUNT -> account(values); case AUDIT -> filterAudit(values);
            case BACKUP -> backup(values); case SETTINGS -> settings(values); case REPORT -> report(values);
        };
    }

    @Override public final List<String> records(Map<String, String> values) {
        return switch (goal) {
            case CREATE -> safeAccounts();
            case PERMISSIONS -> lines(data.records("Role Permissions"));
            case RESET, ACCOUNT -> safeAccountSummary();
            case AUDIT -> auditRows(values);
            case BACKUP -> lines(data.records("Backups"));
            case SETTINGS -> lines(data.records("Station Settings"));
            case REPORT -> usageReport(values);
        };
    }

    @Override public final Map<String, Number> chartData(Map<String, String> values) {
        if (goal != Goal.REPORT) return Map.of();
        Map<String, Number> chart = new LinkedHashMap<>();
        for (String line : usageReport(values)) {
            int split = line.indexOf(": ");
            if (split < 0) continue;
            try { chart.put(line.substring(0, split), Long.parseLong(line.substring(split + 2))); }
            catch (NumberFormatException ignored) { /* Month label is not a chart value. */ }
        }
        return chart;
    }

    private String create(Map<String, String> v) {
        String username = value(v, "username"), badge = value(v, "badge"), email = value(v, "email");
        String rawPassword = value(v, "password");
        if (!username.matches("\\d{4}")) return "Username must contain exactly four digits.";
        if (!email.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) return "Enter a valid email address.";
        if (!strongPassword(rawPassword)) return "Password must be 12+ characters with uppercase, lowercase, a number, and a symbol.";
        List<Map<String, String>> users = data.records("User Accounts");
        if (users.stream().anyMatch(r -> username.equalsIgnoreCase(r.getOrDefault("Username", "")))) {
            return "That username is already in use.";
        }
        if (users.stream().anyMatch(r -> badge.equalsIgnoreCase(r.getOrDefault("Badge No", "")))) {
            return "That badge number is already in use.";
        }
        try {
            Map<String, String> account = new LinkedHashMap<>(Map.of("Full Name", value(v, "name"),
                    "Username", username, "Role", value(v, "role"), "Badge No", badge, "Email", email,
                    "Status", "Active", "Change at next login", "true", "Created", LocalDateTime.now().toString()));
            account.putAll(hashPassword(rawPassword));
            data.add("User Accounts", account);
        } catch (GeneralSecurityException e) { return "The temporary password could not be securely stored."; }
        audit("Create user account", username + " / " + value(v, "role"));
        return "User created successfully.";
    }

    private String permissions(Map<String, String> v) {
        String role = value(v, "role");
        List<String> items = value(v, "permissions").lines().map(String::trim).filter(s -> !s.isEmpty()).distinct().toList();
        if (items.isEmpty()) return "A role must have at least one permission.";
        if ("Administrator".equals(role) && activeAdmins() < 1) return "At least one active Administrator account must remain.";
        Map<String, String> record = Map.of("Role", role, "Permissions", String.join(", ", items));
        if (data.exists("Role Permissions", "Role", role)) {
            data.updateFirstRecord("Role Permissions", "Role", role, record);
        } else data.add("Role Permissions", record);
        audit("Update role permissions", role);
        return "Permissions saved for " + role + ".";
    }

    private String reset(Map<String, String> v) {
        String username = value(v, "username"), raw = value(v, "password");
        if (!strongPassword(raw)) return "Password must be 12+ characters with uppercase, lowercase, a number, and a symbol.";
        Map<String, String> user = findUser("Username", username);
        if (user == null) return "The user account does not exist.";
        if (!"Active".equals(user.getOrDefault("Status", ""))) return "The user account is not active.";
        try {
            data.updateFirstRecord("User Accounts", "Username", username,
                    hashPassword(raw));
        } catch (GeneralSecurityException e) { return "The temporary password could not be securely stored."; }
        audit("Reset user password", username);
        return "Password updated; the user must change it at next login.";
    }

    private String account(Map<String, String> v) {
        String query = value(v, "query");
        Map<String, String> user = data.records("User Accounts").stream()
                .filter(r -> query.equalsIgnoreCase(r.getOrDefault("Username", ""))
                        || query.equalsIgnoreCase(r.getOrDefault("Badge No", ""))).findFirst().orElse(null);
        if (user == null) return "No account matches that username or badge number.";
        boolean deactivate = "Deactivate".equals(value(v, "action"));
        if (deactivate && "Administrator".equals(user.get("Role")) && "Active".equals(user.get("Status"))
                && activeAdmins() <= 1) return "The last active Administrator account cannot be deactivated.";
        String status = deactivate ? "Inactive" : "Active";
        data.updateFirstRecord("User Accounts", "Username", user.get("Username"), Map.of("Status", status));
        audit((deactivate ? "Deactivate" : "Activate") + " user account", user.get("Username"));
        return "Account status updated to " + status + ".";
    }

    private String filterAudit(Map<String, String> v) {
        LocalDate from = parseDate(value(v, "from")), to = parseDate(value(v, "to"));
        if ((!value(v, "from").isBlank() && from == null) || (!value(v, "to").isBlank() && to == null)) {
            return "Enter valid dates for the audit log filters.";
        }
        if (from != null && to != null && to.isBefore(from)) return "The end date must be on or after the start date.";
        return "Audit log filters applied.";
    }

    private String backup(Map<String, String> v) {
        String typedPath = value(v, "path");
        try {
            if ("Create Backup".equals(value(v, "action"))) {
                Path path = typedPath.isBlank()
                        ? Path.of(System.getProperty("user.home"), "ModelThanaBackups",
                        "model-thana-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS")) + ".backup")
                        : Path.of(typedPath);
                data.writeBackup(path);
                String absolute = path.toAbsolutePath().toString();
                data.add("Backups", Map.of("File", absolute, "Created", LocalDateTime.now().toString()));
                audit("Create backup", absolute);
                return "Backup created: " + absolute;
            }
            if (typedPath.isBlank()) return "Select a backup file path to restore.";
            Path path = Path.of(typedPath);
            data.restoreBackup(path);
            audit("Restore backup", path.toAbsolutePath().toString());
            return "System data restored successfully from " + path.toAbsolutePath() + ".";
        } catch (IOException | InvalidPathException e) {
            return "Backup operation failed: " + e.getMessage();
        }
    }

    private String settings(Map<String, String> v) {
        String group = value(v, "group"), name = value(v, "name"), setting = value(v, "value");
        if (name.isBlank()) return "Setting name cannot be empty.";
        if ("Fine Amounts".equals(group)) {
            try { if (Double.parseDouble(setting) <= 0) return "Fine amount must be positive."; }
            catch (NumberFormatException e) { return "Fine amount must be a positive number."; }
        }
        if ("Lockup Cells".equals(group)) {
            int capacity;
            try { capacity = Integer.parseInt(setting); }
            catch (NumberFormatException e) { return "Cell capacity must be a positive whole number."; }
            if (capacity <= 0) return "Cell capacity must be a positive whole number.";
            long occupancy = data.records("Lockup Detainees").stream()
                    .filter(r -> "In Lockup".equals(r.get("Status"))
                            && name.equalsIgnoreCase(r.getOrDefault("Cell No", ""))).count();
            if (capacity < occupancy) return "Cell capacity cannot be less than current occupancy.";
            if (data.exists("Lockup Cells", "Cell No", name)) {
                data.updateFirstRecord("Lockup Cells", "Cell No", name, Map.of("Capacity", setting));
            } else data.add("Lockup Cells", Map.of("Cell No", name, "Capacity", setting));
        }
        Map<String, String> settingRecord = Map.of("Group", group, "Name", name, "Value", setting);
        boolean exists = data.records("Station Settings").stream()
                .anyMatch(r -> group.equalsIgnoreCase(r.getOrDefault("Group", ""))
                        && name.equalsIgnoreCase(r.getOrDefault("Name", "")));
        if (exists) data.updateFirstMatchingRecord("Station Settings",
                Map.of("Group", group, "Name", name), settingRecord);
        else data.add("Station Settings", settingRecord);
        audit("Configure station setting", group + " / " + name);
        return "Setting saved and updated settings displayed.";
    }

    private String report(Map<String, String> v) {
        YearMonth month;
        try { month = YearMonth.of(Integer.parseInt(value(v, "year")), Integer.parseInt(value(v, "month"))); }
        catch (RuntimeException e) { return "Select a valid month and year."; }
        if (month.isAfter(YearMonth.now())) return "The report month cannot be in the future.";
        Path path;
        try {
            path = value(v, "path").isBlank()
                    ? Path.of(System.getProperty("user.home"), "ModelThanaReports", "usage-" + month + ".csv")
                    : Path.of(value(v, "path"));
            Path absolute = path.toAbsolutePath();
            if (absolute.getParent() != null) Files.createDirectories(absolute.getParent());
            List<String> csv = new ArrayList<>(List.of("Metric,Total"));
            for (String line : usageReport(v)) {
                int split = line.indexOf(": ");
                csv.add(split < 0 ? quote(line) + "," : quote(line.substring(0, split)) + "," + quote(line.substring(split + 2)));
            }
            Files.write(absolute, csv);
        } catch (IOException | InvalidPathException e) { return "Report export failed: " + e.getMessage(); }
        return "Usage report generated and exported.";
    }

    private List<String> usageReport(Map<String, String> v) {
        YearMonth month;
        try { month = YearMonth.of(Integer.parseInt(value(v, "year")), Integer.parseInt(value(v, "month"))); }
        catch (RuntimeException e) { return List.of("Select a valid month and year to view the report."); }
        List<Map<String, String>> logs = data.records("Audit Logs").stream().filter(r -> {
            try { return YearMonth.from(LocalDateTime.parse(r.get("Time"))).equals(month); }
            catch (RuntimeException e) { return false; }
        }).toList();
        long success = logs.stream().filter(r -> "Login".equalsIgnoreCase(r.get("Action"))).count();
        long failed = logs.stream().filter(r -> r.getOrDefault("Action", "").toLowerCase().contains("failed login")).count();
        List<String> result = new ArrayList<>(List.of("Month: " + month, "Successful logins: " + success,
                "Failed logins: " + failed));
        Map<String, Long> counts = data.records("User Accounts").stream().filter(r -> {
            try { return YearMonth.from(LocalDateTime.parse(r.getOrDefault("Created", ""))).equals(month); }
            catch (RuntimeException e) { return false; }
        }).collect(Collectors.groupingBy(r -> r.getOrDefault("Role", "Unspecified"), Collectors.counting()));
        counts.forEach((role, count) -> result.add("Accounts created (" + role + "): " + count));
        if (counts.isEmpty()) result.add("Accounts created per role: 0");
        return result;
    }

    private List<String> auditRows(Map<String, String> v) {
        LocalDate from = parseDate(value(v, "from")), to = parseDate(value(v, "to"));
        String user = value(v, "user"), action = value(v, "action");
        return data.records("Audit Logs").stream().filter(r -> {
            try {
                LocalDate date = LocalDate.parse(r.getOrDefault("Time", "").substring(0, 10));
                return (from == null || !date.isBefore(from)) && (to == null || !date.isAfter(to))
                        && (user.isBlank() || user.equalsIgnoreCase(r.getOrDefault("User", "")))
                        && (action.isBlank() || r.getOrDefault("Action", "").toLowerCase().contains(action.toLowerCase()));
            } catch (RuntimeException e) { return false; }
        }).map(r -> r.getOrDefault("Time", "") + " | " + r.getOrDefault("User", "") + " | "
                + r.getOrDefault("Action", "") + " | " + r.getOrDefault("Record Affected", "")).toList();
    }

    private List<String> safeAccounts() {
        List<String> result = new ArrayList<>();
        for (Map<String, String> user : data.records("User Accounts")) {
            Map<String, String> safe = new LinkedHashMap<>(user);
            safe.remove("Password Hash"); safe.remove("Password Salt");
            result.add(safe.toString());
        }
        return result.isEmpty() ? List.of("No user accounts.") : result;
    }
    private List<String> safeAccountSummary() {
        return data.records("User Accounts").stream().map(r -> r.getOrDefault("Username", "") + " | "
                + r.getOrDefault("Badge No", "") + " | " + r.getOrDefault("Full Name", "")
                + " | " + r.getOrDefault("Role", "") + " | " + r.getOrDefault("Status", "")).toList();
    }
    private Map<String, String> findUser(String key, String value) {
        return data.records("User Accounts").stream().filter(r -> value.equalsIgnoreCase(r.getOrDefault(key, "")))
                .findFirst().orElse(null);
    }
    private long activeAdmins() {
        return data.records("User Accounts").stream().filter(r -> "Administrator".equals(r.get("Role"))
                && "Active".equals(r.get("Status"))).count();
    }
    private void audit(String action, String record) {
        data.add("Audit Logs", Map.of("Time", LocalDateTime.now().toString(), "User", "System Administrator",
                "Action", action, "Record Affected", record));
    }
    private static boolean strongPassword(String p) {
        return p.length() >= 12 && p.matches(".*[A-Z].*") && p.matches(".*[a-z].*")
                && p.matches(".*\\d.*") && p.matches(".*[^A-Za-z0-9].*");
    }
    private static Map<String, String> hashPassword(String raw) throws GeneralSecurityException {
        byte[] salt = new byte[16]; RANDOM.nextBytes(salt);
        PBEKeySpec spec = new PBEKeySpec(raw.toCharArray(), salt, 210_000, 256);
        try {
            byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return Map.of("Password Salt", Base64.getEncoder().encodeToString(salt),
                    "Password Hash", Base64.getEncoder().encodeToString(hash), "Change at next login", "true");
        } finally { spec.clearPassword(); }
    }
    private static LocalDate parseDate(String value) {
        if (value.isBlank()) return null;
        try { return LocalDate.parse(value); } catch (RuntimeException e) { return null; }
    }
    private static String quote(String text) { return "\"" + text.replace("\"", "\"\"") + "\""; }
}