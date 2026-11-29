package com.example.modelthana.jobayar;

import com.example.modelthana.shah.controller.GoalController;
import java.util.List;
import java.util.function.Supplier;

public final class JobayarModules {
    public record Module(String title, Supplier<GoalController> controller) {}
    private JobayarModules() {}

    public static List<Module> forRole(String role) {
        if ("User 7 - Evidence & Lockup Custodian".equals(role)) {
            return List.of(new Module("Register Evidence", RegisterEvidenceController::new),
                    new Module("Lockup Admission", LockupAdmissionController::new),
                    new Module("Lockup Release / Transfer", DetaineeReleaseController::new),
                    new Module("Chain of Custody", EvidenceCustodyController::new),
                    new Module("Daily Headcount", DailyHeadcountController::new),
                    new Module("Detainee Property", DetaineePropertyController::new),
                    new Module("Evidence Disposal", EvidenceDisposalController::new),
                    new Module("Inventory Report", InventoryReportController::new));
        }
        return List.of(new Module("Create User Account", CreateUserAccountController::new),
                new Module("Roles & Permissions", ManageRolePermissionsController::new),
                new Module("Reset User Password", ResetUserPasswordController::new),
                new Module("Activate / Deactivate Account", ToggleUserAccountController::new),
                new Module("Audit Logs", ViewAuditLogsController::new),
                new Module("Backup & Restore", BackupRestoreController::new),
                new Module("Station Settings", StationSettingsController::new),
                new Module("System Usage Report", SystemUsageReportController::new));
    }
}