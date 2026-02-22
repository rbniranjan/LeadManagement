package com.krishigyan.LeadManagement.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import com.krishigyan.LeadManagement.utils.SyncStatus;

@Entity(
        tableName = "followups",
        foreignKeys = {
                @ForeignKey(
                        entity = LeadEntity.class,
                        parentColumns = "phone",
                        childColumns = "leadPhone",
                        onUpdate = ForeignKey.CASCADE
                )
        },
        indices = {
                @Index(value = {"serverId"}, unique = true),
                @Index(value = {"leadPhone"}),
                @Index(value = {"nextFollowUpAt"}),
                @Index(value = {"createdAt"}),
                @Index(value = {"syncStatus"})
        }
)
public class FollowUpEntity {

    @PrimaryKey(autoGenerate = true)
    private long localId;

    @Nullable
    private String serverId;

    @NonNull
    private String leadPhone = "";

    @Nullable
    private String type;

    @Nullable
    private String outcome;

    @Nullable
    private String notes;

    private long createdAt;
    private long updatedAt;
    private long nextFollowUpAt;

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
    public String getLeadPhone() {
        return leadPhone;
    }

    public void setLeadPhone(@NonNull String leadPhone) {
        this.leadPhone = leadPhone;
    }

    @Nullable
    public String getType() {
        return type;
    }

    public void setType(@Nullable String type) {
        this.type = type;
    }

    @Nullable
    public String getOutcome() {
        return outcome;
    }

    public void setOutcome(@Nullable String outcome) {
        this.outcome = outcome;
    }

    @Nullable
    public String getNotes() {
        return notes;
    }

    public void setNotes(@Nullable String notes) {
        this.notes = notes;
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

    public long getNextFollowUpAt() {
        return nextFollowUpAt;
    }

    public void setNextFollowUpAt(long nextFollowUpAt) {
        this.nextFollowUpAt = nextFollowUpAt;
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
