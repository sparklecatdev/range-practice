package dev.range.practice;

import dev.range.practice.Controls.Module;
import dev.range.practice.Controls.Option;
import dev.range.practice.PracticeHud.Widget;
import dev.range.practice.foxtrot.Combat.AutoClicker;
import dev.range.practice.foxtrot.Combat.Wtap;
import dev.range.practice.foxtrot.Denick.NickedManager;
import dev.range.practice.foxtrot.Handler.MapDetectionHandler;
import dev.range.practice.foxtrot.Handler.PitDataHandler;
import dev.range.practice.foxtrot.Handler.PlayerTrackerHandler;
import dev.range.practice.foxtrot.Hud.*;
import dev.range.practice.foxtrot.Misc.AutoBulletTime;
import dev.range.practice.foxtrot.Misc.AutoQuickMath;
import dev.range.practice.foxtrot.Misc.EnchantNames;
import dev.range.practice.foxtrot.Misc.NonHighlighter;
import dev.range.practice.foxtrot.Misc.RingHelper;
import dev.range.practice.foxtrot.RangePracticeHooks;
import dev.range.practice.foxtrot.Render.PitESP;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.boss.BossStatus;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.regex.Pattern;

final class FoxtrotPort {
    private static final Pattern PLAYER_NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private final Minecraft mc;
    private final RangePractice mod;
    private final Controls controls;
    private final EnumMap<Widget, DraggableHUD> widgets = new EnumMap<>(Widget.class);
    private World world;
    private String appliedClickWhitelist;

    FoxtrotPort(Minecraft mc, RangePractice mod) {
        this.mc = mc;
        this.mod = mod;
        controls = mod.controls;
        RangePracticeHooks.inPit = mod.engine::inPitWorld;
        RangePracticeHooks.inventoryClickAllowed = (gui, point) -> mod.items.allowsRepeatedShiftClick(gui, point.x, point.y);
        RangePracticeHooks.realPlayer = player -> player != mc.thePlayer && !player.isSpectator() && player.getUniqueID().version() != 2
            && !mod.engine.hideBot(player);
        RangePracticeHooks.hotbarLocked = mod.items::locked;
        RangePracticeHooks.venomPants = PitItems::venomPants;
        RangePracticeHooks.darkPants = PitItems::darkPants;
        RangePracticeHooks.nonHighlightAllowed = player -> selected(Option.NON_HIGHLIGHTER_BYPASS)
            || !mod.engine.filteredBot(player);
        RangePracticeHooks.wTapTargetAllowed = entity -> !(entity instanceof EntityPlayer)
            || !selected(Option.WTAP_ANTIBOT) || !mod.engine.isSimulated((EntityPlayer) entity);
        RangePracticeHooks.featureEnabled = this::featureEnabled;
        RangePracticeHooks.displayText = mod.pit::maskHudText;
        RangePracticeHooks.realName = mod.pit::realName;
        RangePracticeHooks.playerStatus = mod.pit::playerStatus;
        RangePracticeHooks.pitEvents = mod.pit::upcomingEvents;
        RangePracticeHooks.activeEvent = mod.pit::displayedEvent;
        RangePracticeHooks.venomRemaining = () -> mod.pit.venomRemainingMillis();

        widgets.put(Widget.FOX_ARMOR, ArmorHUD.instance);
        widgets.put(Widget.FOX_BOSS, BossBarModule.instance);
        widgets.put(Widget.FOX_CPS, CPSModule.instance);
        widgets.put(Widget.FOX_COORDS, CoordsHUD.instance);
        widgets.put(Widget.FOX_DARKS, DarksHUD.instance);
        widgets.put(Widget.FOX_ENEMIES, EnemyHUD.instance);
        widgets.put(Widget.FOX_EVENTS, EventHUD.instance);
        widgets.put(Widget.FOX_FPS, FPSModule.instance);
        widgets.put(Widget.FOX_FRIENDS, FriendsHUD.instance);
        widgets.put(Widget.FOX_NICKED, NickedHUD.instance);
        widgets.put(Widget.FOX_COUNT, PlayerCounterHUD.instance);
        widgets.put(Widget.FOX_POTIONS, PotionHUD.instance);
        widgets.put(Widget.FOX_REGS, RegHUD.instance);
        widgets.put(Widget.FOX_SESSION, SessionStatsHUD.instance);
        widgets.put(Widget.FOX_TELEBOW, TelebowHUD.instance);
        widgets.put(Widget.FOX_SPRINT, ToggleSprintModule.instance);
        widgets.put(Widget.FOX_VENOM, VenomTimer.instance);
        PitDataHandler.init();
        refreshRelationships();
        for (Object listener : Arrays.asList(this, AutoClicker.instance, Wtap.instance, AutoBulletTime.instance,
            AutoQuickMath.instance, EnchantNames.instance, NonHighlighter.instance, RingHelper.instance,
            PitESP.instance, new PlayerEsp(mc, mod), NameTags.instance,
            MapDetectionHandler.instance, PlayerTrackerHandler.instance, EventHUD.instance,
            SessionStatsHUD.instance, VenomTimer.instance, TelebowHUD.instance, CPSModule.instance,
            ToggleSprintModule.instance, PlayerCounterHUD.instance)) {
            MinecraftForge.EVENT_BUS.register(listener);
        }
    }

