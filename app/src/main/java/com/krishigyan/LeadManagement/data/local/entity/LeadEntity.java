package com.krishigyan.LeadManagement.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import com.krishigyan.LeadManagement.utils.SyncStatus;

@Entity(
        tableName = "leads",
        indices = {
                @Index(value = {"serverId"}, unique = true),
                @Index(value = {"nextFollowUpAt"}),
                @Index(value = {"status"}),
                @Index(value = {"activeTaskLocalId"}),
                @Index(value = {"activeTaskServerId"}),
                @Index(value = {"syncStatus"})
        }
)
public class LeadEntity {

    @PrimaryKey
    @NonNull
    private String phone;

    @Nullable
    private String serverId;

    @Nullable
    private String parentName;

    @Nullable
    private String area;

    @Nullable
    private String address;

    @NonNull
    private String interestedIn = "SCHOOL";

    @NonNull
    private String status = "NEW";

    private long nextFollowUpAt;
    private long lastFollowedUpAt;

    @Nullable
    private String createdByUserId;

    @Nullable
    private String updatedByUserId;

    @Nullable
    private String lastFollowedUpByUserId;

    @Nullable
    private Long activeTaskLocalId;

    @Nullable
    private String activeTaskServerId;

    private long createdAt;
    private long updatedAt;

    @NonNull
    private String syncStatus = SyncStatus.PENDING;

    private long lastSyncedAt;
    private boolean isDeleted;

    public LeadEntity(@NonNull String phone) {
        this.phone = phone;
    }

    @NonNull
    public String getPhone() {
        return phone;
    }

    @Nullable
    public String getServerId() {
        return serverId;
    }

    public void setServerId(@Nullable String serverId) {
        this.serverId = serverId;
    }

    @Nullable
    public String getParentName() {
        return parentName;
    }

    public void setParentName(@Nullable String parentName) {
        this.parentName = parentName;
    }

    @Nullable
    public String getArea() {
        return area;
    }

    public void setArea(@Nullable String area) {
        this.area = area;
    }

    @Nullable
    public String getAddress() {
        return address;
    }

    public void setAddress(@Nullable String address) {
        this.address = address;
    }

    @NonNull
    public String getInterestedIn() {
        return interestedIn;
    }

    public void setInterestedIn(@NonNull String interestedIn) {
        this.interestedIn = interestedIn;
    }

    @NonNull
    public String getStatus() {
        return status;
    }

    public void setStatus(@NonNull String status) {
        this.status = status;
    }

    public long getNextFollowUpAt() {
        return nextFollowUpAt;
    }

    public void setNextFollowUpAt(long nextFollowUpAt) {
        this.nextFollowUpAt = nextFollowUpAt;
    }

    public long getLastFollowedUpAt() {
        return lastFollowedUpAt;
    }

    public void setLastFollowedUpAt(long lastFollowedUpAt) {
        this.lastFollowedUpAt = lastFollowedUpAt;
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

    @Nullable
    public String getLastFollowedUpByUserId() {
        return lastFollowedUpByUserId;
    }

    public void setLastFollowedUpByUserId(@Nullable String lastFollowedUpByUserId) {
        this.lastFollowedUpByUserId = lastFollowedUpByUserId;
    }

    @Nullable
    public Long getActiveTaskLocalId() {
        return activeTaskLocalId;
    }

    public void setActiveTaskLocalId(@Nullable Long activeTaskLocalId) {
        this.activeTaskLocalId = activeTaskLocalId;
    }

    @Nullable
    public String getActiveTaskServerId() {
        return activeTaskServerId;
    }

    public void setActiveTaskServerId(@Nullable String activeTaskServerId) {
        this.activeTaskServerId = activeTaskServerId;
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
