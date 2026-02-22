package com.krishigyan.LeadManagement.data.local.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class PerformanceFilters {

    public static final String ROLE_ALL = "ALL";

    private long fromMillis;
    private long toMillis;

    @NonNull
    private String role = ROLE_ALL;

    @Nullable
    private String staffUserId;

    @Nullable
    private String areaQuery;

    public long getFromMillis() {
        return fromMillis;
    }

    public void setFromMillis(long fromMillis) {
        this.fromMillis = fromMillis;
    }

    public long getToMillis() {
        return toMillis;
    }

    public void setToMillis(long toMillis) {
        this.toMillis = toMillis;
    }

    @NonNull
    public String getRole() {
        return role;
    }

    public void setRole(@NonNull String role) {
        this.role = role;
    }

    @Nullable
    public String getStaffUserId() {
        return staffUserId;
    }

    public void setStaffUserId(@Nullable String staffUserId) {
        this.staffUserId = staffUserId;
    }

    @Nullable
    public String getAreaQuery() {
        return areaQuery;
    }

    public void setAreaQuery(@Nullable String areaQuery) {
        this.areaQuery = areaQuery;
    }
}
