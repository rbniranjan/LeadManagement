package com.krishigyan.LeadManagement.utils;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.krishigyan.LeadManagement.data.local.dao.LeadDao;
import com.krishigyan.LeadManagement.data.local.db.AppDatabase;

public class FollowUpReminderWorker extends Worker {

    private static final String TAG = "FollowUpReminder";

    public FollowUpReminderWorker(
            @NonNull Context context,
            @NonNull WorkerParameters workerParams
    ) {
        super(context, workerParams);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context context = getApplicationContext();
        if (!FollowUpReminderScheduler.isReminderEnabled(context)) {
            AppLogger.d(TAG, "Reminder worker skipped: reminders are disabled.");
            return Result.success();
        }

        try {
            AppDatabase appDatabase = AppDatabase.getInstance(context);
            LeadDao leadDao = appDatabase.leadDao();

            long startOfDay = DateUtils.todayStartMillis();
            long endOfDay = DateUtils.todayEndMillis();
            int dueTodayCount = leadDao.countDueToday(startOfDay, endOfDay);
            int overdueCount = leadDao.countOverdue(startOfDay);

            AppLogger.d(
                    TAG,
                    "Reminder worker counts dueToday="
                            + dueTodayCount
                            + " overdue="
                            + overdueCount
                            + " startOfDay="
                            + startOfDay
            );

            if (dueTodayCount <= 0 && overdueCount <= 0) {
                return Result.success();
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    && ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED) {
                AppLogger.d(TAG, "Reminder worker skipped: notification permission denied.");
                return Result.success();
            }

            NotificationHelper.ensureReminderChannel(context);
            NotificationManagerCompat.from(context).notify(
                    NotificationHelper.FOLLOWUP_REMINDER_NOTIFICATION_ID,
                    NotificationHelper
                            .buildFollowUpReminderNotification(context, dueTodayCount, overdueCount)
                            .build()
            );
            return Result.success();
        } catch (Throwable throwable) {
            AppLogger.e(TAG, "Reminder worker failed", throwable);
            return Result.retry();
        }
    }
}
