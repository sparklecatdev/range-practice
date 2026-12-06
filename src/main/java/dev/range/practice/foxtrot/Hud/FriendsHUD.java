package dev.range.practice.foxtrot.Hud;

import dev.range.practice.foxtrot.Handler.MapDetectionHandler;
import dev.range.practice.foxtrot.Handler.PlayerTrackerHandler;
import dev.range.practice.foxtrot.Util.SpawnRegions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.util.EnumChatFormatting;

import java.util.ArrayList;
import java.util.List;

public class FriendsHUD extends DraggableHUD {
    public static final FriendsHUD instance = new FriendsHUD();
    private final Minecraft mc = Minecraft.getMinecraft();

    public static boolean enabled = true;
    public static List<String> friendsList = new ArrayList<>();

    @Override
    public void draw(boolean isEditing) {
        if ((!enabled && !isEditing) || mc.theWorld == null || mc.thePlayer == null) return;

        MapDetectionHandler.updateMap();

        FontRenderer fr = mc.fontRendererObj;
        int currentY = 0;
        int maxWidth = 0;

        List<HUDRow> rows = new ArrayList<>();
        for (PlayerTrackerHandler.TrackedPlayer player : PlayerTrackerHandler.activePlayers.values()) {
            if (player.name.equals(mc.thePlayer.getName())) continue;
            if (!isFriend(player.uuid, player.name)) continue;

            EntityOtherPlayerMP other = player.entity;
            String displayName = player.lastKnownNamePlate != null ? player.lastKnownNamePlate : (EnumChatFormatting.GRAY + "[?] " + EnumChatFormatting.GREEN + player.name);
            displayName = truncate(displayName, 32);

            String finalDisplayName = EnumChatFormatting.DARK_GREEN + "[" + EnumChatFormatting.GREEN + "F" + EnumChatFormatting.DARK_GREEN + "] " + EnumChatFormatting.RESET + displayName;

            String locStr = "";
            if (other != null) {
                int distance = Math.round(mc.thePlayer.getDistanceToEntity(other));
                EnumChatFormatting distColor = (distance >= 100) ? EnumChatFormatting.GREEN : (distance >= 60) ? EnumChatFormatting.YELLOW : (distance >= 30) ? EnumChatFormatting.GOLD : EnumChatFormatting.RED;
                locStr = SpawnRegions.getRegionString(other) + EnumChatFormatting.GRAY + " (" + distColor + distance + "m" + EnumChatFormatting.GRAY + ")";
            }

            rows.add(new HUDRow(finalDisplayName, locStr));
        }

        if (rows.isEmpty()) {
            if (isEditing) {
                String placeholder = EnumChatFormatting.DARK_GREEN + "[" + EnumChatFormatting.GREEN + "F" + EnumChatFormatting.DARK_GREEN + "] " + EnumChatFormatting.GRAY + "[120] Friend";
                rows.add(new HUDRow(placeholder, EnumChatFormatting.GREEN + "SPAWN (15m)"));
            } else {
                this.width = 0; this.height = 0;
                return;
            }
        }


        for (HUDRow row : rows) {
            String fullLine = row.name;
            if (!row.loc.isEmpty()) fullLine += EnumChatFormatting.GRAY + " - " + row.loc;

            drawText(fr, fullLine, 0, currentY, 0xFFFFFF);
            int lineWidth = fr.getStringWidth(fullLine);
            if (lineWidth > maxWidth) maxWidth = lineWidth;

            currentY += fr.FONT_HEIGHT;
        }

        this.width = maxWidth;
        this.height = currentY;
    }

    public static boolean isFriend(String uuid, String name) {
        return friendsList.stream().anyMatch(f -> f.equalsIgnoreCase(name));
    }

    private static class HUDRow {
        String name, loc;
        HUDRow(String n, String l) { this.name = n; this.loc = l; }
    }
}
