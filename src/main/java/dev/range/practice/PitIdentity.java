package dev.range.practice;

import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class PitIdentity {
    private static final Pattern FORMAT = Pattern.compile("(?i)§[0-9a-fk-or]");
    private static final Pattern BADGE = Pattern.compile("\\[([^\\[\\]\\r\\n]{1,32})\\]");
    private static final Pattern LEVEL_BADGE = Pattern.compile("(?i)(?:([IVXLCDM]+|[0-9]{1,3})\\s*[-–]\\s*)?([0-9]{1,3})");
    private static final Pattern RANK = Pattern.compile("(?i)VIP\\+?|MVP\\+{0,2}|YOUTUBE|YT|HELPER|MOD|GM|ADMIN|OWNER|STAFF|DEFAULT|NONE");
    private static final Pattern SIDEBAR = Pattern.compile("(?i)^(\\s*)(Prestige|Level|Rank|Nickname|Nick|Player|Name)\\s*:\\s*(.*?)\\s*$");
    private static final Pattern TAB_NAME = Pattern.compile(
        "^\\s*(?:[★☆✪]\\s*)?(?:\\[[^\\]\\r\\n]{1,32}\\]\\s*)*([a-zA-Z0-9_]{1,16})(?![a-zA-Z0-9_])");
    private static final Pattern CHAT_SEPARATOR = Pattern.compile("\\s*(?::|»|>)");
    private static final Pattern CHAT_PREFIX = Pattern.compile(
        "(?i)\\s*(?:(?:[A-Za-z -]+|From|To)\\s*>?\\s*)?(?:\\[[^\\]\\r\\n]+\\]\\s*)*");
    private static final Pattern PRIVATE_CHAT = Pattern.compile("(?i)^\\s*(?:(?:party|guild|officer|co-op|friend)\\s*>|(?:from|to)\\s+)");
    private static final Pattern ROMAN = Pattern.compile("(?i)[IVXLCDM]+");
    private static final Pattern DECIMAL = Pattern.compile("[0-9]{1,4}");
    private static final int[] ROMAN_VALUES = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
    private static final String[] ROMAN_DIGITS = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};

    private final String alias;
    private final Pattern ownNames;
    private final Rule rank, level, prestige;

    PitIdentity(Properties preferences, String player, String selfTab, String sidebarNick) {
        alias = preferences.getProperty("alias", "");
        rank = new Rule(preferences.getProperty("rank", ""), "rank");
        level = new Rule(preferences.getProperty("level", ""), "level");
        prestige = new Rule(preferences.getProperty("prestige", ""), "prestige");
        String tabNick = tabName(selfTab);
        ownNames = Pattern.compile("(?i)(?<![a-z0-9_])(?:" + Pattern.quote(player)
            + alternateName(player, tabNick) + alternateName(player, sidebarNick) + ")(?![a-z0-9_])");
    }

    private static String alternateName(String player, String other) {
        return other.matches("[A-Za-z0-9_]{1,16}") && !other.equalsIgnoreCase(player)
            ? "|" + Pattern.quote(other) : "";
    }

    static String tabName(String row) {
        Matcher name = TAB_NAME.matcher(StringUtils.stripControlCodes(row));
        return name.find() ? name.group(1) : "";
    }

    static String sidebarNick(String row) {
        Matcher field = SIDEBAR.matcher(StringUtils.stripControlCodes(row));
        if (!field.matches() || !field.group(2).toLowerCase(Locale.ROOT).startsWith("nick")) return "";
        String value = field.group(3);
        return value.matches("(?i)none|off|inactive|disabled") ? "" : value;
    }

    String ownRow(String text) {
        Text row = new Text(text);
        Matcher name = ownNames.matcher(row.plain);
        if (!name.find()) {
            name = TAB_NAME.matcher(row.plain);
            if (!name.find()) return text;
        }
        int start = name.groupCount() == 0 ? name.start() : name.start(1);
        int end = name.groupCount() == 0 ? name.end() : name.end(1);
        changeHeader(row, start, true);
        if (!alias.isEmpty()) row.edit(start, end, alias);
        return row.render();
    }

    String sidebarRow(String text) {
        Text row = new Text(text);
        Matcher field = SIDEBAR.matcher(row.plain);
        if (field.matches()) {
            String value = field.group(3);
            int start = field.start(3);
            switch (field.group(2).toLowerCase(Locale.ROOT)) {
                case "prestige":
                    if (prestige.matchesPrestige(value)) row.edit(start, field.end(3), prestige.value);
                    break;
                case "level":
                    Matcher number = LEVEL_BADGE.matcher(value);
                    if (number.find() && level.matches(number.group(2))) {
                        row.edit(start + number.start(2), start + number.end(2), level.value);
                    }
                    break;
                case "rank":
                    if (rank.matches(value)) row.edit(start, field.end(3),
                        value.startsWith("[") && value.endsWith("]") ? "[" + rank.value + "]" : rank.value);
                    break;
                default:
                    if (!alias.isEmpty() && !value.isEmpty() && !value.matches("(?i)none|off|inactive|disabled|[-–—]")) {
                        row.edit(start, field.end(3), alias);
                    }
                    break;
            }
        } else {
            maskNames(row);
        }
        return row.render();
    }

    String insertedPrestige() {
        return prestige.matchesPrestige("0") && !prestige.value.equals("0") ? prestige.value : "";
    }

    String chatText(String text) {
        return chatEdits(text).render();
    }

    private Text chatEdits(String text) {
        Text row = new Text(text);
        Matcher names = ownNames.matcher(row.plain);
        if (names.find() && names.start() <= 80
            && CHAT_SEPARATOR.matcher(row.plain).region(names.end(), row.plain.length()).lookingAt()
            && CHAT_PREFIX.matcher(row.plain).region(0, names.start()).matches()) {
            changeHeader(row, names.start(), !PRIVATE_CHAT.matcher(row.plain).find());
        }
        maskNames(row);
        return row;
    }

    private void maskNames(Text row) {
        if (alias.isEmpty()) return;
        Matcher names = ownNames.matcher(row.plain);
        while (names.find()) row.edit(names.start(), names.end(), alias);
    }

    IChatComponent chatComponent(IChatComponent source) {
        Text row = chatEdits(source.getUnformattedText());
        if (row.edits.isEmpty()) return source;
        IChatComponent result = new ChatComponentText("");
        int offset = 0;
        for (IChatComponent part : source) {
            String original = part.getUnformattedTextForChat();
            String output = row.renderPart(offset, offset + original.length());
            if (!output.isEmpty()) {
                result.appendSibling(new ChatComponentText(output).setChatStyle(part.getChatStyle().createDeepCopy()));
            }
            offset += original.length();
        }
        return result;
    }

    private void changeHeader(Text row, int nameStart, boolean addPitBadge) {
        int pitStart = -1, pitEnd = -1, rankStart = -1, rankEnd = -1;
        String oldPrestige = "", oldLevel = "", oldRank = "";
        Matcher badge = BADGE.matcher(row.plain).region(0, nameStart);
        while (badge.find()) {
            String value = badge.group(1).trim();
            Matcher pit = LEVEL_BADGE.matcher(value);
            if (pit.matches() || ROMAN.matcher(value).matches()) {
                pitStart = badge.start();
                pitEnd = badge.end();
                if (pit.matches()) {
                    oldPrestige = pit.group(1) == null ? "" : pit.group(1);
                    oldLevel = pit.group(2);
                } else {
                    oldPrestige = value;
                    oldLevel = "";
                }
            } else if (RANK.matcher(value).matches() || rank.current != null && rank.matches(value)) {
                rankStart = badge.start();
                rankEnd = badge.end();
                oldRank = value;
            }
        }
        if (level.matches(oldLevel) || prestige.matchesPrestige(oldPrestige.isEmpty() ? "0" : oldPrestige)) {
            String shownLevel = level.matches(oldLevel) ? level.value : oldLevel;
            String shownPrestige = prestige.matchesPrestige(oldPrestige.isEmpty() ? "0" : oldPrestige)
                ? prestige.value : oldPrestige;
            if (shownPrestige.equals("0")) shownPrestige = "";
            String inner = shownPrestige.isEmpty() ? shownLevel
                : shownLevel.isEmpty() ? shownPrestige : shownPrestige + "-" + shownLevel;
            if (pitStart >= 0) row.edit(pitStart, pitEnd, inner.isEmpty() ? "" : "[" + inner + "]");
            else if (addPitBadge && !inner.isEmpty()) {
                int at = rankStart >= 0 ? rankStart : nameStart;
                row.edit(at, at, "[" + inner + "] ");
            }
        }
        if (rank.matches(oldRank) || oldRank.isEmpty() && (rank.matches("DEFAULT") || rank.matches("NONE"))) {
            String shown = rank.value.matches("(?i)none|default") ? "" : "[" + rank.value + "]";
            if (rankStart >= 0) row.edit(rankStart, rankEnd, shown);
            else if (!shown.isEmpty()) row.edit(nameStart, nameStart, shown + " ");
        }
    }

    static String rankValue(String value) {
        String rank = unbracket(value);
        return rank.matches("[A-Za-z0-9][A-Za-z0-9 +_-]{0,23}") ? rank.toUpperCase(Locale.ROOT) : "";
    }

    static String setting(String key, String input) {
        String[] parts = input.split("\\s*->\\s*", -1);
        if (parts.length > 2) return "";
        String value = normalize(key, parts[parts.length - 1]);
        if (value.isEmpty() || parts.length == 1) return value;
        String current = normalize(key, parts[0]);
        return current.isEmpty() ? "" : current + " -> " + value;
    }

    private static String normalize(String key, String value) {
        switch (key) {
            case "rank": return rankValue(value);
            case "level": return levelValue(value);
            case "prestige": return prestigeValue(value);
            default: return "";
        }
    }

    static String levelValue(String value) {
        value = unbracket(value);
        if (!DECIMAL.matcher(value).matches()) return "";
        int level = Integer.parseInt(value);
        return level <= 999 ? Integer.toString(level) : "";
    }

    static String prestigeValue(String value) {
        value = unbracket(value).toUpperCase(Locale.ROOT);
        if (value.equals("NONE")) return "0";
        if (DECIMAL.matcher(value).matches()) {
            int number = Integer.parseInt(value);
            return number <= 999 ? roman(number) : "";
        }
        if (!ROMAN.matcher(value).matches() || value.length() > 15) return "";
        int number = 0, last = 0;
        for (int i = value.length() - 1; i >= 0; i--) {
            int digit = ROMAN_VALUES["MDCLXVI".indexOf(value.charAt(i)) * 2];
            number += digit < last ? -digit : digit;
            last = Math.max(last, digit);
        }
        return number <= 999 && roman(number).equals(value) ? value : "";
    }

    private static String roman(int number) {
        if (number == 0) return "0";
        StringBuilder value = new StringBuilder();
        for (int i = 0; i < ROMAN_VALUES.length; i++) {
            while (number >= ROMAN_VALUES[i]) {
                value.append(ROMAN_DIGITS[i]);
                number -= ROMAN_VALUES[i];
            }
        }
        return value.toString();
    }

    private static String unbracket(String input) {
        input = input.trim();
        return input.startsWith("[") && input.endsWith("]") ? input.substring(1, input.length() - 1).trim() : input;
    }

    private static final class Rule {
        final String current, value;

        Rule(String setting, String key) {
            String[] parts = setting.split(" -> ", 2);
            current = parts.length == 2 ? unbracket(parts[0]) : null;
            String original = unbracket(parts[parts.length - 1]);
            String normalized = normalize(key, original);
            value = normalized.isEmpty() ? original : normalized;
        }

        boolean matches(String original) {
            return !value.isEmpty() && (current == null || current.equalsIgnoreCase(unbracket(original)));
        }

        boolean matchesPrestige(String original) {
            if (matches(original)) return true;
            String normalized = prestigeValue(original);
            return !value.isEmpty() && current != null && !normalized.isEmpty() && normalized.equals(prestigeValue(current));
        }
    }

    private static final class Text {
        final String raw, plain;
        final int[] positions;
        final List<Edit> edits = new ArrayList<>();

        Text(String raw) {
            this.raw = raw;
            positions = new int[raw.length()];
            StringBuilder text = new StringBuilder(raw.length());
            Matcher codes = FORMAT.matcher(raw);
            boolean found = codes.find();
            for (int i = 0; i < raw.length(); i++) {
                if (found && i == codes.start()) {
                    i = codes.end() - 1;
                    found = codes.find();
                } else {
                    positions[text.length()] = i;
                    text.append(raw.charAt(i));
                }
            }
            plain = text.toString();
        }

        void edit(int start, int end, String value) {
            int rawStart = start == plain.length() ? raw.length() : positions[start];
            int rawEnd = end == start ? rawStart : positions[end - 1] + 1;
            Matcher formats = FORMAT.matcher(raw).region(rawStart, rawEnd);
            StringBuilder text = new StringBuilder(value);
            while (formats.find()) text.append(formats.group());
            edits.add(new Edit(rawStart, rawEnd, text.toString()));
        }

        String render() {
            return edits.isEmpty() ? raw : renderPart(0, raw.length());
        }

        String renderPart(int start, int end) {
            edits.sort(Comparator.comparingInt((Edit edit) -> edit.start).thenComparingInt(edit -> edit.end));
            StringBuilder output = new StringBuilder();
            int cursor = start;
            for (Edit edit : edits) {
                if (edit.start >= end) break;
                if (edit.end < start || edit.end == start && edit.start < start) continue;
                if (edit.start > cursor) output.append(raw, cursor, edit.start);
                if (edit.start >= cursor) output.append(edit.text);
                cursor = Math.max(cursor, Math.min(end, edit.end));
            }
            return output.append(raw, cursor, end).toString();
        }
    }

    private static final class Edit {
        final int start, end;
        final String text;

        Edit(int start, int end, String text) {
            this.start = start;
            this.end = end;
            this.text = text;
        }
    }
}
