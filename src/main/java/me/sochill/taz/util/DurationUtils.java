package me.sochill.taz.util;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses and formats duration strings such as "1h", "12h", "2d30m", "45s", or "0".
 */
public final class DurationUtils {

    private static final Pattern TOKEN = Pattern.compile("(\\d+)\\s*([dhms])");

    private DurationUtils() {
    }

    public static long parseToSeconds(String raw) {
        if (raw == null) {
            return 0L;
        }
        String trimmed = raw.trim().toLowerCase(Locale.ROOT);
        if (trimmed.isEmpty() || trimmed.equals("0")) {
            return 0L;
        }
        if (trimmed.matches("\\d+")) {
            return Long.parseLong(trimmed);
        }
        long total = 0L;
        Matcher matcher = TOKEN.matcher(trimmed);
        while (matcher.find()) {
            long amount = Long.parseLong(matcher.group(1));
            switch (matcher.group(2)) {
                case "d" -> total += amount * 86400L;
                case "h" -> total += amount * 3600L;
                case "m" -> total += amount * 60L;
                case "s" -> total += amount;
                default -> {}
            }
        }
        return total;
    }

    public static String formatSeconds(long seconds) {
        return NumberUtils.formatPlaytime(seconds);
    }
}
