package com.krishigyan.LeadManagement.utils;

import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.krishigyan.LeadManagement.BuildConfig;

public final class AppLogger {

    private static final boolean ENABLED = BuildConfig.DEBUG;

    private AppLogger() {
        // Utility class.
    }

    public static void d(@NonNull String tag, @NonNull String message) {
        if (!ENABLED) {
            return;
        }
        Log.d(tag, message);
    }

    public static void w(@NonNull String tag, @NonNull String message, @Nullable Throwable throwable) {
        if (!ENABLED) {
            return;
        }
        Log.w(tag, message, throwable);
    }

    public static void e(@NonNull String tag, @NonNull String message, @Nullable Throwable throwable) {
        if (!ENABLED) {
            return;
        }
        Log.e(tag, message, throwable);
    }

    @NonNull
    public static String maskPhone(@Nullable String raw) {
        if (TextUtils.isEmpty(raw)) {
            return "";
        }
        String digits = raw.replaceAll("[^0-9]", "");
        if (digits.length() <= 4) {
            return "****";
        }
        String prefix = digits.substring(0, Math.min(2, digits.length()));
        String suffix = digits.substring(digits.length() - 2);
        return prefix + "****" + suffix;
    }
}
