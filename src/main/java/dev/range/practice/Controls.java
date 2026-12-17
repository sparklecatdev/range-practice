package dev.range.practice;

import dev.range.practice.PracticeHud.Widget;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;

final class Controls {
    enum Page {
        COMBAT("Combat"), MOVEMENT("Movement"), PLAYER("Player"), WORLD("World"),
        RENDER("Render"), CLIENT("Settings"), ACTIVE("Enabled"), SCRIPTS("Scripts"), PROFILES("Profiles"),
        ALL("All modules"), FAVORITES("Favorites");

        final String label;

        Page(String label) {
            this.label = label;
        }
    }

    enum MenuSize {
        COMPACT("Compact", .66f), STANDARD("Standard", .78f), LARGE("Large", .93f);

        final String label;
        final float fraction;

        MenuSize(String label, float fraction) {
            this.label = label;
            this.fraction = fraction;
        }
    }

    enum MenuAccent {
        BLUE("Blue", 0xff98b4ff), MINT("Mint", 0xff8bdfbf), LILAC("Lilac", 0xffd6b4ff);

        final String label;
        final int color;

        MenuAccent(String label, int color) {
            this.label = label;
            this.color = color;
        }
    }

    enum EspGroup {
        FRIENDS(Option.ESP_FRIENDS, 0xff4dff4d),
        ENEMIES(Option.ESP_ENEMIES, 0xffff4d4d),
        TEAMMATES(Option.ESP_TEAMMATES, 0xff00ffff),
        OTHERS(Option.ESP_OTHERS, 0xffffffff);

        final Option toggle;
        final int defaultColor;

        EspGroup(Option toggle, int defaultColor) {
            this.toggle = toggle;
            this.defaultColor = defaultColor;
        }

        static EspGroup forOption(Option option) {
            switch (option) {
                case ESP_FRIENDS: return FRIENDS;
                case ESP_ENEMIES: return ENEMIES;
                case ESP_OTHERS: return OTHERS;
                default: return null;
            }
        }
    }

    enum HudAccent {
        DEFAULT("Default", 0), WHITE("White", RangeUi.TEXT), MINT("Mint", 0xff8bdfbf),
        LILAC("Lilac", 0xffd6b4ff), AMBER("Amber", RangeUi.WARNING);

        final String label;
        final int color;

        HudAccent(String label, int color) {
            this.label = label;
            this.color = color;
        }
    }

    enum TargetPart {
        HEALTH_VALUE("Health value"),
        HEALTH_BAR("Health bar"),
        DISTANCE("Distance"),
        ARMOR_VALUE("Armor value"),
        ABSORPTION("Absorption"),
        ARMOR_BAR("Armor bar"),
        EQUIPMENT("Equipment"),
        BOUNTY("Bounty");

        final String label;

        TargetPart(String label) {
            this.label = label;
        }
    }

    enum HudFont {
        DEFAULT("Appearance"), MINECRAFT("Minecraft"), OUTFIT("Outfit");

        final String label;

        HudFont(String label) {
            this.label = label;
        }

        boolean minecraft(boolean appearanceUsesMinecraft) {
            return this == MINECRAFT || this == DEFAULT && appearanceUsesMinecraft;
        }
    }

    static final class HudLayout {
        static final int MIN_SIZE = 50;
        static final int MAX_SIZE = 200;
        int x;
        int y;
        int size = 100;
        int background = 100;
        boolean visible = true;
        HudFont font = HudFont.DEFAULT;
        boolean showBorder = true;
        boolean showIcon = true;
        boolean showTitle = true;
        HudAccent accent = HudAccent.DEFAULT;
        Integer customAccent;
        int avatarFrame = 100;
        final EnumSet<TargetPart> targetParts = EnumSet.allOf(TargetPart.class);

        HudLayout(Widget widget) {
            x = widget.defaultX;
            y = widget.defaultY;
            if (widget.imported()) {
                showIcon = false;
                showTitle = true;
            }
        }

        int accentColor(Controls controls) {
            if (customAccent != null) return customAccent;
            return accent == HudAccent.DEFAULT ? controls.accentColor() : accent.color;
        }

        boolean hasHeader() {
            return showIcon || showTitle;
        }

        int backgroundTint(int tint, int globalOpacity) {
            return RangeUi.alpha(tint, (tint >>> 24) * background * globalOpacity / 10000);
        }
    }

    enum Module {
        AUTO_USE(Page.COMBAT, "Auto Use", "AutoAura, AutoEgg and other Pit consumables. Toggle each part in the settings."),
        AUTO_AURA_ITEM(Page.COMBAT, "AutoAura", "Use Aura of Protection on a timer, starting when ready.", AUTO_USE),
        AUTO_HEAL_EGG(Page.COMBAT, "AutoEgg", "Select a ready First-Aid Egg at low health and return to your previous slot after use.", AUTO_USE),
        AUTO_SOUP(Page.PLAYER, "AutoSoup", "Use Pit soup or practice stew at low health.", AUTO_USE),
        REFILLER(Page.COMBAT, "Refiller", "Restock obsidian from your inventory."),
        POT_REFILLER(Page.PLAYER, "Pot Refiller", "Restock a jump potion in Pit or a splash potion in practice.", REFILLER),
        AUTO_OBI(Page.PLAYER, "AutoObi", "Restock obsidian when your hotbar supply runs low.", REFILLER),
        AUTO_STREAK(Page.COMBAT, "AutoStreak", "Track mob kills or the Pit's displayed streak. Open settings with /autostreak."),
        SWAPS(Page.COMBAT, "Swaps", "Inventory Swap and AutoMisery. Toggle each part in the settings."),
        INVENTORY_SWAP(Page.COMBAT, "Inventory Swap", "Swap items between the same column in your hotbar and inventory.", SWAPS),
        FEATHER_WARNING(Page.RENDER, "Feather Warning", "Pulse red when you need to carry or put away a Funky Feather. Set detection uses equipped mystic gear."),
        FEATHER_SWAP(Page.PLAYER, "Feather Swap", "Move a Funky Feather into hotbar slot 9 until your megastreak activates."),
        AUTO_MISERY(Page.COMBAT, "AutoMisery", "Equip Misery pants against leather leggings in Pit. Choose an opening slot in practice.", SWAPS),
        VENOM_SWAP(Page.COMBAT, "Venom Swap", "Respond to incoming venom or bind a cycle for Venom pants, defensive leggings, and your original gear.", SWAPS),
        SCRIPTS(Page.SCRIPTS, "Scripts", "Run saved rules when a target, kill, or low health triggers them."),
        KEEP_SPRINT(Page.MOVEMENT, "Keepsprint", "Retain horizontal movement after a sprint hit."),
        AUTO_CLICKER(Page.PLAYER, "Auto Clicker", "Repeat Attack input."),
        RIGHT_CLICKER(Page.PLAYER, "Right Clicker", "Repeat Use Item input."),
        INVENTORY_FILL(Page.PLAYER, "Inventory Fill", "Move stacks by holding Shift and left-click."),
        NO_HIT_DELAY(Page.PLAYER, "No Hit Delay", "Clear the missed-swing delay while aiming at an eligible target."),
        ANTI_BOT(Page.WORLD, "Anti Bot", "Filter simulated players and teammates from Range Practice targeting."),
        HUD_STATS(Page.RENDER, "Practice Stats", "Display FPS, health, your streak, and recent Pit announcements."),
        HUD_MODULES(Page.RENDER, "Active Modules", "Display active controls and their modes."),
        HUD_PLAYERS(Page.RENDER, "Player List", "Display players from the current world's tab list."),
        HUD_PICKED(Page.RENDER, "Picked Players", "Display players marked with the Pick Player key."),
        HUD_TARGET(Page.RENDER, "Target HUD", "Show health, distance, and equipped mystic enchants."),
        AIM_ASSIST(Page.COMBAT, "Aim Assist", "Ease your aim toward a nearby visible target."),
        KILLAURA(Page.COMBAT, "Killaura", "Rank eligible targets and swing or attack within the configured range."),
        AUTO_BOW(Page.COMBAT, "Auto Bow Streak", "Draw, aim, and release your selected bow at visible targets."),
        ARMA_SWAP(Page.COMBAT, "Arma Swap", "Toggle Armageddon and diamond boots. Bind a key or mouse button."),
        AUTO_ARMA(Page.COMBAT, "Auto Arma", "Equip Armageddon Boots after a hit from a player wearing non-Venom dark pants."),
        PANT_SWAP(Page.COMBAT, "Pant Swap", "Toggle the equipped pants and configured inventory slot."),
        SWORD_SWAP(Page.COMBAT, "Sword Swap", "Toggle back and forth from a configured sword slot."),
        DARK_SWAP(Page.COMBAT, "Dark Swap", "Toggle non-Venom dark pants and select your spade."),
        AUTO_DARK(Page.COMBAT, "Auto Dark Swap", "Equip dark pants against weak targets with Pods or Phoenix."),
        AUTO_CHECKOUT(Page.COMBAT, "Auto Self-checkout", "Equip Self-checkout pants at the bounty threshold and restore your leggings when the bounty clears."),
        AUTO_POD(Page.COMBAT, "Auto Pod", "Equip Escape Pod pants at low health in Pit and restore your pants after activation."),
        AUTO_PHOENIX(Page.COMBAT, "Auto Phoenix", "Equip Phoenix pants at low health and restore your pants on proc."),
        BULLET_TIME(Page.COMBAT, "Auto Bullet Time", "Select your Bullet Time sword while Use is held."),
        GAMBLE_CHECK(Page.COMBAT, "Gamble Check", "Block Gamble swings against Mirror pants."),
        W_TAP(Page.MOVEMENT, "W-Tap", "Release and re-press forward after an eligible hit."),
        AUTO_SPRINT(Page.MOVEMENT, "Sprint", "Sprint automatically when moving forward."),
        NO_JUMP_DELAY(Page.MOVEMENT, "No Jump Delay", "Remove the client delay between held jumps."),
        FREE_CAM(Page.MOVEMENT, "Free Cam", "Move the local camera with movement, jump, and sneak controls."),
        TELEBOW_ROTATION(Page.MOVEMENT, "Telebow No Rotate", "Restore facing on a recent Telebow landing."),
        FAST_PLACE(Page.WORLD, "Fast Place", "Shorten the use delay while placing blocks."),
        AUTO_FISH(Page.WORLD, "Auto Fish", "Detect bites from the bobber's movement and recast."),
        RING_HELPER(Page.WORLD, "Ring Helper", "Outline the detected Pit ring or the ring marked with /pittools ring."),
        CARE_PACKAGE(Page.WORLD, "Care Package Clicker", "Quick-move loot from an open Care Package."),
        SPAWN_GUARD(Page.WORLD, "Spawn Guard", "Pause Range Practice combat automation inside the radius set with /pittools spawn."),
        PARTY_WARPER(Page.WORLD, "Party Warper", "Send /p warp periodically while the configured lobby has room."),
        AUTO_PARTY(Page.WORLD, "Auto Party", "Accept recognized invites from names added with /pittools party."),
        LOBBY_FOLLOW(Page.WORLD, "Lobby Follow", "Use a configured lobby command until a chosen player is in tab."),
        DEAD_LOBBY(Page.WORLD, "Dead Lobby Finder", "Use a configured lobby command until population is low."),
        AUTO_RECONNECT(Page.WORLD, "Auto Reconnect", "Retry the last server once after a disconnect."),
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
        ITEM_NAMES(Page.PLAYER, "Custom Item Names", "Rename the held item locally with /pittools name. Use --color to pick a color."),
        ENCHANT_NAMES(Page.PLAYER, "Enchant Names", "Use recognized mystic enchants as tooltip names."),
        LOW_LIFE(Page.PLAYER, "Low-life Highlight", "Highlight mystics with few lives in inventory."),
        NAME_CHANGER(Page.PLAYER, "Name Changer", "Mask your name, rank, level and prestige in chat, tab and scoreboard."),
        AUTO_GHEAD(Page.PLAYER, "Auto Ghead", "Use Golden Heads at low health when you are not holding a bow.", AUTO_USE),
        AUTO_STEAK(Page.PLAYER, "Auto Steak", "Use AAA Steak or Tasty Steak at low health.", AUTO_USE),
        AUTO_POTATO(Page.PLAYER, "Auto Rage Potato", "Use a Rage Potato at low health.", AUTO_USE),
        COOLDOWNS(Page.RENDER, "Consumable Cooldowns", "Track First-Aid Egg and Marvelous Chicken cooldowns and Aura protection time."),
        PIN_TIMER(Page.RENDER, "Pin Timer", "Show time remaining from recognized Pin Down notices."),
        VENOM_TIMER(Page.RENDER, "Venom Timer", "Show time remaining from recognized venom notices."),
        PROXIMITY(Page.RENDER, "Proximity Alert", "Alert when visible enemies or venom users enter range."),
        PROC_TICKS(Page.RENDER, "Proc Ticks", "Estimate hits until Perun or Venom procs."),
        SOLITUDE(Page.RENDER, "Solitude Checker", "Display nearby player count around the crosshair target or you."),
        HEALTH_COUNTER(Page.RENDER, "Health Counter", "Display your exact health and absorption."),
        POTION_HUD(Page.RENDER, "Potion HUD", "Display active potion effects and durations."),
        LIFESTEAL(Page.RENDER, "Lifesteal Tracker", "Track healing amounts explicitly reported by the server."),
        HIDE_PANTS_SMOKE(Page.RENDER, "Hide Got To Go Fast smoke", "Hide smoke close to players wearing Got To Go Fast pants."),
        SOUND_REMOVER(Page.RENDER, "Sound Remover", "Silence the selected vanilla sound used by loud enchants."),
        TELEBOW_TIMER(Page.RENDER, "Telebow Timer", "Estimate your Telebow cooldown from the last shot."),
        BARRIER_ESP(Page.RENDER, "Barrier Highlighter", "Outline nearby barriers."),
        BLOCK_ESP(Page.RENDER, "Block ESP", "Outline nearby chests and dragon eggs."),
        CHERRY_ESP(Page.RENDER, "Cherry ESP", "Outline dropped items named Cherry."),
        ITEM_ESP(Page.RENDER, "Pit Object ESP", "Highlight nearby chests, dragon eggs, raffle tickets, and mystic drops."),
        PLAYER_ESP(Page.RENDER, "Player ESP", "Outline friends, enemies, teammates, and other players with category colors."),
        BOUNTY_HUNTERS(Page.RENDER, "Bounty Hunters", "Highlight players marked as bounty hunters by the server."),
        CHAMS(Page.RENDER, "Chams", "Show translucent silhouettes over tracked player positions."),
        NAMETAGS(Page.RENDER, "Nametags", "Show player health and equipped mystic enchants."),
        FOCUS(Page.RENDER, "Focus Mode", "Render only the chosen player group."),
        NEAR_FOCUS(Page.RENDER, "Near Focus", "Do not render players outside the chosen distance."),
        FPS_BOOSTER(Page.RENDER, "FPS Booster", "Use minimal particles, fast graphics, and shorter render distance."),
        DAMAGE_COUNTER(Page.RENDER, "Damage Counter", "Show observed hit damage and enchant damage reported by the server."),
        LOBBY_COUNT(Page.RENDER, "Lobby Count", "Display the number of players in tab."),
        INCOMING_DAMAGE(Page.RENDER, "Incoming Damage", "Estimate damage from identifiable players in your marked ring."),
        MID_COUNT(Page.RENDER, "Mid Player Count", "Count players inside the ring marked with /pittools ring."),
        PLAYER_GROUPS(Page.RENDER, "Player Lists", "List visible friends, enemies, Regularity, Venom, and Dark users."),
        STREAK_INFO(Page.RENDER, "Streak Info", "Show streak progress, megastreak milestones and personal best."),
        STREAK_HELPER(Page.RENDER, "Streak Helper", "Outline the lowest-health enemy in the marked ring."),
        STAT_TRACKER(Page.RENDER, "Stat Tracker", "Track kills, deaths, and kill rewards this session."),
        EVENT_LIST(Page.RENDER, "Event List", "Show announced events with estimated time until start."),
        PAPARAZZI(Page.RENDER, "Paparazzi Helper", "Remind before an announced event ends and optionally equip Paparazzi pants."),
        AUTO_ARMOR(Page.PLAYER, "Auto Armor", "Equip armor from your inventory."),
        ARMOR_SWITCH(Page.PLAYER, "Armor Switch", "Swap armor using OpenVape's armor slots."),
        AUTO_HOTBAR(Page.PLAYER, "Auto Hotbar", "Arrange items into assigned hotbar slots."),
        AUTO_TOOL(Page.PLAYER, "Auto Tool", "Select a tool for the block you are mining."),
        INVENTORY_MANAGER(Page.PLAYER, "Inventory Manager", "Manage equipment and inventory slots."),
        INVENTORY_CLEANER(Page.PLAYER, "Inventory Cleaner", "Clear inventory items that match your rules."),
        INVENTORY_WALK(Page.MOVEMENT, "Inventory Walk", "Move using the keyboard while a container is open."),
        SAFE_WALK(Page.MOVEMENT, "Safe Walk", "Stop at block edges."),
        PARKOUR(Page.MOVEMENT, "Parkour", "Jump at the edge of a block."),
        JUMP_RESET(Page.MOVEMENT, "Jump Reset", "Time a jump after a hit."),
        SCAFFOLD(Page.MOVEMENT, "Scaffold", "Assist with block placement while bridging."),
        AUTO_LADDER(Page.MOVEMENT, "Auto Ladder", "Place a ladder while moving over an edge."),
        CLUTCH(Page.MOVEMENT, "Clutch", "Try to place a block within reach during a fall."),
        LANDING_ASSIST(Page.MOVEMENT, "Landing Assist", "Use an item to soften a fall."),
        AUTO_PEARL(Page.PLAYER, "Auto Pearl", "Select and use an ender pearl."),
        THROW_POTION(Page.PLAYER, "Throw Potions", "Use a selected splash potion."),
        THROW_DEBUFF(Page.PLAYER, "Throw Debuff", "Use a selected debuff potion."),
        BOW_AIM(Page.COMBAT, "Bow Aim", "Estimate an aim point for a bow shot."),
        BLOCK_HIT(Page.COMBAT, "Block Hit", "Coordinate blocking and attack input."),
        HIT_SELECT(Page.COMBAT, "Hit Select", "Time attacks using the target's recovery state."),
        HIT_FLICK(Page.COMBAT, "Hit Flick", "Adjust view direction before a hit."),
        TRACERS(Page.RENDER, "Tracers", "Draw lines to selected entities."),
        STORAGE_ESP(Page.RENDER, "Storage ESP", "Highlight storage blocks."),
        PROJECTILE_ESP(Page.RENDER, "Projectiles", "Visualize nearby projectiles."),
        TRAJECTORIES(Page.RENDER, "Trajectories", "Display projected paths."),
        ARROWS(Page.RENDER, "Arrows", "Indicate the direction of nearby targets."),
        INDICATORS(Page.RENDER, "Indicators", "Show entity indicators."),
        FULLBRIGHT(Page.RENDER, "Fullbright", "Make dark areas easier to see."),
        SEARCH_BLOCKS(Page.RENDER, "Search Blocks", "Highlight matching blocks already loaded by the client."),
        XRAY(Page.RENDER, "X-Ray", "Highlight selected blocks in the loaded world."),
        SPAWNER_FINDER(Page.RENDER, "Spawner Finder", "Highlight detected spawner blocks."),
        BED_PLATES(Page.RENDER, "Bed Plates", "Display information about beds."),
        PROP_HUNT(Page.RENDER, "Prop Hunt", "Highlight candidate props."),
        MURDER_FINDER(Page.RENDER, "Murderer Finder", "Display equipment-based guesses in Murder Mystery."),
        HUD_KEYS(Page.RENDER, "Keystrokes", "Display keyboard and mouse input."),
        HUD_CLOCK(Page.RENDER, "Clock", "Display the local time."),
        HUD_COMPASS(Page.RENDER, "Compass", "Display heading."),
        HUD_ARMOR(Page.RENDER, "Armor Status", "Display armor and durability."),
        HUD_COORDS(Page.RENDER, "Coordinates", "Display position."),
        HUD_BOSS(Page.RENDER, "Boss Bar", "Move and resize the Minecraft boss bar."),
        HUD_CPS(Page.RENDER, "CPS", "Display attack clicks in the last second."),
        HUD_DARKS(Page.RENDER, "Darks List", "List players wearing dark pants."),
        HUD_ENEMIES(Page.RENDER, "Enemy List", "Show the gear and location of players marked as enemies."),
        HUD_FRIENDS(Page.RENDER, "Friend List", "Show the location of friends in your lobby."),
        HUD_NICKED(Page.RENDER, "Nicked List", "Show nicked players and their resolved names."),
        HUD_REGS(Page.RENDER, "Regularity List", "List players wearing Regularity pants."),
        HUD_SPRINT(Page.RENDER, "Sprint Status", "Show sprint, sneak, riding, and flight state."),
        NON_HIGHLIGHTER(Page.RENDER, "Non Highlighter", "Highlight undergeared Pit players."),
        HUD_FPS(Page.RENDER, "FPS", "Display the frame rate."),
        HUD_REACH(Page.RENDER, "Reach Display", "Display observed hit distance."),
        BLOCK_OVERLAY(Page.RENDER, "Block Overlay", "Style the selected block's outline."),
        WEATHER_DISPLAY(Page.RENDER, "Weather", "Change the weather shown by your client."),
        TIME_DISPLAY(Page.RENDER, "Time Changer", "Change the time shown by your client."),
        CLEAR_WATER(Page.RENDER, "Clear Water", "Reduce underwater fog."),
        NO_HURT_CAMERA(Page.RENDER, "No Hurt Camera", "Reduce screen motion when hit."),
        BLOCK_HIT_ANIMATION(Page.RENDER, "Blockhit Animation", "Change the first-person blockhit animation."),
        MOUSE_DELAY_FIX(Page.PLAYER, "Mouse Delay Fix", "Use OpenVape's 1.8.9 mouse handling."),
        FREE_LOOK(Page.RENDER, "Free Look", "Look around without changing your movement direction.");

        // Modules supplied by the companion mods. Keep their identifiers for older settings,
        // but exclude them from the menu, hotkeys, and local gameplay.
        private static final EnumSet<Module> COMPANION_MODULES = EnumSet.of(
            AFK_SCRIPT, AIM_ASSIST, ARMOR_SWITCH, ARROWS,
            AUTO_ARMOR, AUTO_DENICK, AUTO_FISH,
            AUTO_HOTBAR, AUTO_LADDER, AUTO_PEARL,
            AUTO_SOUP, AUTO_TOOL, BAN_DETECTOR, BED_PLATES,
            BLOCK_ESP, BLOCK_HIT, BLOCK_HIT_ANIMATION, BLOCK_OVERLAY, BOW_AIM,
            CHAMS, CLEAR_WATER, CLUTCH, DEAD_LOBBY,
            FAST_PLACE, FOCUS, FREE_CAM, FREE_LOOK, FULLBRIGHT,
            HEALTH_COUNTER, HIT_FLICK, HIT_SELECT, HUD_CLOCK,
            HUD_COMPASS, HUD_KEYS, HUD_REACH,
            INDICATORS, INVENTORY_CLEANER, INVENTORY_MANAGER, INVENTORY_WALK,
            JUMP_RESET, KEEP_SPRINT, KILLAURA, LANDING_ASSIST,
            MOUSE_DELAY_FIX, MURDER_FINDER,
            NEAR_FOCUS, NO_HURT_CAMERA, NO_JUMP_DELAY, PARKOUR,
            PLAYER_GROUPS, POT_REFILLER, PROJECTILE_ESP, PROP_HUNT,
            SAFE_WALK, SCAFFOLD, SEARCH_BLOCKS,
            SPAWNER_FINDER, STORAGE_ESP, THROW_DEBUFF,
            THROW_POTION, TIME_DISPLAY, TRACERS, TRAJECTORIES,
            WEATHER_DISPLAY, XRAY
        );

        static {
            for (Module group : values()) {
                group.parts.removeIf(part -> !part.included());
            }
        }

        boolean included() {
            return !COMPANION_MODULES.contains(this);
        }

        boolean manualAction() {
            switch (this) {
                case AUTO_AURA_ITEM: case AUTO_HEAL_EGG: case AUTO_GHEAD: case AUTO_STEAK: case AUTO_POTATO:
                case AUTO_OBI: case FEATHER_SWAP: case AUTO_MISERY: case AUTO_CHECKOUT: case AUTO_PHOENIX:
                case AUTO_POD: case AUTO_ARMA: case AUTO_DARK: case PAPARAZZI: case VENOM_SWAP:
                case AUTO_BOW: case BULLET_TIME: case W_TAP: case AUTO_CLICKER: case RIGHT_CLICKER:
                case AUTO_SPRINT: case SCRIPTS: case AUTO_PARTY: case PARTY_WARPER: case LOBBY_FOLLOW:
                case INVENTORY_FILL: case AUTO_MATH: case CARE_PACKAGE: case AUTO_RECONNECT: return true;
                default: return false;
            }
        }

        boolean hasHudEntry() {
            return included() && page != Page.RENDER && parts.isEmpty();
        }

        boolean pitOnly() {
            switch (this) {
                case REFILLER: case AUTO_OBI: case AUTO_STREAK: case SWAPS: case INVENTORY_SWAP:
                case AUTO_MISERY: case SCRIPTS: case NO_HIT_DELAY: case HUD_STATS: case HUD_MODULES:
                case HUD_PLAYERS: case HUD_PICKED: case HUD_TARGET:
                case HUD_ARMOR: case HUD_COORDS: case HUD_FPS: case HUD_BOSS: case HUD_CPS:
                case HUD_SPRINT: case AUTO_SPRINT: case POTION_HUD: case NAMETAGS: case PLAYER_ESP:
                case AUTO_CLICKER: case RIGHT_CLICKER: case INVENTORY_FILL: case W_TAP:
                    return false;
                default:
                    return true;
            }
        }

