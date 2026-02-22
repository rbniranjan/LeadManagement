package com.krishigyan.LeadManagement.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.krishigyan.LeadManagement.data.local.entity.TaskEntity;
import com.krishigyan.LeadManagement.data.local.entity.TaskStatusLogEntity;
import com.krishigyan.LeadManagement.data.local.entity.UserEntity;
import com.krishigyan.LeadManagement.data.repository.TaskRepository;
import com.krishigyan.LeadManagement.utils.LocationSnapshot;
import com.krishigyan.LeadManagement.utils.SyncManager;
import com.krishigyan.LeadManagement.utils.UserRoles;
import com.krishigyan.LeadManagement.utils.UserSession;

import java.util.Collections;
import java.util.List;
import java.util.Map;

public class TasksViewModel extends AndroidViewModel {

    public interface TaskActionListener {
        void onSuccess();

        void onConflict(@NonNull TaskEntity activeTask);

        void onError(@NonNull String message);
    }

    public interface BasicActionListener {
        void onSuccess();

        void onError(@NonNull String message);
    }

    private final TaskRepository taskRepository;
    private final SyncManager syncManager;
    private final MutableLiveData<Map<Long, Integer>> leadCountMap = new MutableLiveData<>();

    public TasksViewModel(@NonNull Application application) {
        super(application);
        taskRepository = new TaskRepository(application);
        syncManager = new SyncManager(application);
        leadCountMap.setValue(Collections.emptyMap());
    }

    public boolean isAdmin() {
        return UserRoles.ADMIN.equals(UserSession.getCurrentUserRole());
    }

    @NonNull
    public String getCurrentUserId() {
        return UserSession.getCurrentUserId();
    }

    @NonNull
    public String getCurrentUserRole() {
        return UserSession.getCurrentUserRole();
    }

    public boolean canAccessTasks() {
        return UserRoles.ADMIN.equals(getCurrentUserRole())
                || UserRoles.FIELD_STAFF.equals(getCurrentUserRole());
    }

    public LiveData<List<TaskEntity>> getTodayTasks(@NonNull String date) {
        return taskRepository.getTasksForDate(date, getAssigneeFilter());
    }

    public LiveData<List<TaskEntity>> getUpcomingTasks(@NonNull String fromDate) {
        return taskRepository.getUpcomingTasks(fromDate, getAssigneeFilter());
    }

    public LiveData<List<TaskEntity>> getCompletedTasks() {
        return taskRepository.getCompletedTasks(getAssigneeFilter());
    }

    public LiveData<TaskEntity> getActiveStartedTaskForUser(@NonNull String userId) {
        return taskRepository.getActiveStartedTaskForUser(userId);
    }

    public LiveData<TaskEntity> getTaskByLocalId(long localId) {
        return taskRepository.getTaskByLocalId(localId);
    }

    public LiveData<List<TaskStatusLogEntity>> getTaskStatusLogs(long taskLocalId) {
        return taskRepository.getStatusLogsForTask(taskLocalId);
    }

    public LiveData<List<UserEntity>> getFieldStaffUsers() {
        return taskRepository.getFieldStaffUsers();
    }

    public LiveData<Map<Long, Integer>> getLeadCountMap() {
        return leadCountMap;
    }

    public void refreshLeadCounts(List<TaskEntity> tasks) {
        taskRepository.loadLeadCountsForTasks(tasks, leadCountMap::setValue);
    }

    public void saveTask(@NonNull TaskEntity taskEntity, @NonNull BasicActionListener listener) {
        taskRepository.saveTask(taskEntity, new TaskRepository.BasicCallback() {
            @Override
            public void onSuccess() {
                queueBackgroundSync();
                listener.onSuccess();
            }

            @Override
            public void onError(@NonNull String message) {
                listener.onError(message);
            }
        });
    }

    public void deleteTask(long taskLocalId, @NonNull BasicActionListener listener) {
        taskRepository.softDeleteTask(taskLocalId, getCurrentUserId(), new TaskRepository.BasicCallback() {
            @Override
            public void onSuccess() {
                queueBackgroundSync();
                listener.onSuccess();
            }

            @Override
            public void onError(@NonNull String message) {
                listener.onError(message);
            }
        });
    }

    public void startTask(long taskLocalId,
                          @NonNull LocationSnapshot locationSnapshot,
                          boolean forceStopExisting,
                          @NonNull TaskActionListener listener) {
        taskRepository.startTask(
                taskLocalId,
                getCurrentUserId(),
                locationSnapshot,
                forceStopExisting,
                new TaskRepository.TaskActionCallback() {
                    @Override
                    public void onSuccess() {
                        queueBackgroundSync();
                        listener.onSuccess();
                    }

                    @Override
                    public void onConflict(@NonNull TaskEntity activeTask) {
                        listener.onConflict(activeTask);
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        listener.onError(message);
                    }
                }
        );
    }

    public void completeTask(long taskLocalId,
                             @NonNull LocationSnapshot locationSnapshot,
                             @NonNull BasicActionListener listener) {
        taskRepository.completeTask(
                taskLocalId,
                getCurrentUserId(),
                locationSnapshot,
                new TaskRepository.BasicCallback() {
                    @Override
                    public void onSuccess() {
                        queueBackgroundSync();
                        listener.onSuccess();
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        listener.onError(message);
                    }
                }
        );
    }

    public void markTaskDone(long taskLocalId,
                             @NonNull LocationSnapshot locationSnapshot,
                             @NonNull BasicActionListener listener) {
        taskRepository.markTaskDone(
                taskLocalId,
                getCurrentUserId(),
                locationSnapshot,
                new TaskRepository.BasicCallback() {
                    @Override
                    public void onSuccess() {
                        queueBackgroundSync();
                        listener.onSuccess();
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        listener.onError(message);
                    }
                }
        );
    }

    public void stopActiveTask(@NonNull LocationSnapshot locationSnapshot,
                               @NonNull BasicActionListener listener) {
        taskRepository.completeActiveTaskForUser(
                getCurrentUserId(),
                locationSnapshot,
                new TaskRepository.BasicCallback() {
                    @Override
                    public void onSuccess() {
                        queueBackgroundSync();
                        listener.onSuccess();
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        listener.onError(message);
                    }
                }
        );
    }

    private String getAssigneeFilter() {
        return isAdmin() ? null : getCurrentUserId();
    }

    private void queueBackgroundSync() {
        syncManager.syncNowAsync(getCurrentUserId(), null);
    }
}
