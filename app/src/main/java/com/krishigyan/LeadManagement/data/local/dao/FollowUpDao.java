package com.krishigyan.LeadManagement.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.krishigyan.LeadManagement.data.local.entity.FollowUpEntity;

import java.util.List;

@Dao
public interface FollowUpDao {

    @Query("SELECT * FROM followups WHERE leadPhone = :leadPhone AND isDeleted = 0 ORDER BY createdAt DESC")
    LiveData<List<FollowUpEntity>> getByLeadPhone(String leadPhone);

    @Query("SELECT * FROM followups WHERE serverId = :serverId LIMIT 1")
    FollowUpEntity getByServerId(String serverId);

    @Query("SELECT COUNT(*) FROM followups WHERE isDeleted = 0 AND createdAt BETWEEN :fromMillis AND :toMillis " +
            "AND (:createdByUserId IS NULL OR createdByUserId = :createdByUserId)")
    int countFollowUpsBetween(long fromMillis, long toMillis, String createdByUserId);

    @Query("SELECT COUNT(*) FROM followups WHERE isDeleted = 0 AND createdAt BETWEEN :fromMillis AND :toMillis " +
            "AND (:createdByUserId IS NULL OR createdByUserId = :createdByUserId)")
    int countFollowUps(long fromMillis, long toMillis, String createdByUserId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(FollowUpEntity followUp);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(List<FollowUpEntity> followUps);

    @Query("SELECT * FROM followups WHERE syncStatus != 'SYNCED' OR isDeleted = 1 ORDER BY updatedAt ASC")
    LiveData<List<FollowUpEntity>> getPendingUploads();

    @Query("SELECT * FROM followups WHERE syncStatus != 'SYNCED' OR isDeleted = 1 ORDER BY updatedAt ASC")
    List<FollowUpEntity> getPendingUploadsSync();

    @Query("UPDATE followups SET isDeleted = 1, syncStatus = :syncStatus, updatedAt = :updatedAt, " +
            "updatedByUserId = :updatedByUserId WHERE localId = :localId")
    void markDeleted(long localId, String syncStatus, long updatedAt, String updatedByUserId);

    @Query("UPDATE followups SET syncStatus = :syncStatus, serverId = COALESCE(:serverId, serverId), " +
            "lastSyncedAt = :lastSyncedAt, updatedAt = :updatedAt WHERE localId = :localId")
    void markSynced(long localId, String serverId, String syncStatus, long lastSyncedAt, long updatedAt);

    @Query("UPDATE followups SET syncStatus = :syncStatus, updatedAt = :updatedAt WHERE localId = :localId")
    void markSyncFailed(long localId, String syncStatus, long updatedAt);

    @Query("UPDATE followups SET syncStatus = :pendingStatus, updatedAt = :updatedAt WHERE syncStatus = 'FAILED'")
    void retryFailedRows(String pendingStatus, long updatedAt);
}
