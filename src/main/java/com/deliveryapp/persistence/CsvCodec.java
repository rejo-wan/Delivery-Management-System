package com.deliveryapp.persistence;

import java.util.ArrayList;
import java.util.List;

/**
 * Minimal RFC 4180 CSV reader/writer used by {@link DataStore}. Fields containing a comma, a double
 * quote, a line break or leading/trailing spaces are wrapped in double quotes (quotes doubled).
 * The reader accepts LF, CRLF and CR record separators, a UTF-8 byte-order mark and quoted line breaks,
 * and ignores completely blank lines.
 */
public final class CsvCodec {
    /** Written at the start of each file so Excel opens non-ASCII (e.g. Bangla) names correctly. */
    public static final char BOM = '﻿';

    private CsvCodec() {
    }

    /** One field, quoted only when necessary. */
    public static String quote(String value) {
        if (value == null) {
            return "";
        }
        boolean needs = value.isEmpty() ? false
                : value.indexOf(',') >= 0 || value.indexOf('"') >= 0 || value.indexOf('\n') >= 0
                || value.indexOf('\r') >= 0 || value.charAt(0) == ' ' || value.charAt(value.length() - 1) == ' ';
        if (!needs) {
            return value;
        }
        return '"' + value.replace("\"", "\"\"") + '"';
    }

    /** One record (without line terminator). */
    public static String row(List<String> fields) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(quote(fields.get(i)));
        }
        return sb.toString();
    }

    /** False when a quoted field is never closed, i.e. the rest of the file would be swallowed. */
    public static boolean hasBalancedQuotes(String text) {
        boolean inQuotes = false;
        boolean fieldEmpty = true;
        int start = !text.isEmpty() && text.charAt(0) == BOM ? 1 : 0;
        for (int i = start; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        i++;
                    } else {
                        inQuotes = false;
                    }
                }
                fieldEmpty = false;
            } else if (c == '"' && fieldEmpty) {
                inQuotes = true;
            } else {
                fieldEmpty = c == ',' || c == '\n' || c == '\r';
            }
        }
        return !inQuotes;
    }

    /** Parses the whole text into records; blank lines produce no record. */
    public static List<List<String>> parse(String text) {
        List<List<String>> rows = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return rows;
        }
        int i = 0;
        int n = text.length();
        if (text.charAt(0) == BOM) {
            i = 1;
        }
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        boolean fieldStarted = false; // distinguishes a blank line from a line holding one empty field ("")
        while (i < n) {
            char c = text.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < n && text.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    field.append(c);
                }
            } else if (c == '"' && field.length() == 0) {
                inQuotes = true;
                fieldStarted = true;
            } else if (c == ',') {
                row.add(field.toString());
                field.setLength(0);
                fieldStarted = true;
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < n && text.charAt(i + 1) == '\n') {
                    i++;
                }
                endRecord(rows, row, field, fieldStarted);
                row = new ArrayList<>();
                fieldStarted = false;
            } else {
                field.append(c);
                fieldStarted = true;
            }
            i++;
        }
        endRecord(rows, row, field, fieldStarted);
        return rows;
    }

    private static void endRecord(List<List<String>> rows, List<String> row, StringBuilder field, boolean started) {
        if (!started && row.isEmpty() && field.length() == 0) {
            return; // blank line
        }
        row.add(field.toString());
        field.setLength(0);
        rows.add(row);
    }
}
