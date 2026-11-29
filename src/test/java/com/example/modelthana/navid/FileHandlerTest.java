package com.example.modelthana.navid;

import com.example.modelthana.navid.model.FileHandler;
import com.example.modelthana.navid.model.SavedRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileHandlerTest {
    @TempDir
    Path tempDir;

    @Test
    void appendsAndReadsSerializedRecords() throws IOException {
        Path file = tempDir.resolve("records.bin");
        SavedRecord first = new SavedRecord("PC-1", "Patrol Log", "PL-1",
                "Central Zone", LocalDate.now().toString(), "Submitted", "observations=First");
        SavedRecord second = new SavedRecord("PC-2", "Incident Report", "Theft",
                "Main Street", LocalDate.now().toString(), "Forwarded", "description=Second");

        FileHandler.saveObject(first, file);
        FileHandler.saveObject(second, file);

        assertTrue(Files.size(file) > 0);
        assertEquals(List.of(first, second), FileHandler.readObjects(file, SavedRecord.class));
    }

    @Test
    void dashboardRecordsPersistAcrossModelInstances() throws IOException {
        Path file = tempDir.resolve("patrol.bin");
        var duty = new com.example.modelthana.navid.model.PatrolConstableModel.DutyAssignment(
                "D-1", LocalDate.now(), "Day", "Central Zone", "PC-4", "PAT-2", "Market", "Check entrances.");
        var first = new com.example.modelthana.navid.model.PatrolConstableModel(
                file.toString(), List.of(duty), List.of());
        first.submit(com.example.modelthana.navid.model.PatrolConstableModel.PATROL_LOG,
                java.util.Map.of("zone", "Central Zone", "date", LocalDate.now().toString(),
                        "start", "09:00", "end", "10:00", "observations", "Route clear",
                        "incidents", "None"));

        var reopened = new com.example.modelthana.navid.model.PatrolConstableModel(
                file.toString(), List.of(duty), List.of());
        assertEquals(1, reopened.getRecords().size());
        assertEquals("Patrol Log", reopened.getRecords().get(0).getOperation());
    }

    @Test
    void migratesLegacyTextHistoryWhenFirstBinaryRecordIsSaved() throws IOException {
        Path binaryFile = tempDir.resolve("user3_records.bin");
        String details = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("observations=Legacy route".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        Files.writeString(tempDir.resolve("user3_records.txt"),
                "PC-1 | Patrol Log | PL-1 | Central Zone | " + LocalDate.now()
                        + " | Submitted | " + details + System.lineSeparator());
        var duty = new com.example.modelthana.navid.model.PatrolConstableModel.DutyAssignment(
                "D-1", LocalDate.now(), "Day", "Central Zone", "PC-4", "PAT-2", "Market", "Check entrances.");
        var model = new com.example.modelthana.navid.model.PatrolConstableModel(
                binaryFile.toString(), List.of(duty), List.of());
        assertEquals(1, model.getRecords().size());

        model.submit(com.example.modelthana.navid.model.PatrolConstableModel.INCIDENT,
                java.util.Map.of("type", "Theft", "severity", "Low", "location", "Main Street",
                        "description", "Legacy migration test", "date", LocalDate.now().toString()));

        var reopened = new com.example.modelthana.navid.model.PatrolConstableModel(
                binaryFile.toString(), List.of(duty), List.of());
        assertEquals(2, reopened.getRecords().size());
        assertTrue(Files.notExists(tempDir.resolve("user3_records.txt")));
        assertEquals("Legacy route", com.example.modelthana.navid.model.DashboardStore
                .decode(reopened.getRecords().get(0).getDetails()).get("observations"));
    }
}
