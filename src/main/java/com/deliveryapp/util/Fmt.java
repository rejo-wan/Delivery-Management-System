package com.deliveryapp.util;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Number formatting and parsing that mirrors the three C++/Qt routes used by the source:
 * <ul>
 *   <li>{@code QString::number(x,'f',n)} / {@code QString::arg(x,0,'f',n)} - {@link #qtFixed}</li>
 *   <li>{@code std::fixed << std::setprecision(n)} - {@link #stdFixed}</li>
 *   <li>default {@code ostream << double} (precision 6, %g style) - {@link #general6}</li>
 *   <li>{@code std::stod} - {@link #stod}</li>
 * </ul>
 * Java's own {@code String.format} is deliberately not used because it rounds the shortest decimal
 * representation rather than the exact binary value.
 */
public final class Fmt {
    private Fmt() {
    }

    private static String fixed(double v, int decimals, RoundingMode mode) {
        if (Double.isNaN(v)) {
            return "nan";
        }
        if (Double.isInfinite(v)) {
            return v < 0 ? "-inf" : "inf";
        }
        boolean negative = v < 0 || (v == 0 && 1.0 / v < 0);
        BigDecimal bd = new BigDecimal(Math.abs(v)).setScale(decimals, mode);
        return (negative ? "-" : "") + bd.toPlainString();
    }

    /**
     * Qt 'f' formatting. ASSUMPTION (not observable from the source): Qt's double-conversion
     * based routine rounds exact binary ties half-up.
     */
    public static String qtFixed(double v, int decimals) {
        return fixed(v, decimals, RoundingMode.HALF_UP);
    }

    /** iostream std::fixed (printf-style): exact binary ties round half-even. */
    public static String stdFixed(double v, int decimals) {
        return fixed(v, decimals, RoundingMode.HALF_EVEN);
    }

    /** Default ostream formatting of a double: %g with precision 6. */
    public static String general6(double v) {
        if (Double.isNaN(v)) {
            return "nan";
        }
        if (Double.isInfinite(v)) {
            return v < 0 ? "-inf" : "inf";
        }
        boolean negative = v < 0 || (v == 0 && 1.0 / v < 0);
        String sign = negative ? "-" : "";
        if (v == 0) {
            return sign + "0";
        }
        BigDecimal bd = new BigDecimal(Math.abs(v)).round(new MathContext(6, RoundingMode.HALF_EVEN));
        int exp = bd.precision() - bd.scale() - 1;
        if (exp < -4 || exp >= 6) {
            String digits = bd.unscaledValue().toString().replaceAll("0+$", "");
            if (digits.isEmpty()) {
                digits = "0";
            }
            String mantissa = digits.substring(0, 1) + (digits.length() > 1 ? "." + digits.substring(1) : "");
            int abs = Math.abs(exp);
            return sign + mantissa + "e" + (exp < 0 ? "-" : "+") + (abs < 10 ? "0" : "") + abs;
        }
        return sign + bd.stripTrailingZeros().toPlainString();
    }

    private static final Pattern STOD = Pattern.compile(
            "^[ \\t\\n\\u000B\\f\\r]*([+-]?(?:(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][+-]?\\d+)?"
                    + "|[iI][nN][fF](?:[iI][nN][iI][tT][yY])?|[nN][aA][nN]))");

    /**
     * std::stod: parses the longest numeric prefix. Throws {@link IllegalArgumentException} when no
     * conversion is possible (std::invalid_argument) and {@link ArithmeticException} on overflow
     * (std::out_of_range). KNOWN LIMITATION: hexadecimal floating-point input such as "0x10" is
     * parsed as "0" here, whereas std::stod would read 16; the data file never contains such text.
     */
    public static double stod(String s) {
        Matcher m = STOD.matcher(s);
        if (!m.find()) {
            throw new IllegalArgumentException("stod: no conversion");
        }
        String token = m.group(1);
        String lower = token.toLowerCase();
        boolean neg = lower.startsWith("-");
        String body = lower.replaceFirst("^[+-]", "");
        if (body.startsWith("inf")) {
            return neg ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;
        }
        if (body.startsWith("nan")) {
            return Double.NaN;
        }
        double d = Double.parseDouble(token);
        if (Double.isInfinite(d)) {
            throw new ArithmeticException("stod: out of range");
        }
        return d;
    }
}