        final Page page;
        final String label;
        final String description;
        final Module parent;
        final List<Module> parts = new ArrayList<>();
        final List<Option> options = new ArrayList<>();
        Option swapDelay, swapSpeed;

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
        MATH_DELAY(Module.AUTO_MATH, "Base response delay (ms)", 0, 5000, 1500),
        MATH_CADENCE(Module.AUTO_MATH, "Timing", 0, 2, 1, "Normal", "Extra", "Extra+"),
        BULLET_RESTORE(Module.BULLET_TIME, "Restore selected slot", 0, 1, 1, "Off", "On"),
        NAMETAG_HEALTH(Module.NAMETAGS, "Show health", 0, 1, 1, "Off", "On"),
        NAMETAG_ITEMS(Module.NAMETAGS, "Show equipment", 0, 1, 1, "Off", "On"),
        ESP_FRIENDS(Module.PLAYER_ESP, "Friends", 0, 1, 1, "Off", "On"),
        ESP_ENEMIES(Module.PLAYER_ESP, "Enemies", 0, 1, 1, "Off", "On"),
        ESP_TEAMMATES(Module.PLAYER_ESP, "Scoreboard teammates", 0, 1, 1, "Off", "On"),
        ESP_OTHERS(Module.PLAYER_ESP, "Other players", 0, 1, 1, "Off", "On"),
        ESP_SEWER(Module.ITEM_ESP, "Nearby chests", 0, 1, 1, "Off", "On"),
        ESP_EGGS(Module.ITEM_ESP, "Dragon eggs", 0, 1, 1, "Off", "On"),
        ESP_TICKETS(Module.ITEM_ESP, "Raffle tickets", 0, 1, 1, "Off", "On"),
        ESP_MYSTICS(Module.ITEM_ESP, "Mystic drops", 0, 1, 1, "Off", "On"),
        BULLET_MAX_DELAY(Module.BULLET_TIME, "Max restore delay (ms)", 0, 1500, 250),
        BULLET_MIN_DELAY(Module.BULLET_TIME, "Min restore delay (ms)", 0, 1500, 100),
        MYSTIC_LIVES(Module.LOW_LIFE, "Highlight at or below (lives)", 0, 20, 5),
        POTION_HIDE_NIGHT_VISION(Module.POTION_HUD, "Hide Night Vision", 0, 1, 1, "Off", "On"),
        POTION_DIRECTION(Module.POTION_HUD, "Layout", 0, 1, 0, "Vertical", "Horizontal"),
        ARMOR_DIRECTION(Module.HUD_ARMOR, "Layout", 0, 1, 0, "Vertical", "Horizontal"),
        COORDS_DIRECTION(Module.HUD_COORDS, "Layout", 0, 1, 0, "Vertical", "Horizontal"),
        SESSION_API(Module.STAT_TRACKER, "PitPanda and PitMart lookup", 0, 1, 0, "Off", "On"),
        FOX_LOBBY_CAPACITY(Module.LOBBY_COUNT, "Lobby capacity", 1, 150, 81),
        EVENT_FEED(Module.EVENT_LIST, "Foxtrot event feed", 0, 1, 0, "Off", "On"),
        SPRINT_TOGGLE(Module.AUTO_SPRINT, "Toggle sprint", 0, 1, 1, "Off", "On"),
        SPRINT_WTAP_FIX(Module.AUTO_SPRINT, "W-Tap compatibility", 0, 1, 1, "Off", "On"),
        SPRINT_FLY_MULTIPLIER(Module.AUTO_SPRINT, "Creative flight multiplier", 1, 10, 4, 2),
        SPRINT_SNEAK(Module.AUTO_SPRINT, "Toggle sneak in singleplayer or as operator", 0, 1, 0, "Off", "On"),
        SPRINT_FLY(Module.AUTO_SPRINT, "Creative flight boost", 0, 1, 0, "Off", "On"),
        AURA_DURATION(Module.AUTO_AURA_ITEM, "Time between uses (seconds)", 1, 120, 15),
        SOUP_HEALTH(Module.SCRIPTS, "Low-health trigger (% max health)", 1, 9, 5, true),
        OBSIDIAN_MIN(Module.AUTO_OBI, "Restock below", 1, 32, 8),
        STREAK_NOTICE(Module.AUTO_STREAK, "Kill notices", 0, 1, 1, "Off", "On"),
        STREAK_INTERVAL(Module.AUTO_STREAK, "Notice every (kills)", 1, 25, 1),
        STREAK_TIMEOUT(Module.AUTO_STREAK, "Practice timeout (s, 0 = off)", 0, 120, 0),
        STREAK_HUD(Module.AUTO_STREAK, "Show streak in HUD", 0, 1, 1, "Off", "On"),
        INVENTORY_SWAP_ROW(Module.INVENTORY_SWAP, "Inventory row", 0, 2, 2, "Top", "Middle", "Bottom"),
        POD_HEALTH(Module.AUTO_POD, "Switch at (% max health)", 1, 9, 4, true),
        POD_RESTORE_HEALTH(Module.AUTO_POD, "Restore at (% max health, 0 = above switch)", 0, 10, 0, true),
        POD_TRIGGER(Module.AUTO_POD, "Trigger", 0, 1, 0, "Low health", "Damage"),
        MISERY_SLOT(Module.AUTO_MISERY, "Practice opener slot", 1, 9, 2),
        MISERY_TRIGGER(Module.AUTO_MISERY, "Trigger", 0, 1, 0, "New target", "Attacking"),
        VENOM_MODE(Module.VENOM_SWAP, "Mode", 0, 1, 0, "Automatic", "Manual cycle"),
        VENOM_LEGGINGS(Module.VENOM_SWAP, "Preferred leggings on second press", 0, 1, 0, "Diamond", "Protection I"),
        DARK_SPADE_SLOT(Module.DARK_SWAP, "Spade hotbar slot", 1, 9, 3),
        VENOM_SLOT(Module.VENOM_SWAP, "Spade hotbar slot", 1, 9, 3),
        SCRIPT_MODE(Module.SCRIPTS, "Mode", 0, 1, 0, "Simple", "Advanced"),
        FILTER_BOTS(Module.ANTI_BOT, "AntiBot", 0, 1, 1, "Off", "On"),
        TEAMS_BY_SERVER(Module.ANTI_BOT, "Teams by server", 0, 1, 0, "Off", "On"),
        TEAMS_BY_COLOR(Module.ANTI_BOT, "Teams by color", 0, 1, 0, "Off", "On"),
        AUTO_DETECT_TEAM_COLOR(Module.ANTI_BOT, "Auto-Detect color", 0, 1, 1, "Off", "On"),
        TEAM_COLOR(Module.ANTI_BOT, "Your team color", 0, 15, 10, "Black", "Dark Blue", "Dark Green", "Dark Aqua",
            "Dark Red", "Dark Purple", "Gold", "Gray", "Dark Gray", "Blue", "Green", "Aqua", "Red", "Purple", "Yellow", "White"),
        RECOLOR_TEAM_VISUALS(Module.ANTI_BOT, "Recolor visuals", 0, 1, 0, "Off", "On"),
        MIDDLE_SLOT(Module.SCRIPTS, "Middle Hotbar", 1, 9, 5),
        DEBUG_LOG(Module.SCRIPTS, "Debug Log", 0, 1, 0, "Off", "On"),
        SPRINT_RETAIN(Module.KEEP_SPRINT, "Retain movement (%)", 60, 100, 95),
        SPRINT_RESET(Module.KEEP_SPRINT, "Reset sprint", 0, 1, 0, "Off", "On"),
        SPRINT_JUMP_GUARD(Module.KEEP_SPRINT, "Block sprint-jump hits", 0, 1, 0, "Off", "On"),
        SPRINT_CANCEL_INVIS(Module.AUTO_SPRINT, "Cancel while invisible", 0, 1, 0, "Off", "On"),
        CLICK_MODE(Module.AUTO_CLICKER, "Cadence", 0, 4, 3, "Steady", "Jitter", "Normal", "Extra", "Extra+"),
        CLICK_RATE(Module.AUTO_CLICKER, "Steady / Jitter CPS", 1, 12, 6),
        CLICK_MIN_CPS(Module.AUTO_CLICKER, "Minimum CPS", 1, 20, 9, 3),
        CLICK_MAX_CPS(Module.AUTO_CLICKER, "Maximum CPS", 1, 20, 13, 3),
        CLICK_LEFT(Module.AUTO_CLICKER, "Left click", 0, 1, 1, "Off", "On"),
        CLICK_HOLD(Module.AUTO_CLICKER, "Activation", 0, 1, 1, "Always", "Hold button"),
        CLICK_BREAK_BLOCKS(Module.AUTO_CLICKER, "Allow sustained mining", 0, 1, 1, "Off", "On"),
        CLICK_BREAK_DELAY(Module.AUTO_CLICKER, "Mining delay (ms)", 0, 2000, 0),
        CLICK_TRIGGER(Module.AUTO_CLICKER, "Trigger mode", 0, 1, 0, "Off", "On"),
        CLICK_WEAPON(Module.AUTO_CLICKER, "Melee weapon only", 0, 1, 0, "Off", "On"),
        CLICK_LIMIT_ITEMS(Module.AUTO_CLICKER, "Use item whitelist", 0, 1, 0, "Off", "On"),
        RIGHT_MODE(Module.RIGHT_CLICKER, "Cadence", 0, 2, 2, "Normal", "Extra", "Extra+"),
        RIGHT_MIN_CPS(Module.RIGHT_CLICKER, "Minimum CPS", 1, 20, 7, 3),
        RIGHT_MAX_CPS(Module.RIGHT_CLICKER, "Maximum CPS", 1, 20, 13, 3),
        RIGHT_HOLD(Module.RIGHT_CLICKER, "Activation", 0, 1, 1, "Always", "Hold button"),
        RIGHT_CAKES(Module.RIGHT_CLICKER, "Cake clicks", 0, 2, 0, "Off", "Include cakes", "Cakes only"),
        RIGHT_BLOCKS(Module.RIGHT_CLICKER, "Blocks only", 0, 1, 1, "Off", "On"),
        CLICK_INV_CPS(Module.INVENTORY_FILL, "Inventory fill CPS", 5, 20, 15, 3),
        ASSIST_FOV(Module.AIM_ASSIST, "Aim cone", 5, 75, 25),
        ASSIST_STEP(Module.AIM_ASSIST, "Max turn per tick", 1, 20, 5),
        ASSIST_DISTANCE(Module.AIM_ASSIST, "Distance", 1, 8, 5),
        ASSIST_PRIORITY(Module.AIM_ASSIST, "Target priority", 0, 4, 1, "Distance", "Yaw", "Threat", "Armor", "Health"),
        ASSIST_AREA(Module.AIM_ASSIST, "Target area", 0, 1, 0, "Center", "Closest"),
        ASSIST_STRAFE(Module.AIM_ASSIST, "Strafe increase", 0, 1, 0, "Off", "On"),
        ASSIST_INPUT(Module.AIM_ASSIST, "Activation", 0, 1, 0, "Hold attack", "Always"),
        ASSIST_VERTICAL(Module.AIM_ASSIST, "Vertical aim", 0, 1, 1, "Off", "On"),
        ASSIST_BLOCK(Module.AIM_ASSIST, "Pause over blocks", 0, 1, 1, "Off", "On"),
        ASSIST_WEAPON(Module.AIM_ASSIST, "Melee weapon only", 0, 1, 0, "Off", "On"),
        KILLAURA_RATE(Module.KILLAURA, "Strikes per second", 1, 12, 5),
        AIM_RANGE(Module.KILLAURA, "Melee range", 1, 3, 3),
        AURA_SWING(Module.KILLAURA, "Swing range", 1, 6, 4),
        AURA_ANGLE(Module.KILLAURA, "Max angle", 1, 360, 90),
        AURA_TARGETS(Module.KILLAURA, "Max targets", 1, 6, 1),
        AURA_PRIORITY(Module.KILLAURA, "Target priority", 0, 4, 0, "Distance", "Yaw", "Threat", "Armor", "Health"),
        AURA_HOLD(Module.KILLAURA, "Require mouse down", 0, 1, 0, "Off", "On"),
        SKIP_TEAMS(Module.AUTO_BOW, "Skip teammates (PvP)", 0, 1, 1, "Off", "On"),
        SKIP_PICKED(Module.AUTO_BOW, "Skip picked players (PvP)", 0, 1, 1, "Off", "On"),
        BOW_RANGE(Module.AUTO_BOW, "Range", 6, 48, 24),
        BOW_DRAW(Module.AUTO_BOW, "Draw ticks", 6, 20, 20),
        BOW_VARIATION(Module.AUTO_BOW, "Extra draw ticks", 0, 10, 2),
        BOW_PAUSE(Module.AUTO_BOW, "Pause ticks", 0, 40, 6),
        PANT_SLOT(Module.PANT_SWAP, "Inventory slot", 1, 36, 9),
        SWORD_SLOT(Module.SWORD_SWAP, "Hotbar slot", 1, 9, 2),
        DARK_HEALTH(Module.AUTO_DARK, "Target health (% of max)", 1, 10, 4, true),
        PHOENIX_HEALTH(Module.AUTO_PHOENIX, "Switch at (% max health)", 1, 9, 4, true),
        PHOENIX_RESTORE_HEALTH(Module.AUTO_PHOENIX, "Restore at (% max health, 0 = above switch)", 0, 10, 0, true),
        VENOM_RESTORE(Module.VENOM_SWAP, "Automatic restore after venom", 0, 1, 1, "Off", "On"),
        TARGET_HUD_TIMEOUT(Module.HUD_TARGET, "Combat linger (seconds)", 0, 60, 5),
        WTAP_ANTIBOT(Module.W_TAP, "Respect Anti Bot", 0, 1, 1, "Off", "On"),
        WTAP_DISTANCE(Module.W_TAP, "Max hit distance", 1, 6, 3),
        WTAP_CHANCE(Module.W_TAP, "Chance (%)", 0, 100, 100),
        WTAP_RELEASE(Module.W_TAP, "Release delay (ms)", 0, 500, 20),
        WTAP_REPRESS(Module.W_TAP, "Re-press delay (ms)", 0, 500, 20),
        WTAP_SELECT(Module.W_TAP, "Select vulnerable hits", 0, 1, 0, "Off", "On"),
        FAST_PLACE_DELAY(Module.FAST_PLACE, "Delay (ticks)", 0, 4, 1),
        FAST_PLACE_ITEMS(Module.FAST_PLACE, "Held item", 0, 2, 1, "All", "Blocks", "Projectiles"),
        FISH_RECAST_CAUGHT(Module.AUTO_FISH, "Recast caught entities", 0, 1, 0, "Off", "On"),
        FISH_RECAST_GROUND(Module.AUTO_FISH, "Recast on ground", 0, 1, 0, "Off", "On"),
        FISH_REFILL(Module.AUTO_FISH, "Refill rods", 0, 1, 1, "Off", "On"),
        LOOT_DELAY(Module.CARE_PACKAGE, "Click delay (ms)", 50, 500, 125),
        LOOT_KEEP_OPEN(Module.CARE_PACKAGE, "Keep chest open", 0, 1, 1, "Off", "On"),
        CAM_SPEED(Module.FREE_CAM, "Camera speed", 1, 15, 5),
        INCOMING_DAMAGE_TIMEOUT(Module.INCOMING_DAMAGE, "Clear after (seconds)", 0, 120, 15),
        RING_RADIUS(Module.MID_COUNT, "Ring radius", 2, 28, 8),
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
        CONSUMABLE_HEALTH(Module.AUTO_GHEAD, "Use at (% max health)", 1, 9, 5, true),
        STEAK_HEALTH(Module.AUTO_STEAK, "Use at (% max health)", 1, 9, 5, true),
        EGG_PAUSE_BEAST(Module.AUTO_HEAL_EGG, "Pause during Beast", 0, 1, 0, "Off", "On"),
        NON_HIGHLIGHTER_BYPASS(Module.NON_HIGHLIGHTER, "Bypass Anti Bot", 0, 1, 0, "Off", "On"),
        HEAL_EGG_HEALTH(Module.AUTO_HEAL_EGG, "Select at (% max health)", 1, 9, 5, true),
        POTATO_HEALTH(Module.AUTO_POTATO, "Use at (% max health)", 1, 9, 5, true),
        PROXIMITY_RANGE(Module.PROXIMITY, "Alert range", 4, 40, 12),
        PROC_HITS(Module.PROC_TICKS, "Perun fallback hits", 2, 8, 4),
        VENOM_PROC_HITS(Module.PROC_TICKS, "Venom fallback hits", 2, 8, 3),
        FOCUS_GROUP(Module.FOCUS, "Show", 0, 2, 0, "Enemies", "Friends", "Diamond"),
        FOCUS_DISTANCE(Module.NEAR_FOCUS, "Range", 8, 64, 32),
        TRACKER_SOUND(Module.SOUND_REMOVER, "Sound", 0, 2, 0, "Thunder", "Note", "Both"),
        TELEBOW_SECONDS(Module.TELEBOW_ROTATION, "Unknown tier cooldown (s)", 1, 90, 20),
        STREAK_GOAL(Module.STREAK_INFO, "Kill goal", 5, 200, 50),
        MEGASTREAK_GOAL(Module.STREAK_INFO, "Megastreak milestone (0 = off)", 0, 200, 50),
        STREAK_GOLD(Module.STREAK_INFO, "Gold target", 0, 100000, 10000),
        PAPARAZZI_EQUIP(Module.PAPARAZZI, "Equip before end", 0, 1, 0, "Off", "On"),
        INVENTORY_SWAP_DELAY(Module.INVENTORY_SWAP),
        INVENTORY_SWAP_SPEED(Module.INVENTORY_SWAP, true),
        FEATHER_SET(Module.FEATHER_WARNING, "Set detection", 0, 2, 0, "Mystic armor", "Armor + mystic weapon", "Any gear"),
        FEATHER_SWAP_DELAY(Module.FEATHER_SWAP),
        FEATHER_SWAP_SPEED(Module.FEATHER_SWAP, true),
        FEATHER_PAUSE_BEAST(Module.FEATHER_SWAP, "Put feather away during Beast", 0, 1, 0, "Off", "On"),
        ARMA_SWAP_DELAY(Module.ARMA_SWAP),
        ARMA_SWAP_SPEED(Module.ARMA_SWAP, true),
        AUTO_ARMA_TIMEOUT(Module.AUTO_ARMA, "Restore after last hit (seconds)", 1, 20, 6),
        AUTO_ARMA_SWAP_DELAY(Module.AUTO_ARMA),
        AUTO_ARMA_SWAP_SPEED(Module.AUTO_ARMA, true),
        PANT_SWAP_DELAY(Module.PANT_SWAP),
        PANT_SWAP_SPEED(Module.PANT_SWAP, true),
        SWORD_SWAP_DELAY(Module.SWORD_SWAP),
        SWORD_SWAP_SPEED(Module.SWORD_SWAP, true),
        DARK_SWAP_DELAY(Module.DARK_SWAP),
        DARK_SWAP_SPEED(Module.DARK_SWAP, true),
        VENOM_SWAP_DELAY(Module.VENOM_SWAP),
        VENOM_SWAP_SPEED(Module.VENOM_SWAP, true),
        RIGHT_SWAP_DELAY(Module.RIGHT_SWAP),
        RIGHT_SWAP_SPEED(Module.RIGHT_SWAP, true),
        HOTBAR_SWAP_DELAY(Module.HOTBAR_SWAP),
        HOTBAR_SWAP_SPEED(Module.HOTBAR_SWAP, true),
        AUTO_PHOENIX_SWAP_DELAY(Module.AUTO_PHOENIX),
        AUTO_PHOENIX_SWAP_SPEED(Module.AUTO_PHOENIX, true),
        CHECKOUT_SWAP_DELAY(Module.AUTO_CHECKOUT),
        CHECKOUT_SWAP_SPEED(Module.AUTO_CHECKOUT, true),
        AUTO_POD_SWAP_DELAY(Module.AUTO_POD),
        AUTO_POD_SWAP_SPEED(Module.AUTO_POD, true),
        AUTO_DARK_SWAP_DELAY(Module.AUTO_DARK),
        AUTO_DARK_SWAP_SPEED(Module.AUTO_DARK, true),
        AUTO_MISERY_SWAP_DELAY(Module.AUTO_MISERY),
        AUTO_MISERY_SWAP_SPEED(Module.AUTO_MISERY, true),
        PAPARAZZI_SWAP_DELAY(Module.PAPARAZZI),
        PAPARAZZI_SWAP_SPEED(Module.PAPARAZZI, true),
        OBSIDIAN_SWAP_DELAY(Module.AUTO_OBI),
        OBSIDIAN_SWAP_SPEED(Module.AUTO_OBI, true),
        SCRIPT_SWAP_DELAY(Module.SCRIPTS),
        SCRIPT_SWAP_SPEED(Module.SCRIPTS, true),
        AURA_SWAP_DELAY(Module.AUTO_AURA_ITEM),
        AURA_SWAP_SPEED(Module.AUTO_AURA_ITEM, true),
        EGG_SWAP_DELAY(Module.AUTO_HEAL_EGG),
        EGG_SWAP_SPEED(Module.AUTO_HEAL_EGG, true),
        STEAK_SWAP_DELAY(Module.AUTO_STEAK),
        STEAK_SWAP_SPEED(Module.AUTO_STEAK, true),
        POTATO_SWAP_DELAY(Module.AUTO_POTATO),
        POTATO_SWAP_SPEED(Module.AUTO_POTATO, true);