    DraggableHUD widget(Widget widget) {
        return widgets.get(widget);
    }

    boolean hudVisible(Module module) {
        return controls.active(module) && (!module.pitOnly() || mod.engine.inPitWorld());
    }

    private boolean gameplay() {
        return mc.thePlayer != null && mc.thePlayer.isEntityAlive() && !mc.thePlayer.isSpectator()
            && mod.engine.canPlay() && !mod.overlay.cameraActive() && !mod.combat.paused();
    }

    private boolean input(Module module) {
        return gameplay() && controls.active(module) && mc.currentScreen == null && mc.inGameHasFocus;
    }

    private boolean featureEnabled(String name, boolean original) {
        if (!original) return false;
        switch (name) {
            case "AUTO_CLICKER": return input(Module.AUTO_CLICKER);
            case "RIGHT_CLICKER": return input(Module.RIGHT_CLICKER);
            case "W_TAP": return input(Module.W_TAP);
            case "AUTO_SPRINT": return input(Module.AUTO_SPRINT);
            case "INVENTORY_FILL": return gameplay() && controls.active(Module.INVENTORY_FILL);
            case "NAMETAGS": return hudVisible(Module.NAMETAGS) && !mc.gameSettings.hideGUI;
            case "HUD_ARMOR": case "HUD_COORDS": case "HUD_FPS": case "POTION_HUD": return true;
            default: return false;
        }
    }

    void sync() {
        if (world != mc.theWorld) {
            world = mc.theWorld;
            PlayerTrackerHandler.activePlayers.clear();
            NickedManager.clear();
            MapDetectionHandler.reset();
            PitESP.instance.reset();
            TelebowHUD.instance.reset();
            VenomTimer.instance.reset();
            AutoBulletTime.instance.reset();
        }

        AutoClicker.enabled = controls.active(Module.AUTO_CLICKER);
        AutoClicker.leftClick = selected(Option.CLICK_LEFT);
        AutoClicker.holdToClick = selected(Option.CLICK_HOLD);
        AutoClicker.breakBlocks = selected(Option.CLICK_BREAK_BLOCKS);
        AutoClicker.limitItems = selected(Option.CLICK_LIMIT_ITEMS);
        if (!controls.clickWhitelist.equals(appliedClickWhitelist)) {
            appliedClickWhitelist = controls.clickWhitelist;
            AutoClicker.itemWhitelist = Arrays.asList(appliedClickWhitelist.split(","));
        }
        AutoClicker.weaponOnly = selected(Option.CLICK_WEAPON);
        AutoClicker.targetOnly = selected(Option.CLICK_TRIGGER);
        AutoClicker.miningDelay = controls.value(Option.CLICK_BREAK_DELAY);
        AutoClicker.inventoryFill = controls.active(Module.INVENTORY_FILL);
        AutoClicker.inventoryFillCps = controls.decimalValue(Option.CLICK_INV_CPS);
        AutoClicker.fastPlaceEnabled = controls.active(Module.RIGHT_CLICKER);
        AutoClicker.rightCakes = controls.value(Option.RIGHT_CAKES);
        AutoClicker.rightHold = selected(Option.RIGHT_HOLD);
        AutoClicker.rightBlocksOnly = selected(Option.RIGHT_BLOCKS);
        AutoClicker.rightMin = controls.decimalValue(Option.RIGHT_MIN_CPS);
        AutoClicker.rightMax = controls.decimalValue(Option.RIGHT_MAX_CPS);
        AutoClicker.rightMode = controls.value(Option.RIGHT_MODE);
        int cadence = controls.value(Option.CLICK_MODE);
        AutoClicker.randomMode = cadence - 2;
        AutoClicker.minCps = cadence < 2 ? controls.value(Option.CLICK_RATE) : controls.decimalValue(Option.CLICK_MIN_CPS);
        AutoClicker.maxCps = cadence < 2 ? AutoClicker.minCps : controls.decimalValue(Option.CLICK_MAX_CPS);

        Wtap.enabled = controls.active(Module.W_TAP);
        Wtap.chance = controls.value(Option.WTAP_CHANCE);
        Wtap.releaseDelay = controls.value(Option.WTAP_RELEASE);
        Wtap.repressDelay = controls.value(Option.WTAP_REPRESS);
        Wtap.selectHits = selected(Option.WTAP_SELECT);
        Wtap.maxDistance = controls.value(Option.WTAP_DISTANCE);

        boolean pit = mod.engine.inPitWorld();
        AutoBulletTime.enabled = pit && input(Module.BULLET_TIME);
        AutoBulletTime.restoreSlot = selected(Option.BULLET_RESTORE);
        AutoBulletTime.minDelay = controls.value(Option.BULLET_MIN_DELAY);
        AutoBulletTime.maxDelay = controls.value(Option.BULLET_MAX_DELAY);
        AutoQuickMath.enabled = pit && controls.active(Module.AUTO_MATH);
        AutoQuickMath.baseDelayMs = controls.value(Option.MATH_DELAY);
        AutoQuickMath.randomMode = controls.value(Option.MATH_CADENCE);

        NameTags.enabled = controls.active(Module.NAMETAGS);
        NameTags.showHealth = selected(Option.NAMETAG_HEALTH);
        NameTags.showItems = selected(Option.NAMETAG_ITEMS);
        boolean pitEsp = pit && controls.active(Module.ITEM_ESP);
        PitESP.espChests = pitEsp && selected(Option.ESP_SEWER);
        PitESP.espDragonEggs = pitEsp && selected(Option.ESP_EGGS);
        PitESP.espRaffleTickets = pitEsp && selected(Option.ESP_TICKETS);
        PitESP.espMystics = pitEsp && selected(Option.ESP_MYSTICS);
        EnchantNames.enabled = pit && controls.active(Module.ENCHANT_NAMES);
        NonHighlighter.enabled = pit && controls.active(Module.NON_HIGHLIGHTER);
        RingHelper.enabled = pit && controls.active(Module.RING_HELPER);
        RingHelper.preventMisplace = selected(Option.RING_GUARD);
        RingHelper.renderRing = RingHelper.enabled && mod.pit.ring() == null;

        PotionHUD.hideNightVision = selected(Option.POTION_HIDE_NIGHT_VISION);
        PotionHUD.instance.isHorizontal = selected(Option.POTION_DIRECTION);
        ArmorHUD.instance.isHorizontal = selected(Option.ARMOR_DIRECTION);
        CoordsHUD.instance.isHorizontal = selected(Option.COORDS_DIRECTION);
        BossBarModule.enabled = controls.active(Module.HUD_BOSS);
        CPSModule.enabled = controls.active(Module.HUD_CPS);
        PlayerCounterHUD.enabled = pit && controls.active(Module.LOBBY_COUNT);
        PlayerCounterHUD.maxPlayers = controls.value(Option.FOX_LOBBY_CAPACITY);
        EventHUD.enabled = pit && controls.active(Module.EVENT_LIST);
        EventHUD.remoteFeed = pit && (EventHUD.enabled || PitESP.espDragonEggs) && selected(Option.EVENT_FEED);
        SessionStatsHUD.enabled = pit && controls.active(Module.STAT_TRACKER);
        SessionStatsHUD.remoteStats = selected(Option.SESSION_API);
        VenomTimer.enabled = pit && controls.active(Module.VENOM_TIMER);
        TelebowHUD.enabled = pit && controls.active(Module.TELEBOW_TIMER);
        PlayerTrackerHandler.enabled = pit && (controls.active(Module.HUD_DARKS) || controls.active(Module.HUD_ENEMIES)
            || controls.active(Module.HUD_FRIENDS) || controls.active(Module.HUD_NICKED)
            || controls.active(Module.HUD_REGS));
        ToggleSprintModule sprint = ToggleSprintModule.instance;
        boolean sprintInput = input(Module.AUTO_SPRINT);
        if (sprint.enabled && (!sprintInput || sprint.cancelInvisible && mc.thePlayer.isInvisible())) {
            resetBinding(mc.gameSettings.keyBindSprint);
            if (!sprintInput && sprint.sneakToggled) resetBinding(mc.gameSettings.keyBindSneak);
        }
        sprint.enabled = sprintInput;
        sprint.toggleSprint = selected(Option.SPRINT_TOGGLE);
        sprint.wTapFix = selected(Option.SPRINT_WTAP_FIX);
        sprint.flyBoostAmount = controls.decimalValue(Option.SPRINT_FLY_MULTIPLIER);
        sprint.toggleSneak = selected(Option.SPRINT_SNEAK);
        sprint.flyBoost = selected(Option.SPRINT_FLY);
        sprint.cancelInvisible = selected(Option.SPRINT_CANCEL_INVIS);
    }

