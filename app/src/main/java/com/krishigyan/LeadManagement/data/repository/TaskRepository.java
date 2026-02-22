package com.krishigyan.LeadManagement.data.repository;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.krishigyan.LeadManagement.data.local.dao.LeadDao;
import com.krishigyan.LeadManagement.data.local.dao.TaskDao;
import com.krishigyan.LeadManagement.data.local.dao.TaskStatusLogDao;
import com.krishigyan.LeadManagement.data.local.dao.UserDao;
import com.krishigyan.LeadManagement.data.local.db.AppDatabase;
import com.krishigyan.LeadManagement.data.local.entity.TaskEntity;
import com.krishigyan.LeadManagement.data.local.entity.TaskStatusLogEntity;
import com.krishigyan.LeadManagement.data.local.entity.UserEntity;
import com.krishigyan.LeadManagement.data.local.model.TaskLeadCount;
import com.krishigyan.LeadManagement.utils.LocationSnapshot;
import com.krishigyan.LeadManagement.utils.SyncStatus;
import com.krishigyan.LeadManagement.utils.TaskStatus;
import com.krishigyan.LeadManagement.utils.UserRoles;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class TaskRepository {

    public interface TaskActionCallback {
        void onSuccess();

        void onConflict(@NonNull TaskEntity activeTask);

        void onError(@NonNull String message);
    }

    public interface BasicCallback {
        void onSuccess();

        void onError(@NonNull String message);
    }

    public interface LeadCountCallback {
        void onResult(@NonNull Map<Long, Integer> leadCountByTask);
    }

    private final AppDatabase appDatabase;
    private final TaskDao taskDao;
    private final TaskStatusLogDao taskStatusLogDao;
    private final LeadDao leadDao;
    private final UserDao userDao;
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public TaskRepository(Application application) {
        appDatabase = AppDatabase.getInstance(application);
        taskDao = appDatabase.taskDao();
        taskStatusLogDao = appDatabase.taskStatusLogDao();
        leadDao = appDatabase.leadDao();
        userDao = appDatabase.userDao();
    }

    public LiveData<List<TaskEntity>> getTasksForDate(@NonNull String date,
                                                       @Nullable String assignedToUserId) {
        return taskDao.getTasksForDate(date, assignedToUserId);
    }

    public LiveData<List<TaskEntity>> getUpcomingTasks(@NonNull String fromDate,
                                                        @Nullable String assignedToUserId) {
        return taskDao.getUpcomingTasks(fromDate, assignedToUserId);
    }

    public LiveData<List<TaskEntity>> getCompletedTasks(@Nullable String assignedToUserId) {
        return taskDao.getCompletedTasks(assignedToUserId);
    }

    public LiveData<TaskEntity> getActiveStartedTaskForUser(@NonNull String userId) {
        return taskDao.getActiveStartedTaskForUser(userId);
    }

    public LiveData<TaskEntity> getTaskByLocalId(long localId) {
        return taskDao.getTaskByLocalId(localId);
    }

    public LiveData<List<TaskStatusLogEntity>> getStatusLogsForTask(long taskLocalId) {
        return taskStatusLogDao.getByTaskLocalId(taskLocalId);
    }

    public LiveData<List<UserEntity>> getFieldStaffUsers() {
        return userDao.getUsersByRole(UserRoles.FIELD_STAFF);
    }

    public void saveTask(@NonNull TaskEntity taskEntity, @NonNull BasicCallback callback) {
        ioExecutor.execute(() -> {
            try {
                taskDao.upsert(taskEntity);
                postSuccess(callback);
            } catch (Throwable throwable) {
                postError(callback, throwable);
            }
        });
    }

    public void softDeleteTask(long localId, @NonNull String currentUserId, @NonNull BasicCallback callback) {
        ioExecutor.execute(() -> {
            try {
                taskDao.markDeleted(
                        localId,
                        SyncStatus.DELETED,
                        System.currentTimeMillis(),
                        currentUserId
                );
                postSuccess(callback);
            } catch (Throwable throwable) {
                postError(callback, throwable);
            }
        });
    }

    public void loadLeadCountsForTasks(@Nullable List<TaskEntity> taskEntities,
                                       @NonNull LeadCountCallback callback) {
        ioExecutor.execute(() -> {
            Map<Long, Integer> counts = new HashMap<>();
            if (taskEntities != null && !taskEntities.isEmpty()) {
                List<Long> taskIds = new ArrayList<>();
                for (TaskEntity taskEntity : taskEntities) {
                    if (taskEntity.getLocalId() > 0) {
                        taskIds.add(taskEntity.getLocalId());
                    }
                }

                if (!taskIds.isEmpty()) {
                    List<TaskLeadCount> rows = leadDao.countLeadsByTaskLocalIds(taskIds);
                    if (rows != null) {
                        for (TaskLeadCount row : rows) {
                            if (row.getTaskLocalId() != null) {
                                counts.put(row.getTaskLocalId(), row.getLeadCount());
                            }
                        }
                    }
                }
            }

            mainHandler.post(() -> callback.onResult(counts));
        });
    }

    public void startTask(long taskLocalId,
                          @NonNull String currentUserId,
                          @NonNull LocationSnapshot locationSnapshot,
                          boolean forceStopExisting,
                          @NonNull TaskActionCallback callback) {
        ioExecutor.execute(() -> {
            TaskEntity targetTask = taskDao.getTaskByLocalIdSync(taskLocalId);
            if (targetTask == null) {
                postError(callback, "Task not found.");
                return;
            }

            TaskEntity activeTask = taskDao.getActiveStartedTaskForUserSync(currentUserId);
            if (activeTask != null
                    && activeTask.getLocalId() != taskLocalId
                    && !forceStopExisting) {
                postConflict(callback, activeTask);
                return;
            }

            long now = System.currentTimeMillis();

            try {
                appDatabase.runInTransaction(() -> {
                    if (activeTask != null && activeTask.getLocalId() != taskLocalId) {
                        applyStatus(activeTask, TaskStatus.COMPLETED, now, currentUserId);
                        taskDao.upsert(activeTask);
                        taskStatusLogDao.upsert(createStatusLog(
                                activeTask.getLocalId(),
                                TaskStatus.COMPLETED,
                                now,
                                currentUserId,
                                locationSnapshot
                        ));
                    }

                    applyStatus(targetTask, TaskStatus.STARTED, now, currentUserId);
                    taskDao.upsert(targetTask);
                    taskStatusLogDao.upsert(createStatusLog(
                            targetTask.getLocalId(),
                            TaskStatus.STARTED,
                            now,
                            currentUserId,
                            locationSnapshot
                    ));
                });
                postSuccess(callback);
            } catch (Throwable throwable) {
                postError(callback, throwable);
            }
        });
    }

    public void completeTask(long taskLocalId,
                             @NonNull String currentUserId,
                             @NonNull LocationSnapshot locationSnapshot,
                             @NonNull BasicCallback callback) {
        updateTaskStatus(taskLocalId, TaskStatus.COMPLETED, currentUserId, locationSnapshot, callback);
    }

    public void markTaskDone(long taskLocalId,
                             @NonNull String currentUserId,
                             @NonNull LocationSnapshot locationSnapshot,
                             @NonNull BasicCallback callback) {
        updateTaskStatus(taskLocalId, TaskStatus.DONE, currentUserId, locationSnapshot, callback);
    }

    public void completeActiveTaskForUser(@NonNull String currentUserId,
                                          @NonNull LocationSnapshot locationSnapshot,
                                          @NonNull BasicCallback callback) {
        ioExecutor.execute(() -> {
            TaskEntity activeTask = taskDao.getActiveStartedTaskForUserSync(currentUserId);
            if (activeTask == null) {
                postSuccess(callback);
                return;
            }

            try {
                long now = System.currentTimeMillis();
                appDatabase.runInTransaction(() -> {
                    applyStatus(activeTask, TaskStatus.COMPLETED, now, currentUserId);
                    taskDao.upsert(activeTask);
                    taskStatusLogDao.upsert(createStatusLog(
                            activeTask.getLocalId(),
                            TaskStatus.COMPLETED,
                            now,
                            currentUserId,
                            locationSnapshot
                    ));
                });
                postSuccess(callback);
            } catch (Throwable throwable) {
                postError(callback, throwable);
            }
        });
    }

    private void updateTaskStatus(long taskLocalId,
                                  @NonNull String status,
                                  @NonNull String currentUserId,
                                  @NonNull LocationSnapshot locationSnapshot,
                                  @NonNull BasicCallback callback) {
        ioExecutor.execute(() -> {
            TaskEntity taskEntity = taskDao.getTaskByLocalIdSync(taskLocalId);
            if (taskEntity == null) {
                postError(callback, "Task not found.");
                return;
            }

            try {
                long now = System.currentTimeMillis();
                appDatabase.runInTransaction(() -> {
                    applyStatus(taskEntity, status, now, currentUserId);
                    taskDao.upsert(taskEntity);
                    taskStatusLogDao.upsert(createStatusLog(
                            taskEntity.getLocalId(),
                            status,
                            now,
                            currentUserId,
                            locationSnapshot
                    ));
                });
                postSuccess(callback);
            } catch (Throwable throwable) {
                postError(callback, throwable);
            }
        });
    }

    private void applyStatus(@NonNull TaskEntity taskEntity,
                             @NonNull String status,
                             long now,
                             @NonNull String currentUserId) {
        taskEntity.setStatus(status);
        taskEntity.setUpdatedAt(now);
        taskEntity.setUpdatedByUserId(currentUserId);
        taskEntity.setSyncStatus(SyncStatus.PENDING);
        taskEntity.setDeleted(false);

        if (TaskStatus.STARTED.equals(status)) {
            taskEntity.setStartedAt(now);
            taskEntity.setCompletedAt(0L);
            taskEntity.setDoneAt(0L);
        } else if (TaskStatus.COMPLETED.equals(status)) {
            if (taskEntity.getStartedAt() == 0L) {
                taskEntity.setStartedAt(now);
            }
            taskEntity.setCompletedAt(now);
            taskEntity.setDoneAt(0L);
        } else if (TaskStatus.DONE.equals(status)) {
            if (taskEntity.getCompletedAt() == 0L) {
                taskEntity.setCompletedAt(now);
            }
            taskEntity.setDoneAt(now);
        }
    }

    @NonNull
    private TaskStatusLogEntity createStatusLog(long taskLocalId,
                                                @NonNull String status,
                                                long now,
                                                @NonNull String currentUserId,
                                                @NonNull LocationSnapshot locationSnapshot) {
        TaskStatusLogEntity logEntity = new TaskStatusLogEntity();
        logEntity.setTaskLocalId(taskLocalId);
        logEntity.setStatus(status);
        logEntity.setChangedAt(now);
        logEntity.setChangedByUserId(currentUserId);
        logEntity.setLat(locationSnapshot.getLat());
        logEntity.setLng(locationSnapshot.getLng());
        logEntity.setAccuracyMeters(locationSnapshot.getAccuracyMeters());
        logEntity.setCreatedAt(now);
        logEntity.setUpdatedAt(now);
        logEntity.setCreatedByUserId(currentUserId);
        logEntity.setUpdatedByUserId(currentUserId);
        logEntity.setSyncStatus(SyncStatus.PENDING);
        logEntity.setLastSyncedAt(0L);
        logEntity.setDeleted(false);
        return logEntity;
    }

    public void upsertFromServer(List<TaskEntity> serverModels) {
        ioExecutor.execute(() -> taskDao.upsert(serverModels));
    }

    public LiveData<List<TaskEntity>> getPendingUploads() {
        return taskDao.getPendingUploads();
    }

    public void markSynced(long localId, String serverId, long lastSyncedAt) {
        ioExecutor.execute(() -> taskDao.markSynced(
                localId,
                serverId,
                SyncStatus.SYNCED,
                lastSyncedAt,
                System.currentTimeMillis()
        ));
    }

    public void markSyncFailed(long localId) {
        ioExecutor.execute(() -> taskDao.markSyncFailed(
                localId,
                SyncStatus.FAILED,
                System.currentTimeMillis()
        ));
    }

    public void softDelete(long localId) {
        ioExecutor.execute(() -> taskDao.markDeleted(
                localId,
                SyncStatus.DELETED,
                System.currentTimeMillis(),
                null
        ));
    }

    private void postSuccess(@NonNull BasicCallback callback) {
        mainHandler.post(callback::onSuccess);
    }

    private void postSuccess(@NonNull TaskActionCallback callback) {
        mainHandler.post(callback::onSuccess);
    }

    private void postConflict(@NonNull TaskActionCallback callback, @NonNull TaskEntity activeTask) {
        mainHandler.post(() -> callback.onConflict(activeTask));
    }

    private void postError(@NonNull TaskActionCallback callback, @Nullable Throwable throwable) {
        postError(callback, throwable != null ? throwable.getMessage() : null);
    }

    private void postError(@NonNull TaskActionCallback callback, @Nullable String message) {
        mainHandler.post(() -> callback.onError(message == null ? "Task action failed." : message));
    }

    private void postError(@NonNull BasicCallback callback, @Nullable Throwable throwable) {
        postError(callback, throwable != null ? throwable.getMessage() : null);
    }

    private void postError(@NonNull BasicCallback callback, @Nullable String message) {
        mainHandler.post(() -> callback.onError(message == null ? "Task action failed." : message));
    }
}
