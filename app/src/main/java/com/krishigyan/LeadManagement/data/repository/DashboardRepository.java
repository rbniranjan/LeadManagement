package com.krishigyan.LeadManagement.data.repository;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.krishigyan.LeadManagement.data.local.dao.FollowUpDao;
import com.krishigyan.LeadManagement.data.local.dao.LeadDao;
import com.krishigyan.LeadManagement.data.local.dao.TaskDao;
import com.krishigyan.LeadManagement.data.local.dao.UserDao;
import com.krishigyan.LeadManagement.data.local.db.AppDatabase;
import com.krishigyan.LeadManagement.data.local.entity.TaskEntity;
import com.krishigyan.LeadManagement.data.local.entity.UserEntity;
import com.krishigyan.LeadManagement.data.local.model.DashboardSummary;
import com.krishigyan.LeadManagement.utils.DateUtils;
import com.krishigyan.LeadManagement.utils.SyncManager;
import com.krishigyan.LeadManagement.utils.SyncResult;
import com.krishigyan.LeadManagement.utils.UserRoles;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DashboardRepository {

    public interface SummaryCallback {
        void onLoaded(@NonNull DashboardSummary summary);

        void onError(@NonNull String message);
    }

    public interface SyncCallback {
        void onSynced(@NonNull SyncResult syncResult);
    }

    private final LeadDao leadDao;
    private final FollowUpDao followUpDao;
    private final TaskDao taskDao;
    private final UserDao userDao;
    private final SyncManager syncManager;
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public DashboardRepository(@NonNull Application application) {
        AppDatabase database = AppDatabase.getInstance(application);
        leadDao = database.leadDao();
        followUpDao = database.followUpDao();
        taskDao = database.taskDao();
        userDao = database.userDao();
        syncManager = new SyncManager(application.getApplicationContext());
    }

    public void loadDashboardSummary(@NonNull String currentUserId,
                                     @NonNull String role,
                                     @NonNull SummaryCallback callback) {
        ioExecutor.execute(() -> {
            try {
                DashboardSummary summary = new DashboardSummary();
                summary.setRole(role);

                UserEntity currentUser = userDao.getByUserIdSync(currentUserId);
                String displayName = currentUser != null && !TextUtils.isEmpty(currentUser.getName())
                        ? currentUser.getName()
                        : currentUserId;
                summary.setUserName(displayName);

                long todayStart = DateUtils.todayStartMillis();
                long todayEnd = DateUtils.todayEndMillis();
                long monthStart = DateUtils.monthStartMillis();
                long monthEnd = DateUtils.monthEndMillis();
                String todayIsoDate = DateUtils.todayIsoDate();

                summary.setTotalLeadsAllTime(leadDao.countAllLeads());
                summary.setDueToday(leadDao.countDueToday(todayStart, todayEnd));
                summary.setOverdue(leadDao.countOverdueAt(todayStart));
                summary.setFollowUpsDoneToday(followUpDao.countFollowUpsBetween(
                        todayStart,
                        todayEnd,
                        currentUserId
                ));
                summary.setLeadsAddedToday(leadDao.countLeadsCreatedBetween(
                        todayStart,
                        todayEnd,
                        currentUserId
                ));
                summary.setMyTasksToday(taskDao.countTasksForDate(todayIsoDate, currentUserId));

                if (UserRoles.SCHOOL_STAFF.equals(role)) {
                    summary.setConvertedThisMonth(leadDao.countConvertedBetween(
                            monthStart,
                            monthEnd,
                            currentUserId
                    ));
                } else {
                    summary.setConvertedThisMonth(leadDao.countConvertedBetween(
                            monthStart,
                            monthEnd,
                            null
                    ));
                }

                TaskEntity activeTask = taskDao.getActiveStartedTaskForUserSync(currentUserId);
                summary.setActiveTask(activeTask);

                mainHandler.post(() -> callback.onLoaded(summary));
            } catch (Throwable throwable) {
                String message = throwable.getMessage() == null
                        ? "Unable to load dashboard."
                        : throwable.getMessage();
                mainHandler.post(() -> callback.onError(message));
            }
        });
    }

    public long getLastSyncTime() {
        return syncManager.getLastLocalSyncAt();
    }

    public void syncNow(@Nullable String fallbackUserId, @NonNull SyncCallback callback) {
        ioExecutor.execute(() -> {
            SyncResult result = syncManager.syncNow(fallbackUserId);
            mainHandler.post(() -> callback.onSynced(result));
        });
    }
}
