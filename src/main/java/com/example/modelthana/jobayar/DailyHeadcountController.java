package com.example.modelthana.jobayar;

import com.example.modelthana.jobayar.model.DailyHeadcountModel;
import com.example.modelthana.shah.controller.GoalController;

public final class DailyHeadcountController extends GoalController {
    public DailyHeadcountController() { super(new DailyHeadcountModel()); }
}