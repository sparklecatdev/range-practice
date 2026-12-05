package dev.range.practice;

import java.awt.Point;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;

final class Controls {
    enum Page {
        COMBAT("Combat"), MOVEMENT("Movement"), PLAYER("Player"), WORLD("World"),
        RENDER("Render"), CLIENT("Client"), ACTIVE("Active"), SCRIPTS("Scripts"), PROFILES("Profiles");

        final String label;

        Page(String label) {
            this.label = label;
        }
    }

    enum Module {
        AUTO_USE(Page.COMBAT, "Auto Use", "AutoAura, AutoEgg and AutoSoup. Toggle each part in the settings."),
        AUTO_AURA_ITEM(Page.COMBAT, "AutoAura", "Use Aura of Protection at low health.", AUTO_USE),
        AUTO_HEAL_EGG(Page.COMBAT, "AutoEgg", "Use a ready First-Aid Egg at low health.", AUTO_USE),
        AUTO_SOUP(Page.PLAYER, "AutoSoup", "Use Pit soup or practice stew at low health.", AUTO_USE),
        REFILLER(Page.COMBAT, "Refiller", "Pot Refiller and AutoObi. Toggle each part in the settings."),
        POT_REFILLER(Page.PLAYER, "Pot Refiller", "Restock a jump potion in Pit or a splash potion in practice.", REFILLER),
        AUTO_OBI(Page.PLAYER, "AutoObi", "Restock obsidian when your hotbar supply runs low.", REFILLER),
        AUTO_STREAK(Page.COMBAT, "AutoStreak", "Track mob kills or Pit kill notices. Open settings with /autostreak."),
        SWAPS(Page.COMBAT, "Swaps", "Inventory Swap, AutoPod, AutoMisery, VenomSwap and Scripts. Toggle each part in the settings."),
        INVENTORY_SWAP(Page.COMBAT, "Inventory Swap", "Toggle between your selected slot and a configured slot.", SWAPS),
        AUTO_POD(Page.COMBAT, "AutoPod", "Choose a defensive slot for low health or further damage below the threshold.", SWAPS),
        AUTO_MISERY(Page.COMBAT, "AutoMisery", "Choose an opening slot when aiming at or attacking a target.", SWAPS),
        VENOM_SWAP(Page.COMBAT, "VenomSwap", "Equip diamond armor and a weapon during Venom. Use the finishing slot on weakened targets.", SWAPS),
        SCRIPTS(Page.SCRIPTS, "Scripts", "Run saved rules when a target, kill, or low health triggers them.", SWAPS),
        KEEP_SPRINT(Page.MOVEMENT, "Keepsprint", "Guard against automated hits during sprint jumps and resume sprinting on landing."),
        AUTO_CLICKER(Page.PLAYER, "Auto Clicker", "Repeat melee strikes against the aimed target while you hold Attack."),
        NO_HIT_DELAY(Page.PLAYER, "No Hit Delay", "Clear the missed-swing delay while aiming at an eligible target."),
        ANTI_BOT(Page.WORLD, "Anti Bot", "Require PvP targets to appear in tab. Filter practice mobs by ground contact and name."),
        HUD_STATS(Page.RENDER, "Practice Stats", "Display FPS, health, your streak, and recent Pit announcements."),
        HUD_MODULES(Page.RENDER, "Active Modules", "Display active controls and their modes."),
        HUD_PLAYERS(Page.RENDER, "Player List", "Display players from the current world's tab list."),
        HUD_PICKED(Page.RENDER, "Picked Players", "Display players marked with the Pick Player key."),
        HUD_TARGET(Page.RENDER, "Target HUD", "Show health, distance, and equipped mystic enchants."),
        AIM_ASSIST(Page.COMBAT, "Aim Assist", "Ease your aim toward a nearby visible player."),
        KILLAURA(Page.COMBAT, "Killaura", "Face and attack eligible players in melee range."),
        AUTO_BOW(Page.COMBAT, "Auto Bow Streak", "Draw, aim, and release your selected bow at visible targets."),
        ARMA_SWAP(Page.COMBAT, "Arma Swap", "Toggle Armageddon and diamond boots. Bind a key or mouse button."),
        PANT_SWAP(Page.COMBAT, "Pant Swap", "Toggle the equipped pants and configured inventory slot."),
        SWORD_SWAP(Page.COMBAT, "Sword Swap", "Toggle back and forth from a configured sword slot."),
        DARK_SWAP(Page.COMBAT, "Dark Swap", "Toggle dark pants and select your spade."),
        AUTO_DARK(Page.COMBAT, "Auto Dark Swap", "Equip dark pants against weak targets with Pods or Phoenix."),
        AUTO_PHOENIX(Page.COMBAT, "Auto Phoenix", "Equip Phoenix pants at low health and restore your pants on proc."),
        BULLET_TIME(Page.COMBAT, "Auto Bullet Time", "Select your Bullet Time sword while Use is held."),
        GAMBLE_CHECK(Page.COMBAT, "Gamble Check", "Block Gamble swings against Mirror pants."),
        W_TAP(Page.MOVEMENT, "W-Tap", "Briefly release forward after a nearby hit when grounded."),
        AUTO_SPRINT(Page.MOVEMENT, "Sprint", "Sprint automatically when moving forward."),
        NO_JUMP_DELAY(Page.MOVEMENT, "No Jump Delay", "Remove the client delay between held jumps."),
        FREE_CAM(Page.MOVEMENT, "Free Cam", "Move the local camera with movement, jump, and sneak controls."),
        LAUNCHER(Page.MOVEMENT, "Launcher Disabler", "Crouch briefly on gold-backed pressure plates."),
        TELEBOW_ROTATION(Page.MOVEMENT, "Telebow No Rotate", "Restore facing on a recent Telebow landing."),
        FAST_PLACE(Page.WORLD, "Fast Place", "Shorten the use delay while placing blocks."),
        CAKE_CLICKER(Page.WORLD, "Cake Clicker", "Use a cake under the crosshair every tick while Use is held."),
        AUTO_FISH(Page.WORLD, "Auto Fish", "Reel on the bite splash and recast."),
        RING_HELPER(Page.WORLD, "Ring Helper", "Outline a configured ring and optionally guard placements."),
        CARE_PACKAGE(Page.WORLD, "Care Package Stealer", "Quick-move prioritized loot from named Care Package chests."),
        SPAWN_GUARD(Page.WORLD, "Anti Spawn Killaura", "Pause combat automation inside the radius set with /pittools spawn."),
        PARTY_WARPER(Page.WORLD, "Party Warper", "Send /p warp periodically while the configured lobby has room."),
        AUTO_PARTY(Page.WORLD, "Auto Party", "Accept recognized invites from names added with /pittools party."),
        LOBBY_FOLLOW(Page.WORLD, "Lobby Follow", "Use a configured lobby command until a chosen player is in tab."),
        DEAD_LOBBY(Page.WORLD, "Dead Lobby Finder", "Use a configured lobby command until population is low."),
        AUTO_RECONNECT(Page.WORLD, "Auto Reconnect", "Retry the opted-in server once after a disconnect."),
        AUTO_MATH(Page.WORLD, "Auto Quick Maths", "Solve arithmetic from recognized Quick Maths notices."),
        BAN_DETECTOR(Page.WORLD, "Ban Detector", "Highlight player names from recognized lobby ban notices."),
        SCAMMER_ALERTS(Page.PLAYER, "Scammer Alerts", "Check trade requests against the /pittools scammers list."),
        AUTO_DENICK(Page.PLAYER, "Autodenicker", "Label nicknames from server notices, a lookup command, or /pittools denick."),
        AFK_SCRIPT(Page.WORLD, "AFK Script", "Periodically perform a configured idle action."),
        CHAT_MACRO(Page.PLAYER, "Chat Macro", "Send the message set with /pittools macro using its bind."),
        CHAT_MACRO_TWO(Page.PLAYER, "Chat Macro 2", "Send the message set with /pittools macro2 using its bind."),
        CHAT_MACRO_THREE(Page.PLAYER, "Chat Macro 3", "Send the message set with /pittools macro3 using its bind."),
        MOD_CHAT(Page.PLAYER, "Mod Chat", "Send /pittools modchat messages through a configured server chat command."),
        RIGHT_SWAP(Page.PLAYER, "Right Click Swap", "Right click armor in hand to equip it when the slot is occupied."),
        DROP_FIX(Page.PLAYER, "Drop Fix", "Protect all mystics or select them with /pittools protect."),
        SLOT_LOCK(Page.PLAYER, "Slot Lock", "Protect selected hotbar slots from clicks, drops and swaps."),
        HOTBAR_SWAP(Page.PLAYER, "Hotbar Swap", "Ctrl-click inventory items to swap them into the hotbar below."),
        ITEM_NAMES(Page.PLAYER, "Custom Item Names", "Use /pittools name to assign a local tooltip alias with color codes."),
        ENCHANT_NAMES(Page.PLAYER, "Enchant Names", "Use recognized mystic enchants as tooltip names."),
        LOW_LIFE(Page.PLAYER, "Low-life Highlight", "Highlight mystics with two or fewer lives in inventory."),
        NAME_CHANGER(Page.PLAYER, "Name Changer", "Mask your name, rank, level and prestige in chat, tab and scoreboard."),
        AUTO_GHEAD(Page.PLAYER, "Auto Ghead", "Use Golden Heads at low health when you are not holding a bow.", AUTO_USE),
        AUTO_STEAK(Page.PLAYER, "Auto Steak", "Use named feast steak at low health.", AUTO_USE),
        AUTO_POTATO(Page.PLAYER, "Auto Rage Potato", "Use a Rage Potato at low health.", AUTO_USE),
        COOLDOWNS(Page.RENDER, "Consumable Cooldowns", "Show estimated cooldowns after using Pit consumables."),
        PIN_TIMER(Page.RENDER, "Pin Timer", "Show time remaining from recognized Pin Down notices."),
        VENOM_TIMER(Page.RENDER, "Venom Timer", "Show time remaining from recognized venom notices."),
        PROXIMITY(Page.RENDER, "Proximity Alert", "Alert when visible enemies or venom users enter range."),
        PROC_TICKS(Page.RENDER, "Proc Ticks", "Estimate hits until Perun or Venom procs."),
        SOLITUDE(Page.RENDER, "Solitude Checker", "Display nearby player count around the crosshair target or you."),
        HEALTH_COUNTER(Page.RENDER, "Health Counter", "Display your exact health and absorption."),
        POTION_HUD(Page.RENDER, "Potion HUD", "Display active potion effects and durations."),
        LIFESTEAL(Page.RENDER, "Lifesteal Tracker", "Track healing amounts explicitly reported by the server."),
        SOUND_REMOVER(Page.RENDER, "Sound Remover", "Silence the selected vanilla sound used by loud enchants."),
        TELEBOW_TIMER(Page.RENDER, "Telebow Timer", "Estimate your Telebow cooldown from the last shot."),
        BARRIER_ESP(Page.RENDER, "Barrier Highlighter", "Outline nearby barriers."),
        BLOCK_ESP(Page.RENDER, "Block ESP", "Outline nearby chests and dragon eggs."),
        CHERRY_ESP(Page.RENDER, "Cherry ESP", "Outline dropped items named Cherry."),
        ITEM_ESP(Page.RENDER, "Item ESP", "Outline dropped mystics, raffle tickets, and gold."),
        PLAYER_ESP(Page.RENDER, "Player ESP", "Outline tracked player boxes with category colors."),
        BOUNTY_HUNTERS(Page.RENDER, "Bounty Hunters", "Highlight players marked as bounty hunters by the server."),
        CHAMS(Page.RENDER, "Chams", "Show translucent silhouettes over tracked player positions."),
        NAMETAGS(Page.RENDER, "Nametags", "Show player health and equipped mystic enchants."),
        FOCUS(Page.RENDER, "Focus Mode", "Render only the chosen player group."),
        NEAR_FOCUS(Page.RENDER, "Near Focus", "Do not render players outside the chosen distance."),
        FPS_BOOSTER(Page.RENDER, "FPS Booster", "Use minimal particles, fast graphics, and shorter render distance."),
        DAMAGE_COUNTER(Page.RENDER, "Damage Counter", "Show observed hit damage and enchant damage reported by the server."),
        KILL_EFFECTS(Page.RENDER, "Kill Effects", "Play local sounds and particles on hits and confirmed kills."),
        LOBBY_COUNT(Page.RENDER, "Lobby Player Count", "Display the number of players in tab."),
        MID_COUNT(Page.RENDER, "Mid Player Count", "Count players inside the ring marked with /pittools ring."),
        PLAYER_GROUPS(Page.RENDER, "Player Lists", "List visible friends, enemies, Regularity, Venom, and Dark users."),
        STREAK_INFO(Page.RENDER, "Streak Info", "Show streak progress, megastreak milestones and personal best."),
        STREAK_HELPER(Page.RENDER, "Streak Helper", "Outline the lowest-health enemy in the marked ring."),
        STAT_TRACKER(Page.RENDER, "Stat Tracker", "Track kills, deaths, and kill rewards this session."),
        EVENT_LIST(Page.RENDER, "Event List", "Show announced events with estimated time until start."),
        PAPARAZZI(Page.RENDER, "Paparazzi Helper", "Remind before an announced event ends and optionally equip Paparazzi pants.");

