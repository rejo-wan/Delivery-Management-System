package com.deliveryapp.util;

import java.nio.charset.StandardCharsets;
import java.util.Comparator;

/**
 * Small string helpers that reproduce the C++/Qt string semantics the source relies on.
 */
public final class Text {
    private Text() {
    }

    /**
     * Order of std::string comparison (unsigned byte order of the UTF-8 text). UTF-8 byte order is
     * identical to Unicode code point order, so code points are compared directly.
     */
    public static final Comparator<String> STD_STRING_ORDER = Text::compareStdString;

    public static int compareStdString(String a, String b) {
        int i = 0;
        int j = 0;
        while (i < a.length() && j < b.length()) {
            int ca = a.codePointAt(i);
            int cb = b.codePointAt(j);
            if (ca != cb) {
                return ca < cb ? -1 : 1;
            }
            i += Character.charCount(ca);
            j += Character.charCount(cb);
        }
        if (i < a.length()) {
            return 1;
        }
        if (j < b.length()) {
            return -1;
        }
        return 0;
    }

    /** {@code std::string::size()} for UTF-8 text: the number of bytes, not characters. */
    public static int stdSize(String s) {
        return s.getBytes(StandardCharsets.UTF_8).length;
    }

    /** QChar::isSpace(): ASCII 9-13, U+0085 and the Unicode separator categories (Zs, Zl, Zp). */
    private static boolean qtIsSpace(int cp) {
        if ((cp >= 9 && cp <= 13) || cp == 0x85) {
            return true;
        }
        int t = Character.getType(cp);
        return t == Character.SPACE_SEPARATOR || t == Character.LINE_SEPARATOR
                || t == Character.PARAGRAPH_SEPARATOR;
    }

    /** QString::trimmed(). */
    public static String trimmed(String s) {
        int start = 0;
        int end = s.length();
        while (start < end && qtIsSpace(s.codePointAt(start))) {
            start += Character.charCount(s.codePointAt(start));
        }
        while (end > start && qtIsSpace(s.codePointBefore(end))) {
            end -= Character.charCount(s.codePointBefore(end));
        }
        return s.substring(start, end);
    }
}
