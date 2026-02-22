package com.krishigyan.LeadManagement.data.local.model;

import androidx.annotation.NonNull;

public class StaffPerformanceItem {

    @NonNull
    private String userId = "";

    @NonNull
    private String name = "";

    @NonNull
    private String role = "";

    private int leadsCreatedCount;
    private int followUpsLoggedCount;
    private int convertedCount;

    @NonNull
    public String getUserId() {
        return userId;
    }

    public void setUserId(@NonNull String userId) {
        this.userId = userId;
    }

    @NonNull
    public String getName() {
        return name;
    }

    public void setName(@NonNull String name) {
        this.name = name;
    }

    @NonNull
    public String getRole() {
        return role;
    }

    public void setRole(@NonNull String role) {
        this.role = role;
    }

    public int getLeadsCreatedCount() {
        return leadsCreatedCount;
    }

    public void setLeadsCreatedCount(int leadsCreatedCount) {
        this.leadsCreatedCount = leadsCreatedCount;
    }

    public int getFollowUpsLoggedCount() {
        return followUpsLoggedCount;
    }

    public void setFollowUpsLoggedCount(int followUpsLoggedCount) {
        this.followUpsLoggedCount = followUpsLoggedCount;
    }

    public int getConvertedCount() {
        return convertedCount;
    }

    public void setConvertedCount(int convertedCount) {
        this.convertedCount = convertedCount;
    }
}
