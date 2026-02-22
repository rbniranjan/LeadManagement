package com.krishigyan.LeadManagement.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public final class UserSession {

    private static final String PREFS_NAME = "dwps_user_session";
    private static final String KEY_IS_LOGGED_IN = "is_logged_in";
    private static final String KEY_FIREBASE_UID = "firebase_uid";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_ROLE = "role";
    private static final String KEY_NAME = "name";
    private static final String KEY_PHONE_E164 = "phone_e164";

    private static final String DEFAULT_USER_ID = "";
    private static final String DEFAULT_ROLE = UserRoles.SCHOOL_STAFF;
    private static final String DEFAULT_NAME = "";
    private static final String DEFAULT_PHONE = "";
    private static final String DEFAULT_FIREBASE_UID = "";

    @Nullable
    private static Context appContext;
    private static volatile boolean initialized;
    private static volatile boolean loggedIn;
    private static volatile String firebaseUid = DEFAULT_FIREBASE_UID;
    private static volatile String currentUserId = DEFAULT_USER_ID;
    private static volatile String currentUserRole = DEFAULT_ROLE;
    private static volatile String currentUserName = DEFAULT_NAME;
    private static volatile String currentUserPhone = DEFAULT_PHONE;

    private UserSession() {
        // Session helper.
    }

    public static synchronized void initialize(@NonNull Context context) {
        appContext = context.getApplicationContext();
        if (initialized) {
            return;
        }
        SharedPreferences prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        loggedIn = prefs.getBoolean(KEY_IS_LOGGED_IN, false);
        firebaseUid = prefs.getString(KEY_FIREBASE_UID, DEFAULT_FIREBASE_UID);
        currentUserId = prefs.getString(KEY_USER_ID, DEFAULT_USER_ID);
        currentUserRole = prefs.getString(KEY_ROLE, DEFAULT_ROLE);
        currentUserName = prefs.getString(KEY_NAME, DEFAULT_NAME);
        currentUserPhone = prefs.getString(KEY_PHONE_E164, DEFAULT_PHONE);
        initialized = true;
    }

    public static synchronized void saveLogin(@NonNull Context context,
                                              @NonNull String firebaseUidValue,
                                              @NonNull String userIdValue,
                                              @NonNull String roleValue,
                                              @NonNull String nameValue,
                                              @NonNull String phoneE164Value) {
        initialize(context);
        loggedIn = true;
        firebaseUid = firebaseUidValue.trim();
        currentUserId = userIdValue.trim();
        currentUserRole = roleValue.trim();
        currentUserName = nameValue.trim();
        currentUserPhone = phoneE164Value.trim();
        persist();
    }

    public static boolean isLoggedIn() {
        return loggedIn && !TextUtils.isEmpty(currentUserId);
    }

    @NonNull
    public static String getFirebaseUid() {
        return firebaseUid;
    }

    public static String getCurrentUserId() {
        return currentUserId;
    }

    public static String getCurrentUserRole() {
        return currentUserRole;
    }

    @NonNull
    public static String getCurrentUserName() {
        return currentUserName;
    }

    @NonNull
    public static String getCurrentUserPhone() {
        return currentUserPhone;
    }

    public static synchronized void setCurrentUser(String userId, String role) {
        if (userId != null && !userId.trim().isEmpty()) {
            currentUserId = userId.trim();
        }
        if (role != null && !role.trim().isEmpty()) {
            currentUserRole = role.trim();
        }
        persist();
    }

    public static synchronized void setCurrentUserRole(String role) {
        if (role != null && !role.trim().isEmpty()) {
            currentUserRole = role.trim();
        }
        persist();
    }

    public static synchronized void setCurrentUserName(String name) {
        if (!TextUtils.isEmpty(name)) {
            currentUserName = name.trim();
            persist();
        }
    }

    public static synchronized void setCurrentUserPhone(String phoneE164) {
        if (!TextUtils.isEmpty(phoneE164)) {
            currentUserPhone = phoneE164.trim();
            persist();
        }
    }

    public static synchronized void clear(@Nullable Context context) {
        if (context != null) {
            initialize(context);
        }
        clear();
    }

    public static synchronized void clear() {
        loggedIn = false;
        firebaseUid = DEFAULT_FIREBASE_UID;
        currentUserId = DEFAULT_USER_ID;
        currentUserRole = DEFAULT_ROLE;
        currentUserName = DEFAULT_NAME;
        currentUserPhone = DEFAULT_PHONE;
        persist();
    }

    private static void persist() {
        if (appContext == null) {
            return;
        }
        appContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_IS_LOGGED_IN, loggedIn)
                .putString(KEY_FIREBASE_UID, firebaseUid)
                .putString(KEY_USER_ID, currentUserId)
                .putString(KEY_ROLE, currentUserRole)
                .putString(KEY_NAME, currentUserName)
                .putString(KEY_PHONE_E164, currentUserPhone)
                .apply();
    }
}
