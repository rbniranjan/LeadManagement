package com.krishigyan.LeadManagement.viewmodel;

import android.app.Application;
import android.content.Context;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.data.local.entity.UserEntity;
import com.krishigyan.LeadManagement.data.repository.UserRepository;
import com.krishigyan.LeadManagement.utils.AppLogger;
import com.krishigyan.LeadManagement.utils.PhoneAuthMapper;
import com.krishigyan.LeadManagement.utils.SyncStatus;
import com.krishigyan.LeadManagement.utils.UserSession;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.SetOptions;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class UserFormViewModel extends AndroidViewModel {

    private static final String COLLECTION_USERS = "users";
    private static final String COLLECTION_AUTH_LINKS = "authLinks";
    private static final String SECONDARY_FIREBASE_APP = "provisioning";
    private static final String TAG_FIRESTORE_AUTHZ = "FIRESTORE_AUTHZ";

    public static final class SaveEvent {
        public static final int TYPE_SAVED = 1;
        public static final int TYPE_PHONE_EXISTS = 2;
        public static final int TYPE_ERROR = 3;

        private final int type;
        @Nullable
        private final String message;

        SaveEvent(int type, @Nullable String message) {
            this.type = type;
            this.message = message;
        }

        public int getType() {
            return type;
        }

        @Nullable
        public String getMessage() {
            return message;
        }
    }

    private final UserRepository userRepository;
    private final MutableLiveData<SaveEvent> saveEvent = new MutableLiveData<>();
    private final MutableLiveData<Boolean> saving = new MutableLiveData<>(false);

    public UserFormViewModel(@NonNull Application application) {
        super(application);
        userRepository = new UserRepository(application);
    }

    public LiveData<UserEntity> loadUser(@NonNull String userId) {
        return userRepository.getUserById(userId);
    }

    public LiveData<SaveEvent> getSaveEvent() {
        return saveEvent;
    }

    public LiveData<Boolean> getSaving() {
        return saving;
    }

    public void clearSaveEvent() {
        saveEvent.setValue(null);
    }

    public void saveUser(@NonNull String mode,
                         @Nullable UserEntity existingUser,
                         @NonNull String fullName,
                         @NonNull String phone,
                         @NonNull String role,
                         boolean isActive,
                         @Nullable String password,
                         @Nullable String confirmPassword) {
        String normalizedPhone = PhoneAuthMapper.normalizePhone(phone);
        if (TextUtils.isEmpty(normalizedPhone)) {
            saveEvent.postValue(new SaveEvent(
                    SaveEvent.TYPE_ERROR,
                    getApplication().getString(R.string.message_validation_phone_invalid)
            ));
            return;
        }

        boolean isEditMode = CreateEditUserMode.EDIT.equals(mode) && existingUser != null;
        if (!isEditMode) {
            if (TextUtils.isEmpty(password)) {
                saveEvent.postValue(new SaveEvent(
                        SaveEvent.TYPE_ERROR,
                        getApplication().getString(R.string.message_validation_password_required)
                ));
                return;
            }
            if (password.length() < 6) {
                saveEvent.postValue(new SaveEvent(
                        SaveEvent.TYPE_ERROR,
                        getApplication().getString(R.string.message_validation_password_min_length)
                ));
                return;
            }
            if (TextUtils.isEmpty(confirmPassword)) {
                saveEvent.postValue(new SaveEvent(
                        SaveEvent.TYPE_ERROR,
                        getApplication().getString(R.string.message_validation_password_confirm_required)
                ));
                return;
            }
            if (!TextUtils.equals(password, confirmPassword)) {
                saveEvent.postValue(new SaveEvent(
                        SaveEvent.TYPE_ERROR,
                        getApplication().getString(R.string.message_validation_password_mismatch)
                ));
                return;
            }
        }

        setSaving(true);
        userRepository.findUserByPhone(normalizedPhone, userWithSamePhone -> {
            if (userWithSamePhone != null
                    && (existingUser == null
                    || !userWithSamePhone.getUserId().equals(existingUser.getUserId()))) {
                setSaving(false);
                saveEvent.postValue(new SaveEvent(SaveEvent.TYPE_PHONE_EXISTS, null));
                return;
            }
            if (isEditMode) {
                persistUser(mode, existingUser, fullName, normalizedPhone, role, isActive);
                return;
            }
            if (!isFirebaseConfigured()) {
                setSaving(false);
                saveEvent.postValue(new SaveEvent(
                        SaveEvent.TYPE_ERROR,
                        getApplication().getString(R.string.message_auth_not_configured)
                ));
                return;
            }
            checkFirestorePhoneDuplicateThenProvision(
                    fullName,
                    normalizedPhone,
                    role,
                    isActive,
                    password
            );
        });
    }

    private void checkFirestorePhoneDuplicateThenProvision(@NonNull String fullName,
                                                           @NonNull String phoneE164,
                                                           @NonNull String role,
                                                           boolean isActive,
                                                           @NonNull String password) {
        FirebaseFirestore.getInstance()
                .collection(COLLECTION_USERS)
                .whereEqualTo("phoneE164", phoneE164)
                .get()
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        Exception exception = task.getException();
                        if (isPermissionDenied(exception)) {
                            AppLogger.e(
                                    TAG_FIRESTORE_AUTHZ,
                                    "Duplicate phone check denied for users collection.",
                                    exception
                            );
                            saveEvent.postValue(new SaveEvent(
                                    SaveEvent.TYPE_ERROR,
                                    getApplication().getString(R.string.message_admin_access_required)
                            ));
                            setSaving(false);
                            return;
                        }
                        saveEvent.postValue(new SaveEvent(
                                SaveEvent.TYPE_ERROR,
                                fallbackMessage(exception)
                        ));
                        setSaving(false);
                        return;
                    }
                    QuerySnapshot snapshots = task.getResult();
                    if (containsActiveUser(snapshots)) {
                        setSaving(false);
                        saveEvent.postValue(new SaveEvent(SaveEvent.TYPE_PHONE_EXISTS, null));
                        return;
                    }
                    provisionFirebaseUserAndSave(
                            fullName,
                            phoneE164,
                            role,
                            isActive,
                            password
                    );
                });
    }

    private void provisionFirebaseUserAndSave(@NonNull String fullName,
                                              @NonNull String phoneE164,
                                              @NonNull String role,
                                              boolean isActive,
                                              @NonNull String password) {
        String internalEmail = PhoneAuthMapper.buildInternalEmail(phoneE164);
        if (TextUtils.isEmpty(internalEmail)) {
            setSaving(false);
            saveEvent.postValue(new SaveEvent(
                    SaveEvent.TYPE_ERROR,
                    getApplication().getString(R.string.message_validation_phone_invalid)
            ));
            return;
        }

        FirebaseApp secondaryApp;
        try {
            secondaryApp = getOrCreateSecondaryFirebaseApp();
        } catch (IllegalStateException stateException) {
            setSaving(false);
            saveEvent.postValue(new SaveEvent(
                    SaveEvent.TYPE_ERROR,
                    getApplication().getString(R.string.message_auth_not_configured)
            ));
            return;
        }

        FirebaseAuth secondaryAuth = FirebaseAuth.getInstance(secondaryApp);
        secondaryAuth.createUserWithEmailAndPassword(internalEmail, password)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        if (task.getException() instanceof FirebaseAuthUserCollisionException) {
                            saveEvent.postValue(new SaveEvent(SaveEvent.TYPE_PHONE_EXISTS, null));
                        } else {
                            saveEvent.postValue(new SaveEvent(
                                    SaveEvent.TYPE_ERROR,
                                    fallbackMessage(task.getException())
                            ));
                        }
                        setSaving(false);
                        safeSecondarySignOut(secondaryAuth);
                        return;
                    }

                    FirebaseUser createdUser = task.getResult() == null
                            ? secondaryAuth.getCurrentUser()
                            : task.getResult().getUser();
                    if (createdUser == null || TextUtils.isEmpty(createdUser.getUid())) {
                        saveEvent.postValue(new SaveEvent(
                                SaveEvent.TYPE_ERROR,
                                getApplication().getString(R.string.message_user_action_failed)
                        ));
                        setSaving(false);
                        safeSecondarySignOut(secondaryAuth);
                        return;
                    }

                    String firebaseUid = createdUser.getUid();
                    UserEntity userEntity = buildUserEntity(
                            CreateEditUserMode.CREATE,
                            null,
                            fullName,
                            phoneE164,
                            role,
                            isActive
                    );

                    writeFirestoreProfileAndAuthLink(
                            userEntity,
                            firebaseUid,
                            secondaryApp,
                            secondaryAuth
                    );
                });
    }

    private void writeFirestoreProfileAndAuthLink(@NonNull UserEntity userEntity,
                                                  @NonNull String firebaseUid,
                                                  @NonNull FirebaseApp secondaryApp,
                                                  @NonNull FirebaseAuth secondaryAuth) {
        Map<String, Object> userPayload = new HashMap<>();
        userPayload.put("userId", userEntity.getUserId());
        userPayload.put(
                "serverId",
                TextUtils.isEmpty(userEntity.getServerId()) ? userEntity.getUserId() : userEntity.getServerId()
        );
        userPayload.put("name", userEntity.getName());
        userPayload.put("phone", userEntity.getPhone());
        userPayload.put("phoneE164", userEntity.getPhone());
        userPayload.put("role", userEntity.getRole());
        userPayload.put("isActive", userEntity.isActive());
        userPayload.put("createdAt", userEntity.getCreatedAt());
        userPayload.put("updatedAt", userEntity.getUpdatedAt());
        userPayload.put("createdByUserId", userEntity.getCreatedByUserId());
        userPayload.put("updatedByUserId", userEntity.getUpdatedByUserId());
        userPayload.put("isDeleted", userEntity.isDeleted());
        userPayload.put("firebaseUid", firebaseUid);

        FirebaseFirestore.getInstance()
                .collection(COLLECTION_USERS)
                .document(userEntity.getUserId())
                .set(userPayload, SetOptions.merge())
                .addOnCompleteListener(userTask -> {
                    if (!userTask.isSuccessful()) {
                        cleanupProvisioningOnFailure(
                                secondaryAuth,
                                null,
                                userTask.getException()
                        );
                        return;
                    }

                    Map<String, Object> linkPayload = new HashMap<>();
                    linkPayload.put("firebaseUid", firebaseUid);
                    linkPayload.put("appUserId", userEntity.getUserId());
                    linkPayload.put("userId", userEntity.getUserId());
                    linkPayload.put("phoneE164", userEntity.getPhone());
                    linkPayload.put("role", userEntity.getRole());
                    linkPayload.put("isActive", userEntity.isActive());
                    linkPayload.put("isDeleted", userEntity.isDeleted());
                    linkPayload.put("createdAt", userEntity.getCreatedAt());
                    linkPayload.put("updatedAt", userEntity.getUpdatedAt());
                    linkPayload.put("createdByUserId", userEntity.getCreatedByUserId());
                    linkPayload.put("updatedByUserId", userEntity.getUpdatedByUserId());

                    FirebaseFirestore.getInstance(secondaryApp)
                            .collection(COLLECTION_AUTH_LINKS)
                            .document(firebaseUid)
                            .set(linkPayload, SetOptions.merge())
                            .addOnCompleteListener(linkTask -> {
                                if (!linkTask.isSuccessful()) {
                                    cleanupProvisioningOnFailure(
                                            secondaryAuth,
                                            userEntity.getUserId(),
                                            linkTask.getException()
                                    );
                                    return;
                                }
                                safeSecondarySignOut(secondaryAuth);
                                userRepository.saveUser(userEntity, new UserRepository.ActionCallback() {
                                    @Override
                                    public void onSuccess() {
                                        setSaving(false);
                                        saveEvent.postValue(new SaveEvent(SaveEvent.TYPE_SAVED, null));
                                    }

                                    @Override
                                    public void onError(@NonNull Throwable throwable) {
                                        setSaving(false);
                                        saveEvent.postValue(new SaveEvent(
                                                SaveEvent.TYPE_ERROR,
                                                throwable.getMessage()
                                        ));
                                    }
                                });
                            });
                });
    }

    private void cleanupProvisioningOnFailure(@NonNull FirebaseAuth secondaryAuth,
                                              @Nullable String staleUserId,
                                              @Nullable Exception exception) {
        if (!TextUtils.isEmpty(staleUserId)) {
            FirebaseFirestore.getInstance()
                    .collection(COLLECTION_USERS)
                    .document(staleUserId)
                    .delete();
        }
        FirebaseUser currentUser = secondaryAuth.getCurrentUser();
        if (currentUser == null) {
            safeSecondarySignOut(secondaryAuth);
            setSaving(false);
            saveEvent.postValue(new SaveEvent(
                    SaveEvent.TYPE_ERROR,
                    fallbackMessage(exception)
            ));
            return;
        }

        currentUser.delete()
                .addOnCompleteListener(deleteTask -> {
                    safeSecondarySignOut(secondaryAuth);
                    setSaving(false);
                    saveEvent.postValue(new SaveEvent(
                            SaveEvent.TYPE_ERROR,
                            fallbackMessage(exception)
                    ));
                });
    }

    private void persistUser(@NonNull String mode,
                             @Nullable UserEntity existingUser,
                             @NonNull String fullName,
                             @NonNull String phone,
                             @NonNull String role,
                             boolean isActive) {
        UserEntity userEntity = buildUserEntity(mode, existingUser, fullName, phone, role, isActive);
        userRepository.saveUser(userEntity, new UserRepository.ActionCallback() {
            @Override
            public void onSuccess() {
                setSaving(false);
                saveEvent.postValue(new SaveEvent(SaveEvent.TYPE_SAVED, null));
            }

            @Override
            public void onError(@NonNull Throwable throwable) {
                setSaving(false);
                saveEvent.postValue(new SaveEvent(
                        SaveEvent.TYPE_ERROR,
                        throwable.getMessage()
                ));
            }
        });
    }

    @NonNull
    private UserEntity buildUserEntity(@NonNull String mode,
                                       @Nullable UserEntity existingUser,
                                       @NonNull String fullName,
                                       @NonNull String phone,
                                       @NonNull String role,
                                       boolean isActive) {
        long now = System.currentTimeMillis();
        String currentUserId = UserSession.getCurrentUserId();

        UserEntity userEntity = new UserEntity();
        boolean isEditMode = CreateEditUserMode.EDIT.equals(mode) && existingUser != null;
        if (isEditMode) {
            userEntity.setUserId(existingUser.getUserId());
            userEntity.setServerId(existingUser.getServerId());
            userEntity.setCreatedAt(existingUser.getCreatedAt());
            userEntity.setCreatedByUserId(existingUser.getCreatedByUserId());
            userEntity.setLastSyncedAt(existingUser.getLastSyncedAt());
        } else {
            userEntity.setUserId(generateUserId());
            userEntity.setServerId(userEntity.getUserId());
            userEntity.setCreatedAt(now);
            userEntity.setCreatedByUserId(currentUserId);
            userEntity.setLastSyncedAt(0L);
        }

        userEntity.setName(fullName);
        userEntity.setPhone(phone);
        userEntity.setRole(role);
        userEntity.setActive(isActive);
        userEntity.setUpdatedAt(now);
        userEntity.setUpdatedByUserId(currentUserId);
        userEntity.setSyncStatus(SyncStatus.PENDING);
        userEntity.setDeleted(false);
        return userEntity;
    }

    @NonNull
    private String generateUserId() {
        return "user_" + UUID.randomUUID().toString().replace("-", "");
    }

    private boolean containsActiveUser(@Nullable QuerySnapshot snapshots) {
        if (snapshots == null || snapshots.isEmpty()) {
            return false;
        }
        for (DocumentSnapshot snapshot : snapshots.getDocuments()) {
            Boolean deleted = snapshot.getBoolean("isDeleted");
            if (Boolean.TRUE.equals(deleted)) {
                continue;
            }
            Boolean active = snapshot.getBoolean("isActive");
            if (active == null || active) {
                return true;
            }
        }
        return false;
    }

    private boolean isFirebaseConfigured() {
        FirebaseApp defaultApp = getDefaultFirebaseApp();
        return defaultApp != null;
    }

    @Nullable
    private FirebaseApp getDefaultFirebaseApp() {
        Context appContext = getApplication().getApplicationContext();
        if (!FirebaseApp.getApps(appContext).isEmpty()) {
            try {
                return FirebaseApp.getInstance();
            } catch (IllegalStateException ignored) {
                // Fallback initialization below.
            }
        }
        return FirebaseApp.initializeApp(appContext);
    }

    @NonNull
    private FirebaseApp getOrCreateSecondaryFirebaseApp() {
        Context appContext = getApplication().getApplicationContext();
        FirebaseApp defaultApp = getDefaultFirebaseApp();
        if (defaultApp == null) {
            throw new IllegalStateException("Firebase not configured");
        }
        for (FirebaseApp firebaseApp : FirebaseApp.getApps(appContext)) {
            if (SECONDARY_FIREBASE_APP.equals(firebaseApp.getName())) {
                return firebaseApp;
            }
        }
        FirebaseOptions options = defaultApp.getOptions();
        FirebaseApp secondary = FirebaseApp.initializeApp(appContext, options, SECONDARY_FIREBASE_APP);
        if (secondary == null) {
            throw new IllegalStateException("Unable to initialize secondary Firebase app");
        }
        return secondary;
    }

    private void safeSecondarySignOut(@NonNull FirebaseAuth secondaryAuth) {
        try {
            secondaryAuth.signOut();
        } catch (Throwable ignored) {
            // No-op.
        }
    }

    private void setSaving(boolean isSaving) {
        saving.postValue(isSaving);
    }

    @NonNull
    private String fallbackMessage(@Nullable Exception exception) {
        if (isPermissionDenied(exception)) {
            AppLogger.e(
                    TAG_FIRESTORE_AUTHZ,
                    "Firestore permission denied during user provisioning operation.",
                    exception
            );
            return getApplication().getString(R.string.message_admin_access_required);
        }
        if (isUnavailable(exception)) {
            return getApplication().getString(R.string.message_firestore_temporarily_unavailable);
        }
        if (exception == null || TextUtils.isEmpty(exception.getMessage())) {
            return getApplication().getString(R.string.message_user_action_failed);
        }
        return exception.getMessage();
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
}
