package com.krishigyan.LeadManagement.utils;

import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.regex.Pattern;

public final class PhoneUtils {

    private static final Pattern E164_PATTERN = Pattern.compile("^\\+[1-9][0-9]{9,14}$");
    private static final Pattern DIGITS_PATTERN = Pattern.compile("[0-9]+");
    private static final Pattern INDIA_MOBILE_PATTERN = Pattern.compile("^[6-9][0-9]{9}$");
    private static final String DEFAULT_COUNTRY_CODE = "+91";

    private PhoneUtils() {
        // Utility class.
    }

    @Nullable
    public static String normalizeIndianPhone(@Nullable String rawPhone) {
        if (TextUtils.isEmpty(rawPhone)) {
            return null;
        }

        String digitsOnly = rawPhone.replaceAll("[^0-9]", "");
        if (TextUtils.isEmpty(digitsOnly)) {
            return null;
        }

        if (digitsOnly.length() == 11 && digitsOnly.startsWith("0")) {
            digitsOnly = digitsOnly.substring(1);
        } else if (digitsOnly.length() == 12 && digitsOnly.startsWith("91")) {
            digitsOnly = digitsOnly.substring(2);
        }

        if (!INDIA_MOBILE_PATTERN.matcher(digitsOnly).matches()) {
            return null;
        }
        return digitsOnly;
    }

    @Nullable
    public static String toE164ForIndia(@Nullable String rawPhone) {
        String localIndian = normalizeIndianPhone(rawPhone);
        if (TextUtils.isEmpty(localIndian)) {
            return null;
        }
        return DEFAULT_COUNTRY_CODE + localIndian;
    }

    @Nullable
    public static String normalizeToE164(@Nullable String rawPhone) {
        String indiaE164 = toE164ForIndia(rawPhone);
        if (!TextUtils.isEmpty(indiaE164)) {
            return indiaE164;
        }
        return normalizeToE164(rawPhone, DEFAULT_COUNTRY_CODE, true);
    }

    @Nullable
    public static String normalizeToE164(@Nullable String rawPhone,
                                         @NonNull String defaultCountryCode) {
        return normalizeToE164(rawPhone, defaultCountryCode, false);
    }

    @Nullable
    private static String normalizeToE164(@Nullable String rawPhone,
                                          @NonNull String defaultCountryCode,
                                          boolean skipIndiaShortcut) {
        if (!skipIndiaShortcut) {
            String indiaE164 = toE164ForIndia(rawPhone);
            if (!TextUtils.isEmpty(indiaE164)) {
                return indiaE164;
            }
        }
        if (TextUtils.isEmpty(rawPhone)) {
            return null;
        }
        String trimmed = rawPhone.trim();
        String sanitized = trimmed
                .replace(" ", "")
                .replace("-", "")
                .replace("(", "")
                .replace(")", "");
        if (sanitized.startsWith("00")) {
            sanitized = "+" + sanitized.substring(2);
        }

        if (sanitized.startsWith("+")) {
            String digits = sanitized.substring(1);
            if (!DIGITS_PATTERN.matcher(digits).matches()) {
                return null;
            }
            return E164_PATTERN.matcher(sanitized).matches() ? sanitized : null;
        }

        if (!DIGITS_PATTERN.matcher(sanitized).matches()) {
            return null;
        }
        if (sanitized.length() == 10 && defaultCountryCode.startsWith("+")) {
            String normalized = defaultCountryCode + sanitized;
            return E164_PATTERN.matcher(normalized).matches() ? normalized : null;
        }
        if (sanitized.length() == 12 && sanitized.startsWith("91")) {
            String normalized = "+" + sanitized;
            return E164_PATTERN.matcher(normalized).matches() ? normalized : null;
        }
        if (sanitized.length() >= 11 && sanitized.length() <= 15) {
            String normalized = "+" + sanitized;
            return E164_PATTERN.matcher(normalized).matches() ? normalized : null;
        }
        return null;
    }
}
