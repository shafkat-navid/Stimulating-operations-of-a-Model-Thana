package com.example.modelthana.jobayar;

import com.example.modelthana.jobayar.model.EvidenceRegistrationModel;
import com.example.modelthana.shah.controller.GoalController;

public final class RegisterEvidenceController extends GoalController {
    public RegisterEvidenceController() { super(new EvidenceRegistrationModel()); }
}