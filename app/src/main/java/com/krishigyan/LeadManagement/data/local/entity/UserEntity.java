package com.krishigyan.LeadManagement.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import com.krishigyan.LeadManagement.utils.SyncStatus;

@Entity(
        tableName = "users",
        indices = {
                @Index(value = {"serverId"}, unique = true),
                @Index(value = {"role"}),
                @Index(value = {"isActive"}),
                @Index(value = {"syncStatus"})
        }
)
public class UserEntity {

    @PrimaryKey
    @NonNull
    private String userId = "";

    @Nullable
    private String serverId;

    @NonNull
    private String name = "";

    @NonNull
    private String phone = "";

    @NonNull
    private String role = "SCHOOL_STAFF";

    private boolean isActive = true;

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

    @NonNull
    public String getUserId() {
        return userId;
    }

    public void setUserId(@NonNull String userId) {
        this.userId = userId;
    }

    @Nullable
    public String getServerId() {
        return serverId;
    }

    public void setServerId(@Nullable String serverId) {
        this.serverId = serverId;
    }

    @NonNull
    public String getName() {
        return name;
    }

    public void setName(@NonNull String name) {
        this.name = name;
    }

    @NonNull
    public String getPhone() {
        return phone;
    }

    public void setPhone(@NonNull String phone) {
        this.phone = phone;
    }

    @NonNull
    public String getRole() {
        return role;
    }

    public void setRole(@NonNull String role) {
        this.role = role;
    }

    public boolean isActive() {
        return isActive;
    }

    public void setActive(boolean active) {
        isActive = active;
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
