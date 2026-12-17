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
import net.minecraft.init.Items;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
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

public final class PitGameplay {
    static final List<String> CLEARABLE = Collections.unmodifiableList(Arrays.asList(
        "spawn", "ring", "party", "follow", "lobby", "modchat-command", "alias", "rank",
        "level", "prestige", "name", "friends", "enemies", "scammers", "protect"));
    private static final String ONECLIENT_DISCONNECTED =
        "org.polyfrost.polyplus.client.gui.screens.connection.DisconnectedShellScreen";
    private static final Pattern PLAYER = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final String CHAT_PLAYER = "(?:\\[[^]\\r\\n]{1,32}\\]\\s*)*([A-Za-z0-9_]{1,16})";
    private static final Pattern INVITE = Pattern.compile(
        "^(?:(?:PARTY(?: INVITE)?[!:]\\s*)?" + CHAT_PLAYER
            + " has invited you to (?:join )?(?:their|the) party\\b|Party invitation from " + CHAT_PLAYER + "\\b)",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern PARTY_ACCEPT = Pattern.compile("(?i)^/(?:p|party) accept ([a-z0-9_]{1,16})$");
    private static final Pattern SERVER_COMMAND = Pattern.compile("(?i)/[a-z][a-z0-9_:-]*(?: [a-z0-9_.:/-]+){0,5}");
    private static final Pattern MATH = Pattern.compile("^(?:QUICK MATHS!?[!: ]+(?:Solve:\\s*)?|Solve: )([0-9 .+*/%^()xX×÷−-]{3,70})(?:\\s*=\\s*\\?)?\\s*$", Pattern.CASE_INSENSITIVE);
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
        "^MEGASTREAK[!: ]+(?:your )?(Overdrive|Beast(?:mode)?|Hermit|Highlander|Grand Finale|Uber(?:streak)?(?:[ -](?:100|200|300|400))?|To the Moon|Magnum Opus)[!.]?$",
        Pattern.CASE_INSENSITIVE);
    private static final int FEATHER_HOTBAR = 8;
    private static final int FEATHER_STORAGE = 27 + FEATHER_HOTBAR;
    private static final int DISPLAY_STREAK_GRACE = 40;
    private static final int DISPLAY_RESET_CONFIRM_TICKS = 10;
    private static final Pattern STREAK_HISTORY_COUNT = Pattern.compile("\\d{1,10}(?:\\.\\d{1,2})?");
    private static final Pattern MAJOR_EVENT_NAMES = Pattern.compile(
        "Rage Pit|Beast|Robbery|Team Deathmatch|Spire|Pizza|Raffle|Blockhead|Squads", Pattern.CASE_INSENSITIVE);
    private static final Pattern BOUNTY_HUNTER = Pattern.compile("\\bbounty[ _-]+hunters?\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern SELF_VENOM = Pattern.compile("^(?:(?:venom[!:]\\s*you (?:have been |were |are |got )(?:venomed|poisoned))|you (?:have been |were |are |got )venomed)\\b.*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern SELF_PIN = Pattern.compile("^(?:pin down[!:]\\s*)?you (?:have been |were |are |got )pinned(?: down)?\\b.*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern OTHER_EFFECT = Pattern.compile("^(VENOM|PIN DOWN)[!:]\\s*(?:you (?:have )?(?:venomed|pinned(?: down)?) |)(?:\\[[^]]+\\] )?(\\w{1,16}) (?:was (?:venomed|pinned(?: down)?) )?for\\b.*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern DENICK = Pattern.compile("^DENICK[!: ]+([\\w]{1,16}) (?:is|->) ([\\w]{1,16})[.!]?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern BAN = Pattern.compile("^(?:BAN[!: ]+|WATCHDOG[!: ]+(?:banned )?)([\\w]{1,16})(?:\\s+was banned)?[.!]?$|^([\\w]{1,16}) was banned[.!]?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern TRADE = Pattern.compile(
        "^(?:(?:TRADE[!:]\\s*)?" + CHAT_PLAYER + " has sent you a trade request\\b"
            + "|You (?:sent|have sent) a trade request to " + CHAT_PLAYER + "(?![a-z0-9_]))",
        Pattern.CASE_INSENSITIVE);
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
    private long streakDropSince = -1;
    private int chatKills;
    private double chatKillGold;
    private boolean knowsStreakGold;
    private String streakServer = "";
    private final MegastreakState megastreak = new MegastreakState();
    private boolean reachedMilestone;
    private boolean wasDead, paparazziNotified, reconnectTried;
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
    private String partyInvite, partyAccept;
    private boolean partySent;
    private String mathPrompt;
    private long mathUntil;
    private long partyUntil, nextDenick;
    private Field rightClick, jumpTicks, particleLayers;
    private boolean particleFilterUnavailable;
    private boolean noUseField, noJumpField;
    private PendingClear pendingClear;
    private PitIdentity identity;

    PitGameplay(Minecraft mc, RangePractice mod) {
        this.mc = mc;
        this.mod = mod;
        controls = mod.controls;
    }

    void tick() {
        restoreTabRows();
        identity = null;
        if (maskedScoreboard) {
            GuiIngameForge.renderObjective = true;
            maskedScoreboard = false;
        }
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
            venomUntil = pinUntil = activeUntil = nextIdle = nextFeatherSwap = checkFeatherAt = 0;
            nextWarp = 0;
            nextDenick = 0;
            partyInvite = mathPrompt = null;
            paparazziNotified = wasDead = false;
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
        if (!dead) {
            syncDisplay(now);
            filterParticles();
        }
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
        if (!dead && !mc.thePlayer.isSpectator()) clickCarePackage(false);
        if (dead || mc.thePlayer.isSpectator() || mc.currentScreen != null || mod.overlay.cameraActive() || !mc.inGameHasFocus) {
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

    @SuppressWarnings("unchecked")
    private void filterParticles() {
        boolean night = value(Option.POTION_HIDE_NIGHT_VISION) == 1;
        boolean smoke = on(Module.HIDE_PANTS_SMOKE);
        if ((!night && !smoke) || particleFilterUnavailable || mc.effectRenderer == null) return;
        try {
            if (particleLayers == null) {
                particleLayers = ReflectionHelper.findField(net.minecraft.client.particle.EffectRenderer.class,
                    "fxLayers", "field_78876_b");
            }
            List<net.minecraft.client.particle.EntityFX>[][] layers =
                (List<net.minecraft.client.particle.EntityFX>[][]) particleLayers.get(mc.effectRenderer);
            List<EntityPlayer> wearers = new ArrayList<>();
            if (smoke) {
                for (EntityPlayer player : world.playerEntities) {
                    if (mc.thePlayer.getDistanceSqToEntity(player) < 48 * 48
                        && PitItems.pantsEnchant(player, "Got To Go Fast")) wearers.add(player);
                }
            }
            for (List<net.minecraft.client.particle.EntityFX> layer : layers[0]) {
                layer.removeIf(particle -> night && nightVisionParticle(particle)
                    || particle instanceof net.minecraft.client.particle.EntitySmokeFX
                        && wearers.stream().anyMatch(player -> particle.getDistanceSqToEntity(player) < 2.25));
            }
        } catch (ReflectiveOperationException | RuntimeException error) {
            particleFilterUnavailable = true;
            mod.warn("Particle filters unavailable", error);
        }
    }

    private static boolean nightVisionParticle(net.minecraft.client.particle.EntityFX particle) {
        if (!(particle instanceof net.minecraft.client.particle.EntitySpellParticleFX)) return false;
        int tint = net.minecraft.potion.Potion.nightVision.getLiquidColor();
        return Math.round(particle.getRedColorF() * 255) == (tint >> 16 & 255)
            && Math.round(particle.getGreenColorF() * 255) == (tint >> 8 & 255)
            && Math.round(particle.getBlueColorF() * 255) == (tint & 255);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onSound(PlaySoundEvent event) {
        if (!mod.engine.inPitWorld() || event.sound == null) {
            return;
        }
        if (event.result == null) return;
        String name = event.result.getSoundLocation().getResourcePath();
        if (on(Module.SOUND_REMOVER)) {
            int mode = value(Option.TRACKER_SOUND);
            if ((mode != 1 && (name.equals("ambient.weather.thunder") || name.equals("entity.lightning.thunder")
                || name.equals("ambient.weather.lightning.impact"))) || (mode != 0 && (name.startsWith("note.") || name.startsWith("block.note.")))) {
                event.result = null;
            }
        }
    }

    @SubscribeEvent
    public void onInteract(PlayerInteractEvent event) {
        if (!mod.engine.inPitWorld() || event.entityPlayer != mc.thePlayer
            || event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK || !on(Module.RING_HELPER)
            || value(Option.RING_GUARD) == 0 || event.face == null) {
            return;
        }
        if (ring() == null) {
            if (dev.range.practice.foxtrot.Misc.RingHelper.instance.shouldBlockPlacement(event.pos, event.face)) {
                event.setCanceled(true);
                mod.notice("Placement on the ring boundary");
            }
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
            if (time >= partyUntil || !listed("party", partyInvite)) {
                partyInvite = null;
            } else if (on(Module.AUTO_PARTY) && !partySent && send(partyAccept)) {
                partySent = true;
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
        if (mc.getNetHandler() == null) return false;
        for (NetworkPlayerInfo info : mc.getNetHandler().getPlayerInfoMap()) {
            IChatComponent displayName = info.getDisplayName();
            if (player.equalsIgnoreCase(info.getGameProfile().getName())
                || displayName != null && player.equalsIgnoreCase(PitIdentity.tabName(displayName.getFormattedText()))) {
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

    void message(String line, byte type, IChatComponent component) {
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
        if ((on(Module.AUTO_DENICK) || on(Module.HUD_NICKED) || on(Module.NAMETAGS)) && denick.matches() && denicks.size() < 100) {
            denicks.put(denick.group(1).toLowerCase(Locale.ROOT), denick.group(2));
        }
        Matcher ban = BAN.matcher(line);
        if (on(Module.BAN_DETECTOR) && ban.matches()) {
            mod.chat("Lobby ban: " + (ban.group(1) == null ? ban.group(2) : ban.group(1)));
        }
        Matcher trade = TRADE.matcher(line);
        if (type != 2 && on(Module.SCAMMER_ALERTS) && trade.find()) {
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
        }
        Matcher reported = LIFESTEAL.matcher(line);
        if (reported.matches()) {
            healed += Double.parseDouble(reported.group(1)) * (lower.contains("heart") ? 2 : 1);
        }
        for (String part : line.split("\\R")) {
            if (type != 2) {
                String activation = ownMegastreak(part.trim(), mc.thePlayer.getName(), streak > 0 || chatKills > 0);
                if (!activation.isEmpty()) megastreak.activate(activation);
            }
            trackEvent(part.trim(), now);
        }
        mod.combat.status(line);
        if (type != 2 && (on(Module.AUTO_PARTY) || controls.manualKeys.get(Module.AUTO_PARTY) != 0)) {
            String inviter = partyInviter(line);
            if (!inviter.isEmpty() && listed("party", inviter)
                && (!inviter.equalsIgnoreCase(partyInvite) || System.currentTimeMillis() >= partyUntil)) {
                partyInvite = inviter;
                partyAccept = partyAccept(inviter, component);
                partyUntil = System.currentTimeMillis() + 12000;
                partySent = false;
            } else if (partyInvite != null && partySent && (lower.startsWith("you are already in a party")
                || lower.startsWith("you must leave your current party"))) {
                partyInvite = null;
                mod.chat("Auto Party kept your current party");
            }
        }
        if ((on(Module.AUTO_MATH) || controls.manualKeys.get(Module.AUTO_MATH) != 0) && (type == 1 || line.regionMatches(true, 0, "QUICK MATHS", 0, 11))) {
            Matcher maths = MATH.matcher(line);
            if (maths.matches()) {
                mathPrompt = maths.group(1);
                mathUntil = System.currentTimeMillis() + 12000;
                if (on(Module.AUTO_MATH)) mod.foxtrot.solveMath(mathPrompt);
            }
        }
    }

    static String partyInviter(String line) {
        for (String row : line.split("\\R")) {
            Matcher invite = INVITE.matcher(row.trim());
            if (invite.find()) return invite.group(1) == null ? invite.group(2) : invite.group(1);
        }
        return "";
    }

    static String partyAccept(String player, IChatComponent message) {
        for (IChatComponent part : message) {
            ClickEvent click = part.getChatStyle().getChatClickEvent();
            if (click == null || click.getAction() != ClickEvent.Action.RUN_COMMAND) continue;
            Matcher command = PARTY_ACCEPT.matcher(click.getValue());
            if (command.matches() && player.equalsIgnoreCase(command.group(1))) return click.getValue();
        }
        return "/p accept " + player;
    }

    private void syncDisplay(long tick) {
        display = PitDisplay.read(mc);
        if (display.streak >= 0) {
            boolean hadDisplay = lastDisplayedCount >= 0;
            boolean lowerCount = hadDisplay && display.streak < lastDisplayedCount;
            if (lowerCount && streakDropSince < 0) streakDropSince = tick;
            boolean reset = lowerCount && tick - streakDropSince >= DISPLAY_RESET_CONFIRM_TICKS;
            if (reset) finishStreak();
            if (reset || !lowerCount) {
                streakDropSince = -1;
                int credited = hadDisplay && !reset ? wholeKills(streak, display.streak) : 0;
                setStreak(display.streak, credited);
                lastDisplayedCount = display.streak;
            }
            lastDisplayedStreak = tick;
        } else {
            streakDropSince = -1;
            if (chatKills > 0 && (lastDisplayedStreak < 0 || tick - lastDisplayedStreak > DISPLAY_STREAK_GRACE)) {
                setStreak(streak + chatKills, chatKills);
            }
        }
        chatKills = 0;
        megastreak.updateDisplay(display.megastreak, tick);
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

    double bounty() { return display.bounty; }

    boolean knowsStreak() { return streak > 0 || display.streak >= 0; }

    double bestStreak() { return Math.max(streak, bestStreak); }

    static String streakText(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    Map<String, Long> upcomingEvents() {
        Map<String, Long> upcoming = new HashMap<>(events);
        for (Map.Entry<String, Long> entry : menuEvents) {
            upcoming.merge(entry.getKey(), entry.getValue(), Math::min);
        }
        long tick = now();
        long millis = System.currentTimeMillis();
        upcoming.values().removeIf(end -> end <= tick);
        upcoming.replaceAll((name, end) -> millis + (end - tick) * 50L);
        return upcoming;
    }

    long venomRemainingMillis() {
        return Math.max(0, venomUntil - now()) * 50L;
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

    static final class MegastreakState {
        String name = "";
        private boolean activeOnDisplay;
        private long inactiveSince = -1;

        boolean active() {
            return !name.isEmpty();
        }

        void activate(String activation) {
            name = activation;
            activeOnDisplay = false;
            inactiveSince = -1;
        }

        void updateDisplay(String state, long tick) {
            if (state == null) {
                inactiveSince = -1;
            } else if (!state.isEmpty()) {
                if (name.isEmpty() || !state.equalsIgnoreCase("active")) name = state;
                activeOnDisplay = true;
                inactiveSince = -1;
            } else if (activeOnDisplay) {
                // A chat activation takes precedence until the display has shown it as active.
                if (inactiveSince < 0) inactiveSince = tick;
                if (tick - inactiveSince >= DISPLAY_RESET_CONFIRM_TICKS) activate("");
            }
        }
    }

    private boolean storeFeather() {
        return featherMegastreakComplete(megastreak.name, streak) || pauseDuringBeast(Option.FEATHER_PAUSE_BEAST);
    }

    static int featherAlert(ItemStack[] armor, ItemStack[] inventory, int mode, boolean store) {
        boolean suited = mode == 2, weapon = mode != 1, carried = false;
        for (ItemStack equipment : armor) {
            if (PitItems.mystic(equipment)) { suited = true; break; }
        }
        if (!suited) return 0;
        for (int i = 0; i < 9; i++) {
            ItemStack item = inventory[i];
            carried |= PitItems.funkyFeather(item);
            if (!weapon && item != null && (item.getItem() instanceof net.minecraft.item.ItemSword
                || item.getItem() instanceof net.minecraft.item.ItemBow)) weapon = PitItems.mystic(item);
        }
        return !weapon || carried != store ? 0 : store ? -1 : 1;
    }

    private int featherAlert;
    private long checkFeatherAt;
    int featherWarning() {
        if (!on(Module.FEATHER_WARNING) || !mod.engine.inPitWorld() || !mc.thePlayer.isEntityAlive()
            || mc.thePlayer.isSpectator() || mc.currentScreen != null || mod.items.inventoryInputLocked()) return 0;
        long tick = now();
        if (tick >= checkFeatherAt || tick + 5 < checkFeatherAt) {
            checkFeatherAt = tick + 5;
            featherAlert = featherAlert(mc.thePlayer.inventory.armorInventory, mc.thePlayer.inventory.mainInventory,
                value(Option.FEATHER_SET), storeFeather());
        }
        return featherAlert;
    }

    private boolean featherSwap(long now) {
        if (!on(Module.FEATHER_SWAP) || mod.combat.paused() || mc.thePlayer.isUsingItem() || now < nextFeatherSwap) {
            return false;
        }
        ItemStack stored = mc.thePlayer.inventory.getStackInSlot(FEATHER_STORAGE);
        ItemStack held = mc.thePlayer.inventory.getStackInSlot(FEATHER_HOTBAR);
        boolean active = storeFeather();
        if (PitItems.funkyFeather(active ? held : stored) && !PitItems.funkyFeather(active ? stored : held)
            && mod.items.canSwap() && !mod.items.locked(FEATHER_HOTBAR)
            && mod.items.swapReady(Module.FEATHER_SWAP, active)) {
            boolean started = mod.items.swapInventorySlotToHotbar(Module.FEATHER_SWAP, FEATHER_STORAGE, FEATHER_HOTBAR,
                () -> nextFeatherSwap = now() + 10);
            if (started) nextFeatherSwap = now + 20;
            return started;
        }
        return false;
    }

    static boolean featherMegastreakComplete(String name, double displayedStreak) {
        if (name.isEmpty()) return false;
        if (!name.matches("(?i)uber(?:streak)?(?:[ -](?:100|200|300|400))?")) return true;
        return displayedStreak >= 400 || name.matches("(?i)uber(?:streak)?[ -]400");
    }

    boolean pauseDuringBeast(Option option) {
        return value(option) == 1 && world != null && world == mc.theWorld && beastActive(display, events, now());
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
                java.time.LocalDate.now(java.time.ZoneOffset.UTC), megastreak.name));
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
        streakDropSince = -1;
        megastreak.activate("");
        reachedMilestone = false;
    }

    void runMacro(Module module) {
        String key = module == Module.CHAT_MACRO ? "macro" : module == Module.CHAT_MACRO_TWO ? "macro2" : "macro3";
        String text = pref(key);
        if (!text.isEmpty()) send(text);
    }

    private long nextCareClick;

    boolean manualScreen(Module module) {
        if (module == Module.CARE_PACKAGE && mc.currentScreen instanceof net.minecraft.client.gui.inventory.GuiChest
            && mc.thePlayer != null && !mod.combat.paused()) {
            clickCarePackage(true);
            return true;
        }
        if (module == Module.AUTO_RECONNECT && lastServer != null && mc.currentScreen != null
            && (mc.currentScreen instanceof GuiDisconnected || ONECLIENT_DISCONNECTED.equals(mc.currentScreen.getClass().getName()))) {
            reconnectTried = true;
            mc.displayGuiScreen(new GuiConnecting(new GuiMultiplayer(new net.minecraft.client.gui.GuiMainMenu()), mc, lastServer));
            return true;
        }
        return false;
    }

    boolean manual(Module module) {
        switch (module) {
            case PARTY_WARPER: return send("/p warp");
            case LOBBY_FOLLOW: return send(pref("lobby"));
            case AUTO_PARTY:
                if (partyInvite == null || partySent || System.currentTimeMillis() >= partyUntil || !listed("party", partyInvite)) return false;
                return partySent = send(partyAccept);
            case AUTO_MATH:
                if (mathPrompt == null || System.currentTimeMillis() >= mathUntil) return false;
                dev.range.practice.foxtrot.Misc.AutoQuickMath.instance.solveNow(mathPrompt);
                mathPrompt = null;
                return true;
            case FEATHER_SWAP:
                if (!PitItems.funkyFeather(mc.thePlayer.inventory.getStackInSlot(FEATHER_STORAGE))
                    && !PitItems.funkyFeather(mc.thePlayer.inventory.getStackInSlot(FEATHER_HOTBAR))) return false;
                return mod.items.swapInventorySlotToHotbar(module, FEATHER_STORAGE, FEATHER_HOTBAR,
                    () -> nextFeatherSwap = now() + 100);
            default: return false;
        }
    }

    private void clickCarePackage(boolean manual) {
        if (!manual && !on(Module.CARE_PACKAGE) || !(mc.currentScreen instanceof net.minecraft.client.gui.inventory.GuiChest)
            || !(mc.thePlayer.openContainer instanceof net.minecraft.inventory.ContainerChest)
            || mc.thePlayer.inventory.getItemStack() != null || mod.items.inventoryInputLocked()) return;
        net.minecraft.inventory.ContainerChest chest = (net.minecraft.inventory.ContainerChest) mc.thePlayer.openContainer;
        net.minecraft.inventory.IInventory loot = chest.getLowerChestInventory();
        if (!StringUtils.stripControlCodes(loot.getDisplayName().getUnformattedText()).toLowerCase(Locale.ROOT)
            .contains("care package")) return;
        long time = System.currentTimeMillis();
        if (time < nextCareClick) return;
        for (int index = 0; index < loot.getSizeInventory(); index++) {
            if (loot.getStackInSlot(index) != null && mod.items.quickMoveCareLoot(chest.getSlot(index))) {
                nextCareClick = time + value(Option.LOOT_DELAY);
                return;
            }
        }
        if (value(Option.LOOT_KEEP_OPEN) == 0) mc.thePlayer.closeScreen();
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

    boolean configure(String[] args) {
        if (args.length == 0) {
            return false;
        }
        String subcommand = args[0].toLowerCase(Locale.ROOT);
        String key = canonicalSetting(subcommand);
        String value = String.join(" ", Arrays.copyOfRange(args, 1, args.length)).trim();
        if (value.length() > 100 || value.contains("\n") || value.contains("\r") || value.indexOf('§') >= 0) {
            return false;
        }
        switch (key) {
            case "clear":
                return clearPreference(canonicalSetting(value.toLowerCase(Locale.ROOT)));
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
                        + (fields[1].equals("-") ? "" : "  |  " + fields[1] + "g")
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
                if (!value.isEmpty()) {
                    value = playerList(value);
                    if (value.isEmpty()) {
                        mod.chat("Enter Minecraft usernames separated by commas or spaces");
                        return true;
                    }
                }
                break;
            case "follow":
                if (!value.isEmpty() && !PLAYER.matcher(value).matches()) {
                    return false;
                }
                break;
            case "lobby":
            case "modchat-command":
                if (!value.isEmpty()) {
                    value = value.replaceAll(" +", " ");
                    if (!validServerCommand(value)) {
                        mod.chat("Enter a slash command handled by your Pit server");
                        return true;
                    }
                }
                break;
            case "modchat":
                return sendModChat(value);
            case "macro": case "macro2": case "macro3":
                if (value.length() > 100) {
                    mod.chat("Chat macros are limited to 100 characters");
                } else if (value.isEmpty()) {
                    requestClear(key, null, key);
                } else {
                    savePreference(key, value, key + " saved");
                }
                return true;
            case "alias":
                if (!subcommand.equals("alias") && value.equalsIgnoreCase("hide")) value = "Player";
                if (!value.isEmpty() && !PLAYER.matcher(value).matches()) {
                    mod.chat("Enter a display name of up to 16 letters, numbers, or underscores, or use /pittools nick hide");
                    return true;
                }
                break;
            case "rank":
            case "level":
            case "prestige":
                if (!value.isEmpty()) {
                    value = PitIdentity.setting(key, value);
                    if (value.isEmpty()) {
                        mod.chat("Enter /pittools " + key + " DISPLAY or /pittools " + key + " CURRENT -> DISPLAY");
                        return true;
                    }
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
        else {
            if (Arrays.asList(IDENTITY_FIELDS).contains(key) && !on(Module.NAME_CHANGER)) {
                if (controls.toggle(Module.NAME_CHANGER)) mod.chat("Name Changer enabled");
                else mod.chat("Unlock and enable Name Changer in Player to see your display changes");
            }
            savePreference(key, value, key + " " + value);
        }
        return true;
    }

    static String canonicalSetting(String name) {
        switch (name) {
            case "nick": case "nickname": return "alias";
            case "pres": return "prestige";
            default: return name;
        }
    }

    static String playerList(String text) {
        Set<String> names = new LinkedHashSet<>();
        for (String name : text.split("[ ,]+")) {
            if (name.isEmpty()) continue;
            if (!PLAYER.matcher(name).matches()) return "";
            names.add(name.toLowerCase(Locale.ROOT));
        }
        return String.join(",", names);
    }

    static boolean validServerCommand(String command) {
        return SERVER_COMMAND.matcher(command).matches()
            && !command.matches("(?i)/(?:pittools|autostreak)(?: .*)?");
    }

    private boolean sendModChat(String message) {
        String command = pref("modchat-command");
        if (message.isEmpty()) mod.chat("Use /pittools modchat MESSAGE");
        else if (!validServerCommand(command)) mod.chat("Set the server command with /pittools modchat-command /COMMAND");
        else if (!on(Module.MOD_CHAT)) mod.chat("Enable Mod Chat in Player before sending");
        else if (command.length() + message.length() + 1 > 100) mod.chat("The message and server command must fit in 100 characters");
        else if (!send(command + " " + message)) mod.chat("Wait a moment and try again");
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
        identity = null;
        controls.pitPreferences.setProperty(key, value);
        if (key.equals("follow") || key.equals("lobby")) hops = 0;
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
            identity = null;
            mod.foxtrot.refreshRelationships();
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
        if (mod.engine.inPitWorld() && event.gui instanceof GuiChat) {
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

    private PitIdentity identity() {
        if (identity == null) {
            NetworkPlayerInfo own = mc.getNetHandler() == null ? null : mc.getNetHandler().getPlayerInfo(mc.thePlayer.getUniqueID());
            IChatComponent tab = own == null ? null : own.getDisplayName();
            String name = tab != null ? tab.getFormattedText()
                : own == null ? "" : ScorePlayerTeam.formatPlayerName(own.getPlayerTeam(), mc.thePlayer.getName());
            identity = new PitIdentity(controls.pitPreferences, mc.thePlayer.getName(), name, display.nick);
        }
        return identity;
    }

    String maskOwnName(String text) {
        return identityActive() ? identity().ownRow(text) : text;
    }

    String maskHudText(String text) {
        return identityActive() ? identity().chatText(text) : text;
    }

    IChatComponent maskChat(IChatComponent source) {
        return identityActive() ? identity().chatComponent(source) : source;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void maskOverlay(RenderGameOverlayEvent.Pre event) {
        if ((event.type != RenderGameOverlayEvent.ElementType.PLAYER_LIST && event.type != RenderGameOverlayEvent.ElementType.ALL)
            || !mod.engine.inPitWorld()) {
            return;
        }
        if (event.type == RenderGameOverlayEvent.ElementType.PLAYER_LIST) {
            maskTabRows();
        } else if (GuiIngameForge.renderObjective && !mc.gameSettings.hideGUI && identityActive()
            && PitDisplay.sidebarObjective(mc.theWorld.getScoreboard(), mc.thePlayer) != null) {
            GuiIngameForge.renderObjective = false;
            maskedScoreboard = true;
        }
    }

    private void maskTabRows() {
        if (mc.getNetHandler() == null) return;
        restoreTabRows();
        boolean disguise = identityActive();
        PitIdentity activeIdentity = disguise ? identity() : null;
        UUID ownId = mc.thePlayer.getUniqueID();
        for (NetworkPlayerInfo info : mc.getNetHandler().getPlayerInfoMap()) {
            boolean maskOwn = disguise && ownId.equals(info.getGameProfile().getId());
            IChatComponent original = info.getDisplayName();
            IChatComponent replacement;
            if (original == null) {
                ScorePlayerTeam team = info.getPlayerTeam();
                if (!maskOwn && (team == null || !hasTabStar(team.getColorPrefix()) && !hasTabStar(team.getColorSuffix()))) continue;
                String name = ScorePlayerTeam.formatPlayerName(team, info.getGameProfile().getName());
                replacement = new ChatComponentText(withoutTabStars(maskOwn ? activeIdentity.ownRow(name) : name));
            } else if (maskOwn) {
                replacement = new ChatComponentText(withoutTabStars(activeIdentity.ownRow(original.getFormattedText())));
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
        if (mc.thePlayer == null || mc.theWorld == null) return;
        Scoreboard board = mc.theWorld.getScoreboard();
        ScoreObjective objective = PitDisplay.sidebarObjective(board, mc.thePlayer);
        if (objective == null) {
            return;
        }
        List<Score> rows = new ArrayList<>(board.getSortedScores(objective));
        rows.removeIf(row -> row.getPlayerName() == null || row.getPlayerName().startsWith("#"));
        rows = rows.subList(Math.max(0, rows.size() - 15), rows.size());
        PitIdentity mask = identity();
        String title = mask.sidebarRow(objective.getDisplayName());
        List<String> names = new ArrayList<>();
        List<String> points = new ArrayList<>();
        int levelRow = -1;
        boolean hasPrestige = false;
        int longest = mc.fontRendererObj.getStringWidth(title);
        for (int i = rows.size() - 1; i >= 0; i--) {
            Score row = rows.get(i);
            String label = ScorePlayerTeam.formatPlayerName(board.getPlayersTeam(row.getPlayerName()), row.getPlayerName());
            String plain = StringUtils.stripControlCodes(label).trim().toLowerCase(Locale.ROOT);
            if (plain.startsWith("level:")) levelRow = names.size();
            if (plain.startsWith("prestige:")) hasPrestige = true;
            names.add(mask.sidebarRow(label));
            points.add(Integer.toString(row.getScorePoints()));
        }
        if (!hasPrestige && levelRow >= 0 && !mask.insertedPrestige().isEmpty()) {
            names.add(levelRow, "§fPrestige: §e" + mask.insertedPrestige());
            points.add(levelRow, "");
        }
        int size = Math.min(names.size(), 15);
        for (int i = 0; i < size; i++) {
            longest = Math.max(longest, mc.fontRendererObj.getStringWidth(names.get(i) + "  " + points.get(i)));
        }
        int rowHeight = mc.fontRendererObj.FONT_HEIGHT;
        int right = width - 2;
        int left = right - longest - 2;
        int top = height / 2 - size * rowHeight * 2 / 3;
        Gui.drawRect(left, top - rowHeight, right, top, 0x60000000);
        mc.fontRendererObj.drawString(title, left + (right - left - mc.fontRendererObj.getStringWidth(title)) / 2,
            top - rowHeight, 0xffffffff);
        for (int i = 0; i < size; i++) {
            int y = top + i * rowHeight;
            Gui.drawRect(left, y, right, y + rowHeight, 0x50000000);
            mc.fontRendererObj.drawString(names.get(i), left + 1, y, 0xffffffff);
            String score = points.get(i);
            mc.fontRendererObj.drawString(score, right - mc.fontRendererObj.getStringWidth(score), y, 0xffff5555);
        }
    }

    private void search(String query) {
        String needle = query.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (Iterator<String> it = chat.descendingIterator(); it.hasNext() && matches.size() < 8;) {
            String line = it.next();
            String visible = identityActive() ? identity().chatText(line) : line;
            if (line.toLowerCase(Locale.ROOT).contains(needle) || visible.toLowerCase(Locale.ROOT).contains(needle)) {
                matches.add(0, visible);
            }
        }
        if (matches.isEmpty()) {
            mod.chat("No matching Pit chat");
        } else {
            for (String line : matches) {
                mod.chat(line);
            }
        }
    }

    static boolean hasHudModules(Controls controls) {
        return controls.active(Module.HEALTH_COUNTER) || controls.active(Module.PIN_TIMER)
            || controls.active(Module.PAPARAZZI) || controls.active(Module.LIFESTEAL)
            || controls.active(Module.SOLITUDE) || controls.active(Module.MID_COUNT)
            || controls.active(Module.INCOMING_DAMAGE) || controls.active(Module.STREAK_INFO) || controls.active(Module.PLAYER_GROUPS)
            || controls.active(Module.COOLDOWNS) || controls.active(Module.DAMAGE_COUNTER)
            || controls.active(Module.PROC_TICKS);
    }

    void addHud(List<String> lines) {
        if (mc.theWorld != world || world == null || mc.thePlayer == null) {
            return;
        }
        long now = now();
        if (on(Module.HEALTH_COUNTER)) {
            lines.add(String.format(Locale.ROOT, "Health %.1f + %.1f absorption", mc.thePlayer.getHealth(), mc.thePlayer.getAbsorptionAmount()));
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
        if (on(Module.INCOMING_DAMAGE)) mod.combat.addIncomingDamage(lines);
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
            if (!megastreak.name.isEmpty()) {
                lines.add("Megastreak: " + megastreak.name);
            } else if (milestone > 0 && knowsStreak()) {
                lines.add("Megastreak milestone " + streakText(Math.min(streak, milestone)) + "/" + milestone);
            }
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
        if (!on(Module.AUTO_DENICK) && !on(Module.HUD_NICKED) && !on(Module.NAMETAGS)) {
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