        final String label;
        final int min;
        final int max;
        final int initial;
        final int decimals;
        final int scale;
        final String[] choices;
        private boolean healthFraction;
        private boolean swapStep;

        Option(Module module) {
            this(module, false);
        }

        Option(Module module, boolean speed) {
            this(module, speed ? "Swap speed (ticks per step)" : "Swap delay (ticks)", 0, speed ? 20 : 40, 0);
            if (speed) {
                swapStep = true;
                module.swapSpeed = this;
            } else {
                module.swapDelay = this;
            }
        }

        Option(Module module, String label, int min, int max, int initial, boolean healthFraction) {
            this(module, label, min, max, initial, 0);
            this.healthFraction = healthFraction;
        }

        Option(Module module, String label, int min, int max, int initial, String... choices) {
            this(module, label, min, max, initial, 0, choices);
        }

        Option(Module module, String label, int min, int max, int initial, int decimals, String... choices) {
            this.label = label;
            this.decimals = decimals;
            this.scale = (int) Math.pow(10, decimals);
            this.min = min * scale;
            this.max = max * scale;
            this.initial = initial * scale;
            this.choices = choices;
            module.options.add(this);
        }

        String displayValue(int value) {
            return decimals == 0 ? Integer.toString(value) : BigDecimal.valueOf(value, decimals).stripTrailingZeros().toPlainString();
        }