    private void resetBinding(net.minecraft.client.settings.KeyBinding binding) {
        net.minecraft.client.settings.KeyBinding.setKeyBindState(binding.getKeyCode(),
            mc.inGameHasFocus && mc.currentScreen == null && RangePractice.physical(binding));
    }

    private boolean selected(Option option) {
        return controls.value(option) != 0;
    }

    void solveMath(String expression) {
        AutoQuickMath.instance.schedule(expression);
    }

    @SubscribeEvent
    public void hideVanillaBossBar(RenderGameOverlayEvent.Pre event) {
        if (event.type == RenderGameOverlayEvent.ElementType.BOSSHEALTH && BossBarModule.enabled
            && mc.currentScreen == null && mc.inGameHasFocus && !mc.gameSettings.showDebugInfo && !mc.gameSettings.hideGUI) {
            event.setCanceled(true);
            if (BossStatus.statusBarTime > 0) --BossStatus.statusBarTime;
        }
    }

    boolean relationship(String kind, String[] args) {
        List<String> names = kind.equals("friend") ? FriendsHUD.friendsList : EnemyHUD.targetList;
        String property = kind.equals("enemy") ? "enemies" : "friends";
        if (args.length == 1 || (args.length == 2 && args[1].equalsIgnoreCase("list"))) {
            mod.chat(names.isEmpty() ? "No " + property + " saved" : kindLabel(property) + "  "
                + names.stream().map(name -> enemyLabel(kind, name)).collect(java.util.stream.Collectors.joining(", ")));
            return true;
        }
        String operation = args.length == 2 ? "toggle" : args[1].toLowerCase(java.util.Locale.ROOT);
        String target = args.length == 2 ? args[1] : args[2];
        boolean withReason = kind.equals("enemy") && operation.equals("add") && args.length > 3;
        if (args.length > 3 && !withReason) target = "";
        final String name = target;
        if (!PLAYER_NAME.matcher(target).matches() || target.equalsIgnoreCase(mc.thePlayer == null ? "" : mc.thePlayer.getName())
            || (!operation.equals("add") && !operation.equals("remove") && !operation.equals("toggle"))) {
            mod.chat("Use /pittools " + kind + " add <player>" + (kind.equals("enemy") ? " [reason]" : "") + ", remove <player>, or list");
            return true;
        }
        boolean existing = names.stream().anyMatch(name::equalsIgnoreCase);
        boolean add = operation.equals("add") || operation.equals("toggle") && !existing;
        if (add && !existing) {
            if (names.size() >= 100) {
                mod.chat("Remove a saved " + kind + " before adding another");
                return true;
            }
            names.add(target);
            List<String> other = kind.equals("enemy") ? FriendsHUD.friendsList : EnemyHUD.targetList;
            if (other.removeIf(name::equalsIgnoreCase)) {
                saveNames(kind.equals("enemy") ? "friends" : "enemies", other);
                if (kind.equals("friend")) controls.pitPreferences.remove(enemyReasonKey(target));
            }
            names.sort(String.CASE_INSENSITIVE_ORDER);
        } else if (!add) {
            names.removeIf(name::equalsIgnoreCase);
        }
        if (withReason) controls.pitPreferences.setProperty(enemyReasonKey(target), String.join(" ",
            java.util.Arrays.copyOfRange(args, 3, args.length)));
        if (!add && kind.equals("enemy")) controls.pitPreferences.remove(enemyReasonKey(target));
        saveNames(property, names);
        mod.save();
        mod.chat(target + (add ? " is on your " : " is off your ") + kind + " list");
        return true;
    }

    private String enemyLabel(String kind, String name) {
        String reason = kind.equals("enemy") ? controls.pitPreferences.getProperty(enemyReasonKey(name), "") : "";
        return reason.isEmpty() ? name : name + " (" + reason + ")";
    }

    private static String enemyReasonKey(String name) {
        return "enemy.reason." + name.toLowerCase(java.util.Locale.ROOT);
    }

    private void saveNames(String property, List<String> names) {
        if (names.isEmpty()) controls.pitPreferences.remove(property);
        else controls.pitPreferences.setProperty(property, String.join(",", names));
    }

    private static String kindLabel(String plural) {
        return Character.toUpperCase(plural.charAt(0)) + plural.substring(1);
    }

    void refreshRelationships() {
        loadNames("friends", FriendsHUD.friendsList);
        loadNames("enemies", EnemyHUD.targetList);
    }

    private void loadNames(String key, List<String> names) {
        names.clear();
        for (String name : controls.pitPreferences.getProperty(key, "").split(",")) {
            if (PLAYER_NAME.matcher(name).matches()) names.add(name);
        }
    }
}
