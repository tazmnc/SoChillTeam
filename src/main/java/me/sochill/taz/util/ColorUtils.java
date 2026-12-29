package me.sochill.taz.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Color formatting helper supporting legacy '&' codes as well as '&#RRGGBB' and '#RRGGBB' hex colors.
 */
public final class ColorUtils {

    private static final Pattern AMPERSAND_HEX = Pattern.compile("&#([A-Fa-f0-9]{6})");
    private static final Pattern PLAIN_HEX = Pattern.compile("(?<!&)#([A-Fa-f0-9]{6})");
    private static final LegacyComponentSerializer SECTION_SERIALIZER = LegacyComponentSerializer.builder()
            .character('§')
            .hexColors()
            .useUnusualXRepeatedCharacterHexFormat()
            .build();

    private ColorUtils() {
    }

    public static String toLegacy(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        String text = replaceHex(AMPERSAND_HEX, input);
        text = replaceHex(PLAIN_HEX, text);
        char[] chars = text.toCharArray();
        for (int i = 0; i < chars.length - 1; i++) {
            if (chars[i] == '&' && isColorCode(chars[i + 1])) {
                chars[i] = '§';
                chars[i + 1] = Character.toLowerCase(chars[i + 1]);
            }
        }
        return new String(chars);
    }

    public static Component toComponent(String input) {
        if (input == null || input.isEmpty()) {
            return Component.empty();
        }
        return SECTION_SERIALIZER.deserialize(toLegacy(input));
    }

    public static Component toItemComponent(String input) {
        return toComponent(input).decoration(TextDecoration.ITALIC, false);
    }

    public static List<Component> toItemLore(List<String> lines) {
        List<Component> result = new ArrayList<>();
        if (lines == null) {
            return result;
        }
        for (String line : lines) {
            result.add(toItemComponent(line));
        }
        return result;
    }

    public static String replacePlaceholders(String input, String... keyValues) {
        if (input == null || keyValues == null || keyValues.length < 2) {
            return input == null ? "" : input;
        }
        String out = input;
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            String key = keyValues[i];
            String value = keyValues[i + 1] == null ? "" : keyValues[i + 1];
            out = out.replace(key, value);
        }
        return out;
    }

    public static String stripColor(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        String legacy = toLegacy(input);
        return legacy.replaceAll("§x(§[0-9a-f]){6}|§[0-9a-fk-or]", "");
    }

    private static String replaceHex(Pattern pattern, String input) {
        Matcher matcher = pattern.matcher(input);
        StringBuilder sb = new StringBuilder(input.length() + 16);
        while (matcher.find()) {
            String hex = matcher.group(1);
            StringBuilder replacement = new StringBuilder("§x");
            for (char c : hex.toCharArray()) {
                replacement.append('§').append(Character.toLowerCase(c));
            }
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement.toString()));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private static boolean isColorCode(char c) {
        return "0123456789AaBbCcDdEeFfKkLlMmNnOoRr".indexOf(c) >= 0;
    }
}