        String sliderValue(int value) {
            if (healthFraction) return value * 10 + "%";
            if (swapStep && value == 0) return "Default";
            return displayValue(value);
        }
    }

    final EnumMap<Module, Boolean> enabled = new EnumMap<>(Module.class);
    final EnumMap<Module, Boolean> locked = new EnumMap<>(Module.class);
    final EnumMap<Module, Integer> manualKeys = new EnumMap<>(Module.class);
    final EnumMap<Module, Integer> keys = new EnumMap<>(Module.class);
    final EnumMap<Option, Integer> values = new EnumMap<>(Option.class);
    final EnumMap<EspGroup, Integer> espColors = new EnumMap<>(EspGroup.class);
    final EnumMap<Widget, HudLayout> hudLayouts = new EnumMap<>(Widget.class);
    final List<ScriptRule> scripts = new ArrayList<>();
    int venomPanicKey;
    final EnumSet<Module> favorites = EnumSet.noneOf(Module.class);
    final EnumSet<Module> hiddenMenuEntries = EnumSet.noneOf(Module.class);
    final EnumSet<Module> hiddenHudEntries = EnumSet.noneOf(Module.class);
    MenuSize menuSize = MenuSize.STANDARD;
    MenuAccent menuAccent = MenuAccent.BLUE;
    Integer customMenuAccent;
    String clickWhitelist = "swords,axes,pickaxes";
    boolean menuDescriptions;
    boolean minecraftGuiFont;
    int panelOpacity = 100;
    int backdropOpacity = 54;
    int hudBackgroundOpacity = 100;
    boolean chat = true;
    boolean checkForUpdates = true;
    String pitServer = "";
    final java.util.Properties pitPreferences = new java.util.Properties();

