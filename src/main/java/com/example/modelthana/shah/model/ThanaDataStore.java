package com.example.modelthana.shah.model;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ThanaDataStore {
    public record CaseFile(String fir, String type, LocalDate registered, String status,
                           String complainant, String accused, boolean accusedInLockup,
                           LocalDate statusChangedAt) {
        private CaseFile withStatus(String newStatus) {
            return new CaseFile(fir, type, registered, newStatus, complainant, accused,
                    accusedInLockup, LocalDate.now());
        }
    }

    private static final ThanaDataStore INSTANCE = new ThanaDataStore();
    private final List<CaseFile> cases = new ArrayList<>();
    private final Map<String, List<Map<String, String>>> records = new LinkedHashMap<>();

    private ThanaDataStore() {
        cases.add(new CaseFile("FIR-2026-001", "Theft", LocalDate.now().minusDays(8),
                "Under Investigation", "Nadia Rahman", "Rafiq Hasan", true, LocalDate.now().minusDays(8)));
        cases.add(new CaseFile("FIR-2026-002", "Assault", LocalDate.now().minusDays(18),
                "Pending Court", "Imran Kabir", "Sajid Alam", false, LocalDate.now().minusDays(18)));
        cases.add(new CaseFile("FIR-2025-041", "Fraud", LocalDate.now().minusMonths(3),
                "Closed", "Maliha Noor", "Tareq Islam", false, LocalDate.now().minusMonths(3)));

        add("Statements", Map.of("FIR", "FIR-2026-001", "Person", "Nadia Rahman",
                "Role", "Witness", "Statement", "Saw the suspect near the shop."));
        add("Case Diary", Map.of("FIR", "FIR-2026-001", "Date", LocalDate.now().minusDays(2).toString(),
                "Notes", "Visited the scene and interviewed the complainant."));
        add("Evidence", Map.of("FIR", "FIR-2026-001", "Evidence ID", "EV-2026-001",
                "Description", "Recovered mobile phone", "Type", "Digital", "Found at", "Shop counter",
                "Custody", "Registered and in custody"));
        add("Charge Sheets", Map.of("FIR", "FIR-2026-002", "Charges", "Assault",
                "Sections of law", "Section 323", "Final remarks", "Complete"));
        add("Hearings", Map.of("FIR", "FIR-2026-001", "Court", "District Court",
                "Date", LocalDate.now().plusDays(1).toString(), "Status", "Scheduled"));
    }

    public static ThanaDataStore getInstance() {
        return INSTANCE;
    }

    public synchronized List<CaseFile> assignedCases() {
        return List.copyOf(cases);
    }

    public synchronized CaseFile findCase(String fir) {
        return cases.stream().filter(item -> item.fir().equalsIgnoreCase(fir)).findFirst().orElse(null);
    }

    public synchronized void updateStatus(String fir, String status) {
        for (int index = 0; index < cases.size(); index++) {
            if (cases.get(index).fir().equalsIgnoreCase(fir)) {
                cases.set(index, cases.get(index).withStatus(status));
                return;
            }
        }
    }

    public synchronized void add(String category, Map<String, String> values) {
        records.computeIfAbsent(category, ignored -> new ArrayList<>())
                .add(Map.copyOf(new LinkedHashMap<>(values)));
    }

    public synchronized void updateNextHearing(String fir, Map<String, String> values) {
        List<Map<String, String>> hearings = records.computeIfAbsent("Hearings", ignored -> new ArrayList<>());
        LocalDate today = LocalDate.now();
        for (int index = 0; index < hearings.size(); index++) {
            Map<String, String> hearing = hearings.get(index);
            if (fir.equalsIgnoreCase(hearing.getOrDefault("FIR", ""))
                    && !LocalDate.parse(hearing.get("Date")).isBefore(today)) {
                hearings.set(index, Map.copyOf(new LinkedHashMap<>(values)));
                return;
            }
        }
        hearings.add(Map.copyOf(new LinkedHashMap<>(values)));
    }

    public synchronized List<Map<String, String>> records(String category) {
        return List.copyOf(records.getOrDefault(category, List.of()));
    }

    public synchronized List<Map<String, String>> recordsForCase(String category, String fir) {
        return records(category).stream()
                .filter(record -> fir.equalsIgnoreCase(record.getOrDefault("FIR", ""))).toList();
    }

    public synchronized boolean hasRecords(String category, String fir) {
        return !recordsForCase(category, fir).isEmpty();
    }

    public synchronized boolean hasEvidenceInCustody(String fir, String evidenceId) {
        return recordsForCase("Evidence", fir).stream().anyMatch(record ->
                evidenceId.equalsIgnoreCase(record.getOrDefault("Evidence ID", ""))
                        && "Registered and in custody".equals(record.get("Custody")));
    }

    public synchronized boolean exists(String category, String key, String value) {
        return records(category).stream().anyMatch(record ->
                value.equalsIgnoreCase(record.getOrDefault(key, "")));
    }

    public synchronized void notify(String recipient, String message, String fir) {
        add("Notifications", Map.of("Recipient", recipient, "Message", message,
                "FIR", fir, "Time", java.time.LocalDateTime.now().toString()));
    }

    public synchronized long countByStatus(String status, YearMonth month) {
        return cases.stream().filter(item -> status.equals(item.status())
                && YearMonth.from(item.statusChangedAt()).equals(month)).count();
    }
}