        final Page page;
        final String label;
        final String description;
        final Module parent;
        final List<Module> parts = new ArrayList<>();
        final List<Option> options = new ArrayList<>();

        Module(Page page, String label, String description) {
            this(page, label, description, null);
        }

        Module(Page page, String label, String description, Module parent) {
            this.page = page;
            this.label = label;
            this.description = description;
            this.parent = parent;
            if (parent != null) {
                parent.parts.add(this);
            }
        }
    }

    enum Option {
        AURA_HEALTH(Module.AUTO_AURA_ITEM, "Use at (hearts)", 1, 9, 7),
        SOUP_HEALTH(Module.AUTO_SOUP, "Heal at (hearts)", 1, 9, 5),
        OBSIDIAN_MIN(Module.AUTO_OBI, "Restock below", 1, 32, 8),
        STREAK_NOTICE(Module.AUTO_STREAK, "Kill notices", 0, 1, 1, "Off", "On"),
        STREAK_INTERVAL(Module.AUTO_STREAK, "Notice every (kills)", 1, 25, 1),
        STREAK_TIMEOUT(Module.AUTO_STREAK, "Timeout (s, 0 = off)", 0, 120, 0),
        STREAK_HUD(Module.AUTO_STREAK, "Show streak in HUD", 0, 1, 1, "Off", "On"),
        INVENTORY_SLOT(Module.INVENTORY_SWAP, "Swap slot", 1, 9, 9),
        POD_SLOT(Module.AUTO_POD, "Defensive slot", 1, 9, 8),
        POD_HEALTH(Module.AUTO_POD, "Switch at (hearts)", 1, 9, 4),
        POD_TRIGGER(Module.AUTO_POD, "Trigger", 0, 1, 0, "Low health", "Damage"),
        MISERY_SLOT(Module.AUTO_MISERY, "Opener slot", 1, 9, 2),
        MISERY_TRIGGER(Module.AUTO_MISERY, "Trigger", 0, 1, 0, "New target", "Attacking"),
        VENOM_SLOT(Module.VENOM_SWAP, "Finisher slot", 1, 9, 3),
        VENOM_HEALTH(Module.VENOM_SWAP, "Target hearts", 1, 10, 3),
        VENOM_TRIGGER(Module.VENOM_SWAP, "Trigger", 0, 1, 0, "Low health", "Attacking"),
        SCRIPT_MODE(Module.SCRIPTS, "Mode", 0, 1, 0, "Simple", "Advanced"),
        MIDDLE_SLOT(Module.SCRIPTS, "Middle Hotbar", 1, 9, 5),
        DEBUG_LOG(Module.SCRIPTS, "Debug Log", 0, 1, 0, "Off", "On"),
        LANDING(Module.KEEP_SPRINT, "Resume after landing", 0, 1, 1, "Off", "On"),
        SPRINT_JUMP_GUARD(Module.KEEP_SPRINT, "Block sprint-jump hits", 0, 1, 1, "Off", "On"),
        CLICK_RATE(Module.AUTO_CLICKER, "Clicks per second", 1, 12, 6),
        CLICK_MODE(Module.AUTO_CLICKER, "Cadence", 0, 1, 0, "Steady", "Jitter"),
        CLICK_WEAPON(Module.AUTO_CLICKER, "Melee weapon only", 0, 1, 0, "Off", "On"),
        TARGET_NAMES(Module.ANTI_BOT, "Target names", 0, 2, 0, "Any", "Unnamed", "Named"),
        TARGET_GROUNDED(Module.ANTI_BOT, "Grounded only", 0, 1, 1, "Off", "On"),
        ASSIST_FOV(Module.AIM_ASSIST, "Aim cone", 5, 75, 25),
        ASSIST_STEP(Module.AIM_ASSIST, "Max turn per tick", 1, 20, 5),
        ASSIST_INPUT(Module.AIM_ASSIST, "Activation", 0, 1, 0, "Hold attack", "Always"),
        ASSIST_VERTICAL(Module.AIM_ASSIST, "Vertical aim", 0, 1, 1, "Off", "On"),
        ASSIST_BLOCK(Module.AIM_ASSIST, "Pause over blocks", 0, 1, 1, "Off", "On"),
        ASSIST_WEAPON(Module.AIM_ASSIST, "Melee weapon only", 0, 1, 0, "Off", "On"),
        KILLAURA_RATE(Module.KILLAURA, "Strikes per second", 1, 12, 5),
        AIM_RANGE(Module.KILLAURA, "Melee range", 1, 3, 3),
        SKIP_TEAMS(Module.KILLAURA, "Skip teammates (PvP)", 0, 1, 1, "Off", "On"),
        SKIP_PICKED(Module.KILLAURA, "Skip picked players (PvP)", 0, 1, 1, "Off", "On"),
        BOW_RANGE(Module.AUTO_BOW, "Range", 6, 48, 24),
        BOW_DRAW(Module.AUTO_BOW, "Draw ticks", 6, 20, 20),
        BOW_VARIATION(Module.AUTO_BOW, "Extra draw ticks", 0, 10, 2),
        BOW_PAUSE(Module.AUTO_BOW, "Pause ticks", 0, 40, 6),
        PANT_SLOT(Module.PANT_SWAP, "Inventory slot", 1, 36, 9),
        SWORD_SLOT(Module.SWORD_SWAP, "Hotbar slot", 1, 9, 2),
        DARK_HEALTH(Module.AUTO_DARK, "Target hearts", 1, 10, 4),
        PHOENIX_HEALTH(Module.AUTO_PHOENIX, "Switch at (hearts)", 1, 9, 4),
        VENOM_RESTORE(Module.VENOM_SWAP, "Restore when clear", 0, 1, 1, "Off", "On"),
        WTAP_DISTANCE(Module.W_TAP, "Max hit distance", 1, 3, 2),
        CAM_SPEED(Module.FREE_CAM, "Camera speed", 1, 15, 5),
        RING_RADIUS(Module.RING_HELPER, "Ring radius", 2, 28, 8),
        RING_GUARD(Module.RING_HELPER, "Guard placements", 0, 1, 0, "Off", "On"),
        SPAWN_RADIUS(Module.SPAWN_GUARD, "Spawn radius", 3, 40, 15),
        LOBBY_CAPACITY(Module.PARTY_WARPER, "Lobby capacity", 5, 150, 75),
        WARP_INTERVAL(Module.PARTY_WARPER, "Interval (s)", 10, 60, 15),
        DEAD_POPULATION(Module.DEAD_LOBBY, "Maximum players", 1, 100, 20),
        AFK_SECONDS(Module.AFK_SCRIPT, "Idle seconds", 10, 120, 60),
        AFK_ACTION(Module.AFK_SCRIPT, "Action", 0, 1, 0, "Look", "Swing"),
        DROP_SCOPE(Module.DROP_FIX, "Protection", 0, 1, 0, "All mystics", "Selected"),
        LOCKED_SLOT(Module.SLOT_LOCK, "Primary slot (0 = off)", 0, 9, 9),
        LOCK_SLOT_1(Module.SLOT_LOCK, "Lock slot 1", 0, 1, 0, "Off", "On"),
        LOCK_SLOT_2(Module.SLOT_LOCK, "Lock slot 2", 0, 1, 0, "Off", "On"),
        LOCK_SLOT_3(Module.SLOT_LOCK, "Lock slot 3", 0, 1, 0, "Off", "On"),
        LOCK_SLOT_4(Module.SLOT_LOCK, "Lock slot 4", 0, 1, 0, "Off", "On"),
        LOCK_SLOT_5(Module.SLOT_LOCK, "Lock slot 5", 0, 1, 0, "Off", "On"),
        LOCK_SLOT_6(Module.SLOT_LOCK, "Lock slot 6", 0, 1, 0, "Off", "On"),
        LOCK_SLOT_7(Module.SLOT_LOCK, "Lock slot 7", 0, 1, 0, "Off", "On"),
        LOCK_SLOT_8(Module.SLOT_LOCK, "Lock slot 8", 0, 1, 0, "Off", "On"),
        LOCK_SLOT_9(Module.SLOT_LOCK, "Lock slot 9", 0, 1, 0, "Off", "On"),
        CONSUMABLE_HEALTH(Module.AUTO_GHEAD, "Use at (hearts)", 1, 9, 5),
        STEAK_HEALTH(Module.AUTO_STEAK, "Use at (hearts)", 1, 9, 5),
        HEAL_EGG_HEALTH(Module.AUTO_HEAL_EGG, "Use at (hearts)", 1, 9, 5),
        POTATO_HEALTH(Module.AUTO_POTATO, "Use at (hearts)", 1, 9, 5),
        PROXIMITY_RANGE(Module.PROXIMITY, "Alert range", 4, 40, 12),
        PROC_HITS(Module.PROC_TICKS, "Perun fallback hits", 2, 8, 4),
        VENOM_PROC_HITS(Module.PROC_TICKS, "Venom fallback hits", 2, 8, 3),
        FOCUS_GROUP(Module.FOCUS, "Show", 0, 2, 0, "Enemies", "Friends", "Diamond"),
        FOCUS_DISTANCE(Module.NEAR_FOCUS, "Range", 8, 64, 32),
        TRACKER_SOUND(Module.SOUND_REMOVER, "Sound", 0, 2, 0, "Thunder", "Note", "Both"),
        TELEBOW_SECONDS(Module.TELEBOW_TIMER, "Cooldown (s)", 1, 90, 20),
        STREAK_GOAL(Module.STREAK_INFO, "Kill goal", 5, 200, 50),
        MEGASTREAK_GOAL(Module.STREAK_INFO, "Megastreak milestone (0 = off)", 0, 200, 50),
        STREAK_GOLD(Module.STREAK_INFO, "Gold target", 0, 100000, 10000),
        PAPARAZZI_EQUIP(Module.PAPARAZZI, "Equip before end", 0, 1, 0, "Off", "On");

