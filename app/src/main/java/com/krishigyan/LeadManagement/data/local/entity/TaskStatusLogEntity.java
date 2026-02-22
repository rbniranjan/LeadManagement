package com.krishigyan.LeadManagement.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import com.krishigyan.LeadManagement.utils.SyncStatus;

@Entity(
        tableName = "task_status_logs",
        indices = {
                @Index(value = {"serverId"}, unique = true),
                @Index(value = {"taskLocalId"}),
                @Index(value = {"taskServerId"}),
                @Index(value = {"status"}),
                @Index(value = {"changedAt"}),
                @Index(value = {"syncStatus"})
        }
)
public class TaskStatusLogEntity {

    @PrimaryKey(autoGenerate = true)
    private long localId;

    @Nullable
    private String serverId;

    private long taskLocalId;

    @Nullable
    private String taskServerId;

    @NonNull
    private String status = "PENDING";

    private long changedAt;

    @Nullable
    private String changedByUserId;

    @Nullable
    private Double lat;

    @Nullable
    private Double lng;

    @Nullable
    private Float accuracyMeters;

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

    public long getTaskLocalId() {
        return taskLocalId;
    }

    public void setTaskLocalId(long taskLocalId) {
        this.taskLocalId = taskLocalId;
    }

    @Nullable
    public String getTaskServerId() {
        return taskServerId;
    }

    public void setTaskServerId(@Nullable String taskServerId) {
        this.taskServerId = taskServerId;
    }

    @NonNull
    public String getStatus() {
        return status;
    }

    public void setStatus(@NonNull String status) {
        this.status = status;
    }

    public long getChangedAt() {
        return changedAt;
    }

    public void setChangedAt(long changedAt) {
        this.changedAt = changedAt;
    }

    @Nullable
    public String getChangedByUserId() {
        return changedByUserId;
    }

    public void setChangedByUserId(@Nullable String changedByUserId) {
        this.changedByUserId = changedByUserId;
    }

    @Nullable
    public Double getLat() {
        return lat;
    }

    public void setLat(@Nullable Double lat) {
        this.lat = lat;
    }

    @Nullable
    public Double getLng() {
        return lng;
    }

    public void setLng(@Nullable Double lng) {
        this.lng = lng;
    }

    @Nullable
    public Float getAccuracyMeters() {
        return accuracyMeters;
    }

    public void setAccuracyMeters(@Nullable Float accuracyMeters) {
        this.accuracyMeters = accuracyMeters;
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
