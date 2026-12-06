package dev.range.practice.foxtrot.Hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class EventHUD extends DraggableHUD {
    public static final EventHUD instance = new EventHUD();
    private final Minecraft mc = Minecraft.getMinecraft();

    public static boolean enabled = true;

    public static boolean remoteFeed;
    private int tickTimer = -1;

    // Thread-safe list to store our API results
    private final List<PitEvent> upcomingEvents = new ArrayList<>();
    private final Object eventsLock = new Object();


    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || mc.theWorld == null) return;

        if (!remoteFeed) {
            tickTimer = -1;
            return;
        }
        if (tickTimer < 0 || ++tickTimer >= 6000) {
            tickTimer = 0;
            fetchEvents();
        }
    }

    private void fetchEvents() {
        new Thread(() -> {
            try {
                URL url = new URL("https://raw.githubusercontent.com/BrookeAFK/brookeafk-api/main/events.js");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(5000);
                conn.setReadTimeout(5000);
                conn.setRequestMethod("GET");
                conn.setRequestProperty("User-Agent", "Mozilla/5.0");

                if (conn.getResponseCode() == 200) {
                    BufferedReader in = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                    String inputLine;
                    StringBuilder content = new StringBuilder();
                    while ((inputLine = in.readLine()) != null) {
                        content.append(inputLine);
                    }
                    in.close();

                    JsonArray jsonArray = new JsonParser().parse(content.toString()).getAsJsonArray();
                    List<PitEvent> parsedEvents = new ArrayList<>();

                    for (int i = 0; i < jsonArray.size(); i++) {
                        JsonObject eventObj = jsonArray.get(i).getAsJsonObject();
                        String eventName = eventObj.has("event") ? eventObj.get("event").getAsString() : "";
                        long timestamp = eventObj.get("timestamp").getAsLong();

                        if (isTrackedEvent(eventName)) {
                            parsedEvents.add(new PitEvent(eventName, timestamp, getColorForEvent(eventName)));
                        }
                    }

                    parsedEvents.sort(Comparator.comparingLong(e -> e.timestamp));

                    synchronized (eventsLock) {
                        upcomingEvents.clear();
                        upcomingEvents.addAll(parsedEvents);
                    }
                }
                conn.disconnect();
            } catch (Exception e) {
                System.out.println("[Foxtrot] Failed to fetch Pit Events.");
                e.printStackTrace();
            }
        }, "Range Practice event feed").start();
    }

    @Override
    public void draw(boolean isEditing) {
        if ((!enabled && !isEditing) || mc.theWorld == null) return;

        FontRenderer fr = mc.fontRendererObj;
        int currentY = 0;

        int maxWidth = 0;
        String active = dev.range.practice.foxtrot.RangePracticeHooks.activeEvent.get();
        if (active != null && !active.isEmpty()) {
            drawText(fr, active, 0, currentY, 0xFFFFFF);
            maxWidth = fr.getStringWidth(active);
            currentY += fr.FONT_HEIGHT + 2;
        }
        List<PitEvent> local = new ArrayList<>();
        dev.range.practice.foxtrot.RangePracticeHooks.pitEvents.get().forEach((name, time) ->
            local.add(new PitEvent(name, time, getColorForEvent(name))));
        local.sort(Comparator.comparingLong(event -> event.timestamp));

        synchronized (eventsLock) {
            int displayedCount = 0;
            long currentTime = System.currentTimeMillis();

            for (PitEvent e : !local.isEmpty() || !remoteFeed ? local : upcomingEvents) {
                if (e.timestamp <= currentTime) continue;

                String timeStr = formatTime(e.timestamp, currentTime);
                String line = e.color + e.name + EnumChatFormatting.GRAY + " in " + EnumChatFormatting.WHITE + timeStr;

                drawText(fr, line, 0, currentY, 0xFFFFFF);
                maxWidth = Math.max(maxWidth, fr.getStringWidth(line));
                currentY += fr.FONT_HEIGHT + 2;

                displayedCount++;
                if (displayedCount >= 6) break;
            }

            if (displayedCount == 0 && !isEditing) {
                String noneText = EnumChatFormatting.GRAY + "No events announced";
                drawText(fr, noneText, 0, currentY, 0xFFFFFF);
                maxWidth = Math.max(maxWidth, fr.getStringWidth(noneText));
                currentY += fr.FONT_HEIGHT + 2;
            } else if (displayedCount == 0 && isEditing) {
                String dummyText1 = EnumChatFormatting.DARK_PURPLE + "Dragon Egg" + EnumChatFormatting.GRAY + " in " + EnumChatFormatting.WHITE + "5m03s";
                String dummyText2 = EnumChatFormatting.AQUA + "Squads" + EnumChatFormatting.GRAY + " in " + EnumChatFormatting.WHITE + "59s";

                drawText(fr, dummyText1, 0, currentY, 0xFFFFFF);
                maxWidth = Math.max(maxWidth, fr.getStringWidth(dummyText1));
                currentY += fr.FONT_HEIGHT + 2;

                drawText(fr, dummyText2, 0, currentY, 0xFFFFFF);
                maxWidth = Math.max(maxWidth, fr.getStringWidth(dummyText2));
                currentY += fr.FONT_HEIGHT + 2;
            }
        }

        this.width = maxWidth;
        this.height = currentY;
    }

    public boolean isDragonEggClose() {
        if (dev.range.practice.foxtrot.RangePracticeHooks.activeEvent.get().toLowerCase(java.util.Locale.ROOT).contains("dragon egg")) return true;
        long now = System.currentTimeMillis();
        if (dev.range.practice.foxtrot.RangePracticeHooks.pitEvents.get().entrySet().stream().anyMatch(event ->
            event.getKey().equalsIgnoreCase("Dragon Egg") && event.getValue() >= now && event.getValue() - now <= 300000)) return true;
        if (!remoteFeed) return false;
        synchronized (eventsLock) {
            long currentTime = System.currentTimeMillis();
            for (PitEvent e : upcomingEvents) {
                if (e.name.equalsIgnoreCase("Dragon Egg")) {
                    long diff = e.timestamp - currentTime;
                    // Active or within 5 minutes
                    return diff >= -180000 && diff <= 300000;
                }
            }
        }
        return false;
    }

    private String formatTime(long timestamp, long currentTime) {
        long diff = timestamp - currentTime;
        if (diff <= 60000) {
            long seconds = diff / 1000;
            return seconds + "s";
        } else if (diff <= 3600000) {
            long minutes = diff / 60000;
            long seconds = (diff / 1000) % 60;
            return String.format("%dm%02ds", minutes, seconds);
        } else {
            long hours = diff / 3600000;
            long minutes = (diff / 60000) % 60;
            return String.format("%dh%02dm", hours, minutes);
        }
    }

    private boolean isTrackedEvent(String name) {
        String lower = name.toLowerCase();
        return lower.equals("blockhead") || lower.equals("pizza") || lower.equals("beast") ||
                lower.equals("robbery") || lower.equals("spire") || lower.equals("squads") ||
                lower.equals("team deathmatch") || lower.equals("raffle") || lower.equals("rage pit") ||
                lower.equals("2x rewards") || lower.equals("giant cake") || lower.equals("kotl") ||
                lower.equals("dragon egg") || lower.equals("auction") || lower.equals("quick maths") ||
                lower.equals("koth") || lower.equals("care package") || lower.equals("all bounty");
    }

    private EnumChatFormatting getColorForEvent(String name) {
        switch (name.toLowerCase()) {
            case "blockhead": return EnumChatFormatting.GOLD;
            case "pizza": return EnumChatFormatting.RED;
            case "beast": return EnumChatFormatting.GREEN;
            case "robbery": return EnumChatFormatting.GOLD;
            case "spire": return EnumChatFormatting.DARK_PURPLE;
            case "squads": return EnumChatFormatting.AQUA;
            case "team deathmatch": return EnumChatFormatting.DARK_PURPLE;
            case "raffle": return EnumChatFormatting.GOLD;
            case "rage pit": return EnumChatFormatting.RED;
            case "2x rewards": return EnumChatFormatting.DARK_GREEN;
            case "giant cake": return EnumChatFormatting.LIGHT_PURPLE;
            case "kotl": return EnumChatFormatting.GREEN;
            case "dragon egg": return EnumChatFormatting.DARK_PURPLE;
            case "auction": return EnumChatFormatting.YELLOW;
            case "quick maths": return EnumChatFormatting.DARK_PURPLE;
            case "koth": return EnumChatFormatting.AQUA;
            case "care package": return EnumChatFormatting.GOLD;
            case "all bounty": return EnumChatFormatting.GOLD;
            default: return EnumChatFormatting.WHITE;
        }
    }

    private static class PitEvent {
        public final String name;
        public final long timestamp;
        public final EnumChatFormatting color;

        public PitEvent(String name, long timestamp, EnumChatFormatting color) {
            this.name = name;
            this.timestamp = timestamp;
            this.color = color;
        }
    }
}
