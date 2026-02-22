package com.krishigyan.LeadManagement.utils;

import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public final class ValidationUtils {

    public static final int MAX_SHORT_TEXT = 50;
    public static final int MAX_PHONE_TEXT = 16;
    public static final int MAX_NOTES_TEXT = 250;
    public static final int MAX_SEARCH_QUERY = 50;

    private ValidationUtils() {
        // Utility class.
    }

    public static boolean exceedsMaxLength(@Nullable String value, int maxLength) {
        return value != null && value.trim().length() > maxLength;
    }

    @NonNull
    public static String sanitizeSearchQuery(@Nullable String query) {
        String safe = query == null ? "" : query.trim();
        if (safe.length() <= MAX_SEARCH_QUERY) {
            return safe;
        }
        return safe.substring(0, MAX_SEARCH_QUERY);
    }

    @Nullable
    public static String normalizePhoneE164(@Nullable String rawPhone) {
        return PhoneUtils.normalizeToE164(rawPhone);
    }

    @Nullable
    public static String normalizeIndianPhone(@Nullable String rawPhone) {
        return PhoneUtils.normalizeIndianPhone(rawPhone);
    }

    public static boolean isBlank(@Nullable String value) {
        return TextUtils.isEmpty(value == null ? null : value.trim());
    }
}
