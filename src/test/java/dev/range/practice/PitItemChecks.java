package dev.range.practice;

import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.fml.common.Loader;

import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public final class PitItemChecks {
    public static void main(String[] args) throws ReflectiveOperationException {
        URLClassLoader testClasspath = (URLClassLoader) PitItemChecks.class.getClassLoader();
        Launch.classLoader = new LaunchClassLoader(testClasspath.getURLs());
        Launch.blackboard = new HashMap<>();
        Thread.currentThread().setContextClassLoader(Launch.classLoader);
        Launch.classLoader.loadClass(PitItemChecks.class.getName()).getMethod("runChecks").invoke(null);
    }

    public static void runChecks() throws IOException {
        Loader.injectData("11", "15", "1", "2318", "1.8.9", "stable_22", new File("."), Collections.emptyList());
        Bootstrap.register();
        consumables();
        enchantments();
        gearIdentity();
        statusNotices();
        eventNotices();
        simulationLabels();
        hudVisibilitySettings();
        standaloneSettingsRoundTrip();
        releaseVersions();
        System.out.println("Pit item, gear, cooldown, status, standalone settings and release checks passed");
    }

    private static void consumables() {
        require(PitCombat.Consumable.GOLDEN_HEAD.ready(item(Items.skull, 3, "§6Golden Head")), "Golden Head");
        require(!PitCombat.Consumable.GOLDEN_HEAD.ready(item(Items.paper, 0, "Golden Head")), "renamed paper is not a head");
        require(PitCombat.Consumable.STEAK.ready(item(Items.cooked_beef, 0, "AAA Steak")), "AAA Steak");
        require(PitCombat.Consumable.STEAK.ready(item(Items.cooked_beef, 0, "Tasty Steak")), "Tasty Steak");
        require(!PitCombat.Consumable.STEAK.ready(item(Items.cooked_beef, 0, "Steak", "Mention of AAA Steak")), "ordinary steak");
        require(PitCombat.Consumable.AURA.ready(item(Items.magma_cream, 0, "Aura of Protection")), "exact Aura name");
        require(PitCombat.Consumable.SOUP.ready(item(Items.mushroom_stew, 0, "Tasty Soup")), "Tasty Soup");
        require(PitCombat.Consumable.SOUP.ready(item(Items.mushroom_stew, 0, "Assist Soup")), "Assist Soup");
        require(!PitCombat.Consumable.SOUP.ready(new ItemStack(Items.mushroom_stew)), "vanilla mushroom stew");
        require(PitCombat.Consumable.RAGE_POTATO.ready(item(Items.baked_potato, 0, "Rage Potato")), "Rage Potato");

        ItemStack readyEgg = item(Items.spawn_egg, 96, "§aFirst-Aid Egg");
        ItemStack cooldownEgg = item(Items.spawn_egg, 51, "§cFirst-Aid Egg");
        require(PitCombat.Consumable.EGG.ready(readyEgg), "ready egg");
        require(PitCombat.Consumable.EGG.onCooldown(cooldownEgg) && !PitCombat.Consumable.EGG.ready(cooldownEgg), "cooldown egg");
        require(!PitCombat.Consumable.EGG.ready(new ItemStack(Items.spawn_egg, 1, 96)), "vanilla spawn egg");
        require(!PitItems.jumpPotion(item(Items.paper, 0, "Jump Potion")), "potion type required");
        require(PitItems.jumpPotion(item(Items.potionitem, 0, "Potion of Jump IV")), "server-named Jump IV");
    }

    private static void enchantments() {
        String perun = "Combo: Perun's Wrath";
        ItemStack sword = item(Items.golden_sword, 0, "§6Tier III Sword", "§dRARE! §9Combo: Perun’s Wrath III",
            "§7Every 4th strike", "§7strikes lightning.", "", "§7Lives: §a4§7/§a10");
        require(PitItems.enchantTier(sword, perun) == 3, "colored Perun header");
        require(PitItems.procHits(sword, perun, 7) == 4, "numeric cadence split across lines");
        require(PitItems.enchants(sword).contains("RARE! Combo: Perun’s Wrath III"), "rare combo displayed in equipment");
        require(PitItems.lives(sword) == 4, "displayed lives");
        require(PitItems.hasEnchant(item(Items.golden_sword, 0, "Mystic Sword", "Gamble! II"), "Gamble"), "Gamble punctuation");
        ItemStack unrelated = item(Items.leather_leggings, 0, "Dark Lookalikes", "Strong versus Combo: Venom", "Lose 1 life on proc");
        require(!PitItems.hasEnchant(unrelated, "Combo: Venom") && !PitItems.darkPants(unrelated), "lore mention is not an enchant");
        require(PitItems.lives(unrelated) == -1, "activation cost is not remaining lives");
        require(PitItems.darkPants(item(Items.leather_leggings, 0, "Tier II Pants", "Somber")), "unranked Somber header");
        require(!PitItems.combatSpade(item(Items.diamond_sword, 0, "Combat Spade")), "spade must be a shovel");
        require(PitItems.enchantTier(item(Items.leather_leggings, 0, "Mystic Pants", "§dRARE! §9Escape Pod II"),
            "Escape Pod") == 2, "colored Escape Pod header");

        require(PitCombat.telebowSeconds(item(Items.bow, 0, "Mystic Bow", "Telebow I"), 12) == 90, "Telebow I default");
        require(PitCombat.telebowSeconds(item(Items.bow, 0, "Mystic Bow", "Telebow II"), 12) == 45, "Telebow II default");
        require(PitCombat.telebowSeconds(item(Items.bow, 0, "Mystic Bow", "Telebow III"), 12) == 20, "Telebow III default");
        require(PitCombat.telebowSeconds(item(Items.bow, 0, "Mystic Bow", "Telebow", "§7A 25 second cooldown."), 12) == 25,
            "server Telebow lore overrides estimate");
        require(PitCombat.telebowSeconds(item(Items.bow, 0, "Mystic Bow", "Better against Telebow III"), 12) == 0,
            "ordinary bow never gets a Telebow timer");
    }

    private static void gearIdentity() {
        ItemStack original = item(Items.leather_leggings, 0, "Mystic Pants", "RARE! Phoenix II", "Lives: 2/10");
        original.getTagCompound().setString("uuid", "original");
        ItemStack used = item(Items.leather_leggings, 1, "Mystic Pants", "RARE! Phoenix II", "Lives: 1/10");
        used.getTagCompound().setString("uuid", "original");
        require(PitItems.sameGear(original, used), "spent life and wear preserve gear identity");
        used.getTagCompound().setString("uuid", "another pair");
        require(!PitItems.sameGear(original, used), "different item IDs must not be restored");
    }

    private static void statusNotices() {
        require(PitGameplay.incomingEffectSeconds("VENOM! You’ve been poisoned for 12s", true) == 12, "incoming Venom");
        require(PitGameplay.incomingEffectSeconds("VENOM! You venomed Alex for 12s", true) == 0, "outgoing Venom");
        require(PitGameplay.incomingEffectSeconds("VENOM! Alex was venomed for 12s", true) == 0, "third-party Venom");
        require(PitGameplay.incomingEffectSeconds("PIN DOWN! You were pinned for 5 seconds", false) == 5, "incoming Pin Down");
        require(PitGameplay.incomingEffectSeconds("PIN DOWN! You pinned Alex for 5 seconds", false) == 0, "outgoing Pin Down");
        require(PitGameplay.incomingEffectSeconds("You were venomed", true) == 0, "duration is required for a countdown");
    }

    private static void eventNotices() {
        Map<String, Long> events = new HashMap<>();
        PitGameplay.updateEvents(events, "MAJOR EVENT! RAGE PIT in 3 mins [INFO]", 100, 0, "pitclassic.net");
        require(Long.valueOf(3700).equals(events.get("major RAGE PIT starts")), "short major countdown");
        PitGameplay.updateEvents(events, "MAJOR EVENT! RAGE PIT starting now", 3700, 0, "pitclassic.net");
        require(events.size() == 1 && Long.valueOf(8500).equals(events.get("major RAGE PIT ends")),
            "start replaces countdown with PitClassic estimate");
        PitGameplay.updateEvents(events, "MAJOR EVENT! RAGE PIT ends in 15 secs", 8180, 0, "pitclassic.net");
        require(Long.valueOf(8480).equals(events.get("major RAGE PIT ends")), "explicit end supersedes estimate");
        PitGameplay.updateEvents(events, "PIT EVENT ENDED: RAGE PIT!", 8400, 0, "pitclassic.net");
        require(events.isEmpty(), "server end clears countdown");
        PitGameplay.updateEvents(events, "MINOR EVENT! KOTH in City for 4 min", 100, 0, "pitclassic.net");
        require(Long.valueOf(4900).equals(events.get("minor KOTH in City ends")), "minor event with location");
        PitGameplay.updateEvents(events, "MINOR EVENT! KOTH in City ended", 4510, 0, "pitclassic.net");
        require(events.isEmpty(), "minor event end without punctuation");
        PitGameplay.updateEvents(events, "MAJOR EVENT! BEAST starting now", 100, 0, "example.test");
        require(events.isEmpty(), "unknown servers need an explicit end");
    }

    private static void simulationLabels() {
        ChatComponentText ordinaryName = new ChatComponentText("NpcFan");
        require(PracticeEngine.labeledSimulation(new ChatComponentText("§a[§bNPC§a] Trainer"), null, null),
            "colored NPC display label");
        require(PracticeEngine.labeledSimulation(ordinaryName, null, new ChatComponentText("[ Simulated ] Trainer")),
            "explicit tab label");
        ScorePlayerTeam team = new Scoreboard().createTeam("test");
        team.setNamePrefix("[NPC] ");
        require(PracticeEngine.labeledSimulation(ordinaryName, team, null), "scoreboard prefix label");
        team.setNamePrefix("");
        team.setNameSuffix(" [SIMULATED]");
        require(PracticeEngine.labeledSimulation(ordinaryName, team, null), "scoreboard suffix label");
        team.setNameSuffix("");
        require(!PracticeEngine.labeledSimulation(ordinaryName, team, new ChatComponentText("[VIP] NpcFan")),
            "ordinary player name and rank");
        require(!PracticeEngine.labeledSimulation(null, null, null), "missing metadata stays unclassified");
        require(new Controls().toggle(Controls.Module.ANTI_BOT), "Range Practice Anti Bot is available");
    }

    private static void hudVisibilitySettings() throws IOException {
        Path directory = Files.createTempDirectory("range-hud-visibility-");
        Path settings = directory.resolve("settings.properties");
        SettingsStore store = new SettingsStore(directory);
        try {
            Files.write(settings, "swaps.enabled=true\ninventory_swap.enabled=true\nscripts.enabled=true\n"
                .getBytes(StandardCharsets.UTF_8));
            Controls controls = new Controls();
            store.load(controls);
            require(controls.activeHudModules().contains(Controls.Module.SCRIPTS), "older settings show HUD entries");
            controls.hiddenHudEntries.add(Controls.Module.SCRIPTS);
            store.save(controls);
            store.saveProfile("Hidden Scripts", controls);

            Controls reloaded = new Controls();
            store.load(reloaded);
            require(reloaded.active(Controls.Module.SCRIPTS), "hiding a HUD entry leaves its module enabled");
            require(!reloaded.activeHudModules().contains(Controls.Module.SCRIPTS), "HUD hides only the selected module");
            require(reloaded.activeHudModules().contains(Controls.Module.INVENTORY_SWAP), "another entry remains visible");
            reloaded.hiddenHudEntries.clear();
            require(reloaded.activeHudModules().contains(Controls.Module.SCRIPTS), "HUD entry can be shown again");
            store.loadProfile("Hidden Scripts", reloaded);
            require(!reloaded.activeHudModules().contains(Controls.Module.SCRIPTS), "profile restores hidden HUD entry");
        } finally {
            Files.deleteIfExists(directory.resolve("profiles").resolve("Hidden Scripts.properties"));
            Files.deleteIfExists(directory.resolve("profiles"));
            Files.deleteIfExists(settings);
            Files.delete(directory);
        }
    }

    private static void standaloneSettingsRoundTrip() throws IOException {
        Path directory = Files.createTempDirectory("range-standalone-check-");
        Path settings = directory.resolve("settings.properties");
        try {
            Files.write(settings, ("auto_clicker.enabled=true\nauto_clicker.key=19\n"
                + "auto_clicker.implementation=RANGE_PRACTICE\nauto_pod.enabled=true\npod_health=5\n"
                + "swaps.enabled=true\ninventory_swap.enabled=true\nscripts.enabled=true\nscripts.count=1\n"
                + "menu.favorites=AUTO_CLICKER,INVENTORY_SWAP\nmenu.accent=MINT\nupdates.auto_check=false\n")
                .getBytes(StandardCharsets.UTF_8));
            SettingsStore store = new SettingsStore(directory);
            Controls controls = new Controls();
            store.load(controls);
            store.save(controls);
            Controls reloaded = new Controls();
            store.load(reloaded);
            require(!reloaded.active(Controls.Module.AUTO_CLICKER), "legacy enabled clicker cannot run");
            require(!reloaded.toggle(Controls.Module.AUTO_CLICKER), "companion modules cannot be toggled");
            require(reloaded.active(Controls.Module.AUTO_POD) && reloaded.value(Controls.Option.POD_HEALTH) == 5,
                "Auto Pod retains saved settings");
            require(Controls.Module.AUTO_POD.parent == null, "Auto Pod appears on its own in Combat");
            require(reloaded.active(Controls.Module.INVENTORY_SWAP), "unique swap remains active");
            require(reloaded.active(Controls.Module.SCRIPTS) && reloaded.scripts.size() == 1, "scripts survive upgrade");
            require(reloaded.favorites.contains(Controls.Module.INVENTORY_SWAP)
                && !reloaded.favorites.contains(Controls.Module.AUTO_CLICKER), "legacy favorites are filtered");
            require(reloaded.menuAccent == Controls.MenuAccent.MINT, "appearance survives upgrade");
            require(!reloaded.checkForUpdates, "automatic update preference survives saving");
            reloaded.enabled.put(Controls.Module.SWAPS, false);
            store.save(reloaded);
            store.load(controls);
            require(controls.active(Controls.Module.SCRIPTS), "Scripts runs independently of Swaps");
            require(controls.active(Controls.Module.AUTO_POD), "Auto Pod runs independently of Swaps");
            Files.write(settings, "swaps.enabled=false\nscripts.enabled=true\nscripts.count=1\n"
                .getBytes(StandardCharsets.UTF_8));
            store.load(controls);
            require(!controls.active(Controls.Module.SCRIPTS) && controls.scripts.size() == 1,
                "legacy paused Scripts stays off while retaining rules");
        } finally {
            Files.deleteIfExists(settings);
            Files.delete(directory);
        }
    }

    private static void releaseVersions() {
        UpdateChecker.Result update = UpdateChecker.readRelease(new StringReader("{\"tag_name\":\"v1.6.10\"}"), "1.6.9");
        require("v1.6.10".equals(update.tag) && update.releaseUrl().endsWith("/releases/tag/v1.6.10"),
            "version components compare numerically");
        require(UpdateChecker.readRelease(new StringReader("{\"tag_name\":\"v1.6.6\"}"), "1.6.6").tag == null,
            "installed release is current");
        require(UpdateChecker.readRelease(new StringReader("{\"tag_name\":\"v1.6.9\"}"), "1.7.0").tag == null,
            "newer installation stays current");
        try {
            UpdateChecker.readRelease(new StringReader("{\"tag_name\":\"v1.6.6-beta\"}"), "1.6.6");
            throw new AssertionError("accepted a prerelease tag");
        } catch (IllegalArgumentException expected) {
            // The stable release endpoint should return a numeric release tag.
        }
    }

    private static ItemStack item(Item item, int metadata, String name, String... lore) {
        ItemStack stack = new ItemStack(item, 1, metadata);
        stack.setStackDisplayName(name);
        NBTTagCompound display = stack.getTagCompound().getCompoundTag("display");
        NBTTagList lines = new NBTTagList();
        for (String line : lore) lines.appendTag(new NBTTagString(line));
        display.setTag("Lore", lines);
        return stack;
    }

    private static void require(boolean condition, String sample) {
        if (!condition) throw new AssertionError(sample);
    }
}
