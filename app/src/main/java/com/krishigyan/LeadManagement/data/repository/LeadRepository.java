package com.krishigyan.LeadManagement.data.repository;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.krishigyan.LeadManagement.data.local.dao.FollowUpDao;
import com.krishigyan.LeadManagement.data.local.dao.LeadDao;
import com.krishigyan.LeadManagement.data.local.dao.StudentDao;
import com.krishigyan.LeadManagement.data.local.dao.TaskDao;
import com.krishigyan.LeadManagement.data.local.db.AppDatabase;
import com.krishigyan.LeadManagement.data.local.entity.FollowUpEntity;
import com.krishigyan.LeadManagement.data.local.entity.LeadEntity;
import com.krishigyan.LeadManagement.data.local.entity.StudentEntity;
import com.krishigyan.LeadManagement.data.local.entity.TaskEntity;
import com.krishigyan.LeadManagement.data.local.model.TaskLeadCount;
import com.krishigyan.LeadManagement.utils.PhoneUtils;
import com.krishigyan.LeadManagement.utils.SyncStatus;
import com.krishigyan.LeadManagement.utils.UserRoles;
import com.krishigyan.LeadManagement.utils.UserSession;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LeadRepository {

    public interface LeadLookupCallback {
        void onResult(LeadEntity leadEntity);
    }

    public interface SaveCallback {
        void onSuccess();

        void onError(Throwable throwable);
    }

    public interface ActionCallback {
        void onSuccess();

        void onError(@Nullable Throwable throwable);
    }

    public interface TaskLeadCountCallback {
        void onResult(@NonNull Map<Long, Integer> leadCountsByTask);
    }

    public interface PrimaryStudentCallback {
        void onResult(@NonNull Map<String, StudentEntity> primaryStudentByLeadPhone);
    }

    public interface StudentsByLeadPhoneCallback {
        void onResult(@NonNull Map<String, List<StudentEntity>> studentsByLeadPhone);
    }

    private final AppDatabase appDatabase;
    private final LeadDao leadDao;
    private final StudentDao studentDao;
    private final FollowUpDao followUpDao;
    private final TaskDao taskDao;
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public LeadRepository(Application application) {
        appDatabase = AppDatabase.getInstance(application);
        leadDao = appDatabase.leadDao();
        studentDao = appDatabase.studentDao();
        followUpDao = appDatabase.followUpDao();
        taskDao = appDatabase.taskDao();
    }

    public LiveData<List<LeadEntity>> getAllLeads() {
        return leadDao.getAllLeads();
    }

    public LiveData<List<String>> getDistinctAreas() {
        return leadDao.getDistinctAreas();
    }

    public LiveData<List<LeadEntity>> getOverdueLeads(long now) {
        return leadDao.getOverdueLeads(now);
    }

    public LiveData<List<LeadEntity>> getDueTodayLeads(long startOfDay, long endOfDay) {
        return leadDao.getDueTodayLeads(startOfDay, endOfDay);
    }

    public LiveData<List<LeadEntity>> searchLeads(String query) {
        return leadDao.searchLeads(query);
    }

    public LiveData<LeadEntity> getLeadByPhone(String phone) {
        return leadDao.getLeadByPhone(phone);
    }

    public LiveData<List<StudentEntity>> getStudentsByLeadPhone(String leadPhone) {
        return studentDao.getByLeadPhone(leadPhone);
    }

    public LiveData<List<FollowUpEntity>> getFollowUpsByLeadPhone(String leadPhone) {
        return followUpDao.getByLeadPhone(leadPhone);
    }

    public LiveData<List<LeadEntity>> getLeadsByTaskLocalId(long taskLocalId) {
        return leadDao.getLeadsByTaskLocalId(taskLocalId);
    }

    public int countLeadsByTaskLocalId(long taskLocalId) {
        return leadDao.countLeadsByTaskLocalId(taskLocalId);
    }

    public void getLeadCountsForTasks(@NonNull List<Long> taskLocalIds,
                                      @NonNull TaskLeadCountCallback callback) {
        ioExecutor.execute(() -> {
            Map<Long, Integer> counts = new HashMap<>();
            if (!taskLocalIds.isEmpty()) {
                List<TaskLeadCount> rawCounts = leadDao.countLeadsByTaskLocalIds(taskLocalIds);
                if (rawCounts != null) {
                    for (TaskLeadCount taskLeadCount : rawCounts) {
                        if (taskLeadCount.getTaskLocalId() != null) {
                            counts.put(taskLeadCount.getTaskLocalId(), taskLeadCount.getLeadCount());
                        }
                    }
                }
            }
            mainHandler.post(() -> callback.onResult(counts));
        });
    }

    public void getPrimaryStudentsByLeadPhones(@NonNull List<String> leadPhones,
                                               @NonNull PrimaryStudentCallback callback) {
        ioExecutor.execute(() -> {
            Map<String, StudentEntity> primaryStudents = new HashMap<>();
            if (!leadPhones.isEmpty()) {
                List<StudentEntity> students = studentDao.getStudentsByLeadPhones(leadPhones);
                if (students != null) {
                    for (StudentEntity student : students) {
                        if (student == null || isBlank(student.getLeadPhone())) {
                            continue;
                        }
                        if (!primaryStudents.containsKey(student.getLeadPhone())) {
                            primaryStudents.put(student.getLeadPhone(), student);
                        }
                    }
                }
            }
            mainHandler.post(() -> callback.onResult(primaryStudents));
        });
    }

    public void getStudentsByLeadPhones(@NonNull List<String> leadPhones,
                                        @NonNull StudentsByLeadPhoneCallback callback) {
        ioExecutor.execute(() -> {
            Map<String, List<StudentEntity>> studentsByLeadPhone = new HashMap<>();
            if (!leadPhones.isEmpty()) {
                List<StudentEntity> students = studentDao.getStudentsByLeadPhones(leadPhones);
                if (students != null) {
                    for (StudentEntity student : students) {
                        if (student == null || isBlank(student.getLeadPhone())) {
                            continue;
                        }
                        String leadPhone = student.getLeadPhone();
                        List<StudentEntity> list = studentsByLeadPhone.get(leadPhone);
                        if (list == null) {
                            list = new ArrayList<>();
                            studentsByLeadPhone.put(leadPhone, list);
                        }
                        list.add(student);
                    }
                }
            }
            mainHandler.post(() -> callback.onResult(studentsByLeadPhone));
        });
    }

    public void upsertFromServer(List<LeadEntity> serverModels) {
        ioExecutor.execute(() -> leadDao.upsert(serverModels));
    }

    public LiveData<List<LeadEntity>> getPendingUploads() {
        return leadDao.getPendingUploads();
    }

    // For leads, localId represents the immutable local business key: phone.
    public void markSynced(String localId, String serverId, long lastSyncedAt) {
        ioExecutor.execute(() -> leadDao.markSynced(
                localId,
                serverId,
                SyncStatus.SYNCED,
                lastSyncedAt,
                System.currentTimeMillis()
        ));
    }

    public void markSyncFailed(String localId) {
        ioExecutor.execute(() -> leadDao.markSyncFailed(
                localId,
                SyncStatus.FAILED,
                System.currentTimeMillis()
        ));
    }

    public void softDelete(String localId) {
        ioExecutor.execute(() -> leadDao.markDeleted(
                localId,
                SyncStatus.DELETED,
                System.currentTimeMillis(),
                null
        ));
    }

    public void findLeadByPhone(String phone, LeadLookupCallback callback) {
        ioExecutor.execute(() -> {
            LeadEntity resolvedLead = leadDao.getLeadByPhoneSync(phone);
            if (resolvedLead == null) {
                String normalizedIndian = PhoneUtils.normalizeIndianPhone(phone);
                String normalizedE164 = PhoneUtils.normalizeToE164(phone);
                if (!isBlank(normalizedIndian) && !sameText(normalizedIndian, phone)) {
                    resolvedLead = leadDao.getLeadByPhoneSync(normalizedIndian);
                }
                if (resolvedLead == null
                        && !isBlank(normalizedE164)
                        && !sameText(normalizedE164, phone)) {
                    resolvedLead = leadDao.getLeadByPhoneSync(normalizedE164);
                }
                if (resolvedLead == null && !isBlank(normalizedE164)) {
                    String indianFromE164 = PhoneUtils.normalizeIndianPhone(normalizedE164);
                    if (!isBlank(indianFromE164) && !sameText(indianFromE164, normalizedE164)) {
                        resolvedLead = leadDao.getLeadByPhoneSync(indianFromE164);
                    }
                }
            }
            LeadEntity finalResolvedLead = resolvedLead;
            mainHandler.post(() -> callback.onResult(finalResolvedLead));
        });
    }

    public void saveLeadAndStudents(LeadEntity lead,
                                    List<StudentEntity> students,
                                    SaveCallback callback) {
        saveLeadAndStudents(lead, students, false, callback);
    }

    public void saveLeadAndStudents(LeadEntity lead,
                                    List<StudentEntity> students,
                                    boolean autoTagActiveTask,
                                    SaveCallback callback) {
        ioExecutor.execute(() -> {
            try {
                if (autoTagActiveTask
                        && lead.getActiveTaskLocalId() == null
                        && UserRoles.FIELD_STAFF.equals(UserSession.getCurrentUserRole())) {
                    TaskEntity activeTask = taskDao.getActiveStartedTaskForUserSync(
                            UserSession.getCurrentUserId()
                    );
                    if (activeTask != null) {
                        lead.setActiveTaskLocalId(activeTask.getLocalId());
                    }
                }

                long now = System.currentTimeMillis();
                String resolvedUpdatedByUserId = lead.getUpdatedByUserId();
                if (isBlank(resolvedUpdatedByUserId)) {
                    resolvedUpdatedByUserId = UserSession.getCurrentUserId();
                }
                final String updatedByUserId = resolvedUpdatedByUserId;
                appDatabase.runInTransaction(() -> {
                    leadDao.upsert(lead);
                    mergeStudentsForLead(
                            lead.getPhone(),
                            students == null ? new ArrayList<>() : students,
                            updatedByUserId,
                            now
                    );
                });
                mainHandler.post(callback::onSuccess);
            } catch (Throwable throwable) {
                mainHandler.post(() -> callback.onError(throwable));
            }
        });
    }

    private void mergeStudentsForLead(@NonNull String leadPhone,
                                      @NonNull List<StudentEntity> incomingStudents,
                                      @NonNull String updatedByUserId,
                                      long now) {
        List<StudentEntity> existingStudents = studentDao.getStudentsByLeadPhone(leadPhone);
        if (existingStudents == null) {
            existingStudents = new ArrayList<>();
        }

        Map<String, StudentEntity> existingByServerId = new HashMap<>();
        Map<Long, StudentEntity> existingByLocalId = new HashMap<>();
        for (StudentEntity existingStudent : existingStudents) {
            if (!isBlank(existingStudent.getServerId())) {
                existingByServerId.put(existingStudent.getServerId(), existingStudent);
            }
            if (existingStudent.getLocalId() > 0) {
                existingByLocalId.put(existingStudent.getLocalId(), existingStudent);
            }
        }

        Set<Long> matchedLocalIds = new HashSet<>();
        List<StudentEntity> rowsToUpsert = new ArrayList<>();

        for (StudentEntity incomingStudent : incomingStudents) {
            if (incomingStudent == null) {
                continue;
            }

            StudentEntity existingStudent = null;
            if (!isBlank(incomingStudent.getServerId())) {
                existingStudent = existingByServerId.get(incomingStudent.getServerId());
            }
            if (existingStudent == null && incomingStudent.getLocalId() > 0) {
                existingStudent = existingByLocalId.get(incomingStudent.getLocalId());
            }

            if (existingStudent != null) {
                matchedLocalIds.add(existingStudent.getLocalId());
                boolean changed = studentContentChanged(existingStudent, incomingStudent, leadPhone);
                if (!changed
                        && isBlank(existingStudent.getServerId())
                        && !isBlank(incomingStudent.getServerId())) {
                    existingStudent.setServerId(incomingStudent.getServerId());
                    changed = true;
                }

                if (changed) {
                    existingStudent.setLeadPhone(leadPhone);
                    existingStudent.setName(incomingStudent.getName());
                    existingStudent.setClassSeeking(incomingStudent.getClassSeeking());
                    existingStudent.setDeleted(false);
                    existingStudent.setSyncStatus(SyncStatus.PENDING);
                    existingStudent.setUpdatedAt(now);
                    existingStudent.setUpdatedByUserId(updatedByUserId);
                }
                rowsToUpsert.add(existingStudent);
                continue;
            }

            StudentEntity newStudent = new StudentEntity();
            if (incomingStudent.getLocalId() > 0) {
                newStudent.setLocalId(incomingStudent.getLocalId());
            }
            newStudent.setServerId(incomingStudent.getServerId());
            newStudent.setLeadPhone(leadPhone);
            newStudent.setName(incomingStudent.getName());
            newStudent.setClassSeeking(incomingStudent.getClassSeeking());
            newStudent.setCreatedAt(incomingStudent.getCreatedAt() > 0 ? incomingStudent.getCreatedAt() : now);
            newStudent.setUpdatedAt(now);

            String createdByUserId = incomingStudent.getCreatedByUserId();
            if (isBlank(createdByUserId)) {
                createdByUserId = updatedByUserId;
            }
            newStudent.setCreatedByUserId(createdByUserId);
            newStudent.setUpdatedByUserId(updatedByUserId);
            newStudent.setSyncStatus(SyncStatus.PENDING);
            newStudent.setLastSyncedAt(incomingStudent.getLastSyncedAt() > 0
                    ? incomingStudent.getLastSyncedAt()
                    : 0L);
            newStudent.setDeleted(false);
            rowsToUpsert.add(newStudent);
        }

        for (StudentEntity existingStudent : existingStudents) {
            if (matchedLocalIds.contains(existingStudent.getLocalId())) {
                continue;
            }
            existingStudent.setDeleted(true);
            existingStudent.setSyncStatus(SyncStatus.DELETED);
            existingStudent.setUpdatedAt(now);
            existingStudent.setUpdatedByUserId(updatedByUserId);
            rowsToUpsert.add(existingStudent);
        }

        if (!rowsToUpsert.isEmpty()) {
            studentDao.upsertStudents(rowsToUpsert);
        }
    }

    private boolean studentContentChanged(@NonNull StudentEntity existingStudent,
                                          @NonNull StudentEntity incomingStudent,
                                          @NonNull String leadPhone) {
        return !sameText(existingStudent.getLeadPhone(), leadPhone)
                || !sameText(existingStudent.getName(), incomingStudent.getName())
                || !sameText(existingStudent.getClassSeeking(), incomingStudent.getClassSeeking())
                || existingStudent.isDeleted();
    }

    private boolean sameText(String left, String right) {
        if (left == null) {
            return right == null;
        }
        return left.equals(right);
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    public void addFollowUp(String leadPhone,
                            String followUpType,
                            String followUpOutcome,
                            long nextFollowUpAt,
                            String notes,
                            String currentUserId) {
        addFollowUp(
                leadPhone,
                followUpType,
                followUpOutcome,
                nextFollowUpAt,
                notes,
                currentUserId,
                null
        );
    }

    public void addFollowUp(String leadPhone,
                            String followUpType,
                            String followUpOutcome,
                            long nextFollowUpAt,
                            String notes,
                            String currentUserId,
                            @Nullable ActionCallback callback) {
        ioExecutor.execute(() -> {
            try {
                LeadEntity leadEntity = leadDao.getLeadByPhoneSync(leadPhone);
                if (leadEntity == null) {
                    if (callback != null) {
                        mainHandler.post(() -> callback.onError(new IllegalStateException("Lead not found.")));
                    }
                    return;
                }

                long now = System.currentTimeMillis();

                FollowUpEntity followUpEntity = new FollowUpEntity();
                followUpEntity.setLeadPhone(leadPhone);
                followUpEntity.setType(followUpType);
                followUpEntity.setOutcome(followUpOutcome);
                followUpEntity.setNotes(notes);
                followUpEntity.setCreatedAt(now);
                followUpEntity.setUpdatedAt(now);
                followUpEntity.setNextFollowUpAt(nextFollowUpAt);
                followUpEntity.setCreatedByUserId(currentUserId);
                followUpEntity.setUpdatedByUserId(currentUserId);
                followUpEntity.setSyncStatus(SyncStatus.PENDING);
                followUpEntity.setLastSyncedAt(0L);
                followUpEntity.setDeleted(false);

                leadEntity.setNextFollowUpAt(nextFollowUpAt);
                leadEntity.setLastFollowedUpAt(now);
                leadEntity.setLastFollowedUpByUserId(currentUserId);
                leadEntity.setUpdatedAt(now);
                leadEntity.setUpdatedByUserId(currentUserId);
                leadEntity.setSyncStatus(SyncStatus.PENDING);
                leadEntity.setDeleted(false);

                if ("Converted".equalsIgnoreCase(followUpOutcome)) {
                    leadEntity.setStatus("CONVERTED");
                } else if ("Not interested (Lost)".equalsIgnoreCase(followUpOutcome)) {
                    leadEntity.setStatus("LOST");
                }

                appDatabase.runInTransaction(() -> {
                    followUpDao.upsert(followUpEntity);
                    leadDao.upsert(leadEntity);
                });
                if (callback != null) {
                    mainHandler.post(callback::onSuccess);
                }
            } catch (Throwable throwable) {
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(throwable));
                }
            }
        });
    }

    public void markAdmissionDone(@NonNull String leadPhone,
                                  @NonNull String currentUserId,
                                  @Nullable ActionCallback callback) {
        updateLeadStatus(leadPhone, "CONVERTED", currentUserId, callback);
    }

    public void updateLeadStatus(@NonNull String leadPhone,
                                 @NonNull String status,
                                 @NonNull String currentUserId,
                                 @Nullable ActionCallback callback) {
        ioExecutor.execute(() -> {
            try {
                LeadEntity leadEntity = leadDao.getLeadByPhoneSync(leadPhone);
                if (leadEntity == null) {
                    if (callback != null) {
                        mainHandler.post(() -> callback.onError(new IllegalStateException("Lead not found.")));
                    }
                    return;
                }

                long now = System.currentTimeMillis();
                String normalizedStatus = normalizeLeadStatus(status);
                leadEntity.setStatus(normalizedStatus);
                leadEntity.setUpdatedAt(now);
                leadEntity.setUpdatedByUserId(currentUserId);
                leadEntity.setSyncStatus(SyncStatus.PENDING);
                leadEntity.setDeleted(false);
                if (("CONVERTED".equals(normalizedStatus) || "LOST".equals(normalizedStatus))
                        && leadEntity.getLastFollowedUpAt() <= 0) {
                    leadEntity.setLastFollowedUpAt(now);
                }
                if (("CONVERTED".equals(normalizedStatus) || "LOST".equals(normalizedStatus))
                        && isBlank(leadEntity.getLastFollowedUpByUserId())) {
                    leadEntity.setLastFollowedUpByUserId(currentUserId);
                }
                leadDao.upsert(leadEntity);

                if (callback != null) {
                    mainHandler.post(callback::onSuccess);
                }
            } catch (Throwable throwable) {
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(throwable));
                }
            }
        });
    }

    @NonNull
    private String normalizeLeadStatus(@Nullable String status) {
        if (isBlank(status)) {
            return "NEW";
        }
        String normalized = status.trim().toUpperCase();
        if ("ACTIVE".equals(normalized)
                || "LOST".equals(normalized)
                || "CONVERTED".equals(normalized)
                || "NEW".equals(normalized)) {
            return normalized;
        }
        return "NEW";
    }
}
