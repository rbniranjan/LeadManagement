package com.krishigyan.LeadManagement.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.krishigyan.LeadManagement.data.local.entity.LeadEntity;
import com.krishigyan.LeadManagement.data.local.model.TaskLeadCount;

import java.util.List;

@Dao
public interface LeadDao {

    @Query("SELECT COUNT(*) FROM leads WHERE isDeleted = 0")
    int countAllLeads();

    @Query("SELECT * FROM leads WHERE isDeleted = 0 ORDER BY updatedAt DESC")
    LiveData<List<LeadEntity>> getAllLeads();

    @Query("SELECT DISTINCT area FROM leads WHERE isDeleted = 0 AND area IS NOT NULL " +
            "AND TRIM(area) != '' ORDER BY area COLLATE NOCASE")
    LiveData<List<String>> getDistinctAreas();

    @Query("SELECT * FROM leads WHERE isDeleted = 0 AND nextFollowUpAt > 0 AND nextFollowUpAt < :now " +
            "ORDER BY nextFollowUpAt ASC")
    LiveData<List<LeadEntity>> getOverdueLeads(long now);

    @Query("SELECT * FROM leads WHERE isDeleted = 0 AND nextFollowUpAt BETWEEN :startOfDay AND :endOfDay " +
            "ORDER BY nextFollowUpAt ASC")
    LiveData<List<LeadEntity>> getDueTodayLeads(long startOfDay, long endOfDay);

    @Query("SELECT COUNT(*) FROM leads WHERE isDeleted = 0 AND status IN ('NEW', 'ACTIVE') " +
            "AND nextFollowUpAt BETWEEN :startOfDay AND :endOfDay")
    int countDueToday(long startOfDay, long endOfDay);

    @Query("SELECT * FROM leads WHERE isDeleted = 0 AND (phone LIKE '%' || :query || '%' " +
            "OR parentName LIKE '%' || :query || '%' OR area LIKE '%' || :query || '%') " +
            "ORDER BY updatedAt DESC")
    LiveData<List<LeadEntity>> searchLeads(String query);

    @Query("SELECT COUNT(*) FROM leads WHERE isDeleted = 0 AND createdAt BETWEEN :fromMillis AND :toMillis " +
            "AND (:createdByUserId IS NULL OR createdByUserId = :createdByUserId)")
    int countLeadsCreatedBetween(long fromMillis, long toMillis, String createdByUserId);

    @Query("SELECT COUNT(*) FROM leads WHERE isDeleted = 0 AND status IN ('NEW', 'ACTIVE') " +
            "AND nextFollowUpAt > 0 AND nextFollowUpAt < :startOfDay")
    int countOverdueAt(long startOfDay);

    @Query("SELECT COUNT(*) FROM leads WHERE isDeleted = 0 AND status IN ('NEW', 'ACTIVE') " +
            "AND nextFollowUpAt > 0 AND nextFollowUpAt < :startOfDay")
    int countOverdue(long startOfDay);

    @Query("SELECT COUNT(*) FROM leads WHERE isDeleted = 0 AND status = 'CONVERTED' " +
            "AND updatedAt BETWEEN :fromMillis AND :toMillis " +
            "AND (:lastFollowedUpByUserId IS NULL OR lastFollowedUpByUserId = :lastFollowedUpByUserId)")
    int countConvertedBetween(long fromMillis, long toMillis, String lastFollowedUpByUserId);

    @Query("SELECT * FROM leads WHERE phone = :phone AND isDeleted = 0 LIMIT 1")
    LiveData<LeadEntity> getLeadByPhone(String phone);

    @Query("SELECT * FROM leads WHERE phone = :phone AND isDeleted = 0 LIMIT 1")
    LeadEntity getLeadByPhoneSync(String phone);

    @Query("SELECT * FROM leads WHERE isDeleted = 0 AND createdByUserId = :userId ORDER BY updatedAt DESC")
    LiveData<List<LeadEntity>> getLeadsByCreatedByUserId(String userId);

    @Query("SELECT COUNT(*) FROM leads WHERE isDeleted = 0 AND createdAt BETWEEN :fromMillis AND :toMillis " +
            "AND (:createdByUserId IS NULL OR createdByUserId = :createdByUserId) " +
            "AND (:areaQuery IS NULL OR :areaQuery = '' OR area LIKE '%' || :areaQuery || '%')")
    int countLeadsCreated(long fromMillis, long toMillis, String createdByUserId, String areaQuery);

    @Query("SELECT COUNT(*) FROM leads WHERE isDeleted = 0 AND status = 'CONVERTED' " +
            "AND updatedAt BETWEEN :fromMillis AND :toMillis " +
            "AND (:lastFollowedUpByUserId IS NULL OR lastFollowedUpByUserId = :lastFollowedUpByUserId) " +
            "AND (:areaQuery IS NULL OR :areaQuery = '' OR area LIKE '%' || :areaQuery || '%')")
    int countConverted(long fromMillis, long toMillis, String lastFollowedUpByUserId, String areaQuery);

