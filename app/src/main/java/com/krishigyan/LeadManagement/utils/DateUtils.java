package com.krishigyan.LeadManagement.utils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public final class DateUtils {

    private static final String DEFAULT_PATTERN = "dd MMM yyyy hh:mm a";
    private static final String ISO_DATE_PATTERN = "yyyy-MM-dd";
    private static final String DISPLAY_DATE_PATTERN = "dd MMM yyyy";
    private static final String TIME_PATTERN = "hh:mm a";

    private DateUtils() {
        // Utility class.
    }

    public static String formatTimestamp(long millis) {
        return new SimpleDateFormat(DEFAULT_PATTERN, Locale.getDefault())
                .format(new Date(millis));
    }

    public static String formatTime(long millis) {
        return new SimpleDateFormat(TIME_PATTERN, Locale.getDefault())
                .format(new Date(millis));
    }

    @NonNull
    public static String todayIsoDate() {
        return new SimpleDateFormat(ISO_DATE_PATTERN, Locale.US).format(new Date());
    }

    public static long todayStartMillis() {
        return startOfDay(System.currentTimeMillis());
    }

    public static long todayEndMillis() {
        return endOfDay(System.currentTimeMillis());
    }

    public static long startOfDay(long millis) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(millis);
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTimeInMillis();
    }

    public static long endOfDay(long millis) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(startOfDay(millis));
        calendar.add(Calendar.DAY_OF_MONTH, 1);
        calendar.add(Calendar.MILLISECOND, -1);
        return calendar.getTimeInMillis();
    }

    public static long monthStartMillis() {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(System.currentTimeMillis());
        calendar.set(Calendar.DAY_OF_MONTH, 1);
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTimeInMillis();
    }

    public static long monthEndMillis() {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(monthStartMillis());
        calendar.add(Calendar.MONTH, 1);
        calendar.add(Calendar.MILLISECOND, -1);
        return calendar.getTimeInMillis();
    }

    @NonNull
    public static String formatIsoDate(@Nullable String isoDate) {
        if (isoDate == null || isoDate.trim().isEmpty()) {
            return "";
        }
        try {
            Date parsed = new SimpleDateFormat(ISO_DATE_PATTERN, Locale.US).parse(isoDate);
            if (parsed == null) {
                return isoDate;
            }
            return new SimpleDateFormat(DISPLAY_DATE_PATTERN, Locale.getDefault()).format(parsed);
        } catch (ParseException exception) {
            return isoDate;
        }
    }

    @Nullable
    public static String toIsoDate(@Nullable Long millis) {
        if (millis == null) {
            return null;
        }
        return new SimpleDateFormat(ISO_DATE_PATTERN, Locale.US).format(new Date(millis));
    }

    @Nullable
    public static Long isoDateToMillis(@Nullable String isoDate) {
        if (isoDate == null || isoDate.trim().isEmpty()) {
            return null;
        }
        try {
            Date parsed = new SimpleDateFormat(ISO_DATE_PATTERN, Locale.US).parse(isoDate);
            return parsed != null ? parsed.getTime() : null;
        } catch (ParseException exception) {
            return null;
        }
    }
}
