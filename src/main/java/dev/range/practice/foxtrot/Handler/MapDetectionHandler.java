package dev.range.practice.foxtrot.Handler;

import net.minecraft.client.Minecraft;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public class MapDetectionHandler {
    public static final MapDetectionHandler instance = new MapDetectionHandler();
    public enum PitMap { ELEMENTS, FOUR_SEASONS, GENESIS, CORALS, CASTLE, UNKNOWN }

    public static PitMap currentMap = PitMap.UNKNOWN;
    private static long lastCheck = 0;

    public static boolean manualOverride = false;

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent event) {
        if (!isInPit()) return;
        String msg = EnumChatFormatting.getTextWithoutFormattingCodes(event.message.getUnformattedText());

        if (msg.startsWith("You are currently playing on ")) {
            String mapName = msg.substring("You are currently playing on ".length()).trim().toLowerCase();

            if (mapName.contains("season")) {
                currentMap = PitMap.FOUR_SEASONS;
            } else if (mapName.contains("abyss") || mapName.contains("coral")) {
                currentMap = PitMap.CORALS;
            } else if (mapName.contains("genesis")) {
                currentMap = PitMap.GENESIS;
            } else if (mapName.contains("element")) {
                currentMap = PitMap.ELEMENTS;
            } else if (mapName.contains("castle")) {
                currentMap = PitMap.CASTLE;
            }

            manualOverride = true;

        }
    }

    public static boolean isInPit() {
        return dev.range.practice.foxtrot.RangePracticeHooks.inPit.getAsBoolean();
    }

    public static void reset() {
        currentMap = PitMap.UNKNOWN;
        manualOverride = false;
        lastCheck = 0;
    }

    public static void updateMap() {
        Minecraft mc = Minecraft.getMinecraft();
        boolean currentlyInPit = isInPit();

        if (manualOverride) return;
        if (!currentlyInPit || mc.theWorld == null || mc.thePlayer == null) return;

        long now = System.currentTimeMillis();
        if (now - lastCheck < 1000) return;
        lastCheck = now;

        int playerY = (int) mc.thePlayer.posY;
        BlockPos bpGenesis = new BlockPos(0, 43, 0);
        BlockPos bpElements = new BlockPos(0, 71, 0);
        BlockPos bpCastle1 = new BlockPos(0, 82, 11);
        BlockPos bpCastle2 = new BlockPos(0, 82, 10);

        if (!mc.theWorld.isBlockLoaded(bpGenesis) || !mc.theWorld.isBlockLoaded(bpElements)) return;

        if (!mc.theWorld.isAirBlock(bpGenesis) || playerY < 60) {
            currentMap = PitMap.GENESIS;
        } else if (!mc.theWorld.isAirBlock(bpElements) || (playerY >= 60 && playerY < 80)) {
            currentMap = PitMap.ELEMENTS;
        } else {
            if (!mc.theWorld.isBlockLoaded(bpCastle1) || !mc.theWorld.isBlockLoaded(bpCastle2)) return;

            if (!mc.theWorld.isAirBlock(bpCastle1)) {
                currentMap = PitMap.FOUR_SEASONS;
            } else if (!mc.theWorld.isAirBlock(bpCastle2)) {
                currentMap = PitMap.CORALS;
            } else if (playerY > 80 && playerY < 100 && mc.theWorld.isAirBlock(bpCastle1)) {
                currentMap = PitMap.CASTLE;
            } else {
                currentMap = PitMap.UNKNOWN;
            }
        }
    }
}