    @Query("SELECT COUNT(*) FROM leads WHERE isDeleted = 0 AND status IN ('NEW', 'ACTIVE') " +
            "AND nextFollowUpAt > 0 AND nextFollowUpAt < :nowMillis " +
            "AND (:areaQuery IS NULL OR :areaQuery = '' OR area LIKE '%' || :areaQuery || '%')")
    int countOverdue(long nowMillis, String areaQuery);

    @Query("SELECT * FROM leads WHERE isDeleted = 0 AND createdAt BETWEEN :fromMillis AND :toMillis " +
            "AND (:createdByUserId IS NULL OR createdByUserId = :createdByUserId) " +
            "AND (:areaQuery IS NULL OR :areaQuery = '' OR area LIKE '%' || :areaQuery || '%') " +
            "ORDER BY updatedAt DESC")
    List<LeadEntity> getLeadsCreated(long fromMillis, long toMillis, String createdByUserId, String areaQuery);

    @Query("SELECT * FROM leads WHERE isDeleted = 0 AND status = 'CONVERTED' " +
            "AND updatedAt BETWEEN :fromMillis AND :toMillis " +
            "AND (:lastFollowedUpByUserId IS NULL OR lastFollowedUpByUserId = :lastFollowedUpByUserId) " +
            "AND (:areaQuery IS NULL OR :areaQuery = '' OR area LIKE '%' || :areaQuery || '%') " +
            "ORDER BY updatedAt DESC")
    List<LeadEntity> getConvertedLeads(long fromMillis, long toMillis,
                                       String lastFollowedUpByUserId,
                                       String areaQuery);

    @Query("SELECT * FROM leads WHERE isDeleted = 0 AND status IN ('NEW', 'ACTIVE') " +
            "AND nextFollowUpAt > 0 AND nextFollowUpAt < :nowMillis " +
            "AND (:areaQuery IS NULL OR :areaQuery = '' OR area LIKE '%' || :areaQuery || '%') " +
            "ORDER BY nextFollowUpAt ASC")
    List<LeadEntity> getOverdueLeadsForReport(long nowMillis, String areaQuery);

    @Query("SELECT * FROM leads WHERE isDeleted = 0 AND phone IN (" +
            "SELECT DISTINCT leadPhone FROM followups WHERE isDeleted = 0 " +
            "AND createdAt BETWEEN :fromMillis AND :toMillis " +
            "AND (:createdByUserId IS NULL OR createdByUserId = :createdByUserId)) " +
            "AND (:areaQuery IS NULL OR :areaQuery = '' OR area LIKE '%' || :areaQuery || '%') " +
            "ORDER BY updatedAt DESC")
    List<LeadEntity> getLeadsWithFollowUps(long fromMillis, long toMillis,
                                           String createdByUserId,
                                           String areaQuery);

    @Query("SELECT COUNT(*) FROM leads WHERE isDeleted = 0 AND activeTaskLocalId = :taskLocalId")
    int countLeadsByTaskLocalId(long taskLocalId);

    @Query("SELECT activeTaskLocalId AS taskLocalId, COUNT(*) AS leadCount FROM leads " +
            "WHERE isDeleted = 0 AND activeTaskLocalId IN (:taskLocalIds) GROUP BY activeTaskLocalId")
    List<TaskLeadCount> countLeadsByTaskLocalIds(List<Long> taskLocalIds);

    @Query("SELECT * FROM leads WHERE isDeleted = 0 AND activeTaskLocalId = :taskLocalId ORDER BY updatedAt DESC")
    LiveData<List<LeadEntity>> getLeadsByTaskLocalId(long taskLocalId);

    @Query("SELECT * FROM leads WHERE serverId = :serverId LIMIT 1")
    LeadEntity getByServerId(String serverId);

    @Query("SELECT * FROM leads WHERE serverId = :serverId LIMIT 1")
    LeadEntity getLeadByServerId(String serverId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(LeadEntity lead);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(List<LeadEntity> leads);

    @Query("SELECT * FROM leads WHERE syncStatus != 'SYNCED' OR isDeleted = 1 ORDER BY updatedAt ASC")
    LiveData<List<LeadEntity>> getPendingUploads();

    @Query("SELECT * FROM leads WHERE syncStatus != 'SYNCED' OR isDeleted = 1 ORDER BY updatedAt ASC")
    List<LeadEntity> getPendingUploadsSync();

    @Query("UPDATE leads SET isDeleted = 1, syncStatus = :syncStatus, updatedAt = :updatedAt, " +
            "updatedByUserId = :updatedByUserId WHERE phone = :phone")
    void markDeleted(String phone, String syncStatus, long updatedAt, String updatedByUserId);

    @Query("UPDATE leads SET syncStatus = :syncStatus, serverId = COALESCE(:serverId, serverId), " +
            "lastSyncedAt = :lastSyncedAt, updatedAt = :updatedAt WHERE phone = :phone")
    void markSynced(String phone, String serverId, String syncStatus, long lastSyncedAt, long updatedAt);

    @Query("UPDATE leads SET syncStatus = :syncStatus, updatedAt = :updatedAt WHERE phone = :phone")
    void markSyncFailed(String phone, String syncStatus, long updatedAt);

    @Query("UPDATE leads SET syncStatus = :pendingStatus, updatedAt = :updatedAt WHERE syncStatus = 'FAILED'")
    void retryFailedRows(String pendingStatus, long updatedAt);
}
