package com.krishigyan.LeadManagement.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.krishigyan.LeadManagement.data.local.entity.TaskEntity;
import com.krishigyan.LeadManagement.data.local.model.DashboardSummary;
import com.krishigyan.LeadManagement.data.repository.DashboardRepository;
import com.krishigyan.LeadManagement.utils.SyncResult;
import com.krishigyan.LeadManagement.utils.UserSession;

public class DashboardViewModel extends AndroidViewModel {

    private final DashboardRepository dashboardRepository;
    private final MutableLiveData<DashboardSummary> dashboardSummary = new MutableLiveData<>();
    private final MutableLiveData<TaskEntity> activeTask = new MutableLiveData<>();
    private final MutableLiveData<Long> lastSyncTime = new MutableLiveData<>(0L);
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<SyncResult> syncResult = new MutableLiveData<>();

    public DashboardViewModel(@NonNull Application application) {
        super(application);
        dashboardRepository = new DashboardRepository(application);
        lastSyncTime.setValue(dashboardRepository.getLastSyncTime());
        refreshDashboard();
    }

    public LiveData<DashboardSummary> getDashboardSummary() {
        return dashboardSummary;
    }

    public LiveData<TaskEntity> getActiveTask() {
        return activeTask;
    }

    public LiveData<Long> getLastSyncTime() {
        return lastSyncTime;
    }

    public LiveData<Boolean> getLoading() {
        return loading;
    }

    public LiveData<SyncResult> getSyncResult() {
        return syncResult;
    }

    public void refreshDashboard() {
        loading.setValue(true);
        dashboardRepository.loadDashboardSummary(
                UserSession.getCurrentUserId(),
                UserSession.getCurrentUserRole(),
                new DashboardRepository.SummaryCallback() {
                    @Override
                    public void onLoaded(@NonNull DashboardSummary summary) {
                        dashboardSummary.postValue(summary);
                        activeTask.postValue(summary.getActiveTask());
                        loading.postValue(false);
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        loading.postValue(false);
                    }
                }
        );
        lastSyncTime.setValue(dashboardRepository.getLastSyncTime());
    }

    public void syncNow() {
        loading.setValue(true);
        dashboardRepository.syncNow(UserSession.getCurrentUserId(), result -> {
            syncResult.setValue(result);
            lastSyncTime.setValue(dashboardRepository.getLastSyncTime());
            refreshDashboard();
        });
    }
}
