package com.deliveryapp.persistence;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Field-level encoding of delivery_data.txt: pipe separators and the (lossy) escaping from
 * backend.cpp. Quirks preserved on purpose: '|' is replaced by '/', CR/LF by a space, and
 * unescape is the identity function.
 */
public final class DataCodec {
    private DataCodec() {
    }

    /** DeliveryBackend::escapeField. */
    public static String escapeField(String value) {
        StringBuilder sb = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '|') {
                sb.append('/');
            } else if (c == '\n' || c == '\r') {
                sb.append(' ');
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /** DeliveryBackend::unescapeField is the identity function in the source. */
    public static String unescapeField(String value) {
        return value;
    }

    /**
     * DeliveryBackend::splitLine. std::getline never yields a final empty token after a trailing
     * '|', and the source compensates by appending one empty token, so the net result is the same as
     * a split that keeps trailing empty strings. An empty line yields no tokens.
     */
    public static List<String> splitLine(String line) {
        if (line.isEmpty()) {
            return new ArrayList<>();
        }
        List<String> tokens = new ArrayList<>(Arrays.asList(line.split("\\|", -1)));
        tokens.replaceAll(DataCodec::unescapeField);
        return tokens;
    }

    public static boolean isValidRole(String r) {
        return r.equals("admin") || r.equals("customer") || r.equals("deliveryman");
    }

    /**
     * Splits file text into lines the way {@code std::getline(file, line, '\n')} followed by the
     * source's "strip one trailing CR" does.
     */
    public static List<String> readLines(String text) {
        List<String> lines = new ArrayList<>();
        if (text.isEmpty()) {
            return lines;
        }
        String[] parts = text.split("\n", -1);
        int count = parts.length;
        if (parts[count - 1].isEmpty()) {
            count--; // getline does not yield a final empty line after the last '\n'
        }
        for (int i = 0; i < count; i++) {
            String line = parts[i];
            if (!line.isEmpty() && line.charAt(line.length() - 1) == '\r') {
                line = line.substring(0, line.length() - 1);
            }
            lines.add(line);
        }
        return lines;
    }
}
