package com.krishigyan.LeadManagement.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.krishigyan.LeadManagement.data.local.entity.TaskEntity;

import java.util.List;

@Dao
public interface TaskDao {

    @Query("SELECT COUNT(*) FROM tasks WHERE isDeleted = 0 AND date = :date " +
            "AND (:assignedToUserId IS NULL OR assignedToUserId = :assignedToUserId)")
    int countTasksForDate(String date, String assignedToUserId);

    @Query("SELECT * FROM tasks WHERE isDeleted = 0 AND date = :date " +
            "AND (:assignedToUserId IS NULL OR assignedToUserId = :assignedToUserId) " +
            "ORDER BY updatedAt DESC")
    LiveData<List<TaskEntity>> getTasksForDate(String date, String assignedToUserId);

    @Query("SELECT * FROM tasks WHERE isDeleted = 0 AND date > :fromDate " +
            "AND (:assignedToUserId IS NULL OR assignedToUserId = :assignedToUserId) " +
            "ORDER BY date ASC, updatedAt DESC")
    LiveData<List<TaskEntity>> getUpcomingTasks(String fromDate, String assignedToUserId);

    @Query("SELECT * FROM tasks WHERE isDeleted = 0 " +
            "AND (:assignedToUserId IS NULL OR assignedToUserId = :assignedToUserId) " +
            "AND status IN ('COMPLETED', 'DONE') ORDER BY updatedAt DESC")
    LiveData<List<TaskEntity>> getCompletedTasks(String assignedToUserId);

    @Query("SELECT * FROM tasks WHERE isDeleted = 0 AND assignedToUserId = :userId " +
            "AND status = 'STARTED' ORDER BY startedAt DESC LIMIT 1")
    LiveData<TaskEntity> getActiveStartedTaskForUser(String userId);

    @Query("SELECT * FROM tasks WHERE isDeleted = 0 AND assignedToUserId = :userId " +
            "AND status = 'STARTED' ORDER BY startedAt DESC LIMIT 1")
    TaskEntity getActiveStartedTaskForUserSync(String userId);

    @Query("SELECT * FROM tasks WHERE localId = :localId AND isDeleted = 0 LIMIT 1")
    LiveData<TaskEntity> getTaskByLocalId(long localId);

    @Query("SELECT * FROM tasks WHERE localId = :localId AND isDeleted = 0 LIMIT 1")
    TaskEntity getTaskByLocalIdSync(long localId);

    @Query("SELECT * FROM tasks WHERE isDeleted = 0 AND assignedToUserId = :userId")
    List<TaskEntity> getTasksForAssigneeSync(String userId);

    @Query("UPDATE tasks SET status = :status, updatedAt = :updatedAt, syncStatus = :syncStatus WHERE localId = :localId")
    void setTaskStatus(long localId, String status, long updatedAt, String syncStatus);

    @Query("SELECT * FROM tasks WHERE serverId = :serverId LIMIT 1")
    TaskEntity getByServerId(String serverId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(TaskEntity task);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(List<TaskEntity> tasks);

    @Query("SELECT * FROM tasks WHERE syncStatus != 'SYNCED' OR isDeleted = 1 ORDER BY updatedAt ASC")
    LiveData<List<TaskEntity>> getPendingUploads();

    @Query("SELECT * FROM tasks WHERE syncStatus != 'SYNCED' OR isDeleted = 1 ORDER BY updatedAt ASC")
    List<TaskEntity> getPendingUploadsSync();

    @Query("UPDATE tasks SET isDeleted = 1, syncStatus = :syncStatus, updatedAt = :updatedAt, " +
            "updatedByUserId = :updatedByUserId WHERE localId = :localId")
    void markDeleted(long localId, String syncStatus, long updatedAt, String updatedByUserId);

    @Query("UPDATE tasks SET syncStatus = :syncStatus, serverId = COALESCE(:serverId, serverId), " +
            "lastSyncedAt = :lastSyncedAt, updatedAt = :updatedAt WHERE localId = :localId")
    void markSynced(long localId, String serverId, String syncStatus, long lastSyncedAt, long updatedAt);

    @Query("UPDATE tasks SET syncStatus = :syncStatus, updatedAt = :updatedAt WHERE localId = :localId")
    void markSyncFailed(long localId, String syncStatus, long updatedAt);

    @Query("UPDATE tasks SET syncStatus = :pendingStatus, updatedAt = :updatedAt WHERE syncStatus = 'FAILED'")
    void retryFailedRows(String pendingStatus, long updatedAt);
}
