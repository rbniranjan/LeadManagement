package com.krishigyan.LeadManagement.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.krishigyan.LeadManagement.data.local.entity.TaskStatusLogEntity;

import java.util.List;

@Dao
public interface TaskStatusLogDao {

    @Query("SELECT * FROM task_status_logs WHERE taskLocalId = :taskLocalId AND isDeleted = 0 ORDER BY changedAt DESC")
    LiveData<List<TaskStatusLogEntity>> getByTaskLocalId(long taskLocalId);

    @Query("SELECT * FROM task_status_logs WHERE serverId = :serverId LIMIT 1")
    TaskStatusLogEntity getByServerId(String serverId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(TaskStatusLogEntity log);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(List<TaskStatusLogEntity> logs);

    @Query("SELECT * FROM task_status_logs WHERE syncStatus != 'SYNCED' OR isDeleted = 1 ORDER BY updatedAt ASC")
    LiveData<List<TaskStatusLogEntity>> getPendingUploads();

    @Query("SELECT * FROM task_status_logs WHERE syncStatus != 'SYNCED' OR isDeleted = 1 ORDER BY updatedAt ASC")
    List<TaskStatusLogEntity> getPendingUploadsSync();

    @Query("UPDATE task_status_logs SET isDeleted = 1, syncStatus = :syncStatus, updatedAt = :updatedAt, " +
            "updatedByUserId = :updatedByUserId WHERE localId = :localId")
    void markDeleted(long localId, String syncStatus, long updatedAt, String updatedByUserId);

    @Query("UPDATE task_status_logs SET syncStatus = :syncStatus, serverId = COALESCE(:serverId, serverId), " +
            "lastSyncedAt = :lastSyncedAt, updatedAt = :updatedAt WHERE localId = :localId")
    void markSynced(long localId, String serverId, String syncStatus, long lastSyncedAt, long updatedAt);

    @Query("UPDATE task_status_logs SET syncStatus = :syncStatus, updatedAt = :updatedAt WHERE localId = :localId")
    void markSyncFailed(long localId, String syncStatus, long updatedAt);

    @Query("UPDATE task_status_logs SET syncStatus = :pendingStatus, updatedAt = :updatedAt WHERE syncStatus = 'FAILED'")
    void retryFailedRows(String pendingStatus, long updatedAt);
}
