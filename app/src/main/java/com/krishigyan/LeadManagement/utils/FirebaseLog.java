package com.krishigyan.LeadManagement.utils;

import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.krishigyan.LeadManagement.BuildConfig;

public final class FirebaseLog {

    private static final String TAG = "FirebaseTrace";

    // Switch this to false (or comment method bodies) to disable Firebase tracing.
    private static volatile boolean ENABLED = BuildConfig.DEBUG;

    private FirebaseLog() {
        // Utility class.
    }

    public static void setEnabled(boolean enabled) {
        ENABLED = enabled;
    }

    public static boolean isEnabled() {
        return ENABLED;
    }

    public static void trigger(@NonNull String event, @Nullable String details) {
        if (!ENABLED) {
            return;
        }
        AppLogger.d(TAG, "[TRIGGER] " + event + formatDetails(details));
    }

    public static void request(@NonNull String operation, @Nullable String details) {
        if (!ENABLED) {
            return;
        }
        AppLogger.d(TAG, "[REQUEST] " + operation + formatDetails(details));
    }

    public static void responseSuccess(@NonNull String operation, @Nullable String details) {
        if (!ENABLED) {
            return;
        }
        AppLogger.d(TAG, "[RESPONSE:OK] " + operation + formatDetails(details));
    }

    public static void responseFailure(@NonNull String operation,
                                       @Nullable String details,
                                       @Nullable Throwable throwable) {
        if (!ENABLED) {
            return;
        }
        AppLogger.e(TAG, "[RESPONSE:FAIL] " + operation + formatDetails(details), throwable);
    }

    @NonNull
    public static String maskPhone(@Nullable String phone) {
        return AppLogger.maskPhone(phone);
    }

    @NonNull
    public static String maskUid(@Nullable String uid) {
        if (TextUtils.isEmpty(uid)) {
            return "";
        }
        if (uid.length() <= 6) {
            return "***";
        }
        return uid.substring(0, 3) + "***" + uid.substring(uid.length() - 3);
    }

    @NonNull
    public static String maskDocId(@Nullable String docId) {
        if (TextUtils.isEmpty(docId)) {
            return "";
        }
        String trimmed = docId.trim();
        if (trimmed.startsWith("+") || trimmed.matches(".*\\d{7,}.*")) {
            return maskPhone(trimmed);
        }
        if (trimmed.length() <= 6) {
            return trimmed;
        }
        return trimmed.substring(0, 3) + "..." + trimmed.substring(trimmed.length() - 2);
    }

    @NonNull
    private static String formatDetails(@Nullable String details) {
        if (TextUtils.isEmpty(details)) {
            return "";
        }
        return " | " + details.trim();
    }
}
