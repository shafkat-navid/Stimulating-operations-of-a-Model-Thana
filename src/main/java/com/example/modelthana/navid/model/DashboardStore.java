package com.example.modelthana.navid.model;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class DashboardStore {
    private DashboardStore() { }

    static ObservableList<RecordRow> load(String file) {
        ObservableList<RecordRow> rows = FXCollections.observableArrayList();
        Path path = Path.of(file);
        try {
            if (Files.exists(path)) {
                for (SavedRecord saved : FileHandler.readObjects(path, SavedRecord.class)) {
                    rows.add(toRow(saved));
                }
            }

            Path legacyPath = legacyPath(path);
            if (Files.exists(legacyPath)) {
                List<RecordRow> legacyRows = new java.util.ArrayList<>();
                for (String line : Files.readAllLines(legacyPath, StandardCharsets.UTF_8)) {
                    String[] parts = line.split("\\s*\\|\\s*", 7);
                    if (parts.length < 6) continue;
                    String details = "";
                    if (parts.length == 7) {
                        try {
                            details = new String(Base64.getUrlDecoder().decode(parts[6]), StandardCharsets.UTF_8);
                        } catch (IllegalArgumentException ignored) {
                            details = parts[6];
                        }
                    }
                    RecordRow legacyRow = new RecordRow(parts[0], parts[1], parts[2], parts[3],
                            parts[4], parts[5], details);
                    if (!containsEquivalent(rows, legacyRow)) {
                        legacyRows.add(legacyRow);
                        rows.add(legacyRow);
                    }
                }
                if (!legacyRows.isEmpty()) {
                    for (RecordRow legacyRow : legacyRows) {
                        FileHandler.saveObject(toSavedRecord(legacyRow), path);
                    }
                }
                Files.delete(legacyPath);
            }
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not read history file " + path + ".", ex);
        }
        return rows;
    }

    private static boolean containsEquivalent(ObservableList<RecordRow> rows, RecordRow candidate) {
        for (RecordRow row : rows) {
            if (row.getId().equals(candidate.getId())
                    && row.getOperation().equals(candidate.getOperation())
                    && row.getSubject().equals(candidate.getSubject())
                    && row.getLocation().equals(candidate.getLocation())
                    && row.getDate().equals(candidate.getDate())
                    && row.getStatus().equals(candidate.getStatus())
                    && row.getDetails().equals(candidate.getDetails())) {
                return true;
            }
        }
        return false;
    }

    public static int nextId(ObservableList<RecordRow> rows, String prefix) {
        int next = 1;
        for (RecordRow row : rows) {
            String id = row.getId();
            if (!id.startsWith(prefix + "-")) continue;
            try {
                next = Math.max(next, Integer.parseInt(id.substring(prefix.length() + 1)) + 1);
            } catch (NumberFormatException ignored) { }
        }
        return next;
    }

    static RecordRow record(ObservableList<RecordRow> rows, String prefix, String operation,
                            String subject, String location, LocalDate date, String status,
                            Map<String, String> values, String file) throws IOException {
        int number = nextId(rows, prefix);
        RecordRow row = new RecordRow(prefix + "-" + number, operation, subject, location,
                date.toString(), status, encode(values));
        Path binaryPath = Path.of(file);
        if (!Files.exists(binaryPath)) {
            for (RecordRow existing : rows) {
                FileHandler.saveObject(toSavedRecord(existing), binaryPath);
            }
        }
        FileHandler.saveObject(toSavedRecord(row), binaryPath);
        rows.add(row);
        return row;
    }

    private static RecordRow toRow(SavedRecord saved) {
        return new RecordRow(saved.id(), saved.operation(), saved.subject(), saved.location(),
                saved.date(), saved.status(), saved.details());
    }

    private static SavedRecord toSavedRecord(RecordRow row) {
        return new SavedRecord(row.getId(), row.getOperation(), row.getSubject(), row.getLocation(),
                row.getDate(), row.getStatus(), row.getDetails());
    }

    private static Path legacyPath(Path binaryPath) {
        String fileName = binaryPath.getFileName().toString();
        if (!fileName.endsWith(".bin")) return binaryPath.resolveSibling(fileName + ".legacy");
        return binaryPath.resolveSibling(fileName.substring(0, fileName.length() - 4) + ".txt");
    }

    public static Map<String, String> decode(String details) {
        Map<String, String> values = new LinkedHashMap<>();
        if (details == null || details.isBlank()) return values;
        for (String item : details.split("\n")) {
            int split = item.indexOf('=');
            if (split > 0) values.put(item.substring(0, split), item.substring(split + 1));
        }
        return values;
    }

    static boolean hasValue(ObservableList<RecordRow> rows, String operation, String key, String value) {
        for (RecordRow row : rows) {
            if (row.getOperation().equals(operation)
                    && value.equals(decode(row.getDetails()).get(key))) return true;
        }
        return false;
    }

    private static String encode(Map<String, String> values) {
        StringBuilder text = new StringBuilder();
        values.forEach((key, value) -> {
            if (!text.isEmpty()) text.append('\n');
            text.append(key.replace("\n", " ")).append('=')
                    .append(value == null ? "" : value.replace("\n", " "));
        });
        return text.toString();
    }

}
