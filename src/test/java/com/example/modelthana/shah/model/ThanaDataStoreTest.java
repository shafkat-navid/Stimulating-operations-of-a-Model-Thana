package com.example.modelthana.shah.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ThanaDataStoreTest {
    @TempDir
    Path tempDir;

    @Test
    void updatesMatchingRecordsAndRestoresBackup() throws IOException {
        ThanaDataStore store = ThanaDataStore.getInstance();
        Path original = tempDir.resolve("original.backup");
        store.writeBackup(original);
        String category = "Backup round-trip test";

        try {
            store.add(category, Map.of("ID", "A-1", "Group", "Test", "Status", "New"));
            store.add(category, Map.of("ID", "A-2", "Group", "Test", "Status", "New"));
            store.updateFirstRecord(category, "ID", "A-1", Map.of("Status", "Updated"));
            store.updateFirstMatchingRecord(category, Map.of("ID", "A-2", "Group", "Test"),
                    Map.of("Status", "Matched"));

            Path backup = tempDir.resolve("round-trip.backup");
            store.writeBackup(backup);
            store.updateFirstRecord(category, "ID", "A-1", Map.of("Status", "Changed"));
            store.restoreBackup(backup);

            assertEquals(List.of(
                    Map.of("ID", "A-1", "Group", "Test", "Status", "Updated"),
                    Map.of("ID", "A-2", "Group", "Test", "Status", "Matched")),
                    store.records(category));
        } finally {
            store.restoreBackup(original);
        }
    }
}
