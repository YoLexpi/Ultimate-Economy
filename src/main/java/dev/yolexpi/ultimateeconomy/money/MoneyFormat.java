package dev.yolexpi.ultimateeconomy.money;

import java.math.BigInteger;

/**
 * Formats money with the suffixes K, M, B and T.
 *
 * Amounts are truncated, never rounded up, so the shown value is never higher
 * than the real balance. Trailing zero decimals are removed: 1000000 becomes
 * "1M" and 2340000 becomes "2.3M" (compact) or "2.34M" (detailed).
 */
public final class MoneyFormat {
    private static final BigInteger THOUSAND = BigInteger.valueOf(1_000L);
    private static final BigInteger MILLION = BigInteger.valueOf(1_000_000L);
    private static final BigInteger BILLION = BigInteger.valueOf(1_000_000_000L);
    private static final BigInteger TRILLION = BigInteger.valueOf(1_000_000_000_000L);

    private MoneyFormat() {
    }

    /**
     * Compact format for the scoreboard: at most one decimal, for example "2.3M".
     */
    public static String compact(long amount) {
        return format(amount, 1);
    }

    /**
     * Detailed format for /bal and sell messages: at most two decimals, for example "4.34B".
     */
    public static String detailed(long amount) {
        return format(amount, 2);
    }

    static String format(long amount, int decimals) {
        if (decimals < 0) {
            throw new IllegalArgumentException("decimals must not be negative");
        }
        if (amount == 0) {
            return "0";
        }
        boolean negative = amount < 0;
        BigInteger absolute = BigInteger.valueOf(amount).abs();

        BigInteger divisor = null;
        String suffix = "";
        if (absolute.compareTo(TRILLION) >= 0) {
            divisor = TRILLION;
            suffix = "T";
        } else if (absolute.compareTo(BILLION) >= 0) {
            divisor = BILLION;
            suffix = "B";
        } else if (absolute.compareTo(MILLION) >= 0) {
            divisor = MILLION;
            suffix = "M";
        } else if (absolute.compareTo(THOUSAND) >= 0) {
            divisor = THOUSAND;
            suffix = "K";
        }
        if (divisor == null) {
            return (negative ? "-" : "") + absolute;
        }

        BigInteger scale = BigInteger.TEN.pow(decimals);
        BigInteger scaled = absolute.multiply(scale).divide(divisor);
        BigInteger whole = scaled.divide(scale);
        BigInteger fraction = scaled.remainder(scale);

        StringBuilder result = new StringBuilder();
        if (negative) {
            result.append('-');
        }
        result.append(whole);
        if (fraction.signum() > 0 && decimals > 0) {
            String digits = fraction.toString();
            StringBuilder padded = new StringBuilder(decimals);
            for (int index = digits.length(); index < decimals; index++) {
                padded.append('0');
            }
            padded.append(digits);
            int end = padded.length();
            while (end > 0 && padded.charAt(end - 1) == '0') {
                end--;
            }
            if (end > 0) {
                result.append('.').append(padded, 0, end);
            }
        }
        result.append(suffix);
        return result.toString();
    }
}
