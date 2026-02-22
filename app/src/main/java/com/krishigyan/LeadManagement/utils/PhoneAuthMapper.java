package com.krishigyan.LeadManagement.utils;

import android.text.TextUtils;

import androidx.annotation.Nullable;

public final class PhoneAuthMapper {

    private static final String INTERNAL_EMAIL_DOMAIN = "@dwps.local";

    private PhoneAuthMapper() {
        // Utility class.
    }

    @Nullable
    public static String normalizePhone(@Nullable String rawPhone) {
        String normalized = PhoneUtils.normalizeToE164(rawPhone);
        if (TextUtils.isEmpty(normalized)) {
            return null;
        }
        String digits = normalized.replaceAll("[^0-9]", "");
        if (TextUtils.isEmpty(digits)) {
            return null;
        }
        return "+" + digits;
    }

    @Nullable
    public static String buildInternalEmail(@Nullable String rawPhone) {
        String normalized = normalizePhone(rawPhone);
        if (TextUtils.isEmpty(normalized)) {
            return null;
        }
        String digits = normalized.replaceAll("[^0-9]", "");
        if (TextUtils.isEmpty(digits)) {
            return null;
        }
        return "u_" + digits + INTERNAL_EMAIL_DOMAIN;
    }
}
