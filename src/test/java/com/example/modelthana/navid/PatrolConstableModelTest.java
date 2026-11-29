package com.example.modelthana.navid;

import com.example.modelthana.navid.model.DashboardStore;
import com.example.modelthana.navid.model.PatrolConstableModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PatrolConstableModelTest {
    @TempDir
    Path tempDir;

    @Test
    void filtersDutyByDateAndAcknowledgesOnlyOnce() throws IOException {
        LocalDate today = LocalDate.now();
        var duty = new PatrolConstableModel.DutyAssignment("D-1", today, "Day",
                "Central Zone", "PC-4", "PAT-2", "Market; Station", "Check entrances.");
        var model = new PatrolConstableModel(tempDir.resolve("patrol.bin").toString(),
                List.of(duty), List.of());

        assertEquals(1, model.getDutyRows(today).size());
        assertTrue(model.getDutyRows(today.plusDays(1)).isEmpty());
        assertTrue(model.getRouteDetails(model.getDutyRows(today).get(0)).contains("Market; Station"));
        assertEquals("Duty acknowledged", model.acknowledgeDuty(model.getDutyRows(today).get(0)));
        assertEquals("Acknowledged", model.getDutyRows(today).get(0).getStatus());
        assertThrows(IllegalArgumentException.class,
                () -> model.acknowledgeDuty(model.getDutyRows(today).get(0)));
    }

    @Test
    void rejectsPatrolLogWithInvalidTimeOrUnassignedZone() {
        var duty = new PatrolConstableModel.DutyAssignment("D-1", LocalDate.now(), "Day",
                "Central Zone", "PC-4", "PAT-2", "Market", "Check entrances.");
        var model = new PatrolConstableModel(tempDir.resolve("patrol.bin").toString(),
                List.of(duty), List.of());
        Map<String, String> data = log("Riverside Zone", "12:00", "11:00");

        assertThrows(IllegalArgumentException.class, () -> model.submit(PatrolConstableModel.PATROL_LOG, data));
        data.put("zone", "Central Zone");
        assertThrows(IllegalArgumentException.class, () -> model.submit(PatrolConstableModel.PATROL_LOG, data));
        assertTrue(model.getRecords().isEmpty());
    }

    @Test
    void acceptsOnlyPendingDispatchAndRecordsEnRouteTime() throws IOException {
        var alert = new PatrolConstableModel.DispatchAlert(
                "DSP-7", "Central Zone", "Theft", "Shop alarm activated.");
        var model = new PatrolConstableModel(tempDir.resolve("patrol.bin").toString(),
                List.of(), List.of(alert));

        assertTrue(model.viewDispatch("DSP-7").contains("Shop alarm activated."));
        assertTrue(model.acceptDispatch("DSP-7").contains("En Route"));
        assertTrue(DashboardStore.decode(model.getRecords().get(0).getDetails()).containsKey("acceptedAt"));
        assertThrows(IllegalArgumentException.class, () -> model.acceptDispatch("DSP-7"));
    }

    @Test
    void validatesAndSavesIncidentArrestBackupAndSearchWorkflows() throws IOException {
        var duty = new PatrolConstableModel.DutyAssignment("D-1", LocalDate.now(), "Day",
                "Central Zone", "PC-4", "PAT-2", "Market", "Check entrances.");
        var model = new PatrolConstableModel(tempDir.resolve("patrol.bin").toString(),
                List.of(duty), List.of());

        Map<String, String> incident = new LinkedHashMap<>();
        incident.put("type", "Theft");
        incident.put("severity", "High");
        incident.put("location", "Main Street");
        incident.put("description", "Reported theft.");
        incident.put("date", LocalDate.now().toString());
        assertTrue(model.submit(PatrolConstableModel.INCIDENT, incident).contains("Duty Officer"));

        Map<String, String> arrest = new LinkedHashMap<>();
        arrest.put("name", "Test Suspect");
        arrest.put("age", "29");
        arrest.put("address", "12 Main Street");
        arrest.put("location", "Main Street");
        arrest.put("reason", "Related to existing case");
        arrest.put("fir", "FIR-1001");
        assertTrue(model.submit(PatrolConstableModel.ARREST, arrest).contains("notified"));
        arrest.put("age", "twenty");
        assertThrows(IllegalArgumentException.class, () -> model.submit(PatrolConstableModel.ARREST, arrest));

        Map<String, String> backup = new LinkedHashMap<>();
        backup.put("location", "Central Zone");
        backup.put("urgency", "High");
        backup.put("count", "0");
        assertThrows(IllegalArgumentException.class, () -> model.submit(PatrolConstableModel.BACKUP, backup));

        Map<String, String> search = new LinkedHashMap<>();
        search.put("person", "Person details");
        search.put("location", "Central Zone");
        search.put("reason", "Safety check");
        search.put("outcome", "Unknown");
        search.put("date", LocalDate.now().toString());
        assertThrows(IllegalArgumentException.class, () -> model.submit(PatrolConstableModel.STOP_SEARCH, search));
        search.put("outcome", "Item Seized");
        assertTrue(model.submit(PatrolConstableModel.STOP_SEARCH, search).contains("saved"));
    }

    private static Map<String, String> log(String zone, String start, String end) {
        Map<String, String> data = new LinkedHashMap<>();
        data.put("zone", zone);
        data.put("date", LocalDate.now().toString());
        data.put("start", start);
        data.put("end", end);
        data.put("observations", "Patrolled route.");
        data.put("incidents", "None");
        return data;
    }
}
