package com.krishigyan.LeadManagement.utils;

import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public final class PhoneEmailMapper {

    public static final String DEFAULT_CC = "91";
    private static final String EMAIL_DOMAIN = "@dwps.local";

    private PhoneEmailMapper() {
        // Utility class.
    }

    @Nullable
    public static EmailVariants buildEmailVariants(@Nullable String rawPhone) {
        String cleaned = clean(rawPhone);
        if (TextUtils.isEmpty(cleaned)) {
            return null;
        }

        String digitsOnly = cleaned.startsWith("+")
                ? digitsOnly(cleaned.substring(1))
                : digitsOnly(cleaned);
        if (TextUtils.isEmpty(digitsOnly)) {
            return null;
        }

        if (!cleaned.startsWith("+") && digitsOnly.length() != 10) {
            return null;
        }
        if (cleaned.startsWith("+") && digitsOnly.length() < 10) {
            return null;
        }

        String lastTenDigits = digitsOnly.length() >= 10
                ? digitsOnly.substring(digitsOnly.length() - 10)
                : digitsOnly;
        String legacy10Email = buildEmailFromDigits(lastTenDigits);
        if (TextUtils.isEmpty(legacy10Email)) {
            return null;
        }

        String canonicalDigitsKey;
        if (cleaned.startsWith("+")) {
            canonicalDigitsKey = digitsOnly;
        } else {
            canonicalDigitsKey = DEFAULT_CC + lastTenDigits;
        }

        String canonicalEmail = buildEmailFromDigits(canonicalDigitsKey);
        if (TextUtils.isEmpty(canonicalEmail)) {
            return null;
        }

        String primaryEmail = legacy10Email;
        String fallbackEmail = null;
        if (!TextUtils.equals(legacy10Email, canonicalEmail)) {
            fallbackEmail = canonicalEmail;
        }

        String normalizedPhone = cleaned.startsWith("+")
                ? "+" + digitsOnly
                : "+" + DEFAULT_CC + lastTenDigits;
        return new EmailVariants(primaryEmail, fallbackEmail, normalizedPhone);
    }

    @NonNull
    private static String clean(@Nullable String rawPhone) {
        if (rawPhone == null) {
            return "";
        }
        return rawPhone
                .trim()
                .replace(" ", "")
                .replace("-", "");
    }

    @NonNull
    private static String digitsOnly(@Nullable String value) {
        if (value == null) {
            return "";
        }
        return value.replaceAll("[^0-9]", "");
    }

    @Nullable
    private static String buildEmailFromDigits(@Nullable String digits) {
        if (TextUtils.isEmpty(digits)) {
            return null;
        }
        return "u_" + digits + EMAIL_DOMAIN;
    }

    public static final class EmailVariants {
        @NonNull
        private final String primaryEmail;
        @Nullable
        private final String fallbackEmail;
        @NonNull
        private final String normalizedPhone;

        EmailVariants(@NonNull String primaryEmail,
                      @Nullable String fallbackEmail,
                      @NonNull String normalizedPhone) {
            this.primaryEmail = primaryEmail;
            this.fallbackEmail = fallbackEmail;
            this.normalizedPhone = normalizedPhone;
        }

        @NonNull
        public String getPrimaryEmail() {
            return primaryEmail;
        }

        @Nullable
        public String getFallbackEmail() {
            return fallbackEmail;
        }

        @NonNull
        public String getNormalizedPhone() {
            return normalizedPhone;
        }
    }
}
