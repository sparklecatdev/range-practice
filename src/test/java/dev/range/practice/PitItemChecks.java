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
import net.minecraftforge.fml.common.Loader;

import java.io.File;
import java.io.IOException;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;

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
        standaloneSettingsRoundTrip();
        System.out.println("Pit item, gear, cooldown, status and standalone settings checks passed");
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
        require(PitGameplay.lootPriority(item(Items.bread, 0, "Golden Sword")) > PitGameplay.lootPriority(sword), "loot uses item types");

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

    private static void standaloneSettingsRoundTrip() throws IOException {
        Path directory = Files.createTempDirectory("range-standalone-check-");
        Path settings = directory.resolve("settings.properties");
        try {
            Files.write(settings, ("auto_clicker.enabled=true\nauto_clicker.key=19\n"
                + "auto_clicker.implementation=RANGE_PRACTICE\nauto_pod.enabled=true\n"
                + "swaps.enabled=true\ninventory_swap.enabled=true\nscripts.enabled=true\nscripts.count=1\n"
                + "menu.favorites=AUTO_CLICKER,INVENTORY_SWAP\nmenu.accent=MINT\n").getBytes(StandardCharsets.UTF_8));
            SettingsStore store = new SettingsStore(directory);
            Controls controls = new Controls();
            store.load(controls);
            store.save(controls);
            Controls reloaded = new Controls();
            store.load(reloaded);
            require(!reloaded.active(Controls.Module.AUTO_CLICKER), "legacy enabled clicker cannot run");
            require(!reloaded.toggle(Controls.Module.AUTO_CLICKER), "companion modules cannot be toggled");
            require(!reloaded.active(Controls.Module.AUTO_POD), "legacy enabled part cannot run");
            require(!Controls.Module.SWAPS.parts.contains(Controls.Module.AUTO_POD), "companion part hidden from group");
            require(reloaded.active(Controls.Module.INVENTORY_SWAP), "unique swap remains active");
            require(reloaded.active(Controls.Module.SCRIPTS) && reloaded.scripts.size() == 1, "scripts survive upgrade");
            require(reloaded.favorites.contains(Controls.Module.INVENTORY_SWAP)
                && !reloaded.favorites.contains(Controls.Module.AUTO_CLICKER), "legacy favorites are filtered");
            require(reloaded.menuAccent == Controls.MenuAccent.MINT, "appearance survives upgrade");
        } finally {
            Files.deleteIfExists(settings);
            Files.delete(directory);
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