    Controls() {
        for (Module module : Module.values()) {
            enabled.put(module, module == Module.HUD_STATS);
            locked.put(module, false);
            keys.put(module, 0);
            manualKeys.put(module, 0);
        }
        for (Option option : Option.values()) {
            values.put(option, option.initial);
        }
        resetHudLayouts();
    }

    int foxtrotColor(String key, int fallback) {
        Integer color = RangeUi.parseHexColor(pitPreferences.getProperty("foxtrot." + key));
        return color == null ? fallback : color;
    }

    int espColor(EspGroup group) {
        return espColors.getOrDefault(group, group.defaultColor);
    }

    int accentColor() {
        return customMenuAccent == null ? menuAccent.color : customMenuAccent;
    }

    void resetHudLayouts() {
        for (Widget widget : Widget.values()) {
            hudLayouts.put(widget, new HudLayout(widget));
        }
    }

    int value(Option option) {
        return values.get(option);
    }

    int swapDelay(Module module) {
        return module.swapDelay == null ? 0 : value(module.swapDelay);
    }

    int swapSpeed(Module module) {
        return module.swapSpeed == null ? 0 : value(module.swapSpeed);
    }

    float decimalValue(Option option) {
        return value(option) / (float) option.scale;
    }

    boolean manualVenom() {
        return value(Option.VENOM_MODE) == 1;
    }

    boolean configuredOn(Module module) {
        return module.included() && enabled.get(module) && (module.parent == null || enabled.get(module.parent));
    }

    boolean active(Module module) {
        return configuredOn(module);
    }

    boolean toggle(Module module) {
        if (!module.included() || locked.get(module)) {
            return false;
        }
        enabled.put(module, !enabled.get(module));
        return true;
    }

    List<Module> activeHudModules() {
        List<Module> modules = new ArrayList<>();
        for (Module module : Module.values()) {
            if (module.hasHudEntry() && active(module) && !hiddenHudEntries.contains(module)) {
                modules.add(module);
            }
        }
        return Collections.unmodifiableList(modules);
    }
}
