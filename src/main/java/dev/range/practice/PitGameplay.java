package dev.range.practice;

import dev.range.practice.Controls.Module;
import dev.range.practice.Controls.Option;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.event.ClickEvent;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.StringUtils;
import net.minecraft.world.World;
import net.minecraftforge.client.GuiIngameForge;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

import java.io.IOException;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.AbstractMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class PitGameplay {
    static final List<String> CLEARABLE = Collections.unmodifiableList(Arrays.asList(
        "spawn", "ring", "party", "follow", "lobby", "modchat-command", "alias", "rank",
        "level", "prestige", "name", "scammers", "protect"));
    private static final String ONECLIENT_DISCONNECTED =
        "org.polyfrost.polyplus.client.gui.screens.connection.DisconnectedShellScreen";
    private static final Pattern PLAYER = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final Pattern INVITE = Pattern.compile("^(?:\\[[^]]+\\] )?([A-Za-z0-9_]{1,16}) has invited you to (?:join )?(?:their|the) party[!.].*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern MATH = Pattern.compile("^(?:QUICK MATHS!?[!: ]+|Solve: )([0-9 .+*/%()xX×÷−-]{3,70})(?:\\s*=\\s*\\?)?\\s*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern GOLD = Pattern.compile("\\+([0-9,]+(?:\\.[0-9]+)?)g\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern LIFESTEAL = Pattern.compile("^lifesteal[!: ]+(?:healed you for |\\+)([0-9]+(?:\\.[0-9]+)?)\\s*(?:hp|health|hearts?)?.*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern DURATION = Pattern.compile("(\\d{1,3})\\s*(?:sec(?:onds?)?s?|s)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern MINUTES = Pattern.compile("(\\d{1,2})\\s*(?:min(?:utes?)?s?|m)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern EVENT = Pattern.compile("^(?:(MAJOR|MINOR) EVENT[!: ]+|EVENT: )(.{2,56}?)\\s+(starts|ends|starting|ending) in\\s+(.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern SHORT_EVENT = Pattern.compile(
        "^(MAJOR|MINOR) EVENT! (.{2,56}?)\\s+(in|for)\\s+([0-9].*)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern EVENT_STARTED = Pattern.compile(
        "^(MAJOR|MINOR) EVENT! (.{2,56}?) starting now[!.]?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern EVENT_ENDED = Pattern.compile(
        "^(?:(?:MAJOR|MINOR) EVENT! (?:The )?(.{2,56}?)(?: event has)? ended|PIT EVENT ENDED: (.{2,56}?))[!.]?$",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern SCHEDULE = Pattern.compile("^EVENT SCHEDULE:[ ]+(?:(MAJOR|MINOR) )?(.{2,56}?)\\s+(at|in)\\s+(.{1,64})$", Pattern.CASE_INSENSITIVE);
    private static final Pattern MENU_EVENT = Pattern.compile("^\\+(?:(\\d{1,3})d)?(?:(\\d{1,3})h)?(?:(\\d{1,2})m)?:\\s+(.{2,56})$");
    private static final Pattern HOURS = Pattern.compile("(\\d{1,3})\\s*(?:hours?\\b|h\\b)", Pattern.CASE_INSENSITIVE);
    private static final String MEGASTREAK_NAME = "([A-Za-z0-9][A-Za-z0-9 _'-]{0,31})";
    private static final Pattern MEGASTREAK_ACTIVATION = Pattern.compile(
        "^MEGASTREAK[!: ]+(?:\\[[^]\\r\\n]{1,24}\\] )*(?:([A-Za-z0-9_]{1,16}) )?(?:has |have )?"
            + "(?:activated|reached|triggered) (?:your )?" + MEGASTREAK_NAME + "[!.]?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern PERSONAL_MEGASTREAK = Pattern.compile(
        "^MEGASTREAK[!: ]+(?:your )?(Overdrive|Beast(?:mode)?|Hermit|Highlander|Grand Finale|Uberstreak|To the Moon|Magnum Opus)[!.]?$",
        Pattern.CASE_INSENSITIVE);
    private static final int FEATHER_HOTBAR = 8;
    private static final int FEATHER_STORAGE = 27 + FEATHER_HOTBAR;
    private static final int DISPLAY_STREAK_GRACE = 40;
    private static final Pattern STREAK_HISTORY_COUNT = Pattern.compile("\\d{1,10}(?:\\.\\d{1,2})?");
    private static final Pattern MAJOR_EVENT_NAMES = Pattern.compile(
        "Rage Pit|Beast|Robbery|Team Deathmatch|Spire|Pizza|Raffle|Blockhead|Squads", Pattern.CASE_INSENSITIVE);
    private static final Pattern BOUNTY_HUNTER = Pattern.compile("\\bbounty[ _-]+hunters?\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern SELF_VENOM = Pattern.compile("^(?:(?:venom[!:]\\s*you (?:have been |were |are |got )(?:venomed|poisoned))|you (?:have been |were |are |got )venomed)\\b.*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern SELF_PIN = Pattern.compile("^(?:pin down[!:]\\s*)?you (?:have been |were |are |got )pinned(?: down)?\\b.*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern OTHER_EFFECT = Pattern.compile("^(VENOM|PIN DOWN)[!:]\\s*(?:you (?:have )?(?:venomed|pinned(?: down)?) |)(?:\\[[^]]+\\] )?(\\w{1,16}) (?:was (?:venomed|pinned(?: down)?) )?for\\b.*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern DENICK = Pattern.compile("^DENICK[!: ]+([\\w]{1,16}) (?:is|->) ([\\w]{1,16})[.!]?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern BAN = Pattern.compile("^(?:BAN[!: ]+|WATCHDOG[!: ]+(?:banned )?)([\\w]{1,16})(?:\\s+was banned)?[.!]?$|^([\\w]{1,16}) was banned[.!]?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern TRADE = Pattern.compile("^(?:TRADE[!: ]+)?(?:\\[[^]]+\\] )?([\\w]{1,16}) has sent you a trade request[.!]?$|^You sent a trade request to (?:\\[[^]]+\\] )?([\\w]{1,16})[.!]?$", Pattern.CASE_INSENSITIVE);
    private static final String[] IDENTITY_FIELDS = {"alias", "rank", "level", "prestige"};
    private static final Pattern TAB_STAR = Pattern.compile("(?i)\\h*((?:§[0-9a-fk-or])*)[✪★☆]\\ufe0f?");
    private final Minecraft mc;
    private final RangePractice mod;
    private final Controls controls;
    private final ArrayDeque<String> chat = new ArrayDeque<>();
    private final Set<UUID> nearby = new HashSet<>();
    private final LinkedHashMap<String, Long> events = new LinkedHashMap<>();
    private final Set<Map.Entry<String, Long>> menuEvents = new LinkedHashSet<>();
    private final ArrayDeque<String> streakHistory = new ArrayDeque<>();
    private final Map<String, Long> venomed = new HashMap<>(), pinned = new HashMap<>();
    private final Map<String, String> denicks = new HashMap<>();
    private World world;
    private EntityPlayer streakOwner;
    private int kills, deaths, hops;
    private double streak, bestStreak;
    private double streakGold, gold, healed;
    private PitDisplay display = new PitDisplay();
    private long lastDisplayedStreak = -1;
    private double lastDisplayedCount = -1;
    private int chatKills;
    private double chatKillGold;
    private boolean knowsStreakGold;
    private String streakServer = "", megastreak = "";
    private boolean reachedMilestone;
    private boolean wasDead, paparazziNotified, reconnectTried, manualSneak;
    private long pinUntil, nextCommand, nextWarp, nextIdle, activeUntil, nextFeatherSwap;
    long venomUntil;
    private float idleYaw, idlePitch;
    private long disconnectedAt;
    private GuiScreen disconnectScreen;
    private GuiScreen eventMenu;
    private ServerData lastServer;
    private GuiButton searchButton;
    private final Map<NetworkPlayerInfo, IChatComponent> originalTabNames = new IdentityHashMap<>();
    private final Map<IChatComponent, IChatComponent> cleanTabNames = new IdentityHashMap<>();
    private boolean maskedScoreboard;
    private String partyInvite;
    private int partyStage;
    private long partyUntil, nextDenick;
    private Field rightClick, jumpTicks;
    private boolean noUseField, noJumpField;
    private PendingClear pendingClear;

    PitGameplay(Minecraft mc, RangePractice mod) {
        this.mc = mc;
        this.mod = mod;
        controls = mod.controls;
    }

    void tick() {
        restoreTabRows();
        if (!cleanTabNames.isEmpty()) cleanTabNames.clear();
        if (mod.engine.canPlay() && mc.thePlayer.isEntityAlive() && !mc.thePlayer.isSpectator()
            && !mod.overlay.cameraActive() && (!mod.engine.inPitWorld() || !mod.combat.paused())
            && mc.currentScreen == null && mc.inGameHasFocus) {
            fastPlace();
        }
        if (!mod.engine.inPitWorld()) {
            pendingClear = null;
            if (world != null) {
                finishStreak();
                world = null;
            }
            if (mc.thePlayer != null && mc.theWorld != null) lastServer = null;
            reconnect();
            return;
        }
        lastServer = mc.getCurrentServerData();
        reconnectTried = false;
        disconnectScreen = null;
        if (world != mc.theWorld) {
            pendingClear = null;
            finishStreak();
            loadStreaks(mod.engine.currentPitServer());
            world = mc.theWorld;
            streakOwner = mc.thePlayer;
            display = new PitDisplay();
            lastDisplayedStreak = -1;
            lastDisplayedCount = -1;
            venomUntil = pinUntil = activeUntil = nextIdle = nextFeatherSwap = 0;
            nextWarp = 0;
            nextDenick = 0;
            partyInvite = null;
            paparazziNotified = wasDead = manualSneak = false;
            events.clear();
            menuEvents.clear();
            eventMenu = null;
            nearby.clear();
            venomed.clear();
            pinned.clear();
            denicks.clear();
        }
        long now = now();
        if (streakOwner != mc.thePlayer) {
            pendingClear = null;
            finishStreak();
            streakOwner = mc.thePlayer;
            display = new PitDisplay();
            lastDisplayedCount = -1;
        }
        boolean dead = !mc.thePlayer.isEntityAlive();
        if (dead && !wasDead) {
            deaths++;
            finishStreak();
            display = new PitDisplay();
            lastDisplayedCount = -1;
            venomUntil = pinUntil = 0;
        }
        wasDead = dead;
        if (!dead) syncDisplay(now);
        events.values().removeIf(until -> until <= now);
        menuEvents.removeIf(event -> event.getValue() <= now);
        if (on(Module.EVENT_LIST)) {
            readEventMenu(now);
        }
        venomed.values().removeIf(until -> until <= now);
        pinned.values().removeIf(until -> until <= now);
        if (on(Module.PAPARAZZI) && paparazziWindow()) {
            if (!paparazziNotified) {
                mod.chat("Paparazzi: event ending soon");
            }
            paparazziNotified = true;
        } else {
            paparazziNotified = false;
        }
        if (dead || mc.thePlayer.isSpectator() || mc.currentScreen != null || mod.overlay.cameraActive() || !mc.inGameHasFocus) {
            clearSneak();
            return;
        }
        if (featherSwap(now)) return;
        movement();
        serverCommands();
        idle(now);
        if (now % 10 == 0) {
            proximity();
        }
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (event.world == world) {
            pendingClear = null;
            finishStreak();
            world = null;
            venomUntil = pinUntil = 0;
        }
    }

    private void reconnect() {
        GuiScreen screen = mc.currentScreen;
        if (!on(Module.AUTO_RECONNECT) || reconnectTried || lastServer == null
            || !controls.pitServer.equalsIgnoreCase(lastServer.serverIP.trim())
            || screen == null || !(screen instanceof GuiDisconnected
                || ONECLIENT_DISCONNECTED.equals(screen.getClass().getName()))) {
            disconnectScreen = null;
            return;
        }
        long now = System.currentTimeMillis();
        if (disconnectScreen != screen) {
            disconnectScreen = screen;
            disconnectedAt = now;
        } else if (now - disconnectedAt >= 5000) {
            reconnectTried = true;
            mc.displayGuiScreen(new GuiConnecting(new GuiMultiplayer(new net.minecraft.client.gui.GuiMainMenu()), mc, lastServer));
        }
    }

    private void movement() {
        if (on(Module.NO_JUMP_DELAY) && !noJumpField) {
            try {
                if (jumpTicks == null) {
                    jumpTicks = ReflectionHelper.findField(net.minecraft.entity.EntityLivingBase.class, "jumpTicks", "field_70773_bE");
                }
                jumpTicks.setInt(mc.thePlayer, 0);
            } catch (IllegalAccessException | RuntimeException error) {
                noJumpField = true;
                mod.warn("Jump control unavailable", error);
            }
        }
        ItemStack held = mc.thePlayer.getHeldItem();
        MovingObjectPosition hit = mc.objectMouseOver;
        if (on(Module.CAKE_CLICKER) && mc.gameSettings.keyBindUseItem.isKeyDown() && hit != null
            && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK && world.getBlockState(hit.getBlockPos()).getBlock() == Blocks.cake
            && mc.playerController.onPlayerRightClick(mc.thePlayer, mc.theWorld, held, hit.getBlockPos(), hit.sideHit, hit.hitVec)) {
            mc.thePlayer.swingItem();
        }
        BlockPos feet = new BlockPos(mc.thePlayer);
        Block plate = world.getBlockState(feet).getBlock();
        boolean launchpad = on(Module.LAUNCHER)
            && (plate == Blocks.light_weighted_pressure_plate || plate == Blocks.heavy_weighted_pressure_plate
                || plate == Blocks.stone_pressure_plate)
            && world.getBlockState(feet.down()).getBlock() == Blocks.gold_block;
        if (launchpad && !mc.gameSettings.keyBindSneak.isKeyDown()) {
            net.minecraft.client.settings.KeyBinding.setKeyBindState(mc.gameSettings.keyBindSneak.getKeyCode(), true);
            manualSneak = true;
        } else if (!launchpad) {
            clearSneak();
        }
    }

    private void fastPlace() {
        ItemStack held = mc.thePlayer.getHeldItem();
        int itemMode = controls.value(Option.FAST_PLACE_ITEMS);
        boolean matchesFastPlace = itemMode == 0 || held != null && (itemMode == 1 ? held.getItem() instanceof ItemBlock
            : held.getItem() == Items.snowball || held.getItem() == Items.egg);
        if (on(Module.FAST_PLACE) && matchesFastPlace && !noUseField) {
            try {
                if (rightClick == null) {
                    rightClick = ReflectionHelper.findField(Minecraft.class, "rightClickDelayTimer", "field_71467_ac");
                }
                int delay = controls.value(Option.FAST_PLACE_DELAY);
                if (rightClick.getInt(mc) > delay) {
                    rightClick.setInt(mc, delay);
                }
            } catch (IllegalAccessException | RuntimeException error) {
                noUseField = true;
                mod.warn("Place delay unavailable", error);
            }
        }
    }

    private void clearSneak() {
        if (manualSneak) {
            int key = mc.gameSettings.keyBindSneak.getKeyCode();
            net.minecraft.client.settings.KeyBinding.setKeyBindState(key, RangePractice.physical(mc.gameSettings.keyBindSneak));
            manualSneak = false;
        }
    }

    @SubscribeEvent
    public void onSound(PlaySoundEvent event) {
        if (!mod.engine.inPitWorld() || event.sound == null) {
            return;
        }
        String name = event.sound.getSoundLocation().getResourcePath();
        if (on(Module.SOUND_REMOVER)) {
            int mode = value(Option.TRACKER_SOUND);
            if ((mode != 1 && name.equals("ambient.weather.thunder")) || (mode != 0 && name.startsWith("note."))) {
                event.result = null;
            }
        }
    }

    @SubscribeEvent
    public void onInteract(PlayerInteractEvent event) {
        if (!mod.engine.inPitWorld() || event.entityPlayer != mc.thePlayer
            || event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK || !on(Module.RING_HELPER)
            || value(Option.RING_GUARD) == 0 || event.face == null || ring() == null) {
            return;
        }
        ItemStack held = mc.thePlayer.getHeldItem();
        Block clicked = event.world.getBlockState(event.pos).getBlock();
        BlockPos destination = clicked.isReplaceable(event.world, event.pos) ? event.pos : event.pos.offset(event.face);
        if (held != null && held.getItem() instanceof ItemBlock && !insideRing(destination)) {
            event.setCanceled(true);
            mod.notice("Placement outside the marked ring");
        }
    }

    private void serverCommands() {
        long time = System.currentTimeMillis();
        if (partyInvite != null) {
            if (time >= partyUntil || !on(Module.AUTO_PARTY)) {
                partyInvite = null;
            } else if ((partyStage == 0 || partyStage == 2) && send("/p accept " + partyInvite)) {
                partyStage++;
                return;
            } else if (partyStage == -1 && send("/p leave")) {
                partyStage = 2;
                return;
            }
        }
        String denick = pref("denick-command");
        if (on(Module.AUTO_DENICK) && !denick.isEmpty() && time >= nextDenick && send(denick)) {
            nextDenick = time + 15000;
            return;
        }
        int count = population();
        if (on(Module.PARTY_WARPER) && count > 0 && count < value(Option.LOBBY_CAPACITY) && time >= nextWarp) {
            if (send("/p warp")) {
                nextWarp = time + value(Option.WARP_INTERVAL) * 1000L;
            }
        }
        String lobby = pref("lobby");
        String follow = pref("follow");
        boolean following = on(Module.LOBBY_FOLLOW) && !follow.isEmpty() && !hasPlayer(follow);
        boolean deadLobby = on(Module.DEAD_LOBBY) && count > value(Option.DEAD_POPULATION);
        if ((!following && !deadLobby) || lobby.isEmpty()) {
            hops = 0;
        } else if (count > 0 && hops < 6 && time >= nextCommand && send(lobby)) {
            hops++;
            nextCommand = time + 12000;
        }
    }

    private boolean hasPlayer(String player) {
        for (NetworkPlayerInfo info : mc.getNetHandler().getPlayerInfoMap()) {
            if (player.equalsIgnoreCase(info.getGameProfile().getName())) {
                return true;
            }
        }
        return false;
    }

    private void idle(long now) {
        if (!on(Module.AFK_SCRIPT)) {
            activeUntil = now;
            return;
        }
        if (mc.thePlayer.rotationYaw != idleYaw || mc.thePlayer.rotationPitch != idlePitch
            || mc.thePlayer.movementInput.moveForward != 0 || mc.thePlayer.movementInput.moveStrafe != 0
            || mc.gameSettings.keyBindUseItem.isKeyDown() || mc.gameSettings.keyBindAttack.isKeyDown()) {
            activeUntil = now;
        }
        if (now >= nextIdle && now - activeUntil > value(Option.AFK_SECONDS) * 20L) {
            if (value(Option.AFK_ACTION) == 0) {
                mc.thePlayer.rotationYaw += (now / 20) % 2 == 0 ? 3 : -3;
            } else {
                mc.thePlayer.swingItem();
            }
            nextIdle = now + value(Option.AFK_SECONDS) * 20L;
        }
        idleYaw = mc.thePlayer.rotationYaw;
        idlePitch = mc.thePlayer.rotationPitch;
    }

    private void proximity() {
        if (!on(Module.PROXIMITY)) {
            nearby.clear();
            return;
        }
        int range = value(Option.PROXIMITY_RANGE);
        Set<UUID> current = new HashSet<>();
        for (EntityPlayer player : world.playerEntities) {
            if (enemy(player) && mc.thePlayer.canEntityBeSeen(player)
                && mc.thePlayer.getDistanceSqToEntity(player) <= range * range) {
                current.add(player.getUniqueID());
                if (!nearby.contains(player.getUniqueID())) {
                    boolean venom = PitItems.pantsEnchant(player, "Combo: Venom");
                    mod.chat((venom ? "Venom nearby: " : "Enemy nearby: ") + player.getName());
                    if (nearby.isEmpty() || venom) {
                        mc.thePlayer.playSound("random.orb", .65f, venom ? .65f : 1.1f);
                    }
                }
            }
        }
        nearby.clear();
        nearby.addAll(current);
    }

    void message(String line, byte type) {
        if (type != 2) {
            if (chat.size() >= 200) {
                chat.removeFirst();
            }
            chat.addLast(line);
        }
        if (world == null || world != mc.theWorld || line.isEmpty()) {
            return;
        }
        String lower = line.toLowerCase(Locale.ROOT);
        long now = now();
        int venomSeconds = incomingEffectSeconds(line, true);
        int pinSeconds = incomingEffectSeconds(line, false);
        if (venomSeconds > 0) venomUntil = now + 20L * venomSeconds;
        if (pinSeconds > 0) pinUntil = now + 20L * pinSeconds;
        if (lower.startsWith("your venom wore off") || lower.equals("venom expired") || lower.equals("venom expired!")) {
            venomUntil = 0;
        }
        Matcher effect = OTHER_EFFECT.matcher(line);
        if (effect.matches() && !effect.group(2).equalsIgnoreCase("you")) {
            int seconds = duration(line, 0);
            if (seconds > 0) {
                boolean venom = effect.group(1).equalsIgnoreCase("venom");
                (venom ? venomed : pinned).put(effect.group(2).toLowerCase(Locale.ROOT), now + 20L * seconds);
            }
        }
        Matcher denick = DENICK.matcher(line);
        if (on(Module.AUTO_DENICK) && denick.matches() && denicks.size() < 100) {
            denicks.put(denick.group(1).toLowerCase(Locale.ROOT), denick.group(2));
        }
        Matcher ban = BAN.matcher(line);
        if (on(Module.BAN_DETECTOR) && ban.matches()) {
            mod.chat("Lobby ban: " + (ban.group(1) == null ? ban.group(2) : ban.group(1)));
        }
        Matcher trade = TRADE.matcher(line);
        if (on(Module.SCAMMER_ALERTS) && trade.matches()) {
            String name = trade.group(1) == null ? trade.group(2) : trade.group(1);
            if (listed("scammers", name)) {
                mod.chat("Trade warning: " + name + " is on your scammer list");
                mc.thePlayer.playSound("random.orb", .7f, .55f);
            }
        }
        if (type != 2 && line.startsWith("KILL! on ")) {
            chatKills++;
            Matcher reward = GOLD.matcher(line);
            if (reward.find()) {
                double received = Double.parseDouble(reward.group(1).replace(",", ""));
                if (Double.isFinite(received)) {
                    chatKillGold += received;
                }
            }
            if (on(Module.KILL_EFFECTS)) {
                mc.thePlayer.playSound("random.levelup", .55f, 1.25f);
                for (int i = 0; i < 8; i++) {
                    world.spawnParticle(EnumParticleTypes.VILLAGER_HAPPY, mc.thePlayer.posX + (i % 3 - 1) * .45,
                        mc.thePlayer.posY + 1.5 + i * .07, mc.thePlayer.posZ + (i / 3 - 1) * .45, 0, .1, 0);
                }
            }
        }
        Matcher reported = LIFESTEAL.matcher(line);
        if (reported.matches()) {
            healed += Double.parseDouble(reported.group(1)) * (lower.contains("heart") ? 2 : 1);
        }
        for (String part : line.split("\\R")) {
            if (type != 2) {
                String activation = ownMegastreak(part.trim(), mc.thePlayer.getName(), streak > 0 || chatKills > 0);
                if (!activation.isEmpty()) megastreak = activation;
            }
            trackEvent(part.trim(), now);
        }
        mod.combat.status(line);
        Matcher invite = INVITE.matcher(line);
        if (type != 2 && on(Module.AUTO_PARTY)) {
            if (invite.matches() && listed("party", invite.group(1))) {
                partyInvite = invite.group(1);
                partyUntil = System.currentTimeMillis() + 12000;
                partyStage = 0;
            } else if (partyInvite != null && partyStage == 1 && (lower.startsWith("you are already in a party")
                || lower.startsWith("you must leave your current party"))) {
                partyStage = -1;
            }
        }
        if (on(Module.AUTO_MATH) && (type == 1 || line.regionMatches(true, 0, "QUICK MATHS", 0, 11))) {
            Matcher maths = MATH.matcher(line);
            if (maths.matches()) {
                String answer = solve(maths.group(1));
                if (answer != null) {
                    send(answer);
                }
            }
        }
    }

    private void syncDisplay(long tick) {
        display = PitDisplay.read(mc);
        if (display.streak >= 0) {
            boolean hadDisplay = lastDisplayedCount >= 0;
            boolean reset = hadDisplay && display.streak < lastDisplayedCount;
            if (reset) {
                finishStreak();
            }
            int credited = hadDisplay && !reset ? wholeKills(streak, display.streak) : 0;
            setStreak(display.streak, credited);
            lastDisplayedStreak = tick;
            lastDisplayedCount = display.streak;
        } else if (chatKills > 0 && (lastDisplayedStreak < 0 || tick - lastDisplayedStreak > DISPLAY_STREAK_GRACE)) {
            setStreak(streak + chatKills, chatKills);
        }
        chatKills = 0;
        if (display.megastreak != null) megastreak = display.megastreak;
        if (display.streakGold >= 0) {
            gold += knowsStreakGold ? Math.max(0, display.streakGold - streakGold) : chatKillGold;
            streakGold = display.streakGold;
            knowsStreakGold = true;
        } else if (chatKillGold > 0) {
            gold += chatKillGold;
            streakGold += chatKillGold;
            knowsStreakGold = true;
        }
        chatKillGold = 0;
    }

    static int wholeKills(double previous, double current) {
        return Math.max(0, (int) Math.floor(current - previous + 1e-6));
    }

    private void setStreak(double value, int credited) {
        double previous = streak;
        streak = value;
        if (credited > 0) {
            kills += credited;
            mod.engine.recordPitKills(credited);
            mod.combat.eggKills(credited);
            int every = value(Option.STREAK_INTERVAL);
            if (on(Module.AUTO_STREAK) && value(Option.STREAK_NOTICE) == 1 && controls.chat
                && Math.floor(previous / every) < Math.floor(streak / every)) {
                mod.chat("Pit streak " + streakText(streak) + "  |  Best " + streakText(bestStreak()));
            }
        }
        int milestone = value(Option.MEGASTREAK_GOAL);
        if (milestone > 0 && streak >= milestone && !reachedMilestone) {
            reachedMilestone = true;
            if (credited > 0 && (on(Module.STREAK_INFO) || on(Module.AUTO_STREAK) && value(Option.STREAK_NOTICE) == 1)) {
                mod.chat("Megastreak milestone: " + streakText(streak));
            }
        }
    }

    double streak() { return streak; }

    boolean knowsStreak() { return streak > 0 || display.streak >= 0; }

    double bestStreak() { return Math.max(streak, bestStreak); }

    static String streakText(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    String displayedEvent() {
        return display.event.isEmpty() ? "" : display.event
            + (display.remaining < 0 ? "" : "  " + eventTime(display.remaining * 20L));
    }

    static String ownMegastreak(String line, String player, boolean streaking) {
        Matcher activation = MEGASTREAK_ACTIVATION.matcher(line);
        if (activation.matches()) {
            String subject = activation.group(1);
            boolean own = subject == null ? streaking : subject.equalsIgnoreCase("you") || subject.equalsIgnoreCase(player);
            return own ? activation.group(2).trim() : "";
        }
        Matcher personal = PERSONAL_MEGASTREAK.matcher(line);
        return streaking && personal.matches() ? personal.group(1) : "";
    }

    private boolean featherSwap(long now) {
        if (!on(Module.FEATHER_SWAP) || mod.combat.paused() || mc.thePlayer.isUsingItem() || now < nextFeatherSwap
            || value(Option.FEATHER_PAUSE_BEAST) == 1 && beastActive(display, events, now)) {
            return false;
        }
        ItemStack stored = mc.thePlayer.inventory.getStackInSlot(FEATHER_STORAGE);
        ItemStack held = mc.thePlayer.inventory.getStackInSlot(FEATHER_HOTBAR);
        boolean active = !megastreak.isEmpty();
        if (PitItems.funkyFeather(active ? held : stored) && !PitItems.funkyFeather(active ? stored : held)
            && mod.items.canSwap() && !mod.items.locked(FEATHER_HOTBAR)
            && mod.items.swapReady(Module.FEATHER_SWAP, active)) {
            nextFeatherSwap = now + 10;
            return mod.items.swapInventorySlotToHotbar(FEATHER_STORAGE, FEATHER_HOTBAR);
        }
        return false;
    }

    static boolean beastActive(PitDisplay display, Map<String, Long> events, long now) {
        if (display.eventKnown) {
            return "Beast".equalsIgnoreCase(display.event) && display.remaining != 0;
        }
        for (Map.Entry<String, Long> event : events.entrySet()) {
            String name = event.getKey();
            if (event.getValue() > now && (name.equalsIgnoreCase("major Beast ends") || name.equalsIgnoreCase("Beast ends"))) {
                return true;
            }
        }
        return false;
    }

    static int incomingEffectSeconds(String line, boolean venom) {
        line = line.replace('’', '\'').replaceFirst("(?i)\\byou've been ", "you have been ");
        return (venom ? SELF_VENOM : SELF_PIN).matcher(line).matches() ? duration(line, 0) : 0;
    }

    private void trackEvent(String line, long now) {
        updateEvents(events, line, now, Instant.now().getEpochSecond(), mod.engine.currentPitServer());
        if (events.size() > 24) {
            events.remove(java.util.Collections.max(events.keySet(), java.util.Comparator.comparingLong(events::get)));
        }
    }

    static void updateEvents(Map<String, Long> events, String line, long now, long epochSeconds, String server) {
        Matcher ended = EVENT_ENDED.matcher(line);
        if (ended.matches()) {
            String event = ended.group(1) == null ? ended.group(2) : ended.group(1);
            removeEvent(events, event, " starts");
            removeEvent(events, event, " ends");
            return;
        }
        Matcher started = EVENT_STARTED.matcher(line);
        if (started.matches()) {
            String event = started.group(2);
            removeEvent(events, event, " starts");
            if (started.group(1).equalsIgnoreCase("major")) {
                int estimatedSeconds = pitClassicEventSeconds(server, event);
                String key = "major " + event + " ends";
                if (estimatedSeconds > 0 && events.keySet().stream().noneMatch(key::equalsIgnoreCase)) {
                    events.put(key, now + estimatedSeconds * 20L);
                }
            }
            return;
        }
        Matcher notice = EVENT.matcher(line);
        if (!notice.matches()) {
            notice = SCHEDULE.matcher(line);
            if (!notice.matches()) {
                notice = SHORT_EVENT.matcher(line);
                if (!notice.matches()) return;
            }
        }
        String kind = notice.group(1);
        String event = notice.group(2).trim();
        String mode = notice.group(3);
        boolean ending = mode.regionMatches(true, 0, "end", 0, 3) || mode.equalsIgnoreCase("for");
        String suffix = ending ? " ends" : " starts";
        long time = eventSeconds(mode, notice.group(4), epochSeconds);
        if (time > 0 && time <= 7 * 86400) {
            if (ending) removeEvent(events, event, " starts");
            removeEvent(events, event, suffix);
            events.put((kind == null ? "" : kind.toLowerCase(Locale.ROOT) + " ") + event + suffix, now + time * 20);
        }
    }

    private static void removeEvent(Map<String, Long> events, String event, String suffix) {
        String name = event.trim() + suffix;
        events.keySet().removeIf(key -> key.equalsIgnoreCase(name)
            || key.equalsIgnoreCase("major " + name) || key.equalsIgnoreCase("minor " + name));
    }

    private static int pitClassicEventSeconds(String server, String event) {
        if (!server.equals("pitclassic.net") && !server.equals("pitclassic.net:25565")) return 0;
        if ("Rage Pit".equalsIgnoreCase(event)) return 4 * 60;
        return "Beast".equalsIgnoreCase(event) ? 5 * 60 : 0;
    }

    private void readEventMenu(long now) {
        if (!(mc.currentScreen instanceof GuiChest)
            || !(((GuiChest) mc.currentScreen).inventorySlots instanceof ContainerChest)) {
            eventMenu = null;
            return;
        }
        if (mc.currentScreen == eventMenu) {
            return;
        }
        IInventory inventory = ((ContainerChest) ((GuiChest) mc.currentScreen).inventorySlots).getLowerChestInventory();
        String title = StringUtils.stripControlCodes(inventory.getDisplayName().getUnformattedText());
        if (!"Pit Supporter: /events".equals(title.trim())) {
            return;
        }
        Set<Map.Entry<String, Long>> upcoming = new LinkedHashSet<>();
        for (int i = 0; i < inventory.getSizeInventory(); i++) {
            for (String line : PitItems.lore(inventory.getStackInSlot(i))) {
                Map.Entry<String, Long> event = menuEvent(line, now);
                if (event != null) {
                    upcoming.add(event);
                }
            }
        }
        if (!upcoming.isEmpty()) {
            menuEvents.clear();
            menuEvents.addAll(upcoming);
            eventMenu = mc.currentScreen;
        }
    }

    static Map.Entry<String, Long> menuEvent(String line, long now) {
        Matcher event = MENU_EVENT.matcher(line);
        if (!event.matches()) {
            return null;
        }
        int days = event.group(1) == null ? 0 : Integer.parseInt(event.group(1));
        int hours = event.group(2) == null ? 0 : Integer.parseInt(event.group(2));
        int minutes = event.group(3) == null ? 0 : Integer.parseInt(event.group(3));
        String name = event.group(4).trim();
        long remaining = ((days * 24L + hours) * 60 + minutes) * 60;
        return remaining > 0 && remaining <= 7 * 86400 && !name.isEmpty()
            ? new AbstractMap.SimpleImmutableEntry<>(name + " starts", now + remaining * 20) : null;
    }

    private static String eventTime(long ticks) {
        long remaining = (ticks + 19) / 20;
        if (remaining >= 86400) {
            return remaining / 86400 + "d " + remaining % 86400 / 3600 + "h";
        }
        if (remaining >= 3600) {
            return remaining / 3600 + "h " + remaining % 3600 / 60 + "m";
        }
        return remaining >= 60 ? remaining / 60 + "m " + remaining % 60 + "s" : remaining + "s";
    }

    static long eventSeconds(String mode, String text, long epochSeconds) {
        if (mode.equalsIgnoreCase("at")) {
            try {
                return OffsetDateTime.parse(text.trim()).toEpochSecond() - epochSeconds;
            } catch (DateTimeParseException ignored) {
                return 0;
            }
        }
        Matcher hours = HOURS.matcher(text);
        return duration(text, 0) + (hours.find() ? Integer.parseInt(hours.group(1)) * 3600 : 0);
    }

    private void loadStreaks(String server) {
        if (server.equals(streakServer)) {
            return;
        }
        streakServer = server;
        streakHistory.clear();
        bestStreak = 0;
        try {
            for (String record : mod.store.loadStreaks(server).split("\\n")) {
                if (STREAK_HISTORY_COUNT.matcher(record).matches()) {
                    double count = Double.parseDouble(record);
                    if (count <= Integer.MAX_VALUE) {
                        bestStreak = Math.max(bestStreak, count);
                    }
                    continue;
                }
                String[] fields = record.split("\\|", -1);
                if (fields.length == 4 && STREAK_HISTORY_COUNT.matcher(fields[0]).matches()
                    && fields[1].matches("-|[0-9]+(?:\\.[0-9]+)?") && fields[2].matches("\\d{4}-\\d{2}-\\d{2}")
                    && fields[3].matches("[A-Za-z0-9 _'-]{0,32}")) {
                    double count = Double.parseDouble(fields[0]);
                    if (count > 0 && count <= Integer.MAX_VALUE) {
                        streakHistory.addLast(record);
                        bestStreak = Math.max(bestStreak, count);
                        if (streakHistory.size() == 10) {
                            break;
                        }
                    }
                }
            }
        } catch (IOException error) {
            mod.warn("Couldn't read streak history", error);
        }
    }

    private void finishStreak() {
        if (streak > 0 && !streakServer.isEmpty()) {
            String earnings = knowsStreakGold ? String.format(Locale.ROOT, "%.0f", streakGold) : "-";
            streakHistory.addFirst(String.format(Locale.ROOT, "%s|%s|%s|%s", streakText(streak), earnings,
                java.time.LocalDate.now(java.time.ZoneOffset.UTC), megastreak));
            bestStreak = Math.max(bestStreak, streak);
            if (streakHistory.size() > 10) {
                streakHistory.removeLast();
            }
            try {
                mod.store.saveStreaks(streakServer, streakText(bestStreak) + "\n" + String.join("\n", streakHistory));
            } catch (IOException error) {
                mod.warn("Couldn't save streak history", error);
            }
        }
        streak = 0;
        streakGold = 0;
        knowsStreakGold = false;
        chatKills = 0;
        chatKillGold = 0;
        megastreak = "";
        reachedMilestone = false;
    }

    private long lastSend;

    private boolean send(String message) {
        if (System.currentTimeMillis() - lastSend < 1500 || message.isEmpty() || message.length() > 100) {
            return false;
        }
        lastSend = System.currentTimeMillis();
        mc.thePlayer.sendChatMessage(message);
        return true;
    }

    private static int duration(String text, int fallback) {
        Matcher seconds = DURATION.matcher(text);
        Matcher minutes = MINUTES.matcher(text);
        int time = (seconds.find() ? Integer.parseInt(seconds.group(1)) : 0)
            + (minutes.find() ? Integer.parseInt(minutes.group(1)) * 60 : 0);
        return time > 0 ? time : fallback;
    }

    static String solve(String expression) {
        if (expression.length() > 70) {
            return null;
        }
        try {
            Arithmetic parser = new Arithmetic(expression.replace(" ", "").replace('x', '*').replace('X', '*')
                .replace('×', '*').replace('÷', '/').replace('−', '-'));
            double answer = parser.sum();
            if (parser.index != parser.text.length() || !Double.isFinite(answer) || Math.abs(answer) > 1.e9) {
                return null;
            }
            return java.math.BigDecimal.valueOf(answer).setScale(6, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
        } catch (IllegalArgumentException error) {
            return null;
        }
    }

    private static final class Arithmetic {
        final String text;
        int index;

        Arithmetic(String text) {
            this.text = text;
        }

        double sum() {
            double value = product();
            while (index < text.length()) {
                if (take('+')) {
                    value += product();
                } else if (take('-')) {
                    value -= product();
                } else {
                    break;
                }
            }
            return value;
        }

        private double product() {
            double value = factor();
            while (index < text.length()) {
                if (take('*')) {
                    value *= factor();
                } else if (take('/')) {
                    value /= factor();
                } else if (take('%')) {
                    value %= factor();
                } else {
                    break;
                }
            }
            return value;
        }

        private double factor() {
            if (take('+')) {
                return factor();
            }
            if (take('-')) {
                return -factor();
            }
            if (take('(')) {
                double value = sum();
                if (!take(')')) {
                    throw new IllegalArgumentException();
                }
                return value;
            }
            int start = index;
            while (index < text.length() && "0123456789.".indexOf(text.charAt(index)) >= 0) {
                index++;
            }
            return Double.parseDouble(text.substring(start, index));
        }

        private boolean take(char token) {
            if (index < text.length() && text.charAt(index) == token) {
                index++;
                return true;
            }
            return false;
        }
    }

    boolean configure(String[] args) {
        if (args.length == 0) {
            return false;
        }
        String key = args[0].toLowerCase(Locale.ROOT);
        String value = String.join(" ", Arrays.copyOfRange(args, 1, args.length)).trim();
        if (value.length() > 100 || value.contains("\n") || value.contains("\r") || value.indexOf('§') >= 0) {
            return false;
        }
        switch (key) {
            case "clear":
                return clearPreference(value.toLowerCase(Locale.ROOT));
            case "confirm":
            case "cancel":
                return answerClear(value, key.equals("confirm"));
            case "protect":
                if (!value.isEmpty() || !mod.engine.inPitWorld()) {
                    return false;
                }
                mod.items.toggleProtection(false);
                return true;
            case "streaks":
                if (!value.isEmpty()) {
                    return false;
                }
                if (streakHistory.isEmpty()) {
                    mod.chat("No completed streaks yet");
                }
                for (String record : streakHistory) {
                    String[] fields = record.split("\\|", -1);
                    mod.chat(fields[2] + "  |  Streak " + fields[0]
                        + ("-".equals(fields[1]) ? "" : "  |  " + fields[1] + " gold")
                        + (fields[3].isEmpty() ? "" : "  |  " + fields[3]));
                }
                return true;
            case "spawn":
            case "ring":
                if (args.length != 1 || mc.thePlayer == null) {
                    return false;
                }
                BlockPos pos = new BlockPos(mc.thePlayer);
                value = pos.getX() + "," + pos.getY() + "," + pos.getZ();
                break;
            case "party":
            case "scammers":
                if (!value.isEmpty() && !value.matches("[\\w, ]{1,100}")) {
                    return false;
                }
                value = value.toLowerCase(Locale.ROOT).replaceAll("[ ,]+", ",");
                break;
            case "modchat-command":
                if (!value.isEmpty() && !value.matches("/[A-Za-z][\\w-]*(?: [\\w-]+){0,4}")) {
                    return false;
                }
                break;
            case "follow":
                if (!value.isEmpty() && !PLAYER.matcher(value).matches()) {
                    return false;
                }
                break;
            case "lobby":
                if (!value.isEmpty() && !value.matches("/(?:play|server|lobby|hub)(?: [\\w-]+){0,5}")) {
                    return false;
                }
                break;
            case "modchat":
                String command = pref("modchat-command");
                if (value.isEmpty() || command.isEmpty() || !on(Module.MOD_CHAT)
                    || command.length() + value.length() + 1 > 100) {
                    return false;
                }
                if (!send(command + " " + value)) {
                    mod.notice("Wait to send again");
                }
                return true;
            case "alias":
                if (!value.isEmpty() && !PLAYER.matcher(value).matches()) {
                    return false;
                }
                break;
            case "rank":
            case "level":
            case "prestige":
                if (!value.isEmpty()) {
                    String[] parts = value.split("\\s*->\\s*", -1);
                    if (parts.length != 2 || parts[0].isEmpty() || parts[1].isEmpty()
                        || parts[0].length() > 32 || parts[1].length() > 32) {
                        return false;
                    }
                    value = parts[0] + " -> " + parts[1];
                }
                break;
            case "name":
                return configureItemName(value);
            case "chat":
                if (value.isEmpty()) {
                    return false;
                }
                search(value);
                return true;
            default: return false;
        }
        if (value.isEmpty()) requestClear(key, null, key);
        else savePreference(key, value, key);
        return true;
    }

    private boolean clearPreference(String key) {
        if (!CLEARABLE.contains(key)) return false;
        if (key.equals("name")) return configureItemName("");
        if (key.equals("protect")) mod.items.toggleProtection(true);
        else requestClear(key, null, key);
        return true;
    }

    private boolean configureItemName(String input) {
        ItemStack held = mc.thePlayer.getHeldItem();
        if (held == null) {
            mod.chat("Hold the item you want to rename");
            return true;
        }
        String key = PitItems.aliasKey(held);
        if (input.isEmpty() || input.equalsIgnoreCase("clear")) {
            requestClear(key, PitItems.legacyAliasKey(held), "the alias for " + PitItems.name(held));
            return true;
        }
        String color = "";
        String name = input;
        String[] parts = input.split("\\s+", 3);
        if (parts[0].equalsIgnoreCase("--color")) {
            if (parts.length == 1) {
                showItemNameColors();
                return true;
            }
            color = PitItems.aliasColor(parts[1]);
            if (color.isEmpty()) {
                mod.chat("Unknown color. Use /pittools name --color to pick one.");
                return true;
            }
            if (parts.length > 2) {
                name = parts[2];
            } else {
                String current = PitItems.itemAlias(controls.pitPreferences, held);
                name = current.isEmpty() ? PitItems.name(held) : StringUtils.stripControlCodes(current);
            }
        }
        String alias = color + PitItems.aliasFormatting(name);
        if (StringUtils.stripControlCodes(alias).trim().isEmpty()) {
            mod.chat("Enter a name with at least one visible character");
            return true;
        }
        savePreference(key, alias, "item name " + PitItems.aliasTitle(alias));
        if (!on(Module.ITEM_NAMES)) mod.chat("Enable Custom Item Names in Player to display your aliases");
        return true;
    }

    private void showItemNameColors() {
        IChatComponent palette = new ChatComponentText("Choose an item name color ");
        for (EnumChatFormatting color : EnumChatFormatting.values()) {
            if (!color.isColor()) continue;
            String name = color.name().toLowerCase(Locale.ROOT);
            ChatComponentText choice = new ChatComponentText("[" + name.replace('_', ' ') + "]");
            choice.getChatStyle().setColor(color == EnumChatFormatting.BLACK ? EnumChatFormatting.DARK_GRAY : color)
                .setChatClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/pittools name --color " + name + " "));
            palette.appendSibling(choice).appendText(" ");
        }
        mod.chat(palette);
    }

    private void savePreference(String key, String value, String label) {
        if (pendingClear != null && pendingClear.key.equals(key)) pendingClear = null;
        controls.pitPreferences.setProperty(key, value);
        mod.save();
        mod.chat("Saved " + label);
    }

    void requestClear(String key, String fallback, String label) {
        pendingClear = null;
        Properties preferences = controls.pitPreferences;
        String stored = preferences.getProperty(key);
        String inherited = fallback == null ? null : preferences.getProperty(fallback);
        String effective = stored == null ? inherited : stored;
        if (effective == null || effective.isEmpty()) {
            mod.chat("There is no saved value to clear for " + label);
            return;
        }
        pendingClear = new PendingClear(key, stored, fallback, inherited, label, mc.theWorld, mc.thePlayer, System.nanoTime());
        String token = pendingClear.token;
        IChatComponent prompt = new ChatComponentText("Clear " + label + "? ")
            .appendSibling(clearButton("[Confirm]", "/pittools confirm " + token, EnumChatFormatting.GREEN))
            .appendText(" ")
            .appendSibling(clearButton("[Cancel]", "/pittools cancel " + token, EnumChatFormatting.GRAY))
            .appendText(" or type /pittools confirm within 20 seconds.");
        mod.chat(prompt);
    }

    private static ChatComponentText clearButton(String label, String command, EnumChatFormatting color) {
        ChatComponentText button = new ChatComponentText(label);
        button.getChatStyle().setColor(color).setChatClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command));
        return button;
    }

    private boolean answerClear(String token, boolean confirmed) {
        PendingClear request = pendingClear;
        if (request == null || !token.isEmpty() && !token.equals(request.token)) {
            mod.chat("No matching clear request");
            return true;
        }
        pendingClear = null;
        if (!confirmed) {
            mod.chat("Clear canceled");
        } else if (!request.apply(controls.pitPreferences, mc.theWorld, mc.thePlayer, System.nanoTime())) {
            mod.chat("This clear request expired or the setting changed. Request it again.");
        } else {
            mod.save();
            mod.chat("Cleared " + request.label);
        }
        return true;
    }

    static final class PendingClear {
        final String key, token, label;
        private final String stored, fallback, inherited;
        private final World world;
        private final EntityPlayer player;
        private final long created;

        PendingClear(String key, String stored, String fallback, String inherited, String label,
                     World world, EntityPlayer player, long created) {
            this.key = key;
            this.stored = stored;
            this.fallback = fallback;
            this.inherited = inherited;
            this.label = label;
            this.world = world;
            this.player = player;
            this.created = created;
            token = Long.toHexString(created);
        }

        boolean apply(Properties preferences, World world, EntityPlayer player, long now) {
            if (this.world != world || this.player != player || now - created >= TimeUnit.SECONDS.toNanos(20)
                || !Objects.equals(stored, preferences.getProperty(key))
                || fallback != null && !Objects.equals(inherited, preferences.getProperty(fallback))) {
                return false;
            }
            if (inherited != null && !inherited.isEmpty()) {
                preferences.setProperty(key, "");
            } else {
                preferences.remove(key);
            }
            return true;
        }
    }

    @SubscribeEvent
    public void addChatSearch(GuiScreenEvent.InitGuiEvent.Post event) {
        if (mod.engine.inPitWorld() && event.gui.getClass() == GuiChat.class) {
            searchButton = new GuiButton(-1423, event.gui.width - 47, event.gui.height - 25, 45, 13, "Search");
            event.buttonList.add(searchButton);
        }
    }

    @SubscribeEvent
    public void openChatSearch(GuiScreenEvent.ActionPerformedEvent.Pre event) {
        if (event.button == searchButton && mod.engine.inPitWorld()) {
            event.setCanceled(true);
            mc.displayGuiScreen(new GuiChat("/pittools chat "));
        }
    }

    private boolean identityActive() {
        if (!on(Module.NAME_CHANGER)) {
            return false;
        }
        for (String field : IDENTITY_FIELDS) {
            if (!pref(field).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static Pattern identityToken(String token) {
        return Pattern.compile("(?i)(?:(?<![a-z0-9_])|(?<=§[0-9a-fk-or]))" + Pattern.quote(token) + "(?![a-z0-9_])");
    }

    private boolean ownNameIn(String text) {
        return identityToken(mc.thePlayer.getName()).matcher(StringUtils.stripControlCodes(text)).find();
    }

    String maskText(String text, boolean ownContext) {
        if (!ownContext || !identityActive()) {
            return text;
        }
        String alias = pref("alias");
        if (!alias.isEmpty()) {
            text = identityToken(mc.thePlayer.getName()).matcher(text).replaceAll(Matcher.quoteReplacement(alias));
        }
        for (int i = 1; i < IDENTITY_FIELDS.length; i++) {
            String[] replacement = pref(IDENTITY_FIELDS[i]).split(" -> ", 2);
            if (replacement.length == 2) {
                text = identityToken(replacement[0]).matcher(text).replaceAll(Matcher.quoteReplacement(replacement[1]));
            }
        }
        return text;
    }

    IChatComponent maskChat(IChatComponent source) {
        return identityActive() && ownNameIn(source.getUnformattedText()) ? maskComponent(source) : source;
    }

    private IChatComponent maskComponent(IChatComponent source) {
        IChatComponent copy;
        if (source instanceof ChatComponentText) {
            copy = new ChatComponentText(maskText(((ChatComponentText) source).getChatComponentText_TextValue(), true));
        } else if (source instanceof ChatComponentTranslation) {
            ChatComponentTranslation translation = (ChatComponentTranslation) source;
            Object[] args = translation.getFormatArgs().clone();
            for (int i = 0; i < args.length; i++) {
                if (args[i] instanceof IChatComponent) {
                    args[i] = maskComponent((IChatComponent) args[i]);
                } else if (args[i] instanceof String) {
                    args[i] = maskText((String) args[i], true);
                }
            }
            copy = new ChatComponentTranslation(translation.getKey(), args);
        } else {
            return source.createCopy();
        }
        copy.setChatStyle(source.getChatStyle().createShallowCopy());
        for (IChatComponent sibling : source.getSiblings()) {
            copy.appendSibling(maskComponent(sibling));
        }
        return copy;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void maskOverlay(RenderGameOverlayEvent.Pre event) {
        if ((event.type != RenderGameOverlayEvent.ElementType.PLAYER_LIST && event.type != RenderGameOverlayEvent.ElementType.ALL)
            || !mod.engine.inPitWorld()) {
            return;
        }
        if (event.type == RenderGameOverlayEvent.ElementType.PLAYER_LIST) {
            maskTabRows();
        } else if (GuiIngameForge.renderObjective && identityActive()) {
            GuiIngameForge.renderObjective = false;
            maskedScoreboard = true;
        }
    }

    private void maskTabRows() {
        if (mc.getNetHandler() == null) return;
        restoreTabRows();
        boolean disguise = identityActive();
        UUID ownId = mc.thePlayer.getUniqueID();
        for (NetworkPlayerInfo info : mc.getNetHandler().getPlayerInfoMap()) {
            boolean maskOwn = disguise && ownId.equals(info.getGameProfile().getId());
            IChatComponent original = info.getDisplayName();
            IChatComponent replacement;
            if (original == null) {
                ScorePlayerTeam team = info.getPlayerTeam();
                if (!maskOwn && (team == null || !hasTabStar(team.getColorPrefix()) && !hasTabStar(team.getColorSuffix()))) continue;
                String name = ScorePlayerTeam.formatPlayerName(team, info.getGameProfile().getName());
                replacement = new ChatComponentText(withoutTabStars(maskText(name, maskOwn)));
            } else if (maskOwn) {
                replacement = cleanTabName(maskComponent(original));
            } else {
                replacement = cleanTabNames.computeIfAbsent(original, PitGameplay::cleanTabName);
            }
            if (replacement != original) {
                originalTabNames.put(info, original);
                info.setDisplayName(replacement);
            }
        }
    }

    private static boolean hasTabStar(String name) {
        return name.indexOf('✪') >= 0 || name.indexOf('★') >= 0 || name.indexOf('☆') >= 0;
    }

    static String withoutTabStars(String name) {
        return hasTabStar(name) ? TAB_STAR.matcher(name).replaceAll("$1").trim() : name;
    }

    static IChatComponent cleanTabName(IChatComponent source) {
        String name = source.getFormattedText();
        String cleaned = withoutTabStars(name);
        return cleaned.equals(name) ? source : new ChatComponentText(cleaned);
    }

    private void restoreTabRows() {
        if (originalTabNames.isEmpty()) return;
        originalTabNames.forEach(NetworkPlayerInfo::setDisplayName);
        originalTabNames.clear();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void restoreOverlay(RenderGameOverlayEvent.Post event) {
        if (event.type == RenderGameOverlayEvent.ElementType.PLAYER_LIST) {
            restoreTabRows();
        } else if (event.type == RenderGameOverlayEvent.ElementType.ALL) {
            restoreTabRows();
            if (maskedScoreboard) {
                GuiIngameForge.renderObjective = true;
                maskedScoreboard = false;
                drawScoreboard(event.resolution.getScaledWidth(), event.resolution.getScaledHeight());
            }
        }
    }

    private void drawScoreboard(int width, int height) {
        Scoreboard board = mc.theWorld.getScoreboard();
        ScorePlayerTeam team = board.getPlayersTeam(mc.thePlayer.getName());
        int color = team == null ? -1 : team.getChatFormat().getColorIndex();
        ScoreObjective objective = color < 0 ? null : board.getObjectiveInDisplaySlot(3 + color);
        if (objective == null) {
            objective = board.getObjectiveInDisplaySlot(1);
        }
        if (objective == null) {
            return;
        }
        List<Score> rows = new ArrayList<>(board.getSortedScores(objective));
        rows.removeIf(row -> row.getPlayerName() == null || row.getPlayerName().startsWith("#"));
        rows = rows.subList(Math.max(0, rows.size() - 15), rows.size());
        String title = maskText(objective.getDisplayName(), true);
        List<String> names = new ArrayList<>();
        int longest = mc.fontRendererObj.getStringWidth(title);
        for (Score row : rows) {
            String name = maskText(ScorePlayerTeam.formatPlayerName(board.getPlayersTeam(row.getPlayerName()), row.getPlayerName()), true);
            names.add(name);
            longest = Math.max(longest, mc.fontRendererObj.getStringWidth(name + ": " + row.getScorePoints()));
        }
        int rowHeight = mc.fontRendererObj.FONT_HEIGHT;
        int right = width - 2;
        int left = right - longest - 2;
        int top = height / 2 - rows.size() * rowHeight * 2 / 3;
        Gui.drawRect(left, top - rowHeight, right, top, 0x60000000);
        mc.fontRendererObj.drawString(title, left + (right - left - mc.fontRendererObj.getStringWidth(title)) / 2,
            top - rowHeight, 0xffffffff);
        for (int i = 0; i < rows.size(); i++) {
            int y = top + i * rowHeight;
            Gui.drawRect(left, y, right, y + rowHeight, 0x50000000);
            mc.fontRendererObj.drawString(names.get(rows.size() - 1 - i), left + 1, y, 0xffffffff);
            String points = Integer.toString(rows.get(rows.size() - 1 - i).getScorePoints());
            mc.fontRendererObj.drawString(points, right - mc.fontRendererObj.getStringWidth(points), y, 0xffff5555);
        }
    }

    private void search(String query) {
        String needle = query.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (Iterator<String> it = chat.descendingIterator(); it.hasNext() && matches.size() < 8;) {
            String line = it.next();
            if (line.toLowerCase(Locale.ROOT).contains(needle)) {
                matches.add(0, line);
            }
        }
        if (matches.isEmpty()) {
            mod.chat("No matching Pit chat");
        } else {
            for (String line : matches) {
                mod.chat(maskText(line, ownNameIn(line)));
            }
        }
    }

    void addHud(List<String> lines) {
        if (mc.theWorld != world || world == null || mc.thePlayer == null) {
            return;
        }
        long now = now();
        if (on(Module.HEALTH_COUNTER)) {
            lines.add(String.format(Locale.ROOT, "Health %.1f + %.1f absorption", mc.thePlayer.getHealth(), mc.thePlayer.getAbsorptionAmount()));
        }
        if (on(Module.POTION_HUD)) {
            for (PotionEffect effect : mc.thePlayer.getActivePotionEffects()) {
                if (effect.getPotionID() >= 0 && effect.getPotionID() < Potion.potionTypes.length) {
                    lines.add(net.minecraft.util.StatCollector.translateToLocal(effect.getEffectName()) + " "
                        + (effect.getAmplifier() + 1) + " " + Potion.getDurationString(effect));
                }
            }
        }
        if (on(Module.VENOM_TIMER) && venomUntil > now) {
            lines.add("Venom " + seconds(venomUntil - now));
        }
        if (on(Module.PIN_TIMER) && pinUntil > now) {
            lines.add("Pinned " + seconds(pinUntil - now));
        }
        if (on(Module.PAPARAZZI) && paparazziWindow()) {
            lines.add("Paparazzi: event ending soon");
        }
        if (on(Module.LIFESTEAL)) {
            lines.add(String.format(Locale.ROOT, "Lifesteal %.1f HP", healed));
        }
        if (on(Module.SOLITUDE)) {
            EntityPlayer center = solitudeCenter();
            int close = 0;
            for (EntityPlayer player : world.playerEntities) {
                if (player != center && !player.isSpectator() && center.getDistanceSqToEntity(player) <= 49) {
                    close++;
                }
            }
            lines.add("Solitude " + close + " within 7 blocks");
        }
        if (on(Module.LOBBY_COUNT)) {
            lines.add("Lobby " + population() + " players");
        }
        if (on(Module.MID_COUNT) && ring() != null) {
            int count = 0;
            for (EntityPlayer player : world.playerEntities) {
                if (insideRing(new BlockPos(player))) {
                    count++;
                }
            }
            lines.add("Mid " + count + " players");
        }
        if (on(Module.STREAK_INFO)) {
            String current = knowsStreak() ? streakText(streak) + "/" + value(Option.STREAK_GOAL) : "—";
            lines.add("Streak " + current + (knowsStreakGold
                ? String.format(Locale.ROOT, "  |  %.0f/%d gold", streakGold, value(Option.STREAK_GOLD)) : ""));
            lines.add("Best streak " + streakText(bestStreak()));
            if (display.bounty > 0) {
                lines.add(String.format(Locale.ROOT, "Bounty %,.0fg", display.bounty));
            } else if (display.bountied) {
                lines.add("Bountied");
            }
            int milestone = value(Option.MEGASTREAK_GOAL);
            if (!megastreak.isEmpty()) {
                lines.add("Megastreak: " + megastreak);
            } else if (milestone > 0 && knowsStreak()) {
                lines.add("Megastreak milestone " + streakText(Math.min(streak, milestone)) + "/" + milestone);
            }
        }
        if (on(Module.STAT_TRACKER)) {
            lines.add(String.format(Locale.ROOT, "Kills %d  |  Deaths %d  |  %.0f gold", kills, deaths, gold));
        }
        if (on(Module.EVENT_LIST)) {
            if (!display.event.isEmpty()) lines.add(displayedEvent());
            Stream.concat(events.entrySet().stream(), menuEvents.stream())
                .filter(event -> event.getValue() > now && !event.getKey().equalsIgnoreCase("major " + display.event + " ends"))
                .sorted(Map.Entry.comparingByValue())
                .limit(8).forEach(event -> lines.add(event.getKey() + " " + eventTime(event.getValue() - now)));
        }
        if (on(Module.PLAYER_GROUPS)) {
            group(lines, "Friends", p -> !enemy(p));
            group(lines, "Enemies", this::enemy);
            group(lines, "Regularity", p -> PitItems.pantsEnchant(p, "Regularity"));
            group(lines, "Venom", p -> PitItems.pantsEnchant(p, "Combo: Venom"));
            group(lines, "Dark", p -> PitItems.darkPants(p.getCurrentArmor(1)));
            group(lines, "Bounty Hunters", this::bountyHunter);
        }
        mod.combat.addHud(lines);
    }

    EntityPlayer solitudeCenter() {
        Entity entity = mc.objectMouseOver == null ? null : mc.objectMouseOver.entityHit;
        return entity instanceof EntityPlayer ? (EntityPlayer) entity : mc.thePlayer;
    }

    private void group(List<String> lines, String label, java.util.function.Predicate<EntityPlayer> belongs) {
        List<String> names = new ArrayList<>();
        for (EntityPlayer player : world.playerEntities) {
            if (player != mc.thePlayer && !player.isSpectator() && belongs.test(player)) {
                names.add(player.getName());
            }
        }
        if (!names.isEmpty()) {
            names.sort(String.CASE_INSENSITIVE_ORDER);
            lines.add(label + " " + String.join(", ", names.subList(0, Math.min(3, names.size())))
                + (names.size() > 3 ? " +" + (names.size() - 3) : ""));
        }
    }

    boolean enemy(EntityPlayer player) {
        return player != mc.thePlayer && !player.isSpectator() && !mc.thePlayer.isOnSameTeam(player)
            && !mod.hud.isPicked(player.getUniqueID());
    }

    boolean bountyHunter(EntityPlayer player) {
        if (bountyHunterName(player.getDisplayName()) || player.getTeam() instanceof ScorePlayerTeam
            && bountyHunterTeam((ScorePlayerTeam) player.getTeam())) {
            return true;
        }
        NetworkPlayerInfo info = mc.getNetHandler() == null ? null : mc.getNetHandler().getPlayerInfo(player.getUniqueID());
        if (info == null) {
            return false;
        }
        ScorePlayerTeam team = info.getPlayerTeam();
        return bountyHunterName(info.getDisplayName()) || team != null && bountyHunterTeam(team);
    }

    private static boolean bountyHunterTeam(ScorePlayerTeam team) {
        return BOUNTY_HUNTER.matcher(StringUtils.stripControlCodes(team.getColorPrefix() + " " + team.getColorSuffix())).find();
    }

    private static boolean bountyHunterName(IChatComponent name) {
        return name != null && BOUNTY_HUNTER.matcher(StringUtils.stripControlCodes(name.getUnformattedText())).find();
    }

    boolean paparazziWindow() {
        if (!display.event.isEmpty() && display.remaining >= 0) {
            return MAJOR_EVENT_NAMES.matcher(display.event).matches() && display.remaining > 0 && display.remaining <= 15;
        }
        long now = now();
        for (String name : events.keySet()) {
            long end = events.get(name);
            if (name.startsWith("major ") && name.endsWith(" ends") && end > now && end - now <= 15 * 20) {
                return true;
            }
        }
        return false;
    }

    boolean inSpawn() {
        BlockPos spawn = point("spawn");
        return on(Module.SPAWN_GUARD) && spawn != null
            && mc.thePlayer.getDistanceSqToCenter(spawn) <= Math.pow(value(Option.SPAWN_RADIUS), 2);
    }

    BlockPos ring() {
        return point("ring");
    }

    boolean insideRing(BlockPos pos) {
        BlockPos center = ring();
        if (center == null) {
            return false;
        }
        double dx = pos.getX() - center.getX();
        double dz = pos.getZ() - center.getZ();
        int radius = value(Option.RING_RADIUS);
        return Math.abs(pos.getY() - center.getY()) <= 8 && dx * dx + dz * dz <= radius * radius;
    }

    private BlockPos point(String key) {
        String[] coordinates = pref(key).split(",");
        if (coordinates.length == 3) {
            try {
                return new BlockPos(Integer.parseInt(coordinates[0]), Integer.parseInt(coordinates[1]), Integer.parseInt(coordinates[2]));
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private int population() {
        return mc.getNetHandler() == null ? 0 : mc.getNetHandler().getPlayerInfoMap().size();
    }

    private long now() {
        return mc.theWorld.getTotalWorldTime();
    }

    String pref(String key) {
        return controls.pitPreferences.getProperty(key, "");
    }

    private boolean listed(String key, String name) {
        return Arrays.asList(pref(key).split(",")).contains(name.toLowerCase(Locale.ROOT));
    }

    String realName(EntityPlayer player) {
        if (!on(Module.AUTO_DENICK)) {
            return "";
        }
        String name = player.getName().toLowerCase(Locale.ROOT);
        return denicks.getOrDefault(name, pref("denick." + name));
    }

    String playerStatus(EntityPlayer player) {
        String name = player.getName().toLowerCase(Locale.ROOT);
        long now = now();
        long pin = pinned.getOrDefault(name, 0L) - now;
        long venom = venomed.getOrDefault(name, 0L) - now;
        return (on(Module.PIN_TIMER) && pin > 0 ? " §ePinned " + seconds(pin) : "")
            + (on(Module.VENOM_TIMER) && venom > 0 ? " §dVenom " + seconds(venom) : "");
    }

    static String seconds(long ticks) {
        return Math.max(0, (ticks + 19) / 20) + "s";
    }

    private boolean on(Module module) {
        return controls.active(module);
    }

    private int value(Option option) {
        return controls.value(option);
    }
}
