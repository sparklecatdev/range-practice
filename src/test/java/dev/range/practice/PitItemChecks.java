package dev.range.practice;

import dev.range.practice.Controls.HudAccent;
import dev.range.practice.Controls.HudFont;
import dev.range.practice.Controls.HudLayout;
import dev.range.practice.Controls.TargetPart;
import dev.range.practice.PracticeHud.Widget;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.event.ClickEvent;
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
import net.minecraft.util.IChatComponent;
import net.minecraft.util.StringUtils;
import net.minecraftforge.fml.common.Loader;

import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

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
        foxtrotMath();
        enchantments();
        lowLifeHighlight();
        gearIdentity();
        venomAndArmageddonGear();
        incomingHitAttribution();
        itemAliases();
        confirmedClears();
        pitCommands();
        pitIdentity();
        defensiveRecovery();
        gemmedMystics();
        swapTiming();
        statusNotices();
        featherSwapSignals();
        featherBeastPause();
        pitDisplaySignals();
        tabStars();
        eventNotices();
        simulationLabels();
        simulationUuids();
        teamColorSettings();
        hudVisibilitySettings();
        cakeClickerMigration();
        manualSettings();
        require(PracticeHud.combatTargetRecent(119, 20, 5) && !PracticeHud.combatTargetRecent(120, 20, 5),
            "combat HUD lasts until the configured timeout");
        require(!PracticeHud.combatTargetRecent(20, 20, 0) && !PracticeHud.combatTargetRecent(19, 20, 5),
            "zero disables combat linger and reset tick counts never carry it over");
        require(RangePractice.completePlayerList("Alice,b", new java.util.LinkedHashSet<>(Arrays.asList("Alice", "Bob", "Carl")))
            .equals(Collections.singletonList("Alice,Bob")), "comma-separated completion replaces only the last name");
        require(RangePractice.completePlayerList("Alice,", new java.util.LinkedHashSet<>(Arrays.asList("alice", "Bob")))
            .equals(Collections.singletonList("Alice,Bob")), "list completion avoids already entered names");
        hudLayoutSettings();
        appearanceAccents();
        playerEspSettings();
        hudVisibilityAndOpacity();
        standaloneSettingsRoundTrip();
        releaseVersions();
        System.out.println("Pit item, gear, cooldown, status, standalone settings and release checks passed");
    }

    private static void foxtrotMath() {
        require(dev.range.practice.foxtrot.Misc.AutoQuickMath.evaluate("(3 + 7) × 4 - 6") == 34,
            "Foxtrot arithmetic honors precedence and multiplication symbols");
        require(dev.range.practice.foxtrot.Misc.AutoQuickMath.evaluate("3 ^ 2 % 5") == 4,
            "Foxtrot arithmetic handles powers and remainders");
        try {
            dev.range.practice.foxtrot.Misc.AutoQuickMath.evaluate("(7 + 3");
            throw new AssertionError("Malformed Quick Maths prompts must be rejected");
        } catch (IllegalArgumentException expected) {
            // Incomplete server prompts should never generate chat output.
        }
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

    private static void venomAndArmageddonGear() {
        ItemStack darks = item(Items.leather_leggings, 0, "Tier II Pants", "Somber", "Misery II");
        ItemStack venom = item(Items.leather_leggings, 0, "Tier III Pants", "Somber", "RARE! Combo: Venom III");
        require(PitItems.nonVenomDarks(darks) && !PitItems.venomPants(darks), "Dark Swap selects ordinary darks");
        require(!PitItems.nonVenomDarks(venom) && PitItems.venomPants(venom), "Venom is excluded from Dark Swap and Auto Arma");

        ItemStack structuredVenom = item(Items.leather_leggings, 0, "Tier II Pants");
        NBTTagList enchants = new NBTTagList();
        NBTTagCompound combo = new NBTTagCompound();
        combo.setString("Key", "combo_venom");
        enchants.appendTag(combo);
        structuredVenom.getTagCompound().setTag("CustomEnchants", enchants);
        require(PitItems.venomPants(structuredVenom), "structured Venom enchant works without lore");

        ItemStack diamond = new ItemStack(Items.diamond_leggings);
        ItemStack protection = item(Items.iron_leggings, 0, "Protection Fixture");
        protection.addEnchantment(Enchantment.protection, 1);
        require(PitItems.venomDefense(diamond, false) && !PitItems.venomDefense(diamond, true), "plain diamond leggings");
        require(PitItems.venomDefense(protection, true) && !PitItems.venomDefense(protection, false), "Protection I leggings");
        ItemStack higherProtection = new ItemStack(Items.iron_leggings);
        higherProtection.addEnchantment(Enchantment.protection, 2);
        require(!PitItems.venomDefense(higherProtection, true) && !PitItems.venomDefense(venom, true),
            "Protection I does not include higher levels or mystics");
        ItemStack enchantedDiamond = diamond.copy();
        enchantedDiamond.addEnchantment(Enchantment.protection, 1);
        require(!PitItems.sameGear(diamond, enchantedDiamond), "armor restore distinguishes vanilla enchantments");
        require(PitItems.armaBoots(item(Items.diamond_boots, 0, "§cArmageddon Boots"))
            && !PitItems.armaBoots(item(Items.paper, 0, "Armageddon Boots")), "Armageddon identification requires boots");
    }

    private static void incomingHitAttribution() {
        Map<String, Integer> swings = new HashMap<>();
        require(PitCombat.uniqueSwing(swings, 10) == null, "hurt alone does not implicate nearby darks");
        swings.put("stale", 6);
        swings.put("dark", 7);
        require("dark".equals(PitCombat.uniqueSwing(swings, 10)), "a recent aimed swing can identify the attacker");
        swings.put("other", 11);
        require(PitCombat.uniqueSwing(swings, 10) == null, "a second plausible melee swing makes attribution ambiguous");
        swings.put("other", 12);
        require("dark".equals(PitCombat.uniqueSwing(swings, 10)), "swings outside the hit window are ignored");
    }

    private static void lowLifeHighlight() {
        ItemStack loreOnly = item(Items.leather_leggings, 0, "Mystic test pants", "§7Lives: §a3§7/§a10");
        require(PitItems.lowLife(loreOnly, 3) && !PitItems.lowLife(loreOnly, 2),
            "lore-only mystics highlight at the configured threshold without Foxtrot tags");
        require(PitItems.lowLife(item(Items.bow, 0, "Mystic Bow", "Remaining lives: 2/10"), 2),
            "alternate remaining-life headers work");
        require(!PitItems.lowLife(item(Items.paper, 0, "Annotation", "Lives: 2/10"), 5),
            "unrelated items are not highlighted");
        ItemStack tagged = new ItemStack(Items.golden_sword);
        NBTTagCompound extra = new NBTTagCompound();
        extra.setInteger("MaxLives", 10);
        tagged.setTagInfo("ExtraAttributes", extra);
        require(!PitItems.lowLife(tagged, 10), "maximum lives alone are not remaining lives");
        extra.setInteger("Lives", 4);
        require(PitItems.lowLife(tagged, 4), "structured remaining lives work without lore");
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

    private static void itemAliases() {
        ItemStack first = item(Items.leather_leggings, 0, "§cMystic Pants", "Phoenix II", "Lives: 3/10");
        ItemStack second = first.copy();
        first.getTagCompound().setString("item_uuid", "first-id");
        second.getTagCompound().setString("item_uuid", "second-id");
        require(!PitItems.aliasKey(first).equals(PitItems.aliasKey(second)), "same-name items have independent server IDs");
        ItemStack worn = first.copy();
        worn.setItemDamage(9);
        worn.setStackDisplayName("Server retitled this item");
        require(PitItems.aliasKey(first).equals(PitItems.aliasKey(worn)), "durability and titles do not change an ID-backed alias");
        ItemStack fallback = item(Items.leather_leggings, 0, "Mystic Pants", "Phoenix II", "Lives: 2/10");
        ItemStack restored = item(Items.leather_leggings, 0, "Mystic Pants", "Phoenix II", "Lives: 3/10");
        ItemStack different = item(Items.leather_leggings, 0, "Mystic Pants", "Phoenix I", "Lives: 3/10");
        require(PitItems.aliasKey(fallback).equals(PitItems.aliasKey(restored)), "remaining lives do not change inherited item identity");
        require(!PitItems.aliasKey(fallback).equals(PitItems.aliasKey(different)), "enchant tiers distinguish items without IDs");
        Properties aliases = new Properties();
        aliases.setProperty(PitItems.legacyAliasKey(first), "Legacy alias");
        aliases.setProperty(PitItems.aliasKey(first), "§bMoon Blade");
        require(PitItems.itemAlias(aliases, first).equals("§bMoon Blade") && PitItems.itemAlias(aliases, second).equals("Legacy alias"),
            "new alias overrides the display-name fallback only for its item");
        ItemStack render = PitItems.labelStack(first, PitItems.itemAlias(aliases, first));
        require(render.getDisplayName().equals("§r§bMoon Blade") && first.getDisplayName().equals("§cMystic Pants"),
            "reset clears inherited italics on the label copy while the inventory stack keeps its server name");
        require(PitItems.aliasTitle(PitItems.aliasFormatting("&dMagenta")).equals("§r§dMagenta"), "legacy color codes work");
        require(PitItems.aliasColor("aqua").equals("§b") && PitItems.aliasColor("dark-purple").equals("§5")
            && PitItems.aliasColor("&6").equals("§6") && PitItems.aliasColor("italic").isEmpty(), "named colors and common codes");
    }

    private static void confirmedClears() {
        Properties prefs = new Properties();
        prefs.setProperty("alias", "Example");
        PitGameplay.PendingClear request = new PitGameplay.PendingClear("alias", "Example", null, null, "alias", null, null, 0);
        require(prefs.getProperty("alias").equals("Example"), "requesting a clear keeps the value");
        require(!request.apply(prefs, null, null, TimeUnit.SECONDS.toNanos(20)) && prefs.containsKey("alias"),
            "an expired confirmation keeps the value");
        prefs.setProperty("alias", "Changed");
        require(!request.apply(prefs, null, null, 1) && prefs.getProperty("alias").equals("Changed"),
            "confirmation cannot clear a replacement value");
        prefs.setProperty("alias", "Example");
        require(request.apply(prefs, null, null, 1) && !prefs.containsKey("alias"), "confirmation clears the recorded value");

        prefs.setProperty("name.mystic pants", "Legacy alias");
        PitGameplay.PendingClear item = new PitGameplay.PendingClear("item_name.first", null, "name.mystic pants",
            "Legacy alias", "an item alias", null, null, 0);
        require(item.apply(prefs, null, null, 1) && prefs.getProperty("item_name.first").isEmpty()
            && prefs.getProperty("name.mystic pants").equals("Legacy alias"), "clearing one item suppresses only its inherited name");
    }

    private static void pitCommands() {
        require(PitGameplay.canonicalSetting("pres").equals("prestige")
            && PitGameplay.canonicalSetting("nick").equals("alias"), "identity command aliases resolve to the same settings");
        require(PitGameplay.playerList(" , Alex,, BOB alex ").equals("alex,bob"), "lists trim, normalize, and deduplicate usernames");
        require(PitGameplay.playerList("name_that_is_too_long").isEmpty(), "lists reject invalid Minecraft usernames");
        require(PitGameplay.validServerCommand("/server pit-1") && PitGameplay.validServerCommand("/chat party")
            && !PitGameplay.validServerCommand("/pittools confirm")
            && !PitGameplay.validServerCommand("/server pit\n/test"), "valid server command syntax and no local recursion");
        require(PitGameplay.partyInviter("--------\n[MVP++] [120] Alex has invited you to join their party! [ACCEPT]").equals("Alex"),
            "invites recognize several badges and a separate message line");
        require(PitGameplay.partyInviter("Party invitation from [VIP] Alex").equals("Alex"), "alternate invite wording");
        ChatComponentText accept = new ChatComponentText("[ACCEPT]");
        accept.getChatStyle().setChatClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/party accept Alex"));
        require(PitGameplay.partyAccept("Alex", accept).equals("/party accept Alex")
            && PitGameplay.partyAccept("Bob", accept).equals("/p accept Bob"), "clickable invite must match its inviter");
    }

    private static void pitIdentity() {
        Properties preferences = new Properties();
        preferences.setProperty("alias", "HiddenName");
        preferences.setProperty("rank", "VIP+");
        preferences.setProperty("level", "120");
        preferences.setProperty("prestige", "XL");
        PitIdentity identity = new PitIdentity(preferences, "RealName", "§b[V-83] [MVP++] PublicNick ✪", "ListedNick");
        require(plain(identity.ownRow("§b[§eV§b-83] [MVP++] §aPublicNick §6[750g]")).equals("[XL-120] [VIP+] HiddenName [750g]"),
            "tab rank, prestige, level, and nickname change while the bounty stays visible");
        require(plain(identity.ownRow("RealName")).equals("[XL-120] [VIP+] HiddenName"), "direct values add missing own tab badges");
        require(plain(identity.sidebarRow("§fPrestige: §eV")).equals("Prestige: XL")
            && plain(identity.sidebarRow("Level: [§b83§r]")).equals("Level: [120]")
            && identity.insertedPrestige().equals("XL"), "sidebar values and absent prestige rows");
        require(plain(identity.sidebarRow("Nickname: ListedNick")).equals("Nickname: HiddenName")
            && identity.sidebarRow("Gold: 83g").equals("Gold: 83g"), "only identity labels change on the sidebar");
        require(identity.chatText("[V-83] [MVP++] Other: RealName took 83 damage").equals("[V-83] [MVP++] Other: HiddenName took 83 damage"),
            "other players' metadata and numbers stay intact in chat");
        require(identity.chatText("Guild > [MVP++] PublicNick: hello").equals("Guild > [VIP+] HiddenName: hello"),
            "network chat uses the alias without a Pit badge");
        ChatComponentText message = new ChatComponentText("[V-");
        message.appendSibling(new ChatComponentText("83] [MVP++] Pub"));
        ChatComponentText remainingName = new ChatComponentText("licNick: hello");
        ClickEvent click = new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/msg PublicNick ");
        remainingName.getChatStyle().setChatClickEvent(click);
        message.appendSibling(remainingName);
        IChatComponent masked = identity.chatComponent(message);
        require(plain(masked.getUnformattedText()).equals("[XL-120] [VIP+] HiddenName: hello"),
            "chat masks a badge and username split across components");
        require(masked.getSiblings().stream().anyMatch(part -> click.equals(part.getChatStyle().getChatClickEvent())),
            "chat click targets remain usable");
        preferences.setProperty("level", "83 -> 115");
        preferences.setProperty("prestige", "5 -> 30");
        PitIdentity legacy = new PitIdentity(preferences, "RealName", "", "");
        require(plain(legacy.ownRow("[V-83] RealName")).equals("[XXX-115] [VIP+] HiddenName"), "legacy decimal conditions match a Roman badge");
        require(PitIdentity.setting("prestige", "30").equals("XXX") && PitIdentity.setting("prestige", "V -> xl").equals("V -> XL")
            && PitIdentity.setting("prestige", "VV").isEmpty(), "prestige accepts decimal and valid Roman numerals");
    }

    private static String plain(String text) {
        return StringUtils.stripControlCodes(text);
    }

    private static void defensiveRecovery() {
        for (float max : new float[] { 20, 24, 40, 48 }) {
            float equip = PitCombat.healthLimit(max, 4);
            float restore = PitCombat.healthLimit(max, 7);
            require(PitCombat.defensivePantsNeeded(equip, max, 4, 7, false), "equip at 40% of " + max);
            require(!PitCombat.defensivePantsNeeded(equip + 1, max, 4, 7, false), "wait until 40% of " + max);
            require(PitCombat.defensivePantsNeeded(restore - 1, max, 4, 7, true), "keep equipped below 70% of " + max);
            require(!PitCombat.defensivePantsNeeded(restore, max, 4, 7, true), "restore at 70% of " + max);
            require(!PitCombat.defensivePantsNeeded(equip + 1, max, 4, 0, true), "default restores above equip at " + max);
            require(PitCombat.defensivePantsNeeded(equip, max, 4, 3, true), "lower restore cannot oscillate at " + max);
        }
        require(PitCombat.healthLimit(24, 4) == 9.6f && PitCombat.healthLimit(40, 4) == 16,
            "40% equals 4.8 and 8 hearts with 12 and 20 hearts of max health");
    }

    private static void gemmedMystics() {
        ItemStack sword = item(Items.golden_sword, 0, "Legendary Tier III Sword", "§7Lives: §c3§7/32 §a♦");
        require(PitItems.mystic(sword) && PitItems.lives(sword) == 3, "gemmed sword with an inline gem marker");
        ItemStack pants = item(Items.leather_leggings, 0, "Tier III Dyed Pants", "§a◆ §7Lives: §c1/16");
        require(PitItems.mystic(pants) && PitItems.lowLife(pants, 1), "gemmed pants still report low lives");
        ItemStack bow = item(Items.bow, 0, "Tier III Bow");
        NBTTagCompound extra = new NBTTagCompound();
        extra.setInteger("UpgradeGemsUses", 1);
        bow.getTagCompound().setTag("ExtraAttributes", extra);
        require(PitItems.mystic(bow), "gem metadata also identifies a mystic with no lives in its lore");
        extra.setInteger("UpgradeGemsUses", 0);
        require(!PitItems.mystic(bow), "a zero gem counter alone does not identify a mystic");
        require(!PitItems.mystic(item(Items.diamond_sword, 0, "♦ Diamond Sword")), "a decorative gem does not protect ordinary gear");
    }

    private static void swapTiming() {
        PitItems.SwapWindow window = new PitItems.SwapWindow();
        require(!window.ready(9, 8, 2), "delayed swap starts on the first eligible tick");
        require(!window.ready(9, 9, 2), "delay does not elapse a tick early");
        require(!window.ready(18, 10, 2), "a new candidate resets the delay");
        require(!window.ready(18, 12, 2), "a missed eligible tick resets the delay");
        require(!window.ready(18, 13, 2) && window.ready(18, 14, 2), "swap is ready after two full ticks");
        Controls controls = new Controls();
        for (Controls.Module module : Controls.Module.values()) {
            if (module.swapDelay != null) {
                require(module.swapSpeed != null && module.options.contains(module.swapSpeed),
                    module.label + " has a visible speed setting");
                require(controls.swapDelay(module) == 0 && controls.swapSpeed(module) == 0,
                    module.label + " preserves default timing");
            }
        }
        require(PitItems.clickInterval(0, 0) == 2 && PitItems.clickInterval(0, 4) == 5,
            "default inventory step interval adapts to latency");
        require(PitItems.clickInterval(8, 4) == 8 && PitItems.clickInterval(1, 4) == 1,
            "explicit speed controls the interval between clicks");
        require(Controls.Option.FEATHER_SWAP_SPEED.sliderValue(0).equals("Default"),
            "zero displays as the default inventory step interval");
        PitItems.SwapPacing pacing = new PitItems.SwapPacing();
        require(pacing.ready(Controls.Module.VENOM_SWAP, 8, 4), "speed allows the first exchange immediately");
        pacing.record(Controls.Module.VENOM_SWAP, 8);
        require(!pacing.ready(Controls.Module.VENOM_SWAP, 11, 4), "speed spaces successive exchanges");
        require(pacing.ready(Controls.Module.VENOM_SWAP, 12, 4), "speed is ready at the requested interval");
        require(pacing.ready(Controls.Module.VENOM_SWAP, 8, 0), "zero speed interval preserves same-tick exchanges");
        require(pacing.ready(Controls.Module.AUTO_ARMA, 8, 4), "speed is independent between modules");
        pacing.clear();
        require(pacing.ready(Controls.Module.VENOM_SWAP, 0, 4), "world changes reset speed tracking");
        require(Controls.Option.PHOENIX_HEALTH.sliderValue(4).equals("40%")
            && Controls.Option.PHOENIX_HEALTH.displayValue(4).equals("4"), "health sliders preserve saved values");
    }

    private static void featherSwapSignals() {
        ItemStack[] gear = new ItemStack[4], bar = new ItemStack[9];
        require(PitGameplay.featherAlert(gear, bar, 0, false) == 0, "ordinary gear stays quiet");
        gear[1] = item(Items.leather_leggings, 0, "Mystic Pants");
        require(PitGameplay.featherAlert(gear, bar, 0, false) == 1, "set without feather");
        require(PitGameplay.featherAlert(gear, bar, 1, false) == 0, "weapon required in strict mode");
        bar[0] = item(Items.iron_sword, 0, "Mystic Sword");
        bar[4] = item(Items.feather, 0, "Funky Feather");
        require(PitGameplay.featherAlert(gear, bar, 1, false) == 0, "any hotbar slot works");
        require(PitGameplay.featherAlert(gear, bar, 1, true) == -1, "stow after mega");
        require(PitItems.funkyFeather(item(Items.feather, 0, "§dFunky Feather")), "colored Funky Feather");
        require(!PitItems.funkyFeather(new ItemStack(Items.feather)), "vanilla feathers are ignored");
        require(!PitItems.funkyFeather(item(Items.paper, 0, "Funky Feather")), "a renamed item is not a feather");
        require("Overdrive".equals(PitGameplay.ownMegastreak("MEGASTREAK! You activated your Overdrive!", "Tester", false)),
            "explicit personal activation");
        require("Grand Finale".equals(PitGameplay.ownMegastreak("MEGASTREAK! [VIP] Tester has triggered Grand Finale!", "Tester", true)),
            "own activation announced to a lobby");
        require(PitGameplay.ownMegastreak("MEGASTREAK! [VIP] Alex activated Overdrive!", "Tester", true).isEmpty(),
            "another player's activation never ends the feather swap");
        require(PitGameplay.ownMegastreak("Megastreak milestone: 50 kills", "Tester", true).isEmpty(),
            "a local streak count is not an activation");
        require("Beastmode".equals(PitGameplay.ownMegastreak("MEGASTREAK! Beastmode", "Tester", true)),
            "known personal shorthand during an active streak");
        require(!PitGameplay.featherMegastreakComplete("Uberstreak", 100)
            && !PitGameplay.featherMegastreakComplete("Uber 200", 200)
            && !PitGameplay.featherMegastreakComplete("Uberstreak 300", 300), "early Uber stages leave the feather equipped");
        require(PitGameplay.featherMegastreakComplete("Uberstreak", 400)
            && PitGameplay.featherMegastreakComplete("Uber 400", 0)
            && PitGameplay.featherMegastreakComplete("Overdrive", 50), "Uber 400 and other megastreaks stow the feather");
        require("Uberstreak 400".equals(PitDisplay.parse(Arrays.asList("Status: Uberstreak (400)")).megastreak),
            "sidebar recognizes a numbered Uberstreak");
        PitGameplay.MegastreakState state = new PitGameplay.MegastreakState();
        state.activate("Overdrive");
        state.updateDisplay("", 2);
        state.updateDisplay("", 20);
        require(state.active(), "stale inactive rows cannot undo a personal activation");
        state.updateDisplay("Overdrive", 21);
        state.updateDisplay("", 22);
        state.updateDisplay(null, 23);
        state.updateDisplay("", 33);
        require(state.active(), "briefly missing or inactive rows do not reset a known active streak");
        state.updateDisplay("", 43);
        require(!state.active(), "sustained inactive rows reset after the display has confirmed the activation");
    }

    private static void featherBeastPause() {
        Map<String, Long> events = new HashMap<>();
        PitDisplay absent = new PitDisplay();
        PitGameplay.updateEvents(events, "MAJOR EVENT! BEAST in 3 mins [INFO]", 100, 0, "pitclassic.net");
        require(!PitGameplay.beastActive(absent, events, 100), "scheduled Beast leaves Feather Swap running");
        PitGameplay.updateEvents(events, "MAJOR EVENT! BEAST starting now", 3700, 0, "pitclassic.net");
        require(PitGameplay.beastActive(absent, events, 3700), "Beast start notice pauses with no event display");
        require(!PitGameplay.beastActive(absent, events, 9700), "expiration resumes Feather Swap");
        require(!PitGameplay.beastActive(PitDisplay.parse(Arrays.asList("Event: None")), events, 4000),
            "explicit end on the display overrides the fallback timer");
        require(!PitGameplay.beastActive(PitDisplay.parse(Arrays.asList("Event: Beast", "Remaining: 0:00")), events, 4000),
            "a displayed countdown at zero resumes Feather Swap");
        PitGameplay.updateEvents(events, "PIT EVENT ENDED: Beast!", 4000, 0, "pitclassic.net");
        require(!PitGameplay.beastActive(absent, events, 4000), "explicit end notice clears the fallback timer");
        require(PitGameplay.beastActive(PitDisplay.parse(Arrays.asList("§eEvent: §cBEAST", "Remaining: 2:34")), events, 4000),
            "the event display pauses without a chat notice");
        require(!PitGameplay.beastActive(PitDisplay.parse(Arrays.asList("Status: Beastmode")), events, 4000),
            "the Beastmode megastreak is independent of the event");
    }

    private static void pitDisplaySignals() {
        PitDisplay standard = PitDisplay.parse(Arrays.asList(
            "§fStatus: §6Highlander", "§fBounty: §67,700g", "§fStreak: §a213.3", "Gold: 148,360.33g"));
        require(standard.streak == 213.3, "Pit Classic publishes a fractional personal streak");
        require(standard.bounty == 7700 && standard.bountied, "personal bounty comes from the sidebar");
        require("Highlander".equals(standard.megastreak), "sidebar status indicates an active megastreak");
        require(standard.streakGold < 0, "wallet gold is separate from streak earnings");
        PitDisplay event = PitDisplay.parse(Arrays.asList(
            "Event: RAGE PIT", "Remaining: 03:51", "All kills: 12/600", "Status: Fighting (50)"));
        require(event.streak < 0 && event.megastreak == null, "combat timers and global kills never count as personal streaks");
        require("RAGE PIT".equals(event.event) && event.remaining == 231, "active event and time come from the sidebar");
        require(PitDisplay.parse(Arrays.asList("Killstreak: 17/50", "Status: Bountied", "Megastreak: Inactive")).streak == 17,
            "a kill goal can appear beside the actual streak");
        require(PitDisplay.bountySuffix(" §6§l2,300g") == 2300 && PitDisplay.bountySuffix(" §aV") < 0,
            "team suffix exposes a player bounty");
        require(PitGameplay.wholeKills(213.8, 214.3) == 0, "an assist crossing a whole number is not a kill");
        require(PitGameplay.wholeKills(213.3, 214.3) == 1, "one full streak point credits one kill");
        require(PitGameplay.wholeKills(213.3, 213.3) == 0, "repeated scoreboard frames cannot count more kills");
        require("213.3".equals(PitGameplay.streakText(213.3)), "the HUD retains the fractional value");
    }

    private static void statusNotices() {
        require(PitGameplay.incomingEffectSeconds("VENOM! You’ve been poisoned for 12s", true) == 12, "incoming Venom");
        require(PitGameplay.incomingEffectSeconds("VENOM! You venomed Alex for 12s", true) == 0, "outgoing Venom");
        require(PitGameplay.incomingEffectSeconds("VENOM! Alex was venomed for 12s", true) == 0, "third-party Venom");
        require(PitGameplay.incomingEffectSeconds("PIN DOWN! You were pinned for 5 seconds", false) == 5, "incoming Pin Down");
        require(PitGameplay.incomingEffectSeconds("PIN DOWN! You pinned Alex for 5 seconds", false) == 0, "outgoing Pin Down");
        require(PitGameplay.incomingEffectSeconds("You were venomed", true) == 0, "duration is required for a countdown");
    }

    private static void tabStars() {
        String name = "§a[VIP] Alex §b§l✪§r §6750g";
        String cleaned = PitGameplay.withoutTabStars(name);
        require(StringUtils.stripControlCodes(cleaned).equals("[VIP] Alex 750g"), "supporter star removed from a tab row");
        require(cleaned.startsWith("§a[VIP] Alex") && cleaned.endsWith("§6750g"), "rank and bounty colors preserved");
        ChatComponentText plain = new ChatComponentText("Alex 750g");
        require(PitGameplay.cleanTabName(plain) == plain, "plain tab components are reused");
        ChatComponentText decorated = new ChatComponentText("Alex");
        decorated.appendSibling(new ChatComponentText(" §e§l✪"));
        IChatComponent replacement = PitGameplay.cleanTabName(decorated);
        require(StringUtils.stripControlCodes(replacement.getUnformattedText()).equals("Alex")
            && decorated.getUnformattedText().contains("✪"), "the tab display copy preserves the original component");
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

    private static void simulationUuids() {
        ChatComponentText ordinaryName = new ChatComponentText("Trainer");
        UUID version2 = UUID.fromString("00000000-0000-2000-8000-000000000001");
        UUID version3 = UUID.fromString("00000000-0000-3000-8000-000000000001");
        UUID version4 = UUID.fromString("00000000-0000-4000-8000-000000000001");
        require(PracticeEngine.simulatedPlayer(version2, ordinaryName, null, ordinaryName),
            "Foxtrot UUID rule filters a simulated player with an ordinary display and tab name");
        require(!PracticeEngine.simulatedPlayer(version3, ordinaryName, null, null), "version 3 UUID stays eligible");
        require(!PracticeEngine.simulatedPlayer(version4, ordinaryName, null, null), "version 4 UUID stays eligible");
        require(PracticeEngine.simulatedPlayer(version4, new ChatComponentText("[NPC] Trainer"), null, null),
            "explicit NPC label still filters other UUID versions");
        require(!PracticeEngine.simulatedPlayer(null, ordinaryName, null, null), "missing UUID is not a bot signal");
    }

    private static void teamColorSettings() throws IOException {
        require(PracticeEngine.colorBeforeName("Trainer", "§6[VIP] §C§lTrainer§r") == 12,
            "name color uses the last color and ignores bold");
        require(PracticeEngine.colorBeforeName("Trainer", "§6[VIP] §rTrainer") == -1,
            "reset clears the prefix's color");
        require(PracticeEngine.colorBeforeName("Trainer", "Trainer §a[VIP]") == -1,
            "suffix color does not determine the team");

        Controls controls = new Controls();
        require(controls.value(Controls.Option.FILTER_BOTS) == 1, "existing Anti Bot settings keep filtering labels");
        require(controls.value(Controls.Option.TEAMS_BY_SERVER) == 0
            && controls.value(Controls.Option.TEAMS_BY_COLOR) == 0, "team filters are opt-in");
        Path directory = Files.createTempDirectory("range-target-filter-");
        try {
            SettingsStore store = new SettingsStore(directory);
            controls.values.put(Controls.Option.FILTER_BOTS, 0);
            controls.values.put(Controls.Option.TEAMS_BY_SERVER, 1);
            controls.values.put(Controls.Option.TEAMS_BY_COLOR, 1);
            controls.values.put(Controls.Option.AUTO_DETECT_TEAM_COLOR, 0);
            controls.values.put(Controls.Option.TEAM_COLOR, 12);
            controls.values.put(Controls.Option.RECOLOR_TEAM_VISUALS, 1);
            store.save(controls);
            Controls reloaded = new Controls();
            store.load(reloaded);
            for (Controls.Option option : Controls.Module.ANTI_BOT.options) {
                require(reloaded.value(option) == controls.value(option), "target filter setting survives reload: " + option);
            }
        } finally {
            Files.deleteIfExists(directory.resolve("settings.properties"));
            Files.delete(directory);
        }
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
            controls.hiddenMenuEntries.add(Controls.Module.INVENTORY_SWAP);
            require(controls.value(Controls.Option.WTAP_ANTIBOT) == 1, "W-Tap respects Anti Bot by default");
            controls.values.put(Controls.Option.WTAP_ANTIBOT, 0);
            controls.values.put(Controls.Option.TARGET_HUD_TIMEOUT, 8);
            controls.minecraftGuiFont = true;
            store.save(controls);
            store.saveProfile("Hidden Scripts", controls);

            Controls reloaded = new Controls();
            store.load(reloaded);
            require(reloaded.active(Controls.Module.SCRIPTS), "hiding a HUD entry leaves its module enabled");
            require(!reloaded.activeHudModules().contains(Controls.Module.SCRIPTS), "HUD hides only the selected module");
            require(reloaded.activeHudModules().contains(Controls.Module.INVENTORY_SWAP)
                && reloaded.hiddenMenuEntries.contains(Controls.Module.INVENTORY_SWAP),
                "hiding a module from menus leaves its in-game entry active");
            require(reloaded.minecraftGuiFont && reloaded.value(Controls.Option.WTAP_ANTIBOT) == 0
                && reloaded.value(Controls.Option.TARGET_HUD_TIMEOUT) == 8, "font, W-Tap filter, and combat linger persist");
            reloaded.hiddenMenuEntries.clear();
            reloaded.hiddenHudEntries.clear();
            require(reloaded.activeHudModules().contains(Controls.Module.SCRIPTS), "HUD entry can be shown again");
            store.loadProfile("Hidden Scripts", reloaded);
            require(!reloaded.activeHudModules().contains(Controls.Module.SCRIPTS)
                && reloaded.hiddenMenuEntries.contains(Controls.Module.INVENTORY_SWAP),
                "profile restores independent menu and HUD visibility");
        } finally {
            Files.deleteIfExists(directory.resolve("profiles").resolve("Hidden Scripts.properties"));
            Files.deleteIfExists(directory.resolve("profiles"));
            Files.deleteIfExists(settings);
            Files.delete(directory);
        }
    }

    private static void manualSettings() throws IOException {
        Path directory = Files.createTempDirectory("range-manual-");
        try {
            SettingsStore store = new SettingsStore(directory);
            Controls controls = new Controls();
            for (Controls.Module module : Controls.Module.values()) {
                if (module.manualAction()) controls.manualKeys.put(module, -98);
            }
            controls.values.put(Controls.Option.AURA_DURATION, 23);
            store.save(controls);
            Controls restored = new Controls();
            store.load(restored);
            require(restored.manualKeys.equals(controls.manualKeys), "manual mouse binds round trip");
            require(restored.value(Controls.Option.AURA_DURATION) == 23, "Aura timer persists");
            require(!restored.active(Controls.Module.AUTO_AURA_ITEM), "manual key leaves automation off");
        } finally {
            Files.deleteIfExists(directory.resolve("settings.properties"));
            Files.deleteIfExists(directory);
        }
    }

    private static void cakeClickerMigration() throws IOException {
        Path directory = Files.createTempDirectory("range-cake-clicker-");
        Path settings = directory.resolve("settings.properties");
        SettingsStore store = new SettingsStore(directory);
        Controls controls = new Controls();
        try {
            Files.write(settings, ("cake_clicker.enabled=true\ncake_clicker.key=25\nright_hold=0\n")
                .getBytes(StandardCharsets.UTF_8));
            store.load(controls);
            require(controls.active(Controls.Module.RIGHT_CLICKER) && controls.value(Controls.Option.RIGHT_CAKES) == 2
                && controls.value(Controls.Option.RIGHT_HOLD) == 1 && controls.keys.get(Controls.Module.RIGHT_CLICKER) == 25,
                "legacy Cake Clicker migrates to hold-to-click cakes only");

            Files.write(settings, ("cake_clicker.enabled=true\nright_clicker.enabled=true\nright_hold=0\n")
                .getBytes(StandardCharsets.UTF_8));
            store.load(controls);
            require(controls.value(Controls.Option.RIGHT_CAKES) == 1 && controls.value(Controls.Option.RIGHT_HOLD) == 0,
                "existing Right Clicker includes cakes and keeps its activation setting");

            controls.values.put(Controls.Option.RIGHT_CAKES, 0);
            store.save(controls);
            store.load(controls);
            require(controls.value(Controls.Option.RIGHT_CAKES) == 0, "explicit cake preference survives reload");
        } finally {
            Files.deleteIfExists(settings);
            Files.delete(directory);
        }
    }

    private static void standaloneSettingsRoundTrip() throws IOException {
        Path directory = Files.createTempDirectory("range-standalone-check-");
        Path settings = directory.resolve("settings.properties");
        try {
            Files.write(settings, ("keep_sprint.enabled=true\nkeep_sprint.key=19\n"
                + "keep_sprint.implementation=RANGE_PRACTICE\nauto_pod.enabled=true\npod_health=5\n"
                + "swaps.enabled=true\ninventory_swap.enabled=true\nscripts.enabled=true\nscripts.count=1\n"
                + "auto_arma.enabled=true\nauto_arma_timeout=8\nauto_arma_swap_delay=3\nauto_arma_swap_speed=9\n"
                + "venom_swap.enabled=true\nvenom_mode=1\n"
                + "venom_leggings=1\nvenom_swap.key=47\nvenom_swap.panic_key=48\n"
                + "menu.favorites=KEEP_SPRINT,INVENTORY_SWAP\nmenu.accent=MINT\nupdates.auto_check=false\n")
                .getBytes(StandardCharsets.UTF_8));
            SettingsStore store = new SettingsStore(directory);
            Controls controls = new Controls();
            store.load(controls);
            store.save(controls);
            Controls reloaded = new Controls();
            store.load(reloaded);
            require(!reloaded.active(Controls.Module.KEEP_SPRINT), "legacy enabled companion module cannot run");
            require(!reloaded.toggle(Controls.Module.KEEP_SPRINT), "companion modules cannot be toggled");
            require(reloaded.active(Controls.Module.AUTO_POD) && reloaded.value(Controls.Option.POD_HEALTH) == 5,
                "Auto Pod retains saved settings");
            require(Controls.Module.AUTO_POD.parent == null, "Auto Pod appears on its own in Combat");
            require(reloaded.active(Controls.Module.INVENTORY_SWAP), "unique swap remains active");
            require(reloaded.active(Controls.Module.AUTO_ARMA) && reloaded.value(Controls.Option.AUTO_ARMA_TIMEOUT) == 8,
                "Auto Arma remains enabled with its configured timeout");
            require(reloaded.swapDelay(Controls.Module.AUTO_ARMA) == 3 && reloaded.swapSpeed(Controls.Module.AUTO_ARMA) == 9,
                "swap delay and speed persist independently");
            require(reloaded.manualVenom() && reloaded.value(Controls.Option.VENOM_LEGGINGS) == 1
                && reloaded.keys.get(Controls.Module.VENOM_SWAP) == 47 && reloaded.venomPanicKey == 48,
                "Venom mode, leggings, and both bindings survive saving");
            require(reloaded.active(Controls.Module.SCRIPTS) && reloaded.scripts.size() == 1, "scripts survive upgrade");
            require(reloaded.favorites.contains(Controls.Module.INVENTORY_SWAP)
                && !reloaded.favorites.contains(Controls.Module.KEEP_SPRINT), "legacy favorites are filtered");
            require(reloaded.menuAccent == Controls.MenuAccent.MINT, "appearance survives upgrade");
            require(!reloaded.checkForUpdates, "automatic update preference survives saving");
            reloaded.enabled.put(Controls.Module.SWAPS, false);
            store.save(reloaded);
            store.load(controls);
            require(controls.active(Controls.Module.SCRIPTS), "Scripts runs independently of Swaps");
            require(controls.active(Controls.Module.AUTO_POD), "Auto Pod runs independently of Swaps");
            require(controls.active(Controls.Module.AUTO_ARMA), "Auto Arma runs independently of manual Swaps");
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

    private static void hudLayoutSettings() throws IOException {
        Path directory = Files.createTempDirectory("range-hud-layout-");
        Path settings = directory.resolve("settings.properties");
        SettingsStore store = new SettingsStore(directory);
        try {
            Files.write(settings, "stats.x=123\nstats.y=987\nmodules.size=999\nmodules.accent=invalid\n"
                .getBytes(StandardCharsets.UTF_8));
            Controls controls = new Controls();
            store.load(controls);
            HudLayout stats = controls.hudLayouts.get(Widget.STATS);
            require(stats.x == 123 && stats.y == 987, "existing HUD positions survive the upgrade");
            require(stats.size == 100 && stats.background == 100 && stats.accent == HudAccent.DEFAULT,
                "older HUD settings use default appearance");
            require(stats.showIcon && stats.showTitle, "older HUD settings show the icon and title");
            require(stats.visible && stats.font == HudFont.DEFAULT, "older HUD layouts are visible and inherit the font");
            require(HudFont.MINECRAFT.minecraft(false) && !HudFont.OUTFIT.minecraft(true)
                && HudFont.DEFAULT.minecraft(true), "widget fonts can override or follow Appearance");
            HudLayout modules = controls.hudLayouts.get(Widget.MODULES);
            require(modules.size == HudLayout.MAX_SIZE && modules.accent == HudAccent.DEFAULT,
                "invalid appearance falls back or clamps to the supported range");

            stats.size = 145;
            stats.background = 0;
            stats.accent = HudAccent.MINT;
            stats.showIcon = false;
            stats.visible = false;
            stats.font = HudFont.MINECRAFT;
            HudLayout target = controls.hudLayouts.get(Widget.TARGET);
            require(target.avatarFrame == 100 && target.targetParts.size() == TargetPart.values().length,
                "previous profiles show all target parts and the full avatar frame");
            require(stats.backgroundTint(0xff445566, 100) == 0x00445566, "zero opacity removes decorative fills");
            target.showTitle = false;
            target.avatarFrame = 25;
            target.targetParts.remove(TargetPart.ARMOR_BAR);
            store.save(controls);
            store.load(controls);
            require(!stats.showIcon && stats.showTitle && target.showIcon && !target.showTitle
                && target.avatarFrame == 25 && !target.targetParts.contains(TargetPart.ARMOR_BAR),
                "HUD visibility settings save independently for each widget");
            require(!stats.visible && stats.font == HudFont.MINECRAFT && target.visible && target.font == HudFont.DEFAULT,
                "widget visibility and font save independently");
            store.saveProfile("Scaled HUD", controls);
            controls.resetHudLayouts();
            require(controls.hudLayouts.get(Widget.STATS).size == 100, "reset restores the widget size");
            require(controls.hudLayouts.get(Widget.STATS).showIcon && controls.hudLayouts.get(Widget.TARGET).showTitle,
                "reset restores icons and titles");
            require(controls.hudLayouts.get(Widget.TARGET).avatarFrame == 100
                && controls.hudLayouts.get(Widget.TARGET).targetParts.contains(TargetPart.ARMOR_BAR), "reset restores Target HUD parts");
            store.loadProfile("Scaled HUD", controls);
            stats = controls.hudLayouts.get(Widget.STATS);
            target = controls.hudLayouts.get(Widget.TARGET);
            require(stats.x == 123 && stats.y == 987 && stats.size == 145
                && stats.background == 0 && stats.accent == HudAccent.MINT, "profile restores position and appearance");
            require(!stats.showIcon && stats.showTitle && target.showIcon && !target.showTitle
                && target.avatarFrame == 25 && !target.targetParts.contains(TargetPart.ARMOR_BAR)
                && target.targetParts.contains(TargetPart.HEALTH_BAR),
                "profile restores independent HUD visibility settings");
            require(!stats.visible && stats.font == HudFont.MINECRAFT && target.visible && target.font == HudFont.DEFAULT,
                "profile restores widget visibility and font");
        } finally {
            Files.deleteIfExists(directory.resolve("profiles").resolve("Scaled HUD.properties"));
            Files.deleteIfExists(directory.resolve("profiles"));
            Files.deleteIfExists(settings);
            Files.delete(directory);
        }
    }

    private static void appearanceAccents() throws IOException {
        require(RangeUi.parseHexColor(" #aB1290 ") == 0xffab1290, "hex codes accept either case and a leading #");
        require(RangeUi.parseHexColor("000000") == 0xff000000, "black is an opaque custom color");
        require(RangeUi.parseHexColor("12FG45") == null && RangeUi.parseHexColor("12345678") == null,
            "invalid and alpha hex codes are rejected");
        require("#00EEFF".equals(RangeUi.hexColor(0xff00eeff)), "saved hex keeps leading zeroes");

        Path directory = Files.createTempDirectory("range-accent-");
        SettingsStore store = new SettingsStore(directory);
        Path settings = directory.resolve("settings.properties");
        try {
            Files.write(settings, "menu.accent=LILAC\nmenu.accent_custom=invalid\nstats.accent_custom=invalid\n"
                .getBytes(StandardCharsets.UTF_8));
            Controls controls = new Controls();
            store.load(controls);
            HudLayout stats = controls.hudLayouts.get(Widget.STATS);
            HudLayout target = controls.hudLayouts.get(Widget.TARGET);
            require(controls.accentColor() == Controls.MenuAccent.LILAC.color && stats.accentColor(controls) == controls.accentColor(),
                "a saved preset applies to inherited accents and invalid customs fall back");
            controls.customMenuAccent = 0xff246b93;
            stats.customAccent = 0xffe1a800;
            target.accent = HudAccent.WHITE;
            store.save(controls);
            store.saveProfile("Accent", controls);

            Controls reloaded = new Controls();
            store.load(reloaded);
            require(reloaded.accentColor() == 0xff246b93, "global custom accent survives reloading");
            require(reloaded.hudLayouts.get(Widget.STATS).accentColor(reloaded) == 0xffe1a800
                && reloaded.hudLayouts.get(Widget.TARGET).accentColor(reloaded) == HudAccent.WHITE.color,
                "widget custom and preset override the global accent");

            reloaded.customMenuAccent = 0xff498c32;
            store.loadProfile("Accent", reloaded);
            require(reloaded.accentColor() == 0xff498c32 && reloaded.hudLayouts.get(Widget.STATS).accentColor(reloaded) == 0xffe1a800,
                "profiles restore widget accents while keeping the shared accent");
            reloaded.resetHudLayouts();
            reloaded.customMenuAccent = null;
            store.save(reloaded);
            store.load(reloaded);
            require(reloaded.customMenuAccent == null && reloaded.hudLayouts.get(Widget.STATS).customAccent == null
                && reloaded.hudLayouts.get(Widget.STATS).accentColor(reloaded) == reloaded.accentColor(),
                "clearing custom accents reverts to the preset and inherited defaults");
        } finally {
            Files.deleteIfExists(directory.resolve("profiles").resolve("Accent.properties"));
            Files.deleteIfExists(directory.resolve("profiles"));
            Files.deleteIfExists(settings);
            Files.delete(directory);
        }
    }

    private static void playerEspSettings() throws IOException {
        Controls controls = new Controls();
        require(!controls.active(Controls.Module.PLAYER_ESP) && controls.value(Controls.Option.ESP_OTHERS) == 1,
            "white outlines are available when Player ESP is enabled");
        require(controls.espColor(Controls.EspGroup.OTHERS) == 0xffffffff, "other players default to white");
        require(PlayerEsp.classify(true, false, true) == Controls.EspGroup.FRIENDS
            && PlayerEsp.classify(false, true, true) == Controls.EspGroup.ENEMIES
            && PlayerEsp.classify(false, false, true) == Controls.EspGroup.TEAMMATES
            && PlayerEsp.classify(false, false, false) == Controls.EspGroup.OTHERS,
            "each player has one ESP group and named relationships override scoreboard teams");
        Path directory = Files.createTempDirectory("range-player-esp-");
        try {
            SettingsStore store = new SettingsStore(directory);
            controls.espColors.put(Controls.EspGroup.FRIENDS, 0xff007744);
            controls.espColors.put(Controls.EspGroup.ENEMIES, 0xfff00040);
            controls.espColors.put(Controls.EspGroup.OTHERS, 0xff44bbcc);
            store.save(controls);
            Controls reloaded = new Controls();
            store.load(reloaded);
            require(reloaded.espColors.equals(controls.espColors), "ESP colors persist independently");
            store.saveProfile("ESP", reloaded);
            reloaded.espColors.clear();
            require(reloaded.espColor(Controls.EspGroup.OTHERS) == 0xffffffff, "clearing a color restores its default");
            store.loadProfile("ESP", reloaded);
            require(reloaded.espColors.equals(controls.espColors), "ESP colors follow the loaded profile");
        } finally {
            Files.deleteIfExists(directory.resolve("profiles").resolve("ESP.properties"));
            Files.deleteIfExists(directory.resolve("profiles"));
            Files.deleteIfExists(directory.resolve("settings.properties"));
            Files.delete(directory);
        }
    }

    private static void hudVisibilityAndOpacity() throws IOException {
        Controls controls = new Controls();
        require(Widget.STATS.enabled(controls, false, false), "Practice Stats can render outside Pit");
        controls.enabled.put(Controls.Module.HUD_STATS, false);
        require(!Widget.STATS.enabled(controls, false, false) && !Widget.STATS.enabled(controls, true, false),
            "a disabled widget is hidden in any world");
        controls.enabled.put(Controls.Module.HUD_MODULES, true);
        require(Widget.MODULES.enabled(controls, false, false), "Active Modules can render outside Pit");
        controls.enabled.put(Controls.Module.EVENT_LIST, true);
        require(!Widget.FOX_EVENTS.enabled(controls, false, false) && Widget.FOX_EVENTS.enabled(controls, true, false),
            "Pit-specific widgets appear on the configured Pit server");
        require(!Widget.PIT.enabled(controls, true, false), "disabled Pit readouts do not produce an empty card");
        controls.enabled.put(Controls.Module.DAMAGE_COUNTER, true);
        require(Widget.PIT.enabled(controls, true, false), "an enabled Pit readout shows the shared card");
        HudLayout stats = controls.hudLayouts.get(Widget.STATS);
        stats.background = 50;
        require(stats.backgroundTint(0xff445566, 50) == 0x3f445566, "HUD and widget background percentages combine");
        require(stats.backgroundTint(0xff445566, 0) == 0x00445566, "global HUD opacity can clear every card");
        stats.showBorder = false;
        controls.panelOpacity = 38;
        controls.backdropOpacity = 0;
        controls.hudBackgroundOpacity = 72;
        Path directory = Files.createTempDirectory("range-hud-opacity-");
        try {
            SettingsStore store = new SettingsStore(directory);
            store.save(controls);
            store.saveProfile("Opacity", controls);
            Controls reloaded = new Controls();
            store.load(reloaded);
            require(reloaded.panelOpacity == 38 && reloaded.backdropOpacity == 0 && reloaded.hudBackgroundOpacity == 72,
                "each global transparency control persists independently");
            require(!reloaded.hudLayouts.get(Widget.STATS).showBorder, "widget border setting persists");
            reloaded.panelOpacity = 61;
            store.loadProfile("Opacity", reloaded);
            require(reloaded.panelOpacity == 61 && !reloaded.hudLayouts.get(Widget.STATS).showBorder,
                "profiles preserve widget borders and the current app opacity");
        } finally {
            Files.deleteIfExists(directory.resolve("profiles").resolve("Opacity.properties"));
            Files.deleteIfExists(directory.resolve("profiles"));
            Files.deleteIfExists(directory.resolve("settings.properties"));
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
