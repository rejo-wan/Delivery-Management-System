package com.deliveryapp.validation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Bangladesh-oriented input rules, shared by the screens (inline messages) and the backend (final check),
 * so both always agree. Every method returns an empty Optional when the value is valid, otherwise a message
 * that names the field. These rules apply to NEW input only; stored records are never rejected by them.
 */
public final class Validators {
    private Validators() {
    }

    /** National ID lengths accepted for delivery men. */
    public static final Set<Integer> NID_LENGTHS = Set.of(10, 13, 17);
    public static final double MAX_RATE = 100000;
    public static final double MAX_WEIGHT_LIMIT = 10000;

    private static final Pattern NAME_CHARS =
            Pattern.compile("[\\p{IsLatin}\\p{IsBengali}\\p{M}\\u200C\\u200D .'\\u2019-]+");
    private static final Pattern USER_ID = Pattern.compile("[A-Za-z0-9]{1,30}");
    private static final Pattern MOBILE = Pattern.compile("01[3-9][0-9]{8}");
    private static final Pattern EMAIL = Pattern.compile(
            "(?=.{3,254}$)[A-Za-z0-9_](?:[A-Za-z0-9_%+-]|\\.(?=[A-Za-z0-9_%+-]))*"
                    + "@(?:[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?\\.)+[A-Za-z]{2,24}");
    private static final Pattern ADDRESS_CHARS = Pattern.compile(
            "[\\p{IsLatin}\\p{IsBengali}\\p{M}0-9\\u200C\\u200D\\s,.\\-\\u2013/#()'\\u2019\":;&+\\u0964]+");
    private static final Pattern TRANSACTION = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_-]{0,39}");
    private static final Pattern DECIMAL = Pattern.compile("[+-]?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)");

    private static String clean(String s) {
        return s == null ? "" : s.strip();
    }

    private static Optional<String> error(String message) {
        return Optional.of(message);
    }

    public static Optional<String> name(String field, String value) {
        String v = clean(value);
        if (v.isEmpty()) {
            return error(field + " is required.");
        }
        long letters = v.codePoints().filter(Character::isLetter).count();
        // Character.isLetter is false for Bangla digits and signs such as the taka sign
        boolean foreignSymbol = v.codePoints().anyMatch(c -> Character.isDigit(c)
                || Character.getType(c) == Character.CURRENCY_SYMBOL
                || Character.getType(c) == Character.OTHER_NUMBER
                || Character.getType(c) == Character.OTHER_SYMBOL);
        if (letters < 2 || foreignSymbol || !NAME_CHARS.matcher(v).matches()
                || !Character.isLetter(v.codePointAt(0))
                || v.matches(".*[.'\\u2019-]{2,}.*")) {
            return error(field + " must be a real name using Bangla or English letters "
                    + "(spaces, dots, hyphens and apostrophes are allowed).");
        }
        if (v.length() > 60) {
            return error(field + " must be 60 characters or fewer.");
        }
        return Optional.empty();
    }

    public static Optional<String> userId(String value) {
        String v = clean(value);
        if (v.isEmpty()) {
            return error("User ID is required.");
        }
        if (!USER_ID.matcher(v).matches()) {
            return error("User ID may contain only English letters and numbers (no spaces or symbols, max 30).");
        }
        return Optional.empty();
    }

    /** Turns +8801XXXXXXXXX into 01XXXXXXXXX; any other text is returned stripped and otherwise unchanged. */
    public static String normalizeMobile(String value) {
        String v = clean(value);
        if (v.startsWith("+880") && MOBILE.matcher(v.substring(3)).matches()) {
            return v.substring(3);
        }
        return v;
    }

    public static Optional<String> mobile(String field, String value) {
        String v = normalizeMobile(value);
        if (v.isEmpty()) {
            return error(field + " is required.");
        }
        if (!MOBILE.matcher(v).matches()) {
            return error(field + " must be an 11-digit Bangladesh number starting 013 to 019 "
                    + "(example: 01711196925).");
        }
        return Optional.empty();
    }

    public static Optional<String> email(String value) {
        String v = clean(value);
        if (v.isEmpty()) {
            return error("Email is required.");
        }
        if (!EMAIL.matcher(v).matches()) {
            return error("Enter a valid email address (example: name@gmail.com).");
        }
        return Optional.empty();
    }

    public static Optional<String> address(String field, String value) {
        String v = clean(value);
        if (v.isEmpty()) {
            return error(field + " is required.");
        }
        if (v.length() > 200) {
            return error(field + " must be 200 characters or fewer.");
        }
        int first = v.codePointAt(0);
        long letters = v.codePoints()
                .filter(c -> Character.isLetter(c) || Character.getType(c) == Character.NON_SPACING_MARK
                        || Character.getType(c) == Character.COMBINING_SPACING_MARK)
                .count();
        long distinctLetters = v.codePoints().filter(Character::isLetter).map(Character::toLowerCase)
                .distinct().count();
        if (v.length() < 4 || letters < 3 || distinctLetters < 2
                || !ADDRESS_CHARS.matcher(v).matches()
                || !(Character.isLetterOrDigit(first) || first == '#')
                || v.matches("(?s).*([\\p{L}])\\1{4,}.*")
                || v.matches("(?s).*[,.\\-/#()':;&+\"]{4,}.*")) {
            return error(field + " must be a real address, for example: House 12, Road 5, Dhaka.");
        }
        return Optional.empty();
    }

    public static Optional<String> nid(String value) {
        String v = clean(value);
        if (v.isEmpty()) {
            return error("NID number is required for deliveryman signup.");
        }
        if (!v.matches("[0-9]+") || !NID_LENGTHS.contains(v.length())) {
            return error("NID must be digits only and exactly 10, 13 or 17 digits long.");
        }
        return Optional.empty();
    }

    public static Optional<String> transactionId(String value) {
        String v = clean(value);
        if (v.isEmpty()) {
            return error("Transaction ID is required for online payment.");
        }
        if (!TRANSACTION.matcher(v).matches()) {
            return error("Transaction ID may contain only letters, numbers, - and _ (max 40).");
        }
        return Optional.empty();
    }

    /** Strict decimal text with at most two decimal places; empty when it is not such a number. */
    public static Optional<Double> parseDecimal(String text) {
        String v = clean(text);
        if (v.length() > 12 || !DECIMAL.matcher(v).matches()) {
            return Optional.empty();
        }
        BigDecimal d = new BigDecimal(v);
        if (d.stripTrailingZeros().scale() > 2) {
            return Optional.empty();
        }
        return Optional.of(d.doubleValue());
    }

    /** "30", "30.5", "162.25" */
    public static String plain(double v) {
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    public static String overWeightMessage(double maxKg) {
        return "Maximum allowed parcel weight is " + plain(maxKg) + " KG. Please reduce the parcel weight.";
    }

    public static Optional<String> weight(double kg, double maxKg) {
        if (!Double.isFinite(kg) || kg <= 0) {
            return error("Weight must be greater than 0 KG.");
        }
        if (kg > maxKg) {
            return error(overWeightMessage(maxKg));
        }
        return Optional.empty();
    }

    public static Optional<String> weightText(String text, double maxKg) {
        if (clean(text).isEmpty()) {
            return error("Parcel weight is required.");
        }
        Optional<Double> v = parseDecimal(text);
        if (v.isEmpty()) {
            return error("Enter the weight as a number with up to 2 decimals, for example 2.5.");
        }
        return weight(v.get(), maxKg);
    }

    /** An admin setting (rate or maximum weight): a number above 0 and not above {@code upper}. */
    public static Optional<String> setting(String field, String text, double upper) {
        if (clean(text).isEmpty()) {
            return error(field + " is required.");
        }
        Optional<Double> v = parseDecimal(text);
        if (v.isEmpty()) {
            return error(field + " must be a number with up to 2 decimals.");
        }
        if (v.get() <= 0 || v.get() > upper) {
            return error(field + " must be greater than 0 and at most " + plain(upper) + ".");
        }
        return Optional.empty();
    }
}
