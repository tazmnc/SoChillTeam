package me.sochill.taz.util;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Number and playtime formatting utilities.
 */
public final class NumberUtils {

    private static final DecimalFormat ONE_OR_TWO_DEC = new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.US));

    private NumberUtils() {
    }

    public static String formatCompact(double value, String thousandFmt, String millionFmt, String billionFmt, String trillionFmt) {
        double abs = Math.abs(value);
        String sign = value < 0 ? "-" : "";
        if (abs >= 1_000_000_000_000.0) {
            return sign + trillionFmt.replace("%number%", ONE_OR_TWO_DEC.format(abs / 1_000_000_000_000.0));
        }
        if (abs >= 1_000_000_000.0) {
            return sign + billionFmt.replace("%number%", ONE_OR_TWO_DEC.format(abs / 1_000_000_000.0));
        }
        if (abs >= 1_000_000.0) {
            return sign + millionFmt.replace("%number%", ONE_OR_TWO_DEC.format(abs / 1_000_000.0));
        }
        if (abs >= 1_000.0) {
            return sign + thousandFmt.replace("%number%", ONE_OR_TWO_DEC.format(abs / 1_000.0));
        }
        return ONE_OR_TWO_DEC.format(value);
    }

    public static String formatPlain(double value) {
        return ONE_OR_TWO_DEC.format(value);
    }

    public static String formatPlaytime(long totalSeconds) {
        if (totalSeconds <= 0) {
            return "0s";
        }
        long days = totalSeconds / 86400;
        long hours = (totalSeconds % 86400) / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        StringBuilder sb = new StringBuilder();
        if (days > 0) sb.append(days).append("d ");
        if (hours > 0) sb.append(hours).append("h ");
        if (minutes > 0) sb.append(minutes).append("m ");
        if (seconds > 0 || sb.isEmpty()) sb.append(seconds).append("s");
        return sb.toString().trim();
    }
}
