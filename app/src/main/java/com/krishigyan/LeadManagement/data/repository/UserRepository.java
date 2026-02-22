package com.krishigyan.LeadManagement.data.repository;

import android.app.Application;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.krishigyan.LeadManagement.data.local.dao.LeadDao;
import com.krishigyan.LeadManagement.data.local.dao.UserDao;
import com.krishigyan.LeadManagement.data.local.db.AppDatabase;
import com.krishigyan.LeadManagement.data.local.entity.LeadEntity;
import com.krishigyan.LeadManagement.data.local.entity.UserEntity;
import com.krishigyan.LeadManagement.utils.PhoneAuthMapper;
import com.krishigyan.LeadManagement.utils.PhoneUtils;
import com.krishigyan.LeadManagement.utils.SyncManager;
import com.krishigyan.LeadManagement.utils.SyncStatus;
import com.krishigyan.LeadManagement.utils.UserSession;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class UserRepository {

    public interface UserLookupCallback {
        void onResult(@Nullable UserEntity userEntity);
    }

    public interface ActionCallback {
        void onSuccess();

        void onError(@NonNull Throwable throwable);
    }

    private final UserDao userDao;
    private final LeadDao leadDao;
    private final Context appContext;
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public UserRepository(Application application) {
        appContext = application.getApplicationContext();
        AppDatabase database = AppDatabase.getInstance(application);
        userDao = database.userDao();
        leadDao = database.leadDao();
    }

    public LiveData<List<UserEntity>> getAllUsers() {
        return userDao.getAllUsers();
    }

    public LiveData<UserEntity> getUserById(@NonNull String userId) {
        return userDao.getById(userId);
    }

    public LiveData<List<UserEntity>> getUsersByRole(@NonNull String role) {
        return userDao.getByRole(role);
    }

    public LiveData<List<UserEntity>> searchUsers(@NonNull String query) {
        return userDao.search(query);
    }

    public LiveData<List<UserEntity>> searchUsersByRole(@NonNull String query, @NonNull String role) {
        return userDao.searchByRole(query, role);
    }

    public LiveData<List<LeadEntity>> getLeadsByCreatedByUserId(@NonNull String userId) {
        return leadDao.getLeadsByCreatedByUserId(userId);
    }

    public void findUserByPhone(@NonNull String phone, @NonNull UserLookupCallback callback) {
        ioExecutor.execute(() -> {
            UserEntity resolvedUser = userDao.getByPhoneSync(phone);
            if (resolvedUser == null) {
                String fallbackE164 = PhoneAuthMapper.normalizePhone(phone);
                if (!android.text.TextUtils.isEmpty(fallbackE164)) {
                    resolvedUser = userDao.getByPhoneSync(fallbackE164);
                }
            }
            if (resolvedUser == null) {
                String localIndian = PhoneUtils.normalizeIndianPhone(phone);
                if (!android.text.TextUtils.isEmpty(localIndian)) {
                    resolvedUser = userDao.getByPhoneSync(localIndian);
                }
            }
            if (resolvedUser == null) {
                String fallbackE164 = PhoneAuthMapper.normalizePhone(phone);
                if (!android.text.TextUtils.isEmpty(fallbackE164)
                        && fallbackE164.startsWith("+91")
                        && fallbackE164.length() > 3) {
                    resolvedUser = userDao.getByPhoneSync(fallbackE164.substring(3));
                }
            }
            UserEntity finalResolvedUser = resolvedUser;
            mainHandler.post(() -> callback.onResult(finalResolvedUser));
        });
    }

    public void saveUser(@NonNull UserEntity userEntity, @NonNull ActionCallback callback) {
        ioExecutor.execute(() -> {
            try {
                userDao.upsert(userEntity);
                new SyncManager(appContext).syncNowAsync(UserSession.getCurrentUserId(), null);
                mainHandler.post(callback::onSuccess);
            } catch (Throwable throwable) {
                mainHandler.post(() -> callback.onError(throwable));
            }
        });
    }

    public void disableUser(@NonNull String userId,
                            @Nullable String updatedByUserId,
                            @NonNull ActionCallback callback) {
        ioExecutor.execute(() -> {
            try {
                userDao.disableUser(
                        userId,
                        SyncStatus.PENDING,
                        System.currentTimeMillis(),
                        updatedByUserId
                );
                new SyncManager(appContext).syncNowAsync(UserSession.getCurrentUserId(), null);
                mainHandler.post(callback::onSuccess);
            } catch (Throwable throwable) {
                mainHandler.post(() -> callback.onError(throwable));
            }
        });
    }

    public void softDelete(@NonNull String localId,
                           @Nullable String updatedByUserId,
                           @NonNull ActionCallback callback) {
        ioExecutor.execute(() -> {
            try {
                userDao.markDeleted(
                        localId,
                        SyncStatus.DELETED,
                        System.currentTimeMillis(),
                        updatedByUserId
                );
                new SyncManager(appContext).syncNowAsync(UserSession.getCurrentUserId(), null);
                mainHandler.post(callback::onSuccess);
            } catch (Throwable throwable) {
                mainHandler.post(() -> callback.onError(throwable));
            }
        });
    }

    public void upsertFromServer(List<UserEntity> serverModels) {
        ioExecutor.execute(() -> userDao.upsert(serverModels));
    }

    public LiveData<List<UserEntity>> getPendingUploads() {
        return userDao.getPendingUploads();
    }

    // For users, localId maps to stable userId.
    public void markSynced(String localId, String serverId, long lastSyncedAt) {
        ioExecutor.execute(() -> userDao.markSynced(
                localId,
                serverId,
                SyncStatus.SYNCED,
                lastSyncedAt,
                System.currentTimeMillis()
        ));
    }

    public void markSyncFailed(String localId) {
        ioExecutor.execute(() -> userDao.markSyncFailed(
                localId,
                SyncStatus.FAILED,
                System.currentTimeMillis()
        ));
    }

    public void softDelete(String localId) {
        ioExecutor.execute(() -> userDao.markDeleted(
                localId,
                SyncStatus.DELETED,
                System.currentTimeMillis(),
                null
        ));
    }
}
