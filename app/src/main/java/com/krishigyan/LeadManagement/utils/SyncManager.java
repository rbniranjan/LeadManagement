package com.krishigyan.LeadManagement.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.data.local.dao.FollowUpDao;
import com.krishigyan.LeadManagement.data.local.dao.LeadDao;
import com.krishigyan.LeadManagement.data.local.dao.StudentDao;
import com.krishigyan.LeadManagement.data.local.dao.TaskDao;
import com.krishigyan.LeadManagement.data.local.dao.TaskStatusLogDao;
import com.krishigyan.LeadManagement.data.local.dao.UserDao;
import com.krishigyan.LeadManagement.data.local.db.AppDatabase;
import com.krishigyan.LeadManagement.data.local.entity.FollowUpEntity;
import com.krishigyan.LeadManagement.data.local.entity.LeadEntity;
import com.krishigyan.LeadManagement.data.local.entity.StudentEntity;
import com.krishigyan.LeadManagement.data.local.entity.TaskEntity;
import com.krishigyan.LeadManagement.data.local.entity.TaskStatusLogEntity;
import com.krishigyan.LeadManagement.data.local.entity.UserEntity;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.SetOptions;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.locks.ReentrantLock;

public class SyncManager {

    public interface SyncCallback {
        void onComplete(@NonNull SyncResult result);
    }

    private static final String TAG = "SyncManager";
    private static final String TAG_FIRESTORE_AUTHZ = "FIRESTORE_AUTHZ";
    private static final long UNAVAILABLE_RETRY_DELAY_MS = 5000L;

    private static final String PREFS_SYNC = "dwps_sync_status";
    private static final String KEY_LAST_SERVER_SYNC_AT = "lastServerSyncAt";
    private static final String KEY_LAST_LOCAL_SYNC_AT = "lastLocalSyncAt";

    private static final String COLLECTION_USERS = "users";
    private static final String COLLECTION_AUTH_LINKS = "authLinks";
    private static final String COLLECTION_LEADS = "leads";
    private static final String COLLECTION_STUDENTS = "students";
    private static final String COLLECTION_FOLLOWUPS = "followups";
    private static final String COLLECTION_TASKS = "tasks";
    private static final String COLLECTION_TASK_STATUS_LOGS = "taskStatusLogs";

    private static final ReentrantLock SYNC_LOCK = new ReentrantLock();
    private static volatile boolean unavailableRetryQueued;

    private final Context appContext;
    private final SharedPreferences sharedPreferences;
    @Nullable
    private final FirebaseFirestore firestore;
    @Nullable
    private final FirebaseAuth firebaseAuth;
    private final LeadDao leadDao;
    private final StudentDao studentDao;
    private final FollowUpDao followUpDao;
    private final TaskDao taskDao;
    private final TaskStatusLogDao taskStatusLogDao;
    private final UserDao userDao;
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();

    @Nullable
    private final ConnectivityManager connectivityManager;
    @Nullable
    private ConnectivityManager.NetworkCallback networkCallback;

    public SyncManager(@NonNull Context context) {
        appContext = context.getApplicationContext();
        FirebaseEmulatorConfigurator.configureIfEnabled(appContext);
        sharedPreferences = appContext.getSharedPreferences(PREFS_SYNC, Context.MODE_PRIVATE);
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            firestore = null;
            firebaseAuth = null;
            FirebaseLog.responseFailure("SyncManager.init", "FirebaseApp not initialized", null);
        } else {
            firestore = FirebaseFirestore.getInstance();
            firebaseAuth = FirebaseAuth.getInstance();
            FirebaseLog.responseSuccess("SyncManager.init", "Firebase initialized");
        }

        AppDatabase database = AppDatabase.getInstance(appContext);
        leadDao = database.leadDao();
        studentDao = database.studentDao();
        followUpDao = database.followUpDao();
        taskDao = database.taskDao();
        taskStatusLogDao = database.taskStatusLogDao();
        userDao = database.userDao();

