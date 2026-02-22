package com.krishigyan.LeadManagement.utils;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.Calendar;
import java.util.concurrent.TimeUnit;

public final class FollowUpReminderScheduler {

    private static final String TAG = "FollowUpReminder";
    private static final String PREFS_NAME = "dwps_notifications";
    private static final String KEY_DAILY_REMINDER_ENABLED = "daily_followup_reminder_enabled";
    private static final String KEY_NOTIFICATION_PERMISSION_REQUESTED = "post_notification_requested";

    private static final String UNIQUE_INITIAL_WORK = "followup_reminder_initial";
    private static final String UNIQUE_PERIODIC_WORK = "followup_reminder_periodic";

    private static final int REMINDER_HOUR_OF_DAY = 9;

    private FollowUpReminderScheduler() {
        // Utility class.
    }

    public static boolean isEligibleRole(@Nullable String role) {
        return UserRoles.ADMIN.equals(role) || UserRoles.SCHOOL_STAFF.equals(role);
    }

    public static boolean isReminderEnabled(@NonNull Context context, @Nullable String role) {
        SharedPreferences preferences = getPreferences(context);
        if (preferences.contains(KEY_DAILY_REMINDER_ENABLED)) {
            return preferences.getBoolean(KEY_DAILY_REMINDER_ENABLED, false);
        }
        return isEligibleRole(role);
    }

    public static boolean isReminderEnabled(@NonNull Context context) {
        return getPreferences(context).getBoolean(KEY_DAILY_REMINDER_ENABLED, true);
    }

    public static void setReminderEnabled(@NonNull Context context, boolean enabled) {
        getPreferences(context).edit()
                .putBoolean(KEY_DAILY_REMINDER_ENABLED, enabled)
                .apply();
    }

    public static boolean hasRequestedNotificationPermission(@NonNull Context context) {
        return getPreferences(context).getBoolean(KEY_NOTIFICATION_PERMISSION_REQUESTED, false);
    }

    public static void markNotificationPermissionRequested(@NonNull Context context) {
        getPreferences(context).edit()
                .putBoolean(KEY_NOTIFICATION_PERMISSION_REQUESTED, true)
                .apply();
    }

    public static void scheduleDailyReminder(@NonNull Context context) {
        NotificationHelper.ensureReminderChannel(context);
        long now = System.currentTimeMillis();
        long initialDelay = calculateDelayToNextReminder(now);
        long periodicInitialDelay = initialDelay + TimeUnit.DAYS.toMillis(1);

        AppLogger.d(
                TAG,
                "Scheduling follow-up reminder initialDelayMs="
                        + initialDelay
                        + " periodicInitialDelayMs="
                        + periodicInitialDelay
        );

        WorkManager workManager = WorkManager.getInstance(context.getApplicationContext());

        OneTimeWorkRequest oneTimeWork = new OneTimeWorkRequest.Builder(FollowUpReminderWorker.class)
                .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
                .addTag(UNIQUE_INITIAL_WORK)
                .build();

        PeriodicWorkRequest periodicWork = new PeriodicWorkRequest.Builder(
                FollowUpReminderWorker.class,
                24,
                TimeUnit.HOURS,
                1,
                TimeUnit.HOURS
        )
                .setInitialDelay(periodicInitialDelay, TimeUnit.MILLISECONDS)
                .addTag(UNIQUE_PERIODIC_WORK)
                .build();

        workManager.enqueueUniqueWork(
                UNIQUE_INITIAL_WORK,
                ExistingWorkPolicy.REPLACE,
                oneTimeWork
        );
        workManager.enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_WORK,
                ExistingPeriodicWorkPolicy.REPLACE,
                periodicWork
        );
    }

    public static void cancelScheduledReminder(@NonNull Context context) {
        AppLogger.d(TAG, "Cancelling follow-up reminder work");
        WorkManager workManager = WorkManager.getInstance(context.getApplicationContext());
        workManager.cancelUniqueWork(UNIQUE_INITIAL_WORK);
        workManager.cancelUniqueWork(UNIQUE_PERIODIC_WORK);
    }

    private static long calculateDelayToNextReminder(long nowMillis) {
        Calendar now = Calendar.getInstance();
        now.setTimeInMillis(nowMillis);

        Calendar nextRun = Calendar.getInstance();
        nextRun.setTimeInMillis(nowMillis);
        nextRun.set(Calendar.HOUR_OF_DAY, REMINDER_HOUR_OF_DAY);
        nextRun.set(Calendar.MINUTE, 0);
        nextRun.set(Calendar.SECOND, 0);
        nextRun.set(Calendar.MILLISECOND, 0);

        if (nextRun.getTimeInMillis() <= now.getTimeInMillis()) {
            nextRun.add(Calendar.DAY_OF_MONTH, 1);
        }
        return Math.max(0L, nextRun.getTimeInMillis() - nowMillis);
    }

    @NonNull
    private static SharedPreferences getPreferences(@NonNull Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }
}
