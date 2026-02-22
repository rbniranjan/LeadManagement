package com.krishigyan.LeadManagement.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import com.krishigyan.LeadManagement.utils.SyncStatus;

@Entity(
        tableName = "tasks",
        indices = {
                @Index(value = {"serverId"}, unique = true),
                @Index(value = {"date"}),
                @Index(value = {"assignedToUserId"}),
                @Index(value = {"status"}),
                @Index(value = {"syncStatus"}),
                @Index(value = {"date", "assignedToUserId"})
        }
)
public class TaskEntity {

    @PrimaryKey(autoGenerate = true)
    private long localId;

    @Nullable
    private String serverId;

    @NonNull
    private String date = "";

    @Nullable
    private String areaPlace;

    @Nullable
    private String notes;

    @Nullable
    private Long startTime;

    @Nullable
    private Long endTime;

    @NonNull
    private String assignedToUserId = "";

    @NonNull
    private String status = "PENDING";

    private long startedAt;
    private long completedAt;
    private long doneAt;

    private long createdAt;
    private long updatedAt;

    @Nullable
    private String createdByUserId;

    @Nullable
    private String updatedByUserId;

    @NonNull
    private String syncStatus = SyncStatus.PENDING;

    private long lastSyncedAt;
    private boolean isDeleted;

    public long getLocalId() {
        return localId;
    }

    public void setLocalId(long localId) {
        this.localId = localId;
    }

    @Nullable
    public String getServerId() {
        return serverId;
    }

    public void setServerId(@Nullable String serverId) {
        this.serverId = serverId;
    }

    @NonNull
    public String getDate() {
        return date;
    }

    public void setDate(@NonNull String date) {
        this.date = date;
    }

    @Nullable
    public String getAreaPlace() {
        return areaPlace;
    }

    public void setAreaPlace(@Nullable String areaPlace) {
        this.areaPlace = areaPlace;
    }

    @Nullable
    public String getNotes() {
        return notes;
    }

    public void setNotes(@Nullable String notes) {
        this.notes = notes;
    }

    @Nullable
    public Long getStartTime() {
        return startTime;
    }

    public void setStartTime(@Nullable Long startTime) {
        this.startTime = startTime;
    }

    @Nullable
    public Long getEndTime() {
        return endTime;
    }

    public void setEndTime(@Nullable Long endTime) {
        this.endTime = endTime;
    }

    @NonNull
    public String getAssignedToUserId() {
        return assignedToUserId;
    }

    public void setAssignedToUserId(@NonNull String assignedToUserId) {
        this.assignedToUserId = assignedToUserId;
    }

    @NonNull
    public String getStatus() {
        return status;
    }

    public void setStatus(@NonNull String status) {
        this.status = status;
    }

    public long getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(long startedAt) {
        this.startedAt = startedAt;
    }

    public long getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(long completedAt) {
        this.completedAt = completedAt;
    }

    public long getDoneAt() {
        return doneAt;
    }

    public void setDoneAt(long doneAt) {
        this.doneAt = doneAt;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(long updatedAt) {
        this.updatedAt = updatedAt;
    }

    @Nullable
    public String getCreatedByUserId() {
        return createdByUserId;
    }

    public void setCreatedByUserId(@Nullable String createdByUserId) {
        this.createdByUserId = createdByUserId;
    }

    @Nullable
    public String getUpdatedByUserId() {
        return updatedByUserId;
    }

    public void setUpdatedByUserId(@Nullable String updatedByUserId) {
        this.updatedByUserId = updatedByUserId;
    }

    @NonNull
    public String getSyncStatus() {
        return syncStatus;
    }

    public void setSyncStatus(@NonNull String syncStatus) {
        this.syncStatus = syncStatus;
    }

    public long getLastSyncedAt() {
        return lastSyncedAt;
    }

    public void setLastSyncedAt(long lastSyncedAt) {
        this.lastSyncedAt = lastSyncedAt;
    }

    public boolean isDeleted() {
        return isDeleted;
    }

    public void setDeleted(boolean deleted) {
        isDeleted = deleted;
    }
}
