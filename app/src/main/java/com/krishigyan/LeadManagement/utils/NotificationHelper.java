package com.krishigyan.LeadManagement.utils;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;

import com.krishigyan.LeadManagement.MainActivity;
import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.ui.leads.LeadListPageFragment;

public final class NotificationHelper {

    public static final String CHANNEL_ID_FOLLOWUP_REMINDERS = "followup_reminders";
    public static final int FOLLOWUP_REMINDER_NOTIFICATION_ID = 1101;

    public static final String EXTRA_OPEN_LEADS_FROM_REMINDER = "extra_open_leads_from_reminder";
    public static final String EXTRA_LEADS_INITIAL_TAB = "extra_leads_initial_tab";

    private NotificationHelper() {
        // Utility class.
    }

    public static void ensureReminderChannel(@NonNull Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }

        NotificationManager notificationManager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (notificationManager == null) {
            return;
        }

        NotificationChannel existingChannel =
                notificationManager.getNotificationChannel(CHANNEL_ID_FOLLOWUP_REMINDERS);
        if (existingChannel != null) {
            return;
        }

        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID_FOLLOWUP_REMINDERS,
                context.getString(R.string.followup_reminder_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
        );
        channel.setDescription(context.getString(R.string.followup_reminder_channel_description));
        notificationManager.createNotificationChannel(channel);
    }

    @NonNull
    public static NotificationCompat.Builder buildFollowUpReminderNotification(
            @NonNull Context context,
            int dueTodayCount,
            int overdueCount
    ) {
        int preferredTab = dueTodayCount > 0
                ? LeadListPageFragment.TAB_DUE_TODAY
                : LeadListPageFragment.TAB_OVERDUE;

        Intent openIntent = new Intent(context, MainActivity.class);
        openIntent.putExtra(EXTRA_OPEN_LEADS_FROM_REMINDER, true);
        openIntent.putExtra(EXTRA_LEADS_INITIAL_TAB, preferredTab);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                1201,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        return new NotificationCompat.Builder(context, CHANNEL_ID_FOLLOWUP_REMINDERS)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle(context.getString(R.string.followup_reminder_title))
                .setContentText(
                        context.getString(
                                R.string.followup_reminder_body_format,
                                dueTodayCount,
                                overdueCount
                        )
                )
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT);
    }
}
