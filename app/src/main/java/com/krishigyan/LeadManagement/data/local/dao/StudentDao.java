package com.krishigyan.LeadManagement.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.krishigyan.LeadManagement.data.local.entity.StudentEntity;

import java.util.List;

@Dao
public interface StudentDao {

    @Query("SELECT * FROM students WHERE leadPhone = :leadPhone AND isDeleted = 0 ORDER BY createdAt DESC")
    LiveData<List<StudentEntity>> getByLeadPhone(String leadPhone);

    @Query("SELECT * FROM students WHERE leadPhone = :leadPhone AND isDeleted = 0 ORDER BY createdAt DESC")
    List<StudentEntity> getStudentsByLeadPhone(String leadPhone);

    @Query("SELECT * FROM students WHERE leadPhone IN (:leadPhones) AND isDeleted = 0 " +
            "ORDER BY leadPhone ASC, createdAt DESC")
    List<StudentEntity> getStudentsByLeadPhones(List<String> leadPhones);

    @Query("SELECT * FROM students WHERE serverId = :serverId LIMIT 1")
    StudentEntity getByServerId(String serverId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(StudentEntity student);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(List<StudentEntity> students);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<StudentEntity> students);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertStudents(List<StudentEntity> students);

    @Query("UPDATE students SET isDeleted = 1, syncStatus = :syncStatus, updatedAt = :updatedAt, " +
            "updatedByUserId = :updatedByUserId WHERE leadPhone = :leadPhone AND isDeleted = 0")
    void markDeletedByLeadPhone(String leadPhone, String syncStatus, long updatedAt, String updatedByUserId);

    @Query("UPDATE students SET isDeleted = 1, syncStatus = :syncStatus, updatedAt = :updatedAt, " +
            "updatedByUserId = :updatedByUserId WHERE localId IN (:localIds)")
    void markDeletedByIds(List<Long> localIds, String syncStatus, long updatedAt, String updatedByUserId);

    @Query("SELECT * FROM students WHERE syncStatus != 'SYNCED' OR isDeleted = 1 ORDER BY updatedAt ASC")
    LiveData<List<StudentEntity>> getPendingUploads();

    @Query("SELECT * FROM students WHERE syncStatus != 'SYNCED' OR isDeleted = 1 ORDER BY updatedAt ASC")
    List<StudentEntity> getPendingUploadsSync();

    @Query("UPDATE students SET isDeleted = 1, syncStatus = :syncStatus, updatedAt = :updatedAt, " +
            "updatedByUserId = :updatedByUserId WHERE localId = :localId")
    void markDeleted(long localId, String syncStatus, long updatedAt, String updatedByUserId);

    @Query("UPDATE students SET syncStatus = :syncStatus, serverId = COALESCE(:serverId, serverId), " +
            "lastSyncedAt = :lastSyncedAt, updatedAt = :updatedAt WHERE localId = :localId")
    void markSynced(long localId, String serverId, String syncStatus, long lastSyncedAt, long updatedAt);

    @Query("UPDATE students SET syncStatus = :syncStatus, updatedAt = :updatedAt WHERE localId = :localId")
    void markSyncFailed(long localId, String syncStatus, long updatedAt);

    @Query("UPDATE students SET syncStatus = :pendingStatus, updatedAt = :updatedAt WHERE syncStatus = 'FAILED'")
    void retryFailedRows(String pendingStatus, long updatedAt);
}
