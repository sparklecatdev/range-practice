package dev.range.practice;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiPlayerTabOverlay;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.StringUtils;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class PitDisplay {
    private static final String NUMBER = "([0-9][0-9,]{0,11}(?:\\.[0-9]{1,2})?)";
    private static final Pattern STREAK = Pattern.compile(
        "^(?:(?:kill ?)?streak\\s*:\\s*" + NUMBER + "(?:\\s*/\\s*[0-9,]+)?(?:\\s+kills?)?|"
            + "status\\s*:\\s*streaking\\s*\\(" + NUMBER + "\\))$", Pattern.CASE_INSENSITIVE);
    private static final Pattern BOUNTY = Pattern.compile(
        "\\bbounty(?:\\s*:\\s*|\\s+)" + NUMBER + "\\s*g\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern BOUNTIED_STATUS = Pattern.compile(
        "^bountied(?:\\s*\\(\\s*" + NUMBER + "\\s*g\\s*\\))?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern STREAK_GOLD = Pattern.compile(
        "^streak gold\\s*:\\s*" + NUMBER + "\\s*g?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern COUNTDOWN = Pattern.compile("^(\\d{1,3}):([0-5]\\d)$");
    private static final Pattern MEGA_NAME = Pattern.compile(
        "^(?:Overdrive|Beast(?:mode)?|Hermit|Highlander|Grand Finale|Uber(?:streak)?(?:[ -](?:100|200|300|400))?|To the Moon|Magnum Opus)$",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern BOUNTY_SUFFIX = Pattern.compile(
        "^\\[?\\s*" + NUMBER + "\\s*g\\s*\\]?$", Pattern.CASE_INSENSITIVE);

    private static Field tabHeader;
    private static Field tabFooter;
    private static boolean tabFieldsUnavailable;

    double streak = -1;
    double bounty = -1;
    boolean bountied;
    double streakGold = -1;
    // null means the server hasn't published a megastreak state.
    String megastreak;
    boolean eventKnown;
    String event = "";
    String nick = "";
    int remaining = -1;

    static PitDisplay read(Minecraft mc) {
        PitDisplay display = parse(sidebarRows(mc.theWorld.getScoreboard(), mc.thePlayer));
        PitDisplay tab = readTab(mc.ingameGUI.getTabList());
        if (display.streak < 0) display.streak = tab.streak;
        if (display.streakGold < 0) display.streakGold = tab.streakGold;
        if (display.nick.isEmpty()) display.nick = tab.nick;
        if (display.megastreak == null || display.megastreak.isEmpty() && tab.megastreak != null
            && !tab.megastreak.isEmpty()) display.megastreak = tab.megastreak;
        if (!display.eventKnown && tab.eventKnown) {
            display.eventKnown = true;
            display.event = tab.event;
            display.remaining = tab.remaining;
        }
        if (display.bounty < 0) display.bounty = tab.bounty;
        display.bountied |= tab.bountied;
        if (display.bounty < 0) {
            display.bounty = playerBounty(mc, mc.thePlayer);
        }
        display.bountied |= display.bounty > 0;
        return display;
    }

    static ScoreObjective sidebarObjective(Scoreboard scoreboard, EntityPlayer player) {
        ScoreObjective objective = null;
        ScorePlayerTeam team = scoreboard.getPlayersTeam(player.getName());
        EnumChatFormatting teamColor = team == null ? null : team.getChatFormat();
        if (teamColor != null && teamColor.getColorIndex() >= 0) {
            objective = scoreboard.getObjectiveInDisplaySlot(3 + teamColor.getColorIndex());
        }
        return objective == null ? scoreboard.getObjectiveInDisplaySlot(1) : objective;
    }

    private static List<String> sidebarRows(Scoreboard scoreboard, EntityPlayer player) {
        ScoreObjective objective = sidebarObjective(scoreboard, player);
        List<String> rows = new ArrayList<>();
        if (objective == null) return rows;
        for (Score score : scoreboard.getSortedScores(objective)) {
            String name = score.getPlayerName();
            if (name != null && !name.startsWith("#")) {
                rows.add(ScorePlayerTeam.formatPlayerName(scoreboard.getPlayersTeam(name), name));
            }
        }
        return rows.subList(Math.max(0, rows.size() - 15), rows.size());
    }

    private static PitDisplay readTab(GuiPlayerTabOverlay overlay) {
        PitDisplay display = new PitDisplay();
        if (tabFieldsUnavailable) return display;
        try {
            if (tabHeader == null) {
                tabHeader = ReflectionHelper.findField(GuiPlayerTabOverlay.class, "header", "field_175256_i");
                tabFooter = ReflectionHelper.findField(GuiPlayerTabOverlay.class, "footer", "field_175255_h");
            }
            display.accept((IChatComponent) tabHeader.get(overlay));
            display.accept((IChatComponent) tabFooter.get(overlay));
        } catch (IllegalAccessException | RuntimeException error) {
            tabFieldsUnavailable = true;
        }
        return display;
    }

    private void accept(IChatComponent component) {
        if (component == null) return;
        for (String row : component.getUnformattedText().split("\\R")) {
            accept(row);
        }
    }

    static PitDisplay parse(Iterable<String> rows) {
        PitDisplay display = new PitDisplay();
        for (String row : rows) {
            display.accept(row);
        }
        return display;
    }

    private void accept(String raw) {
        String row = clean(raw);
        Matcher count = STREAK.matcher(row);
        if (count.matches()) {
            double value = amount(count.group(1) == null ? count.group(2) : count.group(1));
            if (value <= Integer.MAX_VALUE) streak = value;
            return;
        }
        Matcher earnings = STREAK_GOLD.matcher(row);
        if (earnings.matches()) {
            streakGold = amount(earnings.group(1));
            return;
        }
        int separator = row.indexOf(':');
        if (separator < 0) return;
        String label = row.substring(0, separator).trim().toLowerCase(Locale.ROOT);
        String value = row.substring(separator + 1).trim();
        switch (label) {
            case "status":
                acceptStatus(value);
                break;
            case "mega streak": case "megastreak": case "active megastreak":
                String state = value.replaceFirst("(?i)\\s*\\(active\\)$", "");
                if (MEGA_NAME.matcher(state).matches() || state.equalsIgnoreCase("active")) {
                    megastreak = state;
                } else if (state.matches("(?i)none|inactive|no|off|[-–—]")) {
                    megastreak = "";
                }
                break;
            case "bounty":
                bounty = bountyIn(row);
                bountied = bounty > 0;
                break;
            case "nick": case "nickname":
                nick = PitIdentity.sidebarNick(row);
                break;
            case "event":
                if (!value.isEmpty()) {
                    eventKnown = true;
                    event = value.matches("(?i)none|[-–—]") ? "" : value;
                }
                break;
            case "remaining":
                Matcher time = COUNTDOWN.matcher(value);
                if (time.matches()) remaining = 60 * Integer.parseInt(time.group(1)) + Integer.parseInt(time.group(2));
                break;
            default:
                break;
        }
    }

    private void acceptStatus(String value) {
        if (MEGA_NAME.matcher(value).matches()) {
            megastreak = value;
            return;
        }
        String status = value.replaceFirst("\\s*\\([^)]*\\)$", "").trim();
        if (MEGA_NAME.matcher(status).matches()) {
            String stage = value.substring(status.length()).trim();
            megastreak = status.matches("(?i)uber(?:streak)?") && stage.matches("\\((?:100|200|300|400)\\)")
                ? status + " " + stage.substring(1, stage.length() - 1) : status;
        }
        Matcher marked = BOUNTIED_STATUS.matcher(value);
        if (marked.matches()) {
            bountied = true;
            if (marked.group(1) != null) bounty = amount(marked.group(1));
        }
    }

    static double playerBounty(Minecraft mc, EntityPlayer player) {
        NetworkPlayerInfo info = mc.getNetHandler() == null ? null : mc.getNetHandler().getPlayerInfo(player.getUniqueID());
        double amount = bountyIn(player.getDisplayName().getUnformattedText());
        if (amount >= 0) return amount;
        if (info != null && info.getDisplayName() != null) {
            amount = bountyIn(info.getDisplayName().getUnformattedText());
            if (amount >= 0) return amount;
        }
        if (player.getTeam() instanceof ScorePlayerTeam) {
            amount = bountySuffix(((ScorePlayerTeam) player.getTeam()).getColorSuffix());
            if (amount >= 0) return amount;
        }
        ScorePlayerTeam team = info == null ? null : info.getPlayerTeam();
        return team == null ? -1 : bountySuffix(team.getColorSuffix());
    }

    static double bountyIn(String row) {
        Matcher bounty = BOUNTY.matcher(clean(row));
        return bounty.find() ? amount(bounty.group(1)) : -1;
    }

    static double bountySuffix(String suffix) {
        double labeled = bountyIn(suffix);
        if (labeled >= 0) return labeled;
        Matcher bounty = BOUNTY_SUFFIX.matcher(clean(suffix));
        return bounty.matches() ? amount(bounty.group(1)) : -1;
    }

    private static double amount(String value) {
        return Double.parseDouble(value.replace(",", ""));
    }

    private static String clean(String text) {
        return StringUtils.stripControlCodes(text).replace('\u00a0', ' ').trim();
    }
}
