package com.krishigyan.LeadManagement.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.krishigyan.LeadManagement.data.local.entity.UserEntity;

import java.util.List;

@Dao
public interface UserDao {

    @Query("SELECT * FROM users WHERE isDeleted = 0 ORDER BY name ASC")
    LiveData<List<UserEntity>> getAllUsers();

    @Query("SELECT * FROM users WHERE userId = :userId AND isDeleted = 0 LIMIT 1")
    LiveData<UserEntity> getById(String userId);

    @Query("SELECT * FROM users WHERE userId = :userId LIMIT 1")
    LiveData<UserEntity> getByUserId(String userId);

    @Query("SELECT * FROM users WHERE userId = :userId LIMIT 1")
    UserEntity getByIdSync(String userId);

    @Query("SELECT * FROM users WHERE userId = :userId AND isDeleted = 0 LIMIT 1")
    UserEntity getByUserIdSync(String userId);

    @Query("SELECT * FROM users WHERE isDeleted = 0 AND " +
            "UPPER(REPLACE(REPLACE(TRIM(role), ' ', '_'), '-', '_')) = " +
            "UPPER(REPLACE(REPLACE(TRIM(:role), ' ', '_'), '-', '_')) " +
            "ORDER BY name ASC")
    LiveData<List<UserEntity>> getByRole(String role);

    @Query("SELECT * FROM users WHERE isDeleted = 0 AND isActive = 1 AND " +
            "UPPER(REPLACE(REPLACE(TRIM(role), ' ', '_'), '-', '_')) = " +
            "UPPER(REPLACE(REPLACE(TRIM(:role), ' ', '_'), '-', '_')) " +
            "ORDER BY name ASC")
    LiveData<List<UserEntity>> getUsersByRole(String role);

    @Query("SELECT * FROM users WHERE isDeleted = 0 AND (" +
            "name LIKE '%' || :query || '%' OR phone LIKE '%' || :query || '%') ORDER BY name ASC")
    LiveData<List<UserEntity>> search(String query);

    @Query("SELECT * FROM users WHERE isDeleted = 0 AND " +
            "UPPER(REPLACE(REPLACE(TRIM(role), ' ', '_'), '-', '_')) = " +
            "UPPER(REPLACE(REPLACE(TRIM(:role), ' ', '_'), '-', '_')) AND (" +
            "name LIKE '%' || :query || '%' OR phone LIKE '%' || :query || '%') ORDER BY name ASC")
    LiveData<List<UserEntity>> searchByRole(String query, String role);

    @Query("SELECT * FROM users WHERE isDeleted = 0 AND isActive = 1 ORDER BY name ASC")
    List<UserEntity> getAllActiveUsersSync();

    @Query("SELECT * FROM users WHERE isDeleted = 0 AND isActive = 1 AND " +
            "UPPER(REPLACE(REPLACE(TRIM(role), ' ', '_'), '-', '_')) = " +
            "UPPER(REPLACE(REPLACE(TRIM(:role), ' ', '_'), '-', '_')) " +
            "ORDER BY name ASC")
    List<UserEntity> getUsersByRoleSync(String role);

    @Query("SELECT * FROM users WHERE serverId = :serverId LIMIT 1")
    UserEntity getByServerId(String serverId);

    @Query("SELECT * FROM users WHERE isDeleted = 0 AND phone = :phone LIMIT 1")
    UserEntity getByPhoneSync(String phone);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(UserEntity user);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(List<UserEntity> users);

    @Query("SELECT * FROM users WHERE syncStatus != 'SYNCED' OR isDeleted = 1 ORDER BY updatedAt ASC")
    LiveData<List<UserEntity>> getPendingUploads();

    @Query("SELECT * FROM users WHERE syncStatus != 'SYNCED' OR isDeleted = 1 ORDER BY updatedAt ASC")
    List<UserEntity> getPendingUploadsSync();

    @Query("UPDATE users SET isDeleted = 1, syncStatus = :syncStatus, updatedAt = :updatedAt, " +
            "updatedByUserId = :updatedByUserId WHERE userId = :userId")
    void markDeleted(String userId, String syncStatus, long updatedAt, String updatedByUserId);

    @Query("UPDATE users SET isActive = 0, syncStatus = :syncStatus, updatedAt = :updatedAt, " +
            "updatedByUserId = :updatedByUserId WHERE userId = :userId AND isDeleted = 0")
    void disableUser(String userId, String syncStatus, long updatedAt, String updatedByUserId);

    @Query("UPDATE users SET syncStatus = :syncStatus, serverId = COALESCE(:serverId, serverId), " +
            "lastSyncedAt = :lastSyncedAt, updatedAt = :updatedAt WHERE userId = :userId")
    void markSynced(String userId, String serverId, String syncStatus, long lastSyncedAt, long updatedAt);

    @Query("UPDATE users SET syncStatus = :syncStatus, updatedAt = :updatedAt WHERE userId = :userId")
    void markSyncFailed(String userId, String syncStatus, long updatedAt);

    @Query("UPDATE users SET syncStatus = :pendingStatus, updatedAt = :updatedAt WHERE syncStatus = 'FAILED'")
    void retryFailedRows(String pendingStatus, long updatedAt);
}
