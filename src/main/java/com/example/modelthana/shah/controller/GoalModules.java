package com.example.modelthana.shah.controller;

import java.util.List;
import java.util.function.Supplier;

public final class GoalModules {
    public record Module(String group, String title, Supplier<GoalController> controller) {}

    private GoalModules() {}

    public static List<Module> all() {
        return List.of(
                new Module("Investigation Officer", "My Cases", IoAssignedCasesController::new),
                new Module("Investigation Officer", "Record Statement", IoRecordStatementController::new),
                new Module("Investigation Officer", "Case Evidence", IoCaseEvidenceController::new),
                new Module("Investigation Officer", "Case Diary", IoCaseDiaryController::new),
                new Module("Investigation Officer", "Warrant / Remand Request", IoWarrantRequestController::new),
                new Module("Investigation Officer", "Forensic Request", IoForensicRequestController::new),
                new Module("Investigation Officer", "Charge Sheet", IoChargeSheetController::new),
                new Module("Investigation Officer", "Schedule Interview", IoScheduleInterviewController::new),
                new Module("Court Liaison Officer", "Summons & Warrants", CloSummonsWarrantsController::new),
                new Module("Court Liaison Officer", "Submit to Court", CloSubmitToCourtController::new),
                new Module("Court Liaison Officer", "Hearing Calendar", CloHearingCalendarController::new),
                new Module("Court Liaison Officer", "Add / Update Hearing", CloUpdateHearingController::new),
                new Module("Court Liaison Officer", "Court Orders", CloCourtOrderController::new),
                new Module("Court Liaison Officer", "Notify Summons Recipient", CloNotifySummonsController::new),
                new Module("Court Liaison Officer", "Prisoner Transfer", CloPrisonerTransferController::new),
                new Module("Court Liaison Officer", "Court Status Report", CloStatusReportController::new)
        );
    }
}
