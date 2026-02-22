package com.krishigyan.LeadManagement.data.local.model;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;

public class PerformanceReport {

    @NonNull
    private PerformanceKpi kpi = new PerformanceKpi();

    @NonNull
    private List<StaffPerformanceItem> staffPerformanceItems = new ArrayList<>();

    @NonNull
    public PerformanceKpi getKpi() {
        return kpi;
    }

    public void setKpi(@NonNull PerformanceKpi kpi) {
        this.kpi = kpi;
    }

    @NonNull
    public List<StaffPerformanceItem> getStaffPerformanceItems() {
        return staffPerformanceItems;
    }

    public void setStaffPerformanceItems(@NonNull List<StaffPerformanceItem> staffPerformanceItems) {
        this.staffPerformanceItems = staffPerformanceItems;
    }
}
