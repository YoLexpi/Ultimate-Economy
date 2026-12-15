package dev.yolexpi.ultimateeconomy.money;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class MoneyFormatTest {
    @Test
    void compactUsesOneTruncatedDecimalAndTrimsZeros() {
        assertEquals("0", MoneyFormat.compact(0));
        assertEquals("999", MoneyFormat.compact(999));
        assertEquals("1K", MoneyFormat.compact(1_000));
        assertEquals("1.2K", MoneyFormat.compact(1_299));
        assertEquals("1M", MoneyFormat.compact(1_000_000));
        assertEquals("2.3M", MoneyFormat.compact(2_300_000));
        assertEquals("2.3M", MoneyFormat.compact(2_399_999));
        assertEquals("1B", MoneyFormat.compact(1_000_000_000L));
        assertEquals("4.3B", MoneyFormat.compact(4_399_999_999L));
        assertEquals("1T", MoneyFormat.compact(1_000_000_000_000L));
        assertEquals("1.5T", MoneyFormat.compact(1_599_999_999_999L));
        assertEquals("999.9K", MoneyFormat.compact(999_999));
    }

    @Test
    void detailedUsesTwoTruncatedDecimalsAndTrimsZeros() {
        assertEquals("0", MoneyFormat.detailed(0));
        assertEquals("999", MoneyFormat.detailed(999));
        assertEquals("1K", MoneyFormat.detailed(1_000));
        assertEquals("1.23K", MoneyFormat.detailed(1_234));
        assertEquals("1.23M", MoneyFormat.detailed(1_239_999));
        assertEquals("4.34B", MoneyFormat.detailed(4_349_999_999L));
        assertEquals("4.3B", MoneyFormat.detailed(4_300_000_000L));
        assertEquals("999.99K", MoneyFormat.detailed(999_999));
    }

    @Test
    void handlesNegativeAndLargeValues() {
        assertEquals("-2.3M", MoneyFormat.compact(-2_349_999));
        assertEquals("-4.34B", MoneyFormat.detailed(-4_349_999_999L));
        assertEquals("9223372.03T", MoneyFormat.detailed(Long.MAX_VALUE));
        assertEquals("9223372T", MoneyFormat.compact(Long.MAX_VALUE));
    }

    @Test
    void rejectsNegativeDecimals() {
        assertThrows(IllegalArgumentException.class, () -> MoneyFormat.format(1000, -1));
    }
}