        final String label;
        final int min;
        final int max;
        final int initial;
        final String[] choices;

        Option(Module module, String label, int min, int max, int initial, String... choices) {
            this.label = label;
            this.min = min;
            this.max = max;
            this.initial = initial;
            this.choices = choices;
            module.options.add(this);
        }
    }

    final EnumMap<Module, Boolean> enabled = new EnumMap<>(Module.class);
    final EnumMap<Module, Boolean> locked = new EnumMap<>(Module.class);
    final EnumMap<Module, Integer> keys = new EnumMap<>(Module.class);
    final EnumMap<Option, Integer> values = new EnumMap<>(Option.class);
    final EnumMap<PracticeHud.Widget, Point> hudPositions = new EnumMap<>(PracticeHud.Widget.class);
    final List<ScriptRule> scripts = new ArrayList<>();
    boolean chat = true;
    String pitServer = "";
    final java.util.Properties pitPreferences = new java.util.Properties();

    Controls() {
        for (Module module : Module.values()) {
            enabled.put(module, module == Module.HUD_STATS);
            locked.put(module, false);
            keys.put(module, 0);
        }
        for (Option option : Option.values()) {
            values.put(option, option.initial);
        }
        resetHudPositions();
    }

    void resetHudPositions() {
        for (PracticeHud.Widget widget : PracticeHud.Widget.values()) {
            hudPositions.put(widget, new Point(widget.defaultX, widget.defaultY));
        }
    }

    int value(Option option) {
        return values.get(option);
    }

    boolean active(Module module) {
        return enabled.get(module) && (module.parent == null || enabled.get(module.parent));
    }

    int enabledParts(Module group) {
        int enabledCount = 0;
        for (Module part : group.parts) {
            if (enabled.get(part)) {
                enabledCount++;
            }
        }
        return enabledCount;
    }

    boolean toggle(Module module) {
        if (locked.get(module)) {
            return false;
        }
        enabled.put(module, !enabled.get(module));
        return true;
    }

    List<Module> activeModules() {
        List<Module> modules = new ArrayList<>();
        for (Module module : Module.values()) {
            if (active(module)) {
                modules.add(module);
            }
        }
        return Collections.unmodifiableList(modules);
    }
}
