package com.example.modelthana.navid;

import com.example.modelthana.navid.model.DashboardStore;
import com.example.modelthana.navid.model.RecordRow;
import com.example.modelthana.navid.model.TrafficSergeantModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TrafficSergeantModelTest {
    @TempDir
    Path tempDir;

    @Test
    void issuesTicketFromFineTableAndRecordsPaymentAndReport() throws IOException {
        String file = tempDir.resolve("traffic.bin").toString();
        var model = new TrafficSergeantModel(file);
        Map<String, String> ticketData = ticket();

        assertTrue(model.issueTicket(ticketData).contains("Ticket issued successfully"));
        RecordRow ticket = model.getRecords().get(0);
        assertEquals("Unpaid · 1500.00", ticket.getStatus());
        assertEquals("3", DashboardStore.decode(ticket.getDetails()).get("demeritPoints"));
        assertEquals("A. Rahman", model.lookupVehicle("DHK-1234").owner());

        Map<String, String> payment = new LinkedHashMap<>();
        payment.put("ticketId", ticket.getId());
        payment.put("amount", "1500.00");
        payment.put("method", "Cash");
        assertTrue(model.recordPayment(payment).contains("Receipt"));
        assertTrue(ticket.getStatus().startsWith("Paid"));

        var summary = model.generateReport(LocalDate.now(), LocalDate.now(), "Speeding");
        assertEquals(1, summary.totalTickets());
        assertEquals(1, summary.paidTickets());
        assertEquals(0, summary.totalFines().compareTo(BigDecimal.valueOf(1500)));
        assertTrue(new TrafficSergeantModel(file).getRecords().get(0).getStatus().startsWith("Paid"));
    }

    @Test
    void rejectsWrongPaymentAmountAndDeploymentClashes() throws IOException {
        String file = tempDir.resolve("traffic.bin").toString();
        var model = new TrafficSergeantModel(file);
        model.issueTicket(ticket());
        Map<String, String> payment = new LinkedHashMap<>();
        payment.put("ticketId", model.getRecords().get(0).getId());
        payment.put("amount", "1499");
        payment.put("method", "Cash");
        assertThrows(IllegalArgumentException.class, () -> model.recordPayment(payment));

        Map<String, String> deployment = new LinkedHashMap<>();
        deployment.put("point", "Central Crossing");
        deployment.put("constable", "TC-104");
        deployment.put("shift", "Day");
        deployment.put("date", LocalDate.now().toString());
        model.assignDeployment(deployment);
        Map<String, String> clash = new LinkedHashMap<>(deployment);
        clash.put("point", "Station Road");
        assertThrows(IllegalArgumentException.class, () -> model.assignDeployment(clash));
    }

    @Test
    void savesFatalAccidentRoadStatusAndImpoundRecords() throws IOException {
        var model = new TrafficSergeantModel(tempDir.resolve("traffic.bin").toString());
        Map<String, String> accident = new LinkedHashMap<>();
        accident.put("location", "Station Road");
        accident.put("date", LocalDate.now().toString());
        accident.put("time", "10:30");
        accident.put("vehicles", "DHK-1234 and CTG-5678");
        accident.put("severity", "Fatal");
        accident.put("injuries", "One");
        accident.put("description", "Collision at crossing.");
        assertTrue(model.saveAccidentReport(accident).contains("FIR registration requested"));
        assertEquals("true", DashboardStore.decode(model.getRecords().get(0).getDetails()).get("hotspotUpdated"));

        Map<String, String> road = new LinkedHashMap<>();
        road.put("road", "Station Road");
        road.put("cause", "Accident response");
        road.put("status", "Diverted");
        road.put("diversion", "Use Market Street.");
        road.put("clearanceDate", LocalDate.now().toString());
        road.put("clearanceTime", "18:00");
        assertTrue(model.publishRoadStatus(road).contains("Diverted"));

        Map<String, String> impound = new LinkedHashMap<>();
        impound.put("vehicle", "DHK-1234");
        impound.put("reason", "Unroadworthy");
        impound.put("yard", "Central Yard");
        assertTrue(model.impoundVehicle(impound).contains("impounded"));
        assertThrows(IllegalArgumentException.class, () -> model.impoundVehicle(impound));
    }

    private static Map<String, String> ticket() {
        Map<String, String> data = new LinkedHashMap<>();
        data.put("vehicle", "DHK-1234");
        data.put("driver", "A. Rahman");
        data.put("license", "DL-100");
        data.put("violation", "Speeding");
        data.put("location", "Central Road");
        data.put("date", LocalDate.now().toString());
        data.put("time", "10:30");
        return data;
    }
}
