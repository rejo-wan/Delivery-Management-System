package com.deliveryapp;

import static org.junit.jupiter.api.Assertions.*;

import com.deliveryapp.util.Fmt;
import com.deliveryapp.util.Text;
import org.junit.jupiter.api.Test;

class FormatTest {
    @Test
    void general6MatchesOstreamDefault() {
        assertEquals("50", Fmt.general6(50.0));
        assertEquals("0", Fmt.general6(0.0));
        assertEquals("2.5", Fmt.general6(2.5));
        assertEquals("125.5", Fmt.general6(125.5));
        assertEquals("10000", Fmt.general6(10000.0));
        assertEquals("100000", Fmt.general6(100000.0));
        assertEquals("999999", Fmt.general6(999999.0));
        assertEquals("1e+06", Fmt.general6(1000000.0));
        assertEquals("1.23457e+06", Fmt.general6(1234567.0));
        assertEquals("0.0001", Fmt.general6(0.0001));
        assertEquals("1e-05", Fmt.general6(0.00001));
        assertEquals("0.333333", Fmt.general6(1.0 / 3.0));
        assertEquals("162.5", Fmt.general6(3.25 * 50));
        assertEquals("-12.5", Fmt.general6(-12.5));
        assertEquals("33.3333", Fmt.general6(33.33333333));
        assertEquals("1.23457e+07", Fmt.general6(12345678.9));
    }

    @Test
    void fixedUsesExactBinaryValueNotShortestDecimal() {
        // 1.005 is stored as 1.00499999999999989..., so any exact-value formatter yields 1.00
        assertEquals("1.00", Fmt.qtFixed(1.005, 2));
        assertEquals("1.00", Fmt.stdFixed(1.005, 2));
        assertEquals("125.000", Fmt.stdFixed(125.0, 3));
        assertEquals("50.00", Fmt.qtFixed(50.0, 2));
        assertEquals("0.50", Fmt.qtFixed(0.5, 2));
        assertEquals("-0.00", Fmt.qtFixed(-0.001, 2));
        // exact ties: documented assumption (Qt half-up vs iostream half-even)
        assertEquals("12.63", Fmt.qtFixed(12.625, 2));
        assertEquals("12.62", Fmt.stdFixed(12.625, 2));
    }

    @Test
    void stodMatchesCppPrefixParsing() {
        assertEquals(12.5, Fmt.stod("12.5"));
        assertEquals(12.0, Fmt.stod("12abc"));
        assertEquals(3.0, Fmt.stod("  3"));
        assertEquals(-4.0, Fmt.stod("-4"));
        assertEquals(1500.0, Fmt.stod("1.5e3"));
        assertEquals(1.0, Fmt.stod("1e"));
        assertEquals(0.5, Fmt.stod(".5"));
        assertTrue(Double.isInfinite(Fmt.stod("inf")));
        assertTrue(Double.isNaN(Fmt.stod("nan")));
        assertThrows(IllegalArgumentException.class, () -> Fmt.stod(""));
        assertThrows(IllegalArgumentException.class, () -> Fmt.stod("abc"));
        assertThrows(IllegalArgumentException.class, () -> Fmt.stod("-"));
        assertThrows(ArithmeticException.class, () -> Fmt.stod("1e999"));
    }

    @Test
    void qtTrimmedAndStdStringSemantics() {
        assertEquals("a b", Text.trimmed("  \t a b \r\n"));
        assertEquals("x", Text.trimmed(" x "));
        assertEquals("", Text.trimmed("   "));
        assertEquals(6, Text.stdSize("আম"));
        assertTrue(Text.compareStdString("Z", "a") < 0);
        assertTrue(Text.compareStdString("abc", "ab") > 0);
        assertEquals(0, Text.compareStdString("same", "same"));
        assertTrue(Text.compareStdString("😀", "￿") > 0, "UTF-8 byte order == code point order");
    }
}
