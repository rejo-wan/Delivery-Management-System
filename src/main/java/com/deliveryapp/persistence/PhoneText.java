package com.deliveryapp.persistence;

import java.util.regex.Pattern;

/**
 * Keeps phone and NID numbers textual in the CSV files. Spreadsheet programs read a bare 01711196925 as a
 * number and drop the zero (and round 17-digit NIDs), so digit values are written as {@code ="01711196925"},
 * which they show as text. Reading accepts both forms.
 */
public final class PhoneText {
    private PhoneText() {
    }

    private static final Pattern WRAPPED = Pattern.compile("=\"(\\+?[0-9]*)\"");
    private static final Pattern DIGITS = Pattern.compile("\\+?[0-9]+");
    /** A Bangladesh mobile number that has lost its leading zero: exactly 10 digits, 13x to 19x. */
    private static final Pattern LOST_ZERO = Pattern.compile("1[3-9][0-9]{8}");

    public static String protect(String value) {
        return DIGITS.matcher(value).matches() ? "=\"" + value + "\"" : value;
    }

    public static String unwrap(String stored) {
        var m = WRAPPED.matcher(stored);
        return m.matches() ? m.group(1) : stored;
    }

    /** Restores a lost leading zero; every other value is returned unchanged. */
    public static String repairMobile(String value) {
        return LOST_ZERO.matcher(value).matches() ? "0" + value : value;
    }

    /** True when the stored text should be rewritten in the current form. */
    static boolean isOutdated(String stored) {
        String plain = unwrap(stored);
        return DIGITS.matcher(plain).matches() && stored.equals(plain)
                || !repairMobile(plain).equals(plain);
    }
}
