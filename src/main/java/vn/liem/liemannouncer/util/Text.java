package vn.liem.liemannouncer.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.ChatColor;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Chuyen text config -> Component.
 *
 * <p>Mot dong co the tron ca hai kieu:
 * <ul>
 *   <li>Legacy: {@code &a}, {@code &l}, {@code &#RRGGBB}</li>
 *   <li>MiniMessage: {@code <red>}, {@code <gradient:..>}, {@code <bold>}</li>
 * </ul>
 *
 * <p>Chien luoc: chuan hoa hex truoc, roi neu dong co the MiniMessage thi
 * chuyen TOAN BO ma legacy sang tag MiniMessage tuong duong (vi MiniMessage
 * khong hieu {@code &} hay {@code §}), cuoi cung parse bang MiniMessage.
 * Dong khong co tag thi di duong legacy thuan, nhanh hon.</p>
 */
public final class Text {

    private static final Pattern HEX = Pattern.compile("&#([0-9A-Fa-f]{6})");
    /** Ma mo rong do Paper sinh ra: §x§R§R§G§G§B§B */
    private static final Pattern SECTION_HEX =
            Pattern.compile("\u00A7x(\u00A7[0-9A-Fa-f]){6}");
    private static final char SECTION = '\u00A7';
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();
    private static final MiniMessage MINI = MiniMessage.miniMessage();

    /** Bang ma legacy 1 ky tu -> ten tag MiniMessage. */
    private static final String[] CODES = {
            "black", "dark_blue", "dark_green", "dark_aqua", "dark_red", "dark_purple",
            "gold", "gray", "dark_gray", "blue", "green", "aqua", "red", "light_purple",
            "yellow", "white"
    };

    private Text() {
    }

    public static Component parse(String input) {
        if (input == null || input.isEmpty()) {
            return Component.empty();
        }
        String hexed = replaceHex(input);

        if (hasMiniTags(hexed)) {
            // MiniMessage khong hieu & / § -> doi het sang tag truoc khi parse
            return MINI.deserialize(legacyToMini(hexed));
        }
        return LEGACY.deserialize(ChatColor.translateAlternateColorCodes('&', hexed));
    }

    public static List<Component> parseAll(List<String> input) {
        return input.stream().map(Text::parse).toList();
    }

    /** Chuoi legacy de dung cho noi can String. */
    public static String legacy(String input) {
        if (input == null) {
            return "";
        }
        return ChatColor.translateAlternateColorCodes('&', replaceHex(input));
    }

    /** Bo toan bo ma mau + tag — dung de tinh do rong marquee. */
    public static String strip(String input) {
        if (input == null) {
            return "";
        }
        return ChatColor.stripColor(legacy(input)).replaceAll("<[^>]+>", "");
    }

    private static boolean hasMiniTags(String s) {
        return s.indexOf('<') >= 0 && s.indexOf('>') > s.indexOf('<');
    }

    /**
     * Doi &a / §a / &#RRGGBB / §x§R§R§G§G§B§B thanh tag MiniMessage.
     * Chi dung khi dong da co MiniMessage tag.
     */
    static String legacyToMini(String input) {
        StringBuilder sb = new StringBuilder(input.length() + 16);
        int i = 0;
        while (i < input.length()) {
            char c = input.charAt(i);

            // §x§R§R§G§G§B§B (do replaceHex hoac Paper sinh ra)
            if (c == SECTION && i + 13 < input.length() && input.charAt(i + 1) == 'x') {
                StringBuilder hex = new StringBuilder("#");
                for (int k = 0; k < 6; k++) {
                    int idx = i + 2 + k * 2;
                    if (idx + 1 < input.length() && input.charAt(idx) == SECTION) {
                        hex.append(input.charAt(idx + 1));
                    }
                }
                sb.append('<').append(hex).append('>');
                i += 14;
                continue;
            }

            if ((c == '&' || c == SECTION) && i + 1 < input.length()) {
                char code = Character.toLowerCase(input.charAt(i + 1));
                String tag = tagFor(code);
                if (tag != null) {
                    sb.append('<').append(tag).append('>');
                    i += 2;
                    continue;
                }
            }

            sb.append(c);
            i++;
        }
        return sb.toString();
    }

    private static String tagFor(char code) {
        if (code >= '0' && code <= '9') {
            return CODES[code - '0'];
        }
        if (code >= 'a' && code <= 'f') {
            return CODES[10 + (code - 'a')];
        }
        return switch (code) {
            case 'k' -> "obfuscated";
            case 'l' -> "bold";
            case 'm' -> "strikethrough";
            case 'n' -> "underlined";
            case 'o' -> "italic";
            case 'r' -> "reset";
            default -> null;
        };
    }

    private static String replaceHex(String input) {
        Matcher m = HEX.matcher(input);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            StringBuilder legacy = new StringBuilder();
            legacy.append(SECTION).append('x');
            for (char c : m.group(1).toCharArray()) {
                legacy.append(SECTION).append(c);
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(legacy.toString()));
        }
        m.appendTail(sb);
        return sb.toString();
    }
}
