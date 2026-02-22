package com.krishigyan.LeadManagement.utils;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.provider.Settings;

import androidx.annotation.NonNull;

public final class PermissionUxHelper {

    private static final String PREFS_NAME = "dwps_permission_ux";
    private static final String KEY_LOCATION_RATIONALE_SHOWN = "location_rationale_shown";
    private static final String KEY_NOTIFICATION_RATIONALE_SHOWN = "notification_rationale_shown";

    private PermissionUxHelper() {
        // Utility class.
    }

    public static boolean shouldShowLocationRationale(@NonNull Context context) {
        return !getPrefs(context).getBoolean(KEY_LOCATION_RATIONALE_SHOWN, false);
    }

    public static void markLocationRationaleShown(@NonNull Context context) {
        getPrefs(context).edit().putBoolean(KEY_LOCATION_RATIONALE_SHOWN, true).apply();
    }

    public static boolean shouldShowNotificationRationale(@NonNull Context context) {
        return !getPrefs(context).getBoolean(KEY_NOTIFICATION_RATIONALE_SHOWN, false);
    }

    public static void markNotificationRationaleShown(@NonNull Context context) {
        getPrefs(context).edit().putBoolean(KEY_NOTIFICATION_RATIONALE_SHOWN, true).apply();
    }

    public static void openAppSettings(@NonNull Context context) {
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        intent.setData(Uri.fromParts("package", context.getPackageName(), null));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(intent);
    }

    @NonNull
    private static SharedPreferences getPrefs(@NonNull Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }
}
