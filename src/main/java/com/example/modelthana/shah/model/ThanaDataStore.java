package com.example.modelthana.shah.model;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ThanaDataStore {
    private static final int BACKUP_MAGIC = 0x4D544842;
    private static final int BACKUP_VERSION = 1;
    private static final int MAX_BACKUP_ENTRIES = 1_000_000;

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

    public synchronized void updateFirstRecord(String category, String key, String value,
                                               Map<String, String> updates) {
        updateFirstMatchingRecord(category, Map.of(key, value), updates);
    }

    public synchronized void updateFirstMatchingRecord(String category, Map<String, String> criteria,
                                                       Map<String, String> updates) {
        List<Map<String, String>> categoryRecords = records.get(category);
        if (categoryRecords == null) return;

        for (int index = 0; index < categoryRecords.size(); index++) {
            Map<String, String> record = categoryRecords.get(index);
            boolean matches = criteria.entrySet().stream().allMatch(entry ->
                    entry.getValue().equalsIgnoreCase(record.getOrDefault(entry.getKey(), "")));
            if (matches) {
                Map<String, String> updatedRecord = new LinkedHashMap<>(record);
                updatedRecord.putAll(updates);
                categoryRecords.set(index, Map.copyOf(updatedRecord));
                return;
            }
        }
    }

    public synchronized void writeBackup(Path path) throws IOException {
        Path absolute = path.toAbsolutePath();
        if (absolute.getParent() != null) Files.createDirectories(absolute.getParent());

        try (DataOutputStream output = new DataOutputStream(Files.newOutputStream(absolute))) {
            output.writeInt(BACKUP_MAGIC);
            output.writeInt(BACKUP_VERSION);
            output.writeInt(cases.size());
            for (CaseFile item : cases) {
                output.writeUTF(item.fir());
                output.writeUTF(item.type());
                output.writeUTF(item.registered().toString());
                output.writeUTF(item.status());
                output.writeUTF(item.complainant());
                output.writeUTF(item.accused());
                output.writeBoolean(item.accusedInLockup());
                output.writeUTF(item.statusChangedAt().toString());
            }

            output.writeInt(records.size());
            for (Map.Entry<String, List<Map<String, String>>> category : records.entrySet()) {
                output.writeUTF(category.getKey());
                output.writeInt(category.getValue().size());
                for (Map<String, String> record : category.getValue()) {
                    output.writeInt(record.size());
                    for (Map.Entry<String, String> entry : record.entrySet()) {
                        output.writeUTF(entry.getKey());
                        output.writeUTF(entry.getValue());
                    }
                }
            }
        }
    }

    public synchronized void restoreBackup(Path path) throws IOException {
        List<CaseFile> restoredCases = new ArrayList<>();
        Map<String, List<Map<String, String>>> restoredRecords = new LinkedHashMap<>();

        try (DataInputStream input = new DataInputStream(Files.newInputStream(path))) {
            if (input.readInt() != BACKUP_MAGIC) throw new IOException("Unrecognized backup file.");
            if (input.readInt() != BACKUP_VERSION) throw new IOException("Unsupported backup version.");

            int caseCount = readCount(input);
            for (int i = 0; i < caseCount; i++) {
                restoredCases.add(new CaseFile(input.readUTF(), input.readUTF(),
                        LocalDate.parse(input.readUTF()), input.readUTF(), input.readUTF(),
                        input.readUTF(), input.readBoolean(), LocalDate.parse(input.readUTF())));
            }

            int categoryCount = readCount(input);
            for (int i = 0; i < categoryCount; i++) {
                String category = input.readUTF();
                int recordCount = readCount(input);
                List<Map<String, String>> categoryRecords = new ArrayList<>(recordCount);
                for (int j = 0; j < recordCount; j++) {
                    int fieldCount = readCount(input);
                    Map<String, String> record = new LinkedHashMap<>();
                    for (int k = 0; k < fieldCount; k++) {
                        record.put(input.readUTF(), input.readUTF());
                    }
                    categoryRecords.add(Map.copyOf(record));
                }
                if (restoredRecords.putIfAbsent(category, categoryRecords) != null) {
                    throw new IOException("Backup contains a duplicate record category.");
                }
            }
            if (input.read() != -1) throw new IOException("Backup contains unexpected trailing data.");
        } catch (RuntimeException exception) {
            throw new IOException("Backup file contains invalid data.", exception);
        }

        cases.clear();
        cases.addAll(restoredCases);
        records.clear();
        records.putAll(restoredRecords);
    }

    private static int readCount(DataInputStream input) throws IOException {
        int count = input.readInt();
        if (count < 0 || count > MAX_BACKUP_ENTRIES) {
            throw new IOException("Backup contains an invalid entry count.");
        }
        return count;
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