        connectivityManager = (ConnectivityManager) appContext.getSystemService(Context.CONNECTIVITY_SERVICE);
    }

    @NonNull
    public static SyncResult syncNow(@NonNull Context context, @Nullable String userId) {
        return new SyncManager(context).syncNow(userId);
    }

    public void syncNowAsync(@Nullable String fallbackUserId, @Nullable SyncCallback callback) {
        ioExecutor.execute(() -> {
            SyncResult result = syncNow(fallbackUserId);
            if (callback != null) {
                callback.onComplete(result);
            }
        });
    }

    @NonNull
    public SyncResult syncNow(@Nullable String fallbackUserId) {
        SyncResult result = new SyncResult();
        FirebaseLog.trigger(
                "SyncManager.syncNow",
                "fallbackUserId=" + FirebaseLog.maskDocId(fallbackUserId)
        );
        if (firestore == null || firebaseAuth == null) {
            FirebaseLog.responseFailure("SyncManager.syncNow", "Sync service unavailable", null);
            result.incrementFailedCount();
            result.setSuccess(false);
            result.setUnavailable(true);
            result.setMessage("Sync service unavailable.");
            return result;
        }
        if (!isNetworkAvailable()) {
            FirebaseLog.responseFailure("SyncManager.syncNow", "No internet", null);
            result.setSuccess(false);
            result.setSkippedBecauseNoNetwork(true);
            result.setMessage("No network.");
            return result;
        }
        if (!SYNC_LOCK.tryLock()) {
            FirebaseLog.responseFailure("SyncManager.syncNow", "Sync already running", null);
            result.setSuccess(false);
            result.setSkippedBecauseBusy(true);
            result.setMessage("Sync already running.");
            return result;
        }

        try {
            String userId = resolveSyncUserId(fallbackUserId);
            String role = resolveSyncRole(userId);
            if (!TextUtils.isEmpty(UserSession.getCurrentUserId())) {
                userId = UserSession.getCurrentUserId();
            }
            AppLogger.d(TAG, "Running sync for role=" + role);
            FirebaseLog.request(
                    "SyncManager.syncNow.execute",
                    "userId=" + FirebaseLog.maskDocId(userId) + ", role=" + role
            );

            retryFailedRowsForUpload();
            uploadPendingInternal(userId, role, result);
            downloadUpdatesInternal(userId, role, result);

            long now = System.currentTimeMillis();
            SharedPreferences.Editor editor = sharedPreferences.edit()
                    .putLong(KEY_LAST_LOCAL_SYNC_AT, now);
            if (result.getFailedCount() == 0) {
                editor.putLong(KEY_LAST_SERVER_SYNC_AT, now);
                result.setSuccess(true);
                FirebaseLog.responseSuccess(
                        "SyncManager.syncNow.execute",
                        "uploaded=" + result.getUploadedCount() + ", downloaded=" + result.getDownloadedCount()
                );
            } else {
                result.setSuccess(false);
                result.setMessage("Sync completed with failures.");
                FirebaseLog.responseFailure(
                        "SyncManager.syncNow.execute",
                        "uploaded=" + result.getUploadedCount()
                                + ", downloaded=" + result.getDownloadedCount()
                                + ", failed=" + result.getFailedCount(),
                        null
                );
            }
            editor.apply();
        } catch (Throwable throwable) {
            AppLogger.e(TAG, "syncNow failed", throwable);
            handleSyncFailure(result, "SyncManager.syncNow.execute", "Unexpected error", throwable);
            result.incrementFailedCount();
            result.setSuccess(false);
            if (TextUtils.isEmpty(result.getMessage())) {
                result.setMessage("Sync failed.");
            }
        } finally {
            SYNC_LOCK.unlock();
        }
        return result;
    }

    @NonNull
    public SyncResult uploadPending(@Nullable String fallbackUserId) {
        SyncResult result = new SyncResult();
        FirebaseLog.trigger(
                "SyncManager.uploadPending",
                "fallbackUserId=" + FirebaseLog.maskDocId(fallbackUserId)
        );
        if (firestore == null || firebaseAuth == null) {
            FirebaseLog.responseFailure("SyncManager.uploadPending", "Sync service unavailable", null);
            result.incrementFailedCount();
            result.setSuccess(false);
            result.setUnavailable(true);
            result.setMessage("Sync service unavailable.");
            return result;
        }
        if (!isNetworkAvailable()) {
            FirebaseLog.responseFailure("SyncManager.uploadPending", "No internet", null);
            result.setSuccess(false);
            result.setSkippedBecauseNoNetwork(true);
            result.setMessage("No network.");
            return result;
        }
        if (!SYNC_LOCK.tryLock()) {
            FirebaseLog.responseFailure("SyncManager.uploadPending", "Sync already running", null);
            result.setSkippedBecauseBusy(true);
            result.setSuccess(false);
            result.setMessage("Sync already running.");
            return result;
        }
        try {
            String userId = resolveSyncUserId(fallbackUserId);
            String role = resolveSyncRole(userId);
            if (!TextUtils.isEmpty(UserSession.getCurrentUserId())) {
                userId = UserSession.getCurrentUserId();
            }
            retryFailedRowsForUpload();
            uploadPendingInternal(userId, role, result);
            result.setSuccess(result.getFailedCount() == 0);
            if (result.getFailedCount() == 0) {
                FirebaseLog.responseSuccess(
                        "SyncManager.uploadPending",
                        "uploaded=" + result.getUploadedCount()
                );
            } else {
                FirebaseLog.responseFailure(
                        "SyncManager.uploadPending",
                        "uploaded=" + result.getUploadedCount()
                                + ", failed=" + result.getFailedCount(),
                        null
                );
            }
        } finally {
            SYNC_LOCK.unlock();
        }
        return result;
    }

    @NonNull
    public SyncResult downloadUpdates(@Nullable String fallbackUserId) {
        SyncResult result = new SyncResult();
        FirebaseLog.trigger(
                "SyncManager.downloadUpdates",
                "fallbackUserId=" + FirebaseLog.maskDocId(fallbackUserId)
        );
        if (firestore == null || firebaseAuth == null) {
            FirebaseLog.responseFailure("SyncManager.downloadUpdates", "Sync service unavailable", null);
            result.incrementFailedCount();
            result.setSuccess(false);
            result.setUnavailable(true);
            result.setMessage("Sync service unavailable.");
            return result;
        }
        if (!isNetworkAvailable()) {
            FirebaseLog.responseFailure("SyncManager.downloadUpdates", "No internet", null);
            result.setSuccess(false);
            result.setSkippedBecauseNoNetwork(true);
            result.setMessage("No network.");
            return result;
        }
        if (!SYNC_LOCK.tryLock()) {
            FirebaseLog.responseFailure("SyncManager.downloadUpdates", "Sync already running", null);
            result.setSkippedBecauseBusy(true);
            result.setSuccess(false);
            result.setMessage("Sync already running.");
            return result;
        }
        try {
            String userId = resolveSyncUserId(fallbackUserId);
            String role = resolveSyncRole(userId);
            if (!TextUtils.isEmpty(UserSession.getCurrentUserId())) {
                userId = UserSession.getCurrentUserId();
            }
            downloadUpdatesInternal(userId, role, result);
            result.setSuccess(result.getFailedCount() == 0);
            if (result.getFailedCount() == 0) {
                FirebaseLog.responseSuccess(
                        "SyncManager.downloadUpdates",
                        "downloaded=" + result.getDownloadedCount()
                );
            } else {
                FirebaseLog.responseFailure(
                        "SyncManager.downloadUpdates",
                        "downloaded=" + result.getDownloadedCount()
                                + ", failed=" + result.getFailedCount(),
                        null
                );
            }
        } finally {
            SYNC_LOCK.unlock();
        }
        return result;
    }

    public void setNetworkObserver(@Nullable String fallbackUserId) {
        if (connectivityManager == null || networkCallback != null) {
            return;
        }
        networkCallback = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(@NonNull Network network) {
                FirebaseLog.trigger("SyncManager.networkAvailable", "Auto sync trigger");
                syncNowAsync(fallbackUserId, null);
            }
        };
        try {
            connectivityManager.registerDefaultNetworkCallback(networkCallback);
            if (isNetworkAvailable()) {
                syncNowAsync(fallbackUserId, null);
            }
        } catch (Throwable throwable) {
            AppLogger.w(TAG, "Failed to register network observer", throwable);
        }
    }

    public void clearNetworkObserver() {
        if (connectivityManager == null || networkCallback == null) {
            return;
        }
        try {
            connectivityManager.unregisterNetworkCallback(networkCallback);
        } catch (Throwable throwable) {
            AppLogger.w(TAG, "Failed to unregister network observer", throwable);
        } finally {
            networkCallback = null;
        }
    }

    public long getLastServerSyncAt() {
        return sharedPreferences.getLong(KEY_LAST_SERVER_SYNC_AT, 0L);
    }

    public long getLastLocalSyncAt() {
        return sharedPreferences.getLong(KEY_LAST_LOCAL_SYNC_AT, 0L);
    }

    public long getLastSyncAt() {
        return getLastLocalSyncAt();
    }

    private void uploadPendingInternal(@NonNull String userId,
                                       @NonNull String role,
                                       @NonNull SyncResult result) {
        AppLogger.d(TAG, "Upload scope role=" + role);
        FirebaseLog.trigger(
                "SyncManager.uploadPendingInternal",
                "userId=" + FirebaseLog.maskDocId(userId) + ", role=" + role
        );
        if (isAdmin(role)) {
            AppLogger.d(TAG, "Upload query: users (ADMIN scope)");
            uploadUsers(userId, role, result);
        }

        if (isAdmin(role) || isField(role)) {
            AppLogger.d(TAG, "Upload query: tasks/taskStatusLogs (ADMIN/FIELD scope)");
            uploadTasks(userId, role, result);
            uploadTaskStatusLogs(userId, role, result);
        }

        AppLogger.d(TAG, "Upload query: leads/students/followups (role scoped)");
        uploadLeads(userId, role, result);
        uploadStudents(userId, role, result);
        uploadFollowUps(userId, role, result);
    }

    private void downloadUpdatesInternal(@NonNull String userId,
                                         @NonNull String role,
                                         @NonNull SyncResult result) {
        long lastServerSyncAt = getLastServerSyncAt();
        AppLogger.d(TAG, "Download scope role=" + role + ", lastServerSyncAt=" + lastServerSyncAt);
        FirebaseLog.trigger(
                "SyncManager.downloadUpdatesInternal",
                "userId=" + FirebaseLog.maskDocId(userId)
                        + ", role=" + role
                        + ", lastServerSyncAt=" + lastServerSyncAt
        );
        if (isAdmin(role)) {
            AppLogger.d(TAG, "Download path: ADMIN all collections");
            downloadUsers(lastServerSyncAt, result);
            downloadTasks(lastServerSyncAt, result, null, null);
            downloadLeads(lastServerSyncAt, result, null);
            downloadStudents(lastServerSyncAt, result, null);
            downloadFollowUps(lastServerSyncAt, result, null);
            downloadTaskStatusLogs(lastServerSyncAt, result);
            return;
        }

        if (isField(role)) {
            AppLogger.d(TAG, "Download path: FIELD scoped collections");
            Set<String> myTaskServerIds = new HashSet<>();
            downloadLeads(lastServerSyncAt, result, userId);
            downloadTasks(lastServerSyncAt, result, userId, myTaskServerIds);
            collectLocalTaskServerIds(userId, myTaskServerIds);
            downloadStudents(lastServerSyncAt, result, userId);
            downloadFollowUps(lastServerSyncAt, result, userId);
            downloadTaskStatusLogsForField(lastServerSyncAt, myTaskServerIds, result);
            return;
        }

        // School staff shared inbox policy.
        AppLogger.d(TAG, "Download path: SCHOOL shared inbox scope");
        downloadLeads(lastServerSyncAt, result, null);
        downloadStudents(lastServerSyncAt, result, null);
        downloadFollowUps(lastServerSyncAt, result, null);
    }

    private void uploadUsers(@NonNull String userId,
                             @NonNull String role,
                             @NonNull SyncResult result) {
        if (!isAdmin(role)) {
            return;
        }
        List<UserEntity> pending = userDao.getPendingUploadsSync();
        for (UserEntity entity : pending) {
            try {
                String serverId = entity.getServerId();
                if (TextUtils.isEmpty(serverId)) {
                    serverId = entity.getUserId();
                    entity.setServerId(serverId);
                    userDao.upsert(entity);
                }
                String localPhone = PhoneUtils.normalizeIndianPhone(entity.getPhone());
                if (TextUtils.isEmpty(localPhone)) {
                    localPhone = entity.getPhone();
                } else if (!TextUtils.equals(entity.getPhone(), localPhone)) {
                    entity.setPhone(localPhone);
                    userDao.upsert(entity);
                }
                String phoneE164 = PhoneUtils.toE164ForIndia(localPhone);

                long now = System.currentTimeMillis();
                Map<String, Object> payload = new HashMap<>();
                payload.put("serverId", serverId);
                payload.put("userId", entity.getUserId());
                payload.put("name", entity.getName());
                payload.put("phone", localPhone);
                if (!TextUtils.isEmpty(phoneE164)) {
                    payload.put("phoneE164", phoneE164);
                }
                payload.put("role", entity.getRole());
                payload.put("isActive", entity.isActive());
                payload.put("createdAt", nonZero(entity.getCreatedAt(), now));
                payload.put("updatedAt", nonZero(entity.getUpdatedAt(), now));
                payload.put("createdByUserId", fallbackString(entity.getCreatedByUserId(), userId));
                payload.put("updatedByUserId", fallbackString(entity.getUpdatedByUserId(), userId));
                payload.put("isDeleted", entity.isDeleted());
                if (entity.getUserId().equals(UserSession.getCurrentUserId())
                        && !TextUtils.isEmpty(UserSession.getFirebaseUid())) {
                    payload.put("firebaseUid", UserSession.getFirebaseUid());
                }

                writeDocument(COLLECTION_USERS, entity.getUserId(), payload);
                FirebaseLog.responseSuccess(
                        "Sync.upload.users",
                        "userId=" + FirebaseLog.maskDocId(entity.getUserId())
                );
                userDao.markSynced(entity.getUserId(), serverId, SyncStatus.SYNCED, now, payloadLong(payload, "updatedAt"));
                result.incrementUploadedCount();
            } catch (Throwable throwable) {
                handleSyncFailure(
                        result,
                        "Sync.upload.users",
                        "userId=" + FirebaseLog.maskDocId(entity.getUserId()),
                        throwable
                );
                userDao.markSyncFailed(entity.getUserId(), SyncStatus.FAILED, System.currentTimeMillis());
                result.incrementFailedCount();
            }
        }
    }

    private void uploadTasks(@NonNull String userId,
                             @NonNull String role,
                             @NonNull SyncResult result) {
        if (isSchool(role)) {
            return;
        }
        List<TaskEntity> pending = taskDao.getPendingUploadsSync();
        for (TaskEntity entity : pending) {
            if (isField(role) && !userId.equals(entity.getAssignedToUserId())) {
                continue;
            }
            try {
                String serverId = entity.getServerId();
                if (TextUtils.isEmpty(serverId)) {
                    serverId = UUID.randomUUID().toString();
                    entity.setServerId(serverId);
                    taskDao.upsert(entity);
                }

                long now = System.currentTimeMillis();
                Map<String, Object> payload = new HashMap<>();
                payload.put("serverId", serverId);
                payload.put("date", entity.getDate());
                payload.put("areaPlace", entity.getAreaPlace());
                payload.put("notes", entity.getNotes());
                payload.put("startTime", entity.getStartTime());
                payload.put("endTime", entity.getEndTime());
                payload.put("assignedToUserId", entity.getAssignedToUserId());
                payload.put("status", entity.getStatus());
                payload.put("startedAt", entity.getStartedAt());
                payload.put("completedAt", entity.getCompletedAt());
                payload.put("doneAt", entity.getDoneAt());
                payload.put("createdAt", nonZero(entity.getCreatedAt(), now));
                payload.put("updatedAt", nonZero(entity.getUpdatedAt(), now));
                payload.put("createdByUserId", fallbackString(entity.getCreatedByUserId(), userId));
                payload.put("updatedByUserId", fallbackString(entity.getUpdatedByUserId(), userId));
                payload.put("isDeleted", entity.isDeleted());

                writeDocument(COLLECTION_TASKS, serverId, payload);
                FirebaseLog.responseSuccess(
                        "Sync.upload.tasks",
                        "taskServerId=" + FirebaseLog.maskDocId(serverId)
                );
                taskDao.markSynced(entity.getLocalId(), serverId, SyncStatus.SYNCED, now, payloadLong(payload, "updatedAt"));
                result.incrementUploadedCount();
            } catch (Throwable throwable) {
                handleSyncFailure(
                        result,
                        "Sync.upload.tasks",
                        "taskLocalId=" + entity.getLocalId(),
                        throwable
                );
                taskDao.markSyncFailed(entity.getLocalId(), SyncStatus.FAILED, System.currentTimeMillis());
                result.incrementFailedCount();
            }
        }
    }

    private void uploadTaskStatusLogs(@NonNull String userId,
                                      @NonNull String role,
                                      @NonNull SyncResult result) {
        if (isSchool(role)) {
            return;
        }
        List<TaskStatusLogEntity> pending = taskStatusLogDao.getPendingUploadsSync();
        for (TaskStatusLogEntity entity : pending) {
            TaskEntity taskEntity = entity.getTaskLocalId() > 0
                    ? taskDao.getTaskByLocalIdSync(entity.getTaskLocalId())
                    : null;
            if (isField(role) && (taskEntity == null || !userId.equals(taskEntity.getAssignedToUserId()))) {
                continue;
            }

            try {
                String serverId = entity.getServerId();
                if (TextUtils.isEmpty(serverId)) {
                    serverId = UUID.randomUUID().toString();
                    entity.setServerId(serverId);
                    taskStatusLogDao.upsert(entity);
                }

                String taskServerId = entity.getTaskServerId();
                if (TextUtils.isEmpty(taskServerId) && taskEntity != null) {
                    taskServerId = taskEntity.getServerId();
                }
                if (TextUtils.isEmpty(taskServerId)) {
                    taskStatusLogDao.markSyncFailed(entity.getLocalId(), SyncStatus.FAILED, System.currentTimeMillis());
                    result.incrementFailedCount();
                    continue;
                }

                if (!TextUtils.equals(entity.getTaskServerId(), taskServerId)) {
                    entity.setTaskServerId(taskServerId);
                    taskStatusLogDao.upsert(entity);
                }

                long now = System.currentTimeMillis();
                Map<String, Object> payload = new HashMap<>();
                payload.put("serverId", serverId);
                payload.put("taskServerId", taskServerId);
                payload.put("status", entity.getStatus());
                payload.put("changedAt", entity.getChangedAt());
                payload.put("changedByUserId", entity.getChangedByUserId());
                payload.put("lat", entity.getLat());
                payload.put("lng", entity.getLng());
                payload.put("accuracyMeters", entity.getAccuracyMeters());
                payload.put("createdAt", nonZero(entity.getCreatedAt(), now));
                payload.put("updatedAt", nonZero(entity.getUpdatedAt(), now));
                payload.put("createdByUserId", fallbackString(entity.getCreatedByUserId(), userId));
                payload.put("updatedByUserId", fallbackString(entity.getUpdatedByUserId(), userId));
                payload.put("isDeleted", entity.isDeleted());

                writeDocument(COLLECTION_TASK_STATUS_LOGS, serverId, payload);
                FirebaseLog.responseSuccess(
                        "Sync.upload.taskStatusLogs",
                        "logServerId=" + FirebaseLog.maskDocId(serverId)
                );
                taskStatusLogDao.markSynced(entity.getLocalId(), serverId, SyncStatus.SYNCED, now, payloadLong(payload, "updatedAt"));
                result.incrementUploadedCount();
            } catch (Throwable throwable) {
                handleSyncFailure(
                        result,
                        "Sync.upload.taskStatusLogs",
                        "logLocalId=" + entity.getLocalId(),
                        throwable
                );
                taskStatusLogDao.markSyncFailed(entity.getLocalId(), SyncStatus.FAILED, System.currentTimeMillis());
                result.incrementFailedCount();
            }
        }
    }

    private void uploadLeads(@NonNull String userId,
                             @NonNull String role,
                             @NonNull SyncResult result) {
        List<LeadEntity> pending = leadDao.getPendingUploadsSync();
        for (LeadEntity entity : pending) {
            String leadOwnerUserId = entity.getCreatedByUserId();
            if (isField(role) && !TextUtils.equals(userId, leadOwnerUserId)) {
                continue;
            }
            if (TextUtils.isEmpty(leadOwnerUserId)) {
                leadOwnerUserId = userId;
            }

            try {
                String serverId = entity.getPhone();
                if (!TextUtils.equals(entity.getServerId(), serverId)) {
                    entity.setServerId(serverId);
                    leadDao.upsert(entity);
                }

                String activeTaskServerId = entity.getActiveTaskServerId();
                if (TextUtils.isEmpty(activeTaskServerId) && entity.getActiveTaskLocalId() != null) {
                    TaskEntity activeTask = taskDao.getTaskByLocalIdSync(entity.getActiveTaskLocalId());
                    if (activeTask != null) {
                        activeTaskServerId = activeTask.getServerId();
                    }
                }
                if (!TextUtils.equals(entity.getActiveTaskServerId(), activeTaskServerId)) {
                    entity.setActiveTaskServerId(activeTaskServerId);
                    leadDao.upsert(entity);
                }

                long now = System.currentTimeMillis();
                Map<String, Object> payload = new HashMap<>();
                payload.put("serverId", serverId);
                payload.put("phone", entity.getPhone());
                payload.put("parentName", entity.getParentName());
                payload.put("area", entity.getArea());
                payload.put("address", entity.getAddress());
                payload.put("interestedIn", entity.getInterestedIn());
                payload.put("status", entity.getStatus());
                payload.put("nextFollowUpAt", entity.getNextFollowUpAt());
                payload.put("lastFollowedUpAt", entity.getLastFollowedUpAt());
                payload.put("lastFollowedUpByUserId", entity.getLastFollowedUpByUserId());
                payload.put("activeTaskServerId", activeTaskServerId);
                payload.put("createdAt", nonZero(entity.getCreatedAt(), now));
                payload.put("updatedAt", nonZero(entity.getUpdatedAt(), now));
                payload.put("createdByUserId", leadOwnerUserId);
                payload.put("updatedByUserId", fallbackString(entity.getUpdatedByUserId(), userId));
                payload.put("isDeleted", entity.isDeleted());

                writeDocument(COLLECTION_LEADS, entity.getPhone(), payload);
                FirebaseLog.responseSuccess(
                        "Sync.upload.leads",
                        "leadPhone=" + FirebaseLog.maskPhone(entity.getPhone())
                );
                leadDao.markSynced(entity.getPhone(), serverId, SyncStatus.SYNCED, now, payloadLong(payload, "updatedAt"));
                result.incrementUploadedCount();
            } catch (Throwable throwable) {
                handleSyncFailure(
                        result,
                        "Sync.upload.leads",
                        "leadPhone=" + FirebaseLog.maskPhone(entity.getPhone()),
                        throwable
                );
                leadDao.markSyncFailed(entity.getPhone(), SyncStatus.FAILED, System.currentTimeMillis());
                result.incrementFailedCount();
            }
        }
    }

    private void uploadStudents(@NonNull String userId,
                                @NonNull String role,
                                @NonNull SyncResult result) {
        List<StudentEntity> pending = studentDao.getPendingUploadsSync();
        for (StudentEntity entity : pending) {
            String leadCreatedByUserId = resolveLeadCreatedByUserId(entity.getLeadPhone());
            if (isField(role) && !TextUtils.equals(userId, leadCreatedByUserId)) {
                continue;
            }
            if (TextUtils.isEmpty(leadCreatedByUserId)) {
                leadCreatedByUserId = fallbackString(entity.getCreatedByUserId(), userId);
            }

            try {
                String serverId = entity.getServerId();
                if (TextUtils.isEmpty(serverId)) {
                    serverId = UUID.randomUUID().toString();
                    entity.setServerId(serverId);
                    studentDao.upsert(entity);
                }

                long now = System.currentTimeMillis();
                Map<String, Object> payload = new HashMap<>();
                payload.put("serverId", serverId);
                payload.put("leadPhone", entity.getLeadPhone());
                payload.put("leadCreatedByUserId", leadCreatedByUserId);
                payload.put("name", entity.getName());
                payload.put("classSeeking", entity.getClassSeeking());
                payload.put("createdAt", nonZero(entity.getCreatedAt(), now));
                payload.put("updatedAt", nonZero(entity.getUpdatedAt(), now));
                payload.put("createdByUserId", fallbackString(entity.getCreatedByUserId(), userId));
                payload.put("updatedByUserId", fallbackString(entity.getUpdatedByUserId(), userId));
                payload.put("isDeleted", entity.isDeleted());

                writeDocument(COLLECTION_STUDENTS, serverId, payload);
                FirebaseLog.responseSuccess(
                        "Sync.upload.students",
                        "studentServerId=" + FirebaseLog.maskDocId(serverId)
                );
                studentDao.markSynced(entity.getLocalId(), serverId, SyncStatus.SYNCED, now, payloadLong(payload, "updatedAt"));
                result.incrementUploadedCount();
            } catch (Throwable throwable) {
                handleSyncFailure(
                        result,
                        "Sync.upload.students",
                        "studentLocalId=" + entity.getLocalId(),
                        throwable
                );
                studentDao.markSyncFailed(entity.getLocalId(), SyncStatus.FAILED, System.currentTimeMillis());
                result.incrementFailedCount();
            }
        }
    }

    private void uploadFollowUps(@NonNull String userId,
                                 @NonNull String role,
                                 @NonNull SyncResult result) {
        List<FollowUpEntity> pending = followUpDao.getPendingUploadsSync();
        for (FollowUpEntity entity : pending) {
            String leadCreatedByUserId = resolveLeadCreatedByUserId(entity.getLeadPhone());
            if (isField(role) && !TextUtils.equals(userId, leadCreatedByUserId)) {
                continue;
            }
            if (TextUtils.isEmpty(leadCreatedByUserId)) {
                leadCreatedByUserId = fallbackString(entity.getCreatedByUserId(), userId);
            }

            try {
                String serverId = entity.getServerId();
                if (TextUtils.isEmpty(serverId)) {
                    serverId = UUID.randomUUID().toString();
                    entity.setServerId(serverId);
                    followUpDao.upsert(entity);
                }

                long now = System.currentTimeMillis();
                Map<String, Object> payload = new HashMap<>();
                payload.put("serverId", serverId);
                payload.put("leadPhone", entity.getLeadPhone());
                payload.put("leadCreatedByUserId", leadCreatedByUserId);
                payload.put("type", entity.getType());
                payload.put("outcome", entity.getOutcome());
                payload.put("notes", entity.getNotes());
                payload.put("nextFollowUpAt", entity.getNextFollowUpAt());
                payload.put("createdAt", nonZero(entity.getCreatedAt(), now));
                payload.put("updatedAt", nonZero(entity.getUpdatedAt(), now));
                payload.put("createdByUserId", fallbackString(entity.getCreatedByUserId(), userId));
                payload.put("updatedByUserId", fallbackString(entity.getUpdatedByUserId(), userId));
                payload.put("isDeleted", entity.isDeleted());

                writeDocument(COLLECTION_FOLLOWUPS, serverId, payload);
                FirebaseLog.responseSuccess(
                        "Sync.upload.followups",
                        "followUpServerId=" + FirebaseLog.maskDocId(serverId)
                );
                followUpDao.markSynced(entity.getLocalId(), serverId, SyncStatus.SYNCED, now, payloadLong(payload, "updatedAt"));
                result.incrementUploadedCount();
            } catch (Throwable throwable) {
                handleSyncFailure(
                        result,
                        "Sync.upload.followups",
                        "followUpLocalId=" + entity.getLocalId(),
                        throwable
                );
                followUpDao.markSyncFailed(entity.getLocalId(), SyncStatus.FAILED, System.currentTimeMillis());
                result.incrementFailedCount();
            }
        }
    }

    private void downloadUsers(long lastServerSyncAt, @NonNull SyncResult result) {
        try {
            AppLogger.d(TAG, "Download query: users (ADMIN scope)");
            QuerySnapshot snapshot = readUpdatedDocuments(COLLECTION_USERS, lastServerSyncAt);
            FirebaseLog.responseSuccess(
                    "Sync.download.users",
                    "docs=" + snapshot.size()
            );
            long now = System.currentTimeMillis();
            for (DocumentSnapshot doc : snapshot.getDocuments()) {
                UserEntity remote = mapRemoteUser(doc, now);
                if (remote == null) {
                    continue;
                }
                UserEntity local = !TextUtils.isEmpty(remote.getServerId())
                        ? userDao.getByServerId(remote.getServerId())
                        : null;
                if (local != null && local.getUpdatedAt() >= remote.getUpdatedAt()) {
                    continue;
                }
                userDao.upsert(remote);
                result.incrementDownloadedCount();
            }
        } catch (Throwable throwable) {
            handleSyncFailure(result, "Sync.download.users", "query failed", throwable);
            result.incrementFailedCount();
        }
    }

    private void downloadTasks(long lastServerSyncAt,
                               @NonNull SyncResult result,
                               @Nullable String assignedToUserId,
                               @Nullable Set<String> taskServerIdsCollector) {
        try {
            QuerySnapshot snapshot;
            if (TextUtils.isEmpty(assignedToUserId)) {
                AppLogger.d(TAG, "Download query: tasks (ADMIN scope)");
                snapshot = readUpdatedDocuments(COLLECTION_TASKS, lastServerSyncAt);
            } else {
                AppLogger.d(TAG, "Download query: tasks (FIELD scope assignedToUserId)");
                snapshot = readUpdatedDocumentsByField(
                        COLLECTION_TASKS,
                        lastServerSyncAt,
                        "assignedToUserId",
                        assignedToUserId
                );
            }
            FirebaseLog.responseSuccess(
                    "Sync.download.tasks",
                    "docs=" + snapshot.size()
            );

            long now = System.currentTimeMillis();
            for (DocumentSnapshot doc : snapshot.getDocuments()) {
                TaskEntity remote = mapRemoteTask(doc, now);
                if (remote == null || TextUtils.isEmpty(remote.getServerId())) {
                    continue;
                }
                TaskEntity local = taskDao.getByServerId(remote.getServerId());
                if (local != null && local.getUpdatedAt() >= remote.getUpdatedAt()) {
                    if (taskServerIdsCollector != null) {
                        taskServerIdsCollector.add(remote.getServerId());
                    }
                    continue;
                }
                if (local != null) {
                    remote.setLocalId(local.getLocalId());
                }
                taskDao.upsert(remote);
                if (taskServerIdsCollector != null) {
                    taskServerIdsCollector.add(remote.getServerId());
                }
                result.incrementDownloadedCount();
            }
        } catch (Throwable throwable) {
            handleSyncFailure(result, "Sync.download.tasks", "query failed", throwable);
            result.incrementFailedCount();
        }
    }

    private void downloadLeads(long lastServerSyncAt,
                               @NonNull SyncResult result,
                               @Nullable String createdByUserId) {
        try {
            QuerySnapshot snapshot;
            if (TextUtils.isEmpty(createdByUserId)) {
                AppLogger.d(TAG, "Download query: leads (shared/admin scope)");
                snapshot = readUpdatedDocuments(COLLECTION_LEADS, lastServerSyncAt);
            } else {
                AppLogger.d(TAG, "Download query: leads (FIELD scope createdByUserId)");
                snapshot = readUpdatedDocumentsByField(
                        COLLECTION_LEADS,
                        lastServerSyncAt,
                        "createdByUserId",
                        createdByUserId
                );
            }
            FirebaseLog.responseSuccess(
                    "Sync.download.leads",
                    "docs=" + snapshot.size()
            );
            long now = System.currentTimeMillis();
            for (DocumentSnapshot doc : snapshot.getDocuments()) {
                LeadEntity remote = mapRemoteLead(doc, now);
                if (remote == null) {
                    continue;
                }
                LeadEntity local = leadDao.getLeadByPhoneSync(remote.getPhone());
                if (local != null && local.getUpdatedAt() >= remote.getUpdatedAt()) {
                    continue;
                }

                if (!TextUtils.isEmpty(remote.getActiveTaskServerId())) {
                    TaskEntity taskEntity = taskDao.getByServerId(remote.getActiveTaskServerId());
                    remote.setActiveTaskLocalId(taskEntity != null ? taskEntity.getLocalId() : null);
                } else {
                    remote.setActiveTaskLocalId(null);
                }

                leadDao.upsert(remote);
                result.incrementDownloadedCount();
            }
        } catch (Throwable throwable) {
            handleSyncFailure(result, "Sync.download.leads", "query failed", throwable);
            result.incrementFailedCount();
        }
    }

    private void downloadStudents(long lastServerSyncAt,
                                  @NonNull SyncResult result,
                                  @Nullable String leadCreatedByUserId) {
        try {
            QuerySnapshot snapshot;
            if (TextUtils.isEmpty(leadCreatedByUserId)) {
                AppLogger.d(TAG, "Download query: students (shared/admin scope)");
                snapshot = readUpdatedDocuments(COLLECTION_STUDENTS, lastServerSyncAt);
            } else {
                AppLogger.d(TAG, "Download query: students (FIELD scope leadCreatedByUserId)");
                snapshot = readUpdatedDocumentsByField(
                        COLLECTION_STUDENTS,
                        lastServerSyncAt,
                        "leadCreatedByUserId",
                        leadCreatedByUserId
                );
            }
            FirebaseLog.responseSuccess(
                    "Sync.download.students",
                    "docs=" + snapshot.size()
            );

            long now = System.currentTimeMillis();
            for (DocumentSnapshot doc : snapshot.getDocuments()) {
                StudentEntity remote = mapRemoteStudent(doc, now);
                if (remote == null || TextUtils.isEmpty(remote.getServerId())) {
                    continue;
                }
                StudentEntity local = studentDao.getByServerId(remote.getServerId());
                if (local != null && local.getUpdatedAt() >= remote.getUpdatedAt()) {
                    continue;
                }
                if (local != null) {
                    remote.setLocalId(local.getLocalId());
                }
                studentDao.upsert(remote);
                result.incrementDownloadedCount();
            }
        } catch (Throwable throwable) {
            handleSyncFailure(result, "Sync.download.students", "query failed", throwable);
            result.incrementFailedCount();
        }
    }

    private void downloadFollowUps(long lastServerSyncAt,
                                   @NonNull SyncResult result,
                                   @Nullable String leadCreatedByUserId) {
        try {
            QuerySnapshot snapshot;
            if (TextUtils.isEmpty(leadCreatedByUserId)) {
                AppLogger.d(TAG, "Download query: followups (shared/admin scope)");
                snapshot = readUpdatedDocuments(COLLECTION_FOLLOWUPS, lastServerSyncAt);
            } else {
                AppLogger.d(TAG, "Download query: followups (FIELD scope leadCreatedByUserId)");
                snapshot = readUpdatedDocumentsByField(
                        COLLECTION_FOLLOWUPS,
                        lastServerSyncAt,
                        "leadCreatedByUserId",
                        leadCreatedByUserId
                );
            }
            FirebaseLog.responseSuccess(
                    "Sync.download.followups",
                    "docs=" + snapshot.size()
            );
            long now = System.currentTimeMillis();
            for (DocumentSnapshot doc : snapshot.getDocuments()) {
                FollowUpEntity remote = mapRemoteFollowUp(doc, now);
                if (remote == null || TextUtils.isEmpty(remote.getServerId())) {
                    continue;
                }
                FollowUpEntity local = followUpDao.getByServerId(remote.getServerId());
                if (local != null && local.getUpdatedAt() >= remote.getUpdatedAt()) {
                    continue;
                }
                if (local != null) {
                    remote.setLocalId(local.getLocalId());
                }
                followUpDao.upsert(remote);
                result.incrementDownloadedCount();
            }
        } catch (Throwable throwable) {
            handleSyncFailure(result, "Sync.download.followups", "query failed", throwable);
            result.incrementFailedCount();
        }
    }

    private void downloadTaskStatusLogs(long lastServerSyncAt,
                                        @NonNull SyncResult result) {
        try {
            AppLogger.d(TAG, "Download query: taskStatusLogs (ADMIN scope)");
            QuerySnapshot snapshot = readUpdatedDocuments(COLLECTION_TASK_STATUS_LOGS, lastServerSyncAt);
            FirebaseLog.responseSuccess(
                    "Sync.download.taskStatusLogs",
                    "docs=" + snapshot.size()
            );
            applyTaskStatusLogSnapshot(snapshot, result);
        } catch (Throwable throwable) {
            handleSyncFailure(result, "Sync.download.taskStatusLogs", "query failed", throwable);
            result.incrementFailedCount();
        }
    }

    private void downloadTaskStatusLogsForField(long lastServerSyncAt,
                                                @NonNull Set<String> taskServerIds,
                                                @NonNull SyncResult result) {
        if (taskServerIds.isEmpty()) {
            return;
        }
        for (String taskServerId : taskServerIds) {
            try {
                AppLogger.d(TAG, "Download query: taskStatusLogs (FIELD scope taskServerId)");
                QuerySnapshot snapshot = readUpdatedDocumentsByField(
                        COLLECTION_TASK_STATUS_LOGS,
                        lastServerSyncAt,
                        "taskServerId",
                        taskServerId
                );
                FirebaseLog.responseSuccess(
                        "Sync.download.taskStatusLogs.field",
                        "taskServerId=" + FirebaseLog.maskDocId(taskServerId)
                                + ", docs=" + snapshot.size()
                );
                applyTaskStatusLogSnapshot(snapshot, result);
            } catch (Throwable throwable) {
                handleSyncFailure(
                        result,
                        "Sync.download.taskStatusLogs.field",
                        "taskServerId=" + FirebaseLog.maskDocId(taskServerId),
                        throwable
                );
                result.incrementFailedCount();
            }
        }
    }

    private void applyTaskStatusLogSnapshot(@NonNull QuerySnapshot snapshot,
                                            @NonNull SyncResult result) {
        long now = System.currentTimeMillis();
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            TaskStatusLogEntity remote = mapRemoteTaskStatusLog(doc, now);
            if (remote == null || TextUtils.isEmpty(remote.getServerId())) {
                continue;
            }
            TaskStatusLogEntity local = taskStatusLogDao.getByServerId(remote.getServerId());
            if (local != null && local.getUpdatedAt() >= remote.getUpdatedAt()) {
                continue;
            }

            long taskLocalId = 0L;
            if (!TextUtils.isEmpty(remote.getTaskServerId())) {
                TaskEntity taskEntity = taskDao.getByServerId(remote.getTaskServerId());
                if (taskEntity != null) {
                    taskLocalId = taskEntity.getLocalId();
                }
            }
            if (taskLocalId <= 0 && local != null) {
                taskLocalId = local.getTaskLocalId();
            }
            if (taskLocalId <= 0) {
                result.incrementFailedCount();
                continue;
            }

            remote.setTaskLocalId(taskLocalId);
            if (local != null) {
                remote.setLocalId(local.getLocalId());
            }
            taskStatusLogDao.upsert(remote);
            result.incrementDownloadedCount();
        }
    }

    @Nullable
    private UserEntity mapRemoteUser(@NonNull DocumentSnapshot doc, long now) {
        String docId = doc.getId();
        String serverId = defaultString(doc.getString("serverId"), docId);
        String userId = defaultString(doc.getString("userId"), serverId);
        if (TextUtils.isEmpty(userId)) {
            return null;
        }
        UserEntity entity = new UserEntity();
        entity.setUserId(userId);
        entity.setServerId(serverId);
        entity.setName(defaultString(doc.getString("name"), userId));
        String phoneLocal = defaultString(doc.getString("phone"), "");
        if (TextUtils.isEmpty(phoneLocal)) {
            phoneLocal = defaultString(doc.getString("phoneE164"), "");
        }
        String normalizedPhone = PhoneUtils.normalizeIndianPhone(phoneLocal);
        entity.setPhone(TextUtils.isEmpty(normalizedPhone) ? phoneLocal : normalizedPhone);
        entity.setRole(defaultString(doc.getString("role"), UserRoles.SCHOOL_STAFF));
        entity.setActive(Boolean.TRUE.equals(doc.getBoolean("isActive")));
        entity.setCreatedAt(nonZero(doc.getLong("createdAt"), now));
        entity.setUpdatedAt(nonZero(doc.getLong("updatedAt"), now));
        entity.setCreatedByUserId(doc.getString("createdByUserId"));
        entity.setUpdatedByUserId(doc.getString("updatedByUserId"));
        entity.setDeleted(Boolean.TRUE.equals(doc.getBoolean("isDeleted")));
        entity.setSyncStatus(SyncStatus.SYNCED);
        entity.setLastSyncedAt(now);
        return entity;
    }

    @Nullable
    private TaskEntity mapRemoteTask(@NonNull DocumentSnapshot doc, long now) {
        String docId = doc.getId();
        String serverId = defaultString(doc.getString("serverId"), docId);
        if (TextUtils.isEmpty(serverId)) {
            return null;
        }
        TaskEntity entity = new TaskEntity();
        entity.setServerId(serverId);
        entity.setDate(defaultString(doc.getString("date"), DateUtils.todayIsoDate()));
        entity.setAreaPlace(doc.getString("areaPlace"));
        entity.setNotes(doc.getString("notes"));
        entity.setStartTime(doc.getLong("startTime"));
        entity.setEndTime(doc.getLong("endTime"));
        entity.setAssignedToUserId(defaultString(doc.getString("assignedToUserId"), ""));
        entity.setStatus(defaultString(doc.getString("status"), TaskStatus.PENDING));
        entity.setStartedAt(nonZero(doc.getLong("startedAt"), 0L));
        entity.setCompletedAt(nonZero(doc.getLong("completedAt"), 0L));
        entity.setDoneAt(nonZero(doc.getLong("doneAt"), 0L));
        entity.setCreatedAt(nonZero(doc.getLong("createdAt"), now));
        entity.setUpdatedAt(nonZero(doc.getLong("updatedAt"), now));
        entity.setCreatedByUserId(doc.getString("createdByUserId"));
        entity.setUpdatedByUserId(doc.getString("updatedByUserId"));
        entity.setDeleted(Boolean.TRUE.equals(doc.getBoolean("isDeleted")));
        entity.setSyncStatus(SyncStatus.SYNCED);
        entity.setLastSyncedAt(now);
        return entity;
    }

    @Nullable
    private LeadEntity mapRemoteLead(@NonNull DocumentSnapshot doc, long now) {
        String phone = defaultString(doc.getString("phone"), doc.getId());
        if (TextUtils.isEmpty(phone)) {
            return null;
        }
        LeadEntity entity = new LeadEntity(phone);
        entity.setServerId(defaultString(doc.getString("serverId"), phone));
        entity.setParentName(doc.getString("parentName"));
        entity.setArea(doc.getString("area"));
        entity.setAddress(doc.getString("address"));
        entity.setInterestedIn(defaultString(doc.getString("interestedIn"), "SCHOOL"));
        entity.setStatus(defaultString(doc.getString("status"), "NEW"));
        entity.setNextFollowUpAt(nonZero(doc.getLong("nextFollowUpAt"), 0L));
        entity.setLastFollowedUpAt(nonZero(doc.getLong("lastFollowedUpAt"), 0L));
        entity.setLastFollowedUpByUserId(doc.getString("lastFollowedUpByUserId"));
        entity.setActiveTaskServerId(doc.getString("activeTaskServerId"));
        entity.setCreatedAt(nonZero(doc.getLong("createdAt"), now));
        entity.setUpdatedAt(nonZero(doc.getLong("updatedAt"), now));
        entity.setCreatedByUserId(doc.getString("createdByUserId"));
        entity.setUpdatedByUserId(doc.getString("updatedByUserId"));
        entity.setDeleted(Boolean.TRUE.equals(doc.getBoolean("isDeleted")));
        entity.setSyncStatus(SyncStatus.SYNCED);
        entity.setLastSyncedAt(now);
        return entity;
    }

    @Nullable
    private StudentEntity mapRemoteStudent(@NonNull DocumentSnapshot doc, long now) {
        String docId = doc.getId();
        String serverId = defaultString(doc.getString("serverId"), docId);
        String leadPhone = doc.getString("leadPhone");
        if (TextUtils.isEmpty(serverId) || TextUtils.isEmpty(leadPhone)) {
            return null;
        }
        StudentEntity entity = new StudentEntity();
        entity.setServerId(serverId);
        entity.setLeadPhone(leadPhone);
        entity.setName(doc.getString("name"));
        entity.setClassSeeking(doc.getString("classSeeking"));
        entity.setCreatedAt(nonZero(doc.getLong("createdAt"), now));
        entity.setUpdatedAt(nonZero(doc.getLong("updatedAt"), now));
        entity.setCreatedByUserId(doc.getString("createdByUserId"));
        entity.setUpdatedByUserId(doc.getString("updatedByUserId"));
        entity.setDeleted(Boolean.TRUE.equals(doc.getBoolean("isDeleted")));
        entity.setSyncStatus(SyncStatus.SYNCED);
        entity.setLastSyncedAt(now);
        return entity;
    }

    @Nullable
    private FollowUpEntity mapRemoteFollowUp(@NonNull DocumentSnapshot doc, long now) {
        String docId = doc.getId();
        String serverId = defaultString(doc.getString("serverId"), docId);
        String leadPhone = doc.getString("leadPhone");
        if (TextUtils.isEmpty(serverId) || TextUtils.isEmpty(leadPhone)) {
            return null;
        }
        FollowUpEntity entity = new FollowUpEntity();
        entity.setServerId(serverId);
        entity.setLeadPhone(leadPhone);
        entity.setType(doc.getString("type"));
        entity.setOutcome(doc.getString("outcome"));
        entity.setNotes(doc.getString("notes"));
        entity.setNextFollowUpAt(nonZero(doc.getLong("nextFollowUpAt"), 0L));
        entity.setCreatedAt(nonZero(doc.getLong("createdAt"), now));
        entity.setUpdatedAt(nonZero(doc.getLong("updatedAt"), now));
        entity.setCreatedByUserId(doc.getString("createdByUserId"));
        entity.setUpdatedByUserId(doc.getString("updatedByUserId"));
        entity.setDeleted(Boolean.TRUE.equals(doc.getBoolean("isDeleted")));
        entity.setSyncStatus(SyncStatus.SYNCED);
        entity.setLastSyncedAt(now);
        return entity;
    }

    @Nullable
    private TaskStatusLogEntity mapRemoteTaskStatusLog(@NonNull DocumentSnapshot doc, long now) {
        String docId = doc.getId();
        String serverId = defaultString(doc.getString("serverId"), docId);
        if (TextUtils.isEmpty(serverId)) {
            return null;
        }
        TaskStatusLogEntity entity = new TaskStatusLogEntity();
        entity.setServerId(serverId);
        entity.setTaskServerId(doc.getString("taskServerId"));
        entity.setStatus(defaultString(doc.getString("status"), TaskStatus.PENDING));
        entity.setChangedAt(nonZero(doc.getLong("changedAt"), now));
        entity.setChangedByUserId(doc.getString("changedByUserId"));
        entity.setLat(doc.getDouble("lat"));
        entity.setLng(doc.getDouble("lng"));
        Double accuracyValue = doc.getDouble("accuracyMeters");
        entity.setAccuracyMeters(accuracyValue == null ? null : accuracyValue.floatValue());
        entity.setCreatedAt(nonZero(doc.getLong("createdAt"), now));
        entity.setUpdatedAt(nonZero(doc.getLong("updatedAt"), now));
        entity.setCreatedByUserId(doc.getString("createdByUserId"));
        entity.setUpdatedByUserId(doc.getString("updatedByUserId"));
        entity.setDeleted(Boolean.TRUE.equals(doc.getBoolean("isDeleted")));
        entity.setSyncStatus(SyncStatus.SYNCED);
        entity.setLastSyncedAt(now);
        return entity;
    }

    private void collectLocalTaskServerIds(@NonNull String userId, @NonNull Set<String> taskServerIds) {
        List<TaskEntity> localTasks = taskDao.getTasksForAssigneeSync(userId);
        for (TaskEntity taskEntity : localTasks) {
            if (!TextUtils.isEmpty(taskEntity.getServerId())) {
                taskServerIds.add(taskEntity.getServerId());
            }
        }
    }

    @NonNull
    private QuerySnapshot readUpdatedDocuments(@NonNull String collection, long lastServerSyncAt) throws Exception {
        if (firestore == null) {
            throw new IllegalStateException("Firebase Firestore not configured.");
        }
        FirebaseLog.request(
                "Firestore.readUpdatedDocuments",
                "collection=" + collection + ", updatedAt>" + lastServerSyncAt
        );
        QuerySnapshot querySnapshot = Tasks.await(
                firestore.collection(collection)
                        .whereGreaterThan("updatedAt", lastServerSyncAt)
                        .get()
        );
        FirebaseLog.responseSuccess(
                "Firestore.readUpdatedDocuments",
                "collection=" + collection + ", docs=" + querySnapshot.size()
        );
        return querySnapshot;
    }

    @NonNull
    private QuerySnapshot readUpdatedDocumentsByField(@NonNull String collection,
                                                      long lastServerSyncAt,
                                                      @NonNull String field,
                                                      @NonNull String fieldValue) throws Exception {
        if (firestore == null) {
            throw new IllegalStateException("Firebase Firestore not configured.");
        }
        FirebaseLog.request(
                "Firestore.readUpdatedDocumentsByField",
                "collection=" + collection
                        + ", " + field + "=" + FirebaseLog.maskDocId(fieldValue)
                        + ", updatedAt>" + lastServerSyncAt
        );
        QuerySnapshot querySnapshot = Tasks.await(
                firestore.collection(collection)
                        .whereEqualTo(field, fieldValue)
                        .whereGreaterThan("updatedAt", lastServerSyncAt)
                        .get()
        );
        FirebaseLog.responseSuccess(
                "Firestore.readUpdatedDocumentsByField",
                "collection=" + collection + ", docs=" + querySnapshot.size()
        );
        return querySnapshot;
    }

    private void writeDocument(@NonNull String collection,
                               @NonNull String documentId,
                               @NonNull Map<String, Object> payload) throws Exception {
        if (firestore == null) {
            throw new IllegalStateException("Firebase Firestore not configured.");
        }
        FirebaseLog.request(
                "Firestore.writeDocument",
                "collection=" + collection + ", docId=" + FirebaseLog.maskDocId(documentId)
        );
        DocumentReference ref = firestore.collection(collection).document(documentId);
        Tasks.await(ref.set(payload, SetOptions.merge()));
        FirebaseLog.responseSuccess(
                "Firestore.writeDocument",
                "collection=" + collection + ", docId=" + FirebaseLog.maskDocId(documentId)
        );
    }

    private void handleSyncFailure(@NonNull SyncResult result,
                                   @NonNull String operation,
                                   @Nullable String details,
                                   @NonNull Throwable throwable) {
        logFirestoreFailure(operation, details, throwable);
        if (isPermissionDenied(throwable)) {
            result.setMessage(appContext.getString(R.string.message_admin_access_required));
            return;
        }
        if (isUnavailable(throwable)) {
            if (TextUtils.isEmpty(result.getMessage())) {
                result.setMessage(appContext.getString(R.string.message_sync_retry_queued));
            }
            queueSyncRetry();
            return;
        }
        if (TextUtils.isEmpty(result.getMessage()) && !TextUtils.isEmpty(throwable.getMessage())) {
            result.setMessage(throwable.getMessage());
        }
    }

    private void logFirestoreFailure(@NonNull String operation,
                                     @Nullable String details,
                                     @Nullable Throwable throwable) {
        FirebaseLog.responseFailure(operation, details, throwable);
        if (isPermissionDenied(throwable)) {
            AppLogger.e(
                    TAG_FIRESTORE_AUTHZ,
                    operation + " denied. " + defaultString(details, "No details"),
                    throwable
            );
            return;
        }
        if (isUnavailable(throwable)) {
            AppLogger.w(TAG, operation + " unavailable. Retry will be queued.", throwable);
        }
    }

    private void queueSyncRetry() {
        if (unavailableRetryQueued) {
            return;
        }
        unavailableRetryQueued = true;
        ioExecutor.execute(() -> {
            try {
                Thread.sleep(UNAVAILABLE_RETRY_DELAY_MS);
                syncNow(UserSession.getCurrentUserId());
            } catch (InterruptedException interruptedException) {
                Thread.currentThread().interrupt();
            } catch (Throwable throwable) {
                AppLogger.w(TAG, "Queued sync retry failed", throwable);
            } finally {
                unavailableRetryQueued = false;
            }
        });
    }

    private boolean isPermissionDenied(@Nullable Throwable throwable) {
        FirebaseFirestoreException firestoreException = findFirestoreException(throwable);
        return firestoreException != null
                && firestoreException.getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED;
    }

    private boolean isUnavailable(@Nullable Throwable throwable) {
        FirebaseFirestoreException firestoreException = findFirestoreException(throwable);
        return firestoreException != null
                && firestoreException.getCode() == FirebaseFirestoreException.Code.UNAVAILABLE;
    }

    @Nullable
    private FirebaseFirestoreException findFirestoreException(@Nullable Throwable throwable) {
        Throwable current = throwable;
        int depth = 0;
        while (current != null && depth < 8) {
            if (current instanceof FirebaseFirestoreException) {
                return (FirebaseFirestoreException) current;
            }
            current = current.getCause();
            depth++;
        }
        return null;
    }

    private boolean isNetworkAvailable() {
        if (connectivityManager == null) {
            return false;
        }
        Network activeNetwork = connectivityManager.getActiveNetwork();
        if (activeNetwork == null) {
            return false;
        }
        NetworkCapabilities capabilities = connectivityManager.getNetworkCapabilities(activeNetwork);
        return capabilities != null
                && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    private void retryFailedRowsForUpload() {
        long now = System.currentTimeMillis();
        leadDao.retryFailedRows(SyncStatus.PENDING, now);
        studentDao.retryFailedRows(SyncStatus.PENDING, now);
        followUpDao.retryFailedRows(SyncStatus.PENDING, now);
        taskDao.retryFailedRows(SyncStatus.PENDING, now);
        taskStatusLogDao.retryFailedRows(SyncStatus.PENDING, now);
        userDao.retryFailedRows(SyncStatus.PENDING, now);
        AppLogger.d(TAG, "FAILED rows reset to PENDING for retry.");
    }

    @NonNull
    private String resolveSyncUserId(@Nullable String fallbackUserId) {
        if (!TextUtils.isEmpty(fallbackUserId)) {
            FirebaseLog.responseSuccess(
                    "SyncManager.resolveSyncUserId",
                    "Using fallback userId=" + FirebaseLog.maskDocId(fallbackUserId)
            );
            return fallbackUserId;
        }
        String sessionUserId = UserSession.getCurrentUserId();
        if (!TextUtils.isEmpty(sessionUserId)) {
            FirebaseLog.responseSuccess(
                    "SyncManager.resolveSyncUserId",
                    "Using session userId=" + FirebaseLog.maskDocId(sessionUserId)
            );
            return sessionUserId;
        }
        FirebaseUser firebaseUser = firebaseAuth == null ? null : firebaseAuth.getCurrentUser();
        if (firebaseUser != null && !TextUtils.isEmpty(firebaseUser.getUid())) {
            FirebaseLog.responseSuccess(
                    "SyncManager.resolveSyncUserId",
                    "Using firebaseUid=" + FirebaseLog.maskUid(firebaseUser.getUid())
            );
            return firebaseUser.getUid();
        }
        FirebaseLog.responseFailure("SyncManager.resolveSyncUserId", "No user id resolved", null);
        return "";
    }

    @NonNull
    private String resolveSyncRole(@NonNull String userId) {
        String firestoreRole = fetchRoleFromFirestore(userId);
        if (!TextUtils.isEmpty(firestoreRole)) {
            FirebaseLog.responseSuccess(
                    "SyncManager.resolveSyncRole",
                    "role(fromFirestore)=" + firestoreRole
            );
            return firestoreRole;
        }
        String localRole = UserSession.getCurrentUserRole();
        if (isKnownRole(localRole)) {
            FirebaseLog.responseSuccess(
                    "SyncManager.resolveSyncRole",
                    "role(fromSession)=" + localRole
            );
            return localRole;
        }
        FirebaseLog.responseFailure(
                "SyncManager.resolveSyncRole",
                "Fallback role=FIELD_STAFF",
                null
        );
        return UserRoles.FIELD_STAFF;
    }

    @Nullable
    private String fetchRoleFromFirestore(@NonNull String userId) {
        if (firestore == null) {
            return null;
        }
        try {
            FirebaseUser firebaseUser = firebaseAuth == null ? null : firebaseAuth.getCurrentUser();
            if (firebaseUser != null && !TextUtils.isEmpty(firebaseUser.getUid())) {
                String firebaseUid = firebaseUser.getUid();
                FirebaseLog.request(
                        "Firestore.authLinks.fetchByFirebaseUid",
                        "firebaseUid=" + FirebaseLog.maskUid(firebaseUid)
                );
                DocumentSnapshot authLinkSnapshot = Tasks.await(
                        firestore.collection(COLLECTION_AUTH_LINKS)
                                .document(firebaseUid)
                                .get()
                );
                if (authLinkSnapshot.exists()) {
                    Boolean isDeleted = authLinkSnapshot.getBoolean("isDeleted");
                    Boolean isActive = authLinkSnapshot.getBoolean("isActive");
                    String role = authLinkSnapshot.getString("role");
                    String mappedAppUserId = defaultString(
                            authLinkSnapshot.getString("appUserId"),
                            userId
                    );
                    if (!Boolean.TRUE.equals(isDeleted)
                            && (isActive == null || isActive)
                            && isKnownRole(role)
                            && !TextUtils.isEmpty(mappedAppUserId)) {
                        UserSession.setCurrentUser(mappedAppUserId, role);
                        FirebaseLog.responseSuccess(
                                "Firestore.authLinks.fetchByFirebaseUid",
                                "appUserId=" + FirebaseLog.maskDocId(mappedAppUserId)
                                        + ", role=" + role
                        );
                        return role;
                    }
                    FirebaseLog.responseFailure(
                            "Firestore.authLinks.fetchByFirebaseUid",
                            "Invalid authLink payload",
                            null
                    );
                } else {
                    FirebaseLog.responseFailure(
                            "Firestore.authLinks.fetchByFirebaseUid",
                            "No authLink document",
                            null
                    );
                }
            }

            if (!TextUtils.isEmpty(userId)) {
                FirebaseLog.request(
                        "Firestore.users.fetchRole.byUserId",
                        "userId=" + FirebaseLog.maskDocId(userId)
                );
                DocumentSnapshot snapshot = Tasks.await(
                        firestore.collection(COLLECTION_USERS).document(userId).get()
                );
                if (snapshot.exists()) {
                    String role = snapshot.getString("role");
                    if (isKnownRole(role)) {
                        String resolvedUserId = defaultString(snapshot.getString("userId"), userId);
                        UserSession.setCurrentUser(resolvedUserId, role);
                        FirebaseLog.responseSuccess(
                                "Firestore.users.fetchRole.byUserId",
                                "resolvedUserId=" + FirebaseLog.maskDocId(resolvedUserId)
                                        + ", role=" + role
                        );
                        return role;
                    }
                }
            }

            if (firebaseUser == null || TextUtils.isEmpty(firebaseUser.getUid())) {
                FirebaseLog.responseFailure(
                        "Firestore.users.fetchRole.byFirebaseUid",
                        "firebaseUid missing",
                        null
                );
                return null;
            }
            FirebaseLog.request(
                    "Firestore.users.fetchRole.byFirebaseUid",
                    "firebaseUid=" + FirebaseLog.maskUid(firebaseUser.getUid())
            );
            QuerySnapshot querySnapshot = Tasks.await(
                    firestore.collection(COLLECTION_USERS)
                            .whereEqualTo("firebaseUid", firebaseUser.getUid())
                            .limit(1)
                            .get()
            );
            if (querySnapshot.isEmpty()) {
                FirebaseLog.responseFailure(
                        "Firestore.users.fetchRole.byFirebaseUid",
                        "No matching user doc",
                        null
                );
                return null;
            }
            DocumentSnapshot snapshot = querySnapshot.getDocuments().get(0);
            String role = snapshot.getString("role");
            if (!isKnownRole(role)) {
                FirebaseLog.responseFailure(
                        "Firestore.users.fetchRole.byFirebaseUid",
                        "Role missing/invalid",
                        null
                );
                return null;
            }
            String resolvedUserId = defaultString(snapshot.getString("userId"), snapshot.getId());
            UserSession.setCurrentUser(resolvedUserId, role);
            FirebaseLog.responseSuccess(
                    "Firestore.users.fetchRole.byFirebaseUid",
                    "resolvedUserId=" + FirebaseLog.maskDocId(resolvedUserId)
                            + ", role=" + role
            );
            return role;
        } catch (Throwable throwable) {
            logFirestoreFailure(
                    "Firestore.users.fetchRole",
                    "Exception while resolving role",
                    throwable
            );
            return null;
        }
    }

    @Nullable
    private String resolveLeadCreatedByUserId(@Nullable String leadPhone) {
        if (TextUtils.isEmpty(leadPhone)) {
            return null;
        }
        LeadEntity leadEntity = leadDao.getLeadByPhoneSync(leadPhone);
        return leadEntity == null ? null : leadEntity.getCreatedByUserId();
    }

    private boolean isKnownRole(@Nullable String role) {
        return isAdmin(role) || isField(role) || isSchool(role);
    }

    private boolean isAdmin(@Nullable String role) {
        return UserRoles.ADMIN.equals(role);
    }

    private boolean isField(@Nullable String role) {
        return UserRoles.FIELD_STAFF.equals(role);
    }

    private boolean isSchool(@Nullable String role) {
        return UserRoles.SCHOOL_STAFF.equals(role);
    }

    @NonNull
    private String fallbackString(@Nullable String value, @NonNull String fallback) {
        return TextUtils.isEmpty(value) ? fallback : value;
    }

    @NonNull
    private String defaultString(@Nullable String value, @NonNull String fallback) {
        return TextUtils.isEmpty(value) ? fallback : value;
    }

    private long nonZero(@Nullable Long value, long fallback) {
        if (value == null || value <= 0L) {
            return fallback;
        }
        return value;
    }

    private long payloadLong(@NonNull Map<String, Object> payload, @NonNull String key) {
        Object value = payload.get(key);
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        return System.currentTimeMillis();
    }
}
