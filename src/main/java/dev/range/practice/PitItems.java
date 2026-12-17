package dev.range.practice;

import dev.range.practice.Controls.Module;
import dev.range.practice.Controls.Option;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiIngame;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerPlayer;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.StringUtils;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.world.World;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.nio.charset.StandardCharsets;
import java.lang.reflect.Method;
import java.lang.reflect.Field;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PitItems {
    private static final int PICKUP = 0;
    private static final int HOTBAR_SWAP = 2;
    private static final String[] ITEM_ID_FIELDS = {"item_uuid", "uuid", "UUID"};
    private static final Pattern ALIAS_FORMAT = Pattern.compile("(?i)&([0-9a-fk-or])");
    private static final Pattern LIVES = Pattern.compile(
        "^(?:(?:remaining lives?|lives?(?: remaining)?)\\s*[:：]\\s*(\\d{1,3})(?:\\s*/\\s*\\d{1,3})?|(\\d{1,3})\\s*/\\s*\\d{1,3}\\s+lives?(?: remaining)?)$",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern GEM_ICON = Pattern.compile("[♦◆]\\uFE0F?");
    private static final Pattern LEGACY_ENCHANT = Pattern.compile("([A-Za-z][A-Za-z '’-]{1,26}) (I{1,3}|IV|V)");
    private static final Pattern ENCHANT = Pattern.compile("(?:RARE!\\s*)?[A-Za-z][A-Za-z '’!&:\\-]{1,36} (?:III|II|I|IV|V)");
    private static final Pattern ENCHANT_TIER = Pattern.compile("^(.+?)\\s+(III|II|I|IV|V)$");
    private static final Pattern PROC_CADENCE = Pattern.compile("\\b(?:each|every)\\s+(\\w+)\\s+(?:hit|strike|melee hit)\\b");
    private static final Pattern COOLDOWN = Pattern.compile("\\b(\\d{1,3})\\s*(?:s|sec(?:ond)?s?)\\s+cooldown\\b");
    private static final List<String> ORDINALS = Arrays.asList("first", "second", "third", "fourth",
        "fifth", "sixth", "seventh", "eighth");
    private static final Pattern TIER_COLOR = Pattern.compile("\\b(?:tier (?:iii|3)|t3)\\b.*?\\b(red|orange|yellow|lime|green|blue|aqua|cyan|purple|pink|white|black|gray|grey|brown|dark|sewer)\\b", Pattern.CASE_INSENSITIVE);
    private static final Option[] EXTRA_LOCKS = {Option.LOCK_SLOT_1, Option.LOCK_SLOT_2, Option.LOCK_SLOT_3,
        Option.LOCK_SLOT_4, Option.LOCK_SLOT_5, Option.LOCK_SLOT_6, Option.LOCK_SLOT_7, Option.LOCK_SLOT_8, Option.LOCK_SLOT_9};
    private final Minecraft mc;
    private final RangePractice mod;
    private final Controls controls;
    private Method inventoryClick;
    private boolean inventoryClickUnavailable;
    private GuiInventory openedInventory;
    private EntityPlayerSP inventoryOwner;
    private int clientTick, closeInventoryAt;
    private EntityPlayerSP timingPlayer;
    private World timingWorld;
    private final EnumMap<Module, SwapWindow> swapWindows = new EnumMap<>(Module.class);
    private final SwapPacing hotbarPacing = new SwapPacing();
    private InventoryMove inventoryMove;
    private GuiContainer recoveryScreen;
    private final BitSet blockedMouseButtons = new BitSet();
    private final java.util.LinkedHashMap<Module, PendingSwap> pendingSwaps = new java.util.LinkedHashMap<>();
    private int retryAfter;
    private Field highlightedItem, highlightTicks;
    private GuiIngame aliasHud;
    private ItemStack originalHighlight, renderedHighlight;
    private ItemStack preparedSource, preparedHighlight;
    private boolean highlightUnavailable;
    private java.lang.reflect.Field guiLeft, guiTop, guiWidth, guiHeight;
    private Field dragSlots, dragging, doubleClick, lastClickTime, shiftClicked, touchSlot, ignoreMouseUp;
    private Field eventButton, touchCount, draggedStack;

    PitItems(Minecraft mc, RangePractice mod) {
        this.mc = mc;
        this.mod = mod;
        controls = mod.controls;
    }

    static List<String> lore(ItemStack stack) {
        List<String> lines = new ArrayList<>();
        if (stack != null && stack.hasTagCompound()) {
            NBTTagCompound display = stack.getTagCompound().getCompoundTag("display");
            NBTTagList lore = display.getTagList("Lore", 8);
            for (int i = 0; i < lore.tagCount(); i++) {
                lines.add(StringUtils.stripControlCodes(lore.getStringTagAt(i)).trim());
            }
        }
        return lines;
    }

    static String name(ItemStack stack) {
        return stack == null ? "" : StringUtils.stripControlCodes(stack.getDisplayName()).trim();
    }

    static boolean named(ItemStack stack, String expected) {
        return stack != null && stack.hasDisplayName() && name(stack).equalsIgnoreCase(expected);
    }

    static boolean funkyFeather(ItemStack stack) {
        return stack != null && stack.stackSize > 0 && stack.getItem() == Items.feather && named(stack, "Funky Feather");
    }

    static boolean armor(ItemStack stack, int index) {
        return stack != null && stack.getItem() instanceof ItemArmor
            && ((ItemArmor) stack.getItem()).armorType == 3 - index;
    }

    static boolean darkPants(ItemStack stack) {
        return armor(stack, 1) && (hasEnchant(stack, "Somber") || hasArmorEnchantKey(stack, "somber")
            || named(stack, "Dark Pants") || named(stack, "Fresh Dark Pants"));
    }

    static boolean nonVenomDarks(ItemStack stack) {
        return darkPants(stack) && !venomPants(stack);
    }

    static boolean armaBoots(ItemStack stack) {
        return armor(stack, 0) && named(stack, "Armageddon Boots");
    }

    static boolean venomPants(ItemStack stack) {
        return armor(stack, 1) && (hasEnchant(stack, "Combo: Venom") || hasArmorEnchantKey(stack, "venom")
            || hasArmorEnchantKey(stack, "combo_venom"));
    }

    private static boolean hasArmorEnchantKey(ItemStack stack, String key) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) return false;
        return hasArmorEnchantKey(tag.getTagList("CustomEnchants", 10), key)
            || hasArmorEnchantKey(tag.getCompoundTag("ExtraAttributes").getTagList("CustomEnchants", 10), key);
    }

    private static boolean hasArmorEnchantKey(NBTTagList enchants, String key) {
        for (int i = 0; i < enchants.tagCount(); i++) {
            if (enchants.getCompoundTagAt(i).getString("Key").equals(key)) return true;
        }
        return false;
    }

    static boolean venomDefense(ItemStack stack, boolean protection) {
        if (!armor(stack, 1) || mystic(stack)) return false;
        return protection ? EnchantmentHelper.getEnchantmentLevel(Enchantment.protection.effectId, stack) == 1
            : stack.getItem() == Items.diamond_leggings;
    }

    static boolean combatSpade(ItemStack stack) {
        return stack != null && stack.getItem() == Items.diamond_shovel && named(stack, "Combat Spade");
    }

    static boolean jumpPotion(ItemStack stack) {
        if (stack == null || stack.getItem() != Items.potionitem || ItemPotion.isSplash(stack.getMetadata())) {
            return false;
        }
        List<PotionEffect> effects = Items.potionitem.getEffects(stack);
        return effects != null && effects.stream().anyMatch(effect -> effect.getPotionID() == Potion.jump.id)
            || named(stack, "Jump Potion") || named(stack, "Potion of Jump IV") || named(stack, "Potion of Jump Boost IV");
    }

    static int lives(ItemStack stack) {
        for (String line : lore(stack)) {
            Matcher matcher = LIVES.matcher(GEM_ICON.matcher(line).replaceAll("").trim());
            if (matcher.matches()) {
                return Integer.parseInt(matcher.group(1) == null ? matcher.group(2) : matcher.group(1));
            }
        }
        if (stack != null && stack.hasTagCompound()) {
            NBTTagCompound tag = stack.getTagCompound();
            int stored = storedLives(tag.getCompoundTag("ExtraAttributes"));
            return stored < 0 ? storedLives(tag) : stored;
        }
        return -1;
    }

    private static int storedLives(NBTTagCompound tag) {
        if (tag.hasKey("Lives", 99)) return Math.max(-1, tag.getInteger("Lives"));
        if (tag.hasKey("lives", 99)) return Math.max(-1, tag.getInteger("lives"));
        return -1;
    }

    static boolean lowLife(ItemStack stack, int threshold) {
        if (stack == null || !(stack.getItem() instanceof ItemArmor || stack.getItem() instanceof ItemSword
            || stack.getItem() instanceof ItemBow)) return false;
        int remaining = lives(stack);
        return remaining >= 0 && remaining <= threshold;
    }

    static boolean hasEnchant(ItemStack stack, String enchant) {
        return enchantTier(stack, enchant) != 0;
    }

    static int enchantTier(ItemStack stack, String enchant) {
        String expected = enchantKey(enchant);
        for (String line : lore(stack)) {
            int tier = headerTier(line, expected);
            if (tier != 0) return tier;
        }
        return 0;
    }

    static int procHits(ItemStack stack, String enchant, int fallback) {
        Matcher cadence = PROC_CADENCE.matcher(enchantDescription(stack, enchant));
        if (cadence.find()) {
            String word = cadence.group(1);
            int hits = ORDINALS.indexOf(word) + 1;
            if (word.matches("[2-9](?:nd|rd|th)?")) hits = word.charAt(0) - '0';
            if (hits >= 2) return hits;
        }
        return fallback;
    }

    static int enchantCooldown(ItemStack stack, String enchant, int fallback) {
        Matcher cooldown = COOLDOWN.matcher(enchantDescription(stack, enchant));
        return cooldown.find() ? Integer.parseInt(cooldown.group(1)) : fallback;
    }

    private static String enchantDescription(ItemStack stack, String enchant) {
        List<String> lines = lore(stack);
        String expected = enchantKey(enchant);
        for (int i = 0; i < lines.size(); i++) {
            if (headerTier(lines.get(i), expected) != 0) {
                StringBuilder description = new StringBuilder();
                for (int next = i + 1; next < lines.size(); next++) {
                    String line = lines.get(next);
                    if (line.isEmpty() || line.startsWith("RARE!") || ENCHANT.matcher(line).matches()) break;
                    description.append(line.toLowerCase(Locale.ROOT)).append(' ');
                }
                return description.toString();
            }
        }
        return "";
    }

    private static int headerTier(String line, String expected) {
        String header = line.replaceFirst("(?i)^RARE!\\s*", "");
        Matcher ranked = ENCHANT_TIER.matcher(header);
        if (ranked.matches() && enchantKey(ranked.group(1)).equals(expected)) {
            return Arrays.asList("I", "II", "III", "IV", "V").indexOf(ranked.group(2)) + 1;
        }
        return enchantKey(header).equals(expected) ? -1 : 0;
    }

    private static String enchantKey(String text) {
        return text.toLowerCase(Locale.ROOT).replace('’', '\'').replaceFirst("!+$", "")
            .replaceAll("\\s*:\\s*", ": ").trim();
    }

    static List<String> enchants(ItemStack stack) {
        List<String> names = new ArrayList<>();
        for (String line : lore(stack)) {
            if (ENCHANT.matcher(line).matches()) {
                names.add(line);
            }
        }
        return names;
    }

    static boolean pantsEnchant(EntityPlayer player, String enchant) {
        ItemStack pants = player.getCurrentArmor(1);
        return armor(pants, 1) && hasEnchant(pants, enchant);
    }

    static String equipment(EntityPlayer player) {
        List<String> names = enchants(player.getHeldItem());
        for (int i = 0; i < 4; i++) {
            names.addAll(enchants(player.getCurrentArmor(i)));
        }
        return String.join(", ", names);
    }

    boolean locked(int hotbar) {
        return hotbar >= 0 && hotbar < EXTRA_LOCKS.length && active(Module.SLOT_LOCK)
            && (controls.value(Option.LOCKED_SLOT) == hotbar + 1 || controls.value(EXTRA_LOCKS[hotbar]) == 1);
    }

    boolean protectedDrop(ItemStack stack) {
        return !(mc.currentScreen instanceof GuiContainer) && active(Module.DROP_FIX) && mystic(stack) && (controls.value(Option.DROP_SCOPE) == 0
            || controls.pitPreferences.containsKey(protectionKey(stack)));
    }

    public static boolean mystic(ItemStack stack) {
        if (stack == null) return false;
        Item item = stack.getItem();
        if (!(item instanceof ItemArmor || item instanceof ItemSword || item instanceof ItemBow)) {
            return false;
        }
        String name = name(stack).toLowerCase(Locale.ROOT);
        return lives(stack) >= 0 || gemmedMystic(stack) || darkPants(stack) || venomPants(stack) || name.startsWith("mystic ")
            || name.matches("fresh (?:mystic sword|mystic bow|[a-z]+ pants)");
    }

    private static boolean gemmedMystic(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        return tag != null && (tag.getInteger("UpgradeGemsUses") > 0
            || tag.getCompoundTag("ExtraAttributes").getInteger("UpgradeGemsUses") > 0);
    }

    private static String protectionKey(ItemStack stack) {
        String item = Item.itemRegistry.getNameForObject(stack.getItem()) + ":"
            + (stack.getHasSubtypes() ? stack.getMetadata() : 0);
        String id = itemId(stack);
        if (!id.isEmpty()) {
            return "protect." + UUID.nameUUIDFromBytes((item + ":" + id).getBytes(StandardCharsets.UTF_8));
        }
        List<String> originalHeaders = new ArrayList<>();
        for (String line : lore(stack)) {
            if (LEGACY_ENCHANT.matcher(line).matches()) originalHeaders.add(line);
        }
        String identity = item + ":" + name(stack) + ":" + String.join("|", originalHeaders);
        return "protect." + UUID.nameUUIDFromBytes(identity.getBytes(StandardCharsets.UTF_8));
    }

    private static String itemId(ItemStack stack) {
        if (stack.hasTagCompound()) {
            for (String field : ITEM_ID_FIELDS) {
                String id = stack.getTagCompound().getString(field);
                if (id.isEmpty()) id = stack.getTagCompound().getCompoundTag("ExtraAttributes").getString(field);
                if (!id.isEmpty()) return id;
            }
        }
        return "";
    }

    static String aliasKey(ItemStack stack) {
        String type = Item.itemRegistry.getNameForObject(stack.getItem()) + ":"
            + (stack.getHasSubtypes() ? stack.getMetadata() : 0);
        String id = itemId(stack);
        if (id.isEmpty() && stack.hasTagCompound()) {
            NBTTagCompound attributes = stack.getTagCompound().getCompoundTag("ExtraAttributes");
            for (String field : ITEM_ID_FIELDS) {
                id = attributes.getString(field);
                if (!id.isEmpty()) break;
            }
        }
        String identity;
        if (!id.isEmpty()) {
            identity = "id:" + type + ":" + id;
        } else {
            List<String> headers = enchants(stack);
            Collections.sort(headers);
            identity = "gear:" + type + ":" + name(stack).toLowerCase(Locale.ROOT) + ":" + String.join("|", headers);
        }
        return "item_name." + UUID.nameUUIDFromBytes(identity.getBytes(StandardCharsets.UTF_8));
    }

    static String legacyAliasKey(ItemStack stack) {
        return "name." + name(stack).toLowerCase(Locale.ROOT);
    }

    static String itemAlias(Properties preferences, ItemStack stack) {
        if (stack == null || stack.stackSize <= 0) return "";
        return preferences.getProperty(aliasKey(stack), preferences.getProperty(legacyAliasKey(stack), ""));
    }

    static String aliasFormatting(String name) {
        return ALIAS_FORMAT.matcher(name).replaceAll("§$1");
    }

    static String aliasColor(String color) {
        String name = color.toLowerCase(Locale.ROOT).replace('-', '_');
        if (name.length() == 2 && name.charAt(0) == '&') name = name.substring(1);
        if (name.length() == 1 && "0123456789abcdef".contains(name)) return "§" + name;
        switch (name) {
            case "purple": name = "dark_purple"; break;
            case "pink": name = "light_purple"; break;
            case "grey": name = "gray"; break;
            case "dark_grey": name = "dark_gray"; break;
            case "cyan": name = "dark_aqua"; break;
            default: break;
        }
        EnumChatFormatting formatting = EnumChatFormatting.getValueByName(name);
        return formatting != null && formatting.isColor() ? formatting.toString() : "";
    }

    static String aliasTitle(String alias) {
        return "§r" + alias;
    }

    void toggleProtection(boolean clearOnly) {
        ItemStack stack = mc.thePlayer.getHeldItem();
        if (!mystic(stack)) {
            mod.chat("Hold a mystic to change its drop protection");
            return;
        }
        String key = protectionKey(stack);
        if (clearOnly || controls.pitPreferences.containsKey(key)) {
            mod.pit.requestClear(key, null, "drop protection for " + name(stack));
        } else {
            controls.pitPreferences.setProperty(key, "true");
            mod.save();
            mod.chat("Added to selected protection: " + name(stack));
        }
    }

    int find(int limit, Predicate<ItemStack> matches) {
        for (int i = 0; i < limit; i++) {
            ItemStack stack = mc.thePlayer.inventory.getStackInSlot(i);
            if (stack != null && stack.stackSize > 0 && !locked(i) && matches.test(stack)) {
                return i;
            }
        }
        return -1;
    }

    boolean canSwap() {
        EntityPlayerSP player = mc.thePlayer;
        return clientTick >= retryAfter && inventoryMove == null && player != null && player.isEntityAlive() && !player.isSpectator()
            && player.openContainer == player.inventoryContainer && player.inventory.getItemStack() == null
            && (mc.currentScreen instanceof GuiInventory || mc.currentScreen == null && mc.inGameHasFocus
                && !player.capabilities.isCreativeMode);
    }

    void beginTick() {
        restoreHighlightedItem();
        preparedSource = preparedHighlight = null;
        clientTick++;
        if (timingPlayer != mc.thePlayer || timingWorld != mc.theWorld) {
            timingPlayer = mc.thePlayer;
            timingWorld = mc.theWorld;
            swapWindows.clear();
            retryAfter = 0;
            hotbarPacing.clear();
            if (inventoryMove != null) inventoryMove.releaseInput();
            inventoryMove = null;
            recoveryScreen = null;
            blockedMouseButtons.clear();
            openedInventory = null;
            inventoryOwner = null;
            pendingSwaps.clear();
        } else if (recoveryScreen != null && !recoveringCursor(recoveryScreen)) {
            recoveryScreen = null;
        }
    }

    void finishTick() {
        if (inventoryMove != null) {
            inventoryMove.tick();
            if (inventoryMove != null) return;
        }
        for (int button = blockedMouseButtons.nextSetBit(0); button >= 0; button = blockedMouseButtons.nextSetBit(button + 1)) {
            if (!Mouse.isButtonDown(button)) blockedMouseButtons.clear(button);
        }
        if (openedInventory != null && clientTick >= closeInventoryAt) {
            if (mc.currentScreen == openedInventory && mc.thePlayer == inventoryOwner
                && inventoryOwner.openContainer == openedInventory.inventorySlots) {
                if (inventoryOwner.inventory.getItemStack() == null) {
                    inventoryOwner.closeScreen();
                } else {
                    mod.notice("Place the item in a slot before closing");
                }
            }
            openedInventory = null;
            inventoryOwner = null;
        }
        if (clientTick >= retryAfter && !pendingSwaps.isEmpty()) {
            for (Module module : new ArrayList<>(pendingSwaps.keySet())) {
                PendingSwap pending = pendingSwaps.get(module);
                if (pending == null) continue;
                if (!pending.matches() || (pending.manual ? controls.locked.get(module) : !controls.active(module)) || !mod.engine.canPlay() || mod.overlay.cameraActive()) {
                    pendingSwaps.remove(module);
                } else if (clientTick >= pending.due) {
                    pendingSwaps.remove(module);
                    pending.action.getAsBoolean();
                    if (inventoryMove != null) return;
                }
            }
        }
    }

    boolean swapReady(Module module, Object reason) {
        int delay = controls.swapDelay(module);
        if (delay == 0) {
            swapWindows.remove(module);
            return true;
        }
        SwapWindow window = swapWindows.computeIfAbsent(module, ignored -> new SwapWindow());
        if (!window.ready(reason, clientTick, delay)) return false;
        swapWindows.remove(module);
        return true;
    }

    boolean inventoryInputLocked() {
        return inventoryMove != null && inventoryMove.ownsScreen();
    }

    boolean cursorNeedsPlacement() {
        return recoveryScreen != null && recoveringCursor(recoveryScreen);
    }

    private boolean recoveringCursor(GuiContainer gui) {
        EntityPlayerSP player = mc.thePlayer;
        return gui == recoveryScreen && mc.currentScreen == gui && player != null && player.isEntityAlive()
            && player.openContainer == gui.inventorySlots && player.inventory.getItemStack() != null;
    }

    boolean movingGear(Module module) {
        return inventoryMove != null && inventoryMove.module == module;
    }

    void cancelScheduledSwap(Module module) {
        pendingSwaps.remove(module);
    }

    boolean scheduleSwap(Module module, BooleanSupplier action) {
        return scheduleSwap(module, action, false);
    }

    boolean scheduleSwap(Module module, BooleanSupplier action, boolean manual) {
        int delay = controls.swapDelay(module);
        if (pendingSwaps.containsKey(module)) return true;
        if (delay == 0 && inventoryMove == null && clientTick >= retryAfter) return action.getAsBoolean();
        if (mc.thePlayer == null || !mc.thePlayer.isEntityAlive()) return false;
        pendingSwaps.putIfAbsent(module, new PendingSwap(clientTick + delay, action, manual));
        return true;
    }

    boolean selectHotbar(Module module, int slot) {
        if (inventoryMove != null || slot == mc.thePlayer.inventory.currentItem
            || !hotbarPacing.ready(module, clientTick, controls.swapSpeed(module))) return false;
        mc.thePlayer.inventory.currentItem = slot;
        hotbarPacing.record(module, clientTick);
        return true;
    }

    static final class SwapPacing {
        private final EnumMap<Module, Integer> lastSwap = new EnumMap<>(Module.class);

        boolean ready(Module module, int tick, int interval) {
            Integer last = lastSwap.get(module);
            return interval == 0 || last == null || tick - last >= interval;
        }

        void record(Module module, int tick) {
            lastSwap.put(module, tick);
        }

        void clear() {
            lastSwap.clear();
        }
    }

    static final class SwapWindow {
        private Object reason;
        private int first, last;

        boolean ready(Object request, int tick, int delay) {
            if (reason == null || !Objects.equals(reason, request) || tick - last > 1) first = tick;
            reason = request;
            last = tick;
            return tick - first >= delay;
        }
    }

    private final class PendingSwap {
        private final GuiScreen screen = mc.currentScreen == openedInventory ? null : mc.currentScreen;
        private final EntityPlayerSP player = mc.thePlayer;
        private final World world = mc.theWorld;
        private final Container container = player.openContainer;
        private final int selected = player.inventory.currentItem;
        private final int due;
        private final BooleanSupplier action;

        private final boolean manual;

        PendingSwap(int due, BooleanSupplier action, boolean manual) {
            this.manual = manual;
            this.due = due;
            this.action = action;
        }

        boolean matches() {
            return player == mc.thePlayer && world == mc.theWorld && mc.currentScreen == screen
                && player.openContainer == container && player.isEntityAlive() && !player.isSpectator()
                && player.inventory.currentItem == selected && player.inventory.getItemStack() == null
                && (screen != null || mc.inGameHasFocus);
        }
    }

    private GuiContainer playerInventory() {
        if (inventoryClickUnavailable || !canSwap()) return null;
        EntityPlayerSP player = mc.thePlayer;
        if (mc.currentScreen instanceof GuiInventory) {
            GuiInventory gui = (GuiInventory) mc.currentScreen;
            return gui.inventorySlots == player.inventoryContainer ? gui : null;
        }
        GuiInventory gui = new GuiInventory(player);
        mc.displayGuiScreen(gui);
        if (mc.currentScreen != gui || mc.thePlayer != player || player.openContainer != gui.inventorySlots) return null;
        openedInventory = gui;
        inventoryOwner = player;
        closeInventoryAt = clientTick + 1;
        return gui;
    }

    boolean quickMoveCareLoot(Slot slot) {
        if (inventoryInputLocked() || !(mc.currentScreen instanceof GuiContainer)) return false;
        GuiContainer gui = (GuiContainer) mc.currentScreen;
        return !shiftCouldFillLocked(gui, slot) && click(gui, slot, 0, 1);
    }

    private boolean click(GuiContainer gui, Slot slot, int button, int mode) {
        if (inventoryClickUnavailable || mc.currentScreen != gui || mc.thePlayer.openContainer != gui.inventorySlots) {
            return false;
        }
        try {
            if (inventoryClick == null) {
                inventoryClick = ReflectionHelper.findMethod(GuiContainer.class, gui,
                    new String[]{"handleMouseClick", "func_146984_a"}, Slot.class, int.class, int.class, int.class);
            }
            inventoryClick.invoke(gui, slot, slot.slotNumber, button, mode);
            return true;
        } catch (ReflectiveOperationException | RuntimeException error) {
            inventoryClickUnavailable = true;
            mod.warn("Inventory controls unavailable", error);
            return false;
        }
    }

    boolean swapInventorySlotToHotbar(Module module, int source, int hotbar) {
        return swapInventorySlotToHotbar(module, source, hotbar, () -> {});
    }

    boolean swapInventorySlotToHotbar(Module module, int source, int hotbar, Runnable completed) {
        if (source < 9 || source >= 36 || hotbar < 0 || hotbar >= 9 || locked(hotbar) || !canSwap()) return false;
        GuiContainer gui = playerInventory();
        return gui != null && clickHotbarSwap(module, gui, gui.inventorySlots.getSlot(source), hotbar, completed);
    }

    private boolean clickHotbarSwap(Module module, GuiContainer gui, Slot slot, int hotbar, Runnable completed) {
        if (inventoryMove != null || mc.thePlayer.inventory.getItemStack() != null || locked(hotbar)) return false;
        Slot target = gui.inventorySlots.getSlotFromInventory(mc.thePlayer.inventory, hotbar);
        if (target == null || slot == target || !slot.getHasStack() && !target.getHasStack()) return false;
        return startMove(module, gui, slot, target, hotbar, completed);
    }

    boolean scheduleHotbarSwap(Module module, int source, int hotbar, BooleanSupplier swap) {
        if (controls.swapDelay(module) == 0 && clientTick >= retryAfter && inventoryMove == null && !pendingSwaps.containsKey(module)) {
            return swap.getAsBoolean();
        }
        ItemStack stored = ItemStack.copyItemStack(mc.thePlayer.inventory.getStackInSlot(source));
        ItemStack held = ItemStack.copyItemStack(mc.thePlayer.inventory.getStackInSlot(hotbar));
        return scheduleSwap(module, () -> !locked(hotbar)
            && ItemStack.areItemStacksEqual(stored, mc.thePlayer.inventory.getStackInSlot(source))
            && ItemStack.areItemStacksEqual(held, mc.thePlayer.inventory.getStackInSlot(hotbar))
            && swap.getAsBoolean());
    }

    boolean equip(Module module, int slot, int armor, Consumer<Swap> completed) {
        return swap(module, slot, 8 - armor, completed);
    }

    boolean weapon(Module module, int slot, int hotbar, Consumer<Swap> completed) {
        return slot != hotbar && swap(module, slot, 36 + hotbar, completed);
    }

    private boolean swap(Module module, int slot, int destination, Consumer<Swap> completed) {
        if (slot < 0 || slot >= 36 || locked(slot) || destination >= 36 && locked(destination - 36) || !canSwap()) {
            return false;
        }
        int source = slot < 9 ? slot + 36 : slot;
        Container inventory = mc.thePlayer.inventoryContainer;
        ItemStack incoming = inventory.getSlot(source).getStack();
        if (incoming == null) return false;
        Swap record = new Swap(module, source, destination, incoming, inventory.getSlot(destination).getStack());
        return exchange(module, source, destination, () -> completed.accept(record));
    }

    boolean restore(Swap record, Runnable completed) {
        return restore(record, false, completed);
    }

    boolean restore(Swap record, boolean consumedArmor, Runnable completed) {
        if (record == null) {
            completed.run();
            return true;
        }
        if (!canSwap() || record.source >= 36 && locked(record.source - 36)
            || record.destination >= 36 && locked(record.destination - 36)) return false;
        Container inventory = mc.thePlayer.inventoryContainer;
        ItemStack worn = inventory.getSlot(record.destination).getStack();
        int source = record.source;
        boolean equipped = sameGear(worn, record.equipped);
        boolean spent = consumedArmor && worn == null && record.original != null;
        if ((equipped || spent) && !sameGear(inventory.getSlot(source).getStack(), record.original)) {
            // A refill or a manual rearrangement can move the original. Only
            // follow a unique match. Never overwrite the new occupant.
            int found = -1;
            for (int slot = 9; slot < 45; slot++) {
                if (slot == record.destination || slot >= 36 && locked(slot - 36)) continue;
                if (!sameGear(inventory.getSlot(slot).getStack(), record.original)) continue;
                if (found >= 0 && record.original != null) {
                    found = -1;
                    break;
                }
                found = slot;
                if (record.original == null) break;
            }
            source = found;
        }
        if (source >= 0 && equipped) return exchange(record.module, record.destination, source, completed);
        if (source >= 0 && spent) return exchange(record.module, source, record.destination, completed);
        if (source < 0) mod.notice("Restore skipped • original gear missing or ambiguous");
        completed.run();
        return true;
    }

    private boolean exchange(Module module, int source, int target, Runnable completed) {
        EntityPlayerSP player = mc.thePlayer;
        Slot from = player.inventoryContainer.getSlot(source);
        Slot to = player.inventoryContainer.getSlot(target);
        ItemStack moving = from.getStack();
        ItemStack replaced = to.getStack();
        if (moving == null || !from.canTakeStack(player) || !fits(to, moving)
            || replaced != null && (!to.canTakeStack(player) || !fits(from, replaced))) return false;
        GuiContainer gui = playerInventory();
        if (gui == null) return false;
        // Number-key exchanges leave the cursor empty, only use them between player inventory slots.
        if (source >= 9 && target >= 36) return startMove(module, gui, from, to, target - 36, completed);
        if (target >= 9 && source >= 36) return startMove(module, gui, to, from, source - 36, completed);
        return startMove(module, gui, from, to, -1, completed);
    }

    private boolean startMove(Module module, GuiContainer gui, Slot source, Slot target, int hotbar, Runnable completed) {
        if (clientTick < retryAfter || !resetMouseGesture(gui)) return false;
        blockedMouseButtons.clear();
        for (int button = 0; button < Mouse.getButtonCount(); button++) {
            blockedMouseButtons.set(button, Mouse.isButtonDown(button));
        }
        inventoryMove = new InventoryMove(module, gui, source, target, hotbar, completed);
        return true;
    }

    private boolean resetMouseGesture(GuiContainer gui) {
        try {
            inventoryGestureFields();
            if (eventButton == null) {
                touchCount = ReflectionHelper.findField(GuiScreen.class, "touchValue", "field_146298_h");
                draggedStack = guiField("draggedStack", "field_147012_x");
                eventButton = ReflectionHelper.findField(GuiScreen.class, "eventButton", "field_146287_f");
            }
            clearInventoryGesture(gui, (Set<?>) dragSlots.get(gui));
            eventButton.setInt(gui, -1);
            touchCount.setInt(gui, 0);
            draggedStack.set(gui, null);
            return true;
        } catch (ReflectiveOperationException | RuntimeException error) {
            inventoryClickUnavailable = true;
            mod.warn("Couldn't protect inventory swap input", error);
            return false;
        }
    }

    private static boolean fits(Slot slot, ItemStack item) {
        return slot.isItemValid(item) && item.stackSize <= slot.getItemStackLimit(item);
    }

    private static boolean sameStack(ItemStack actual, ItemStack expected) {
        return actual == expected || (actual != null && expected != null && actual.stackSize == expected.stackSize
            && (ItemStack.areItemStacksEqual(actual, expected) || sameGear(actual, expected)));
    }

    static int clickInterval(int speed, int pingTicks) {
        return speed == 0 ? Math.min(10, Math.max(2, pingTicks + 1)) : speed;
    }

    private int pingTicks(EntityPlayerSP player) {
        NetworkPlayerInfo info = mc.getNetHandler() == null ? null : mc.getNetHandler().getPlayerInfo(player.getUniqueID());
        int ping = info == null ? 0 : info.getResponseTime();
        return (Math.min(1000, Math.max(0, ping)) + 49) / 50;
    }

    enum MoveState { START, CARRYING, RETURNING, VERIFY, RECOVER }

    // A click changes the local inventory optimistically. Re-read all three
    // locations before every subsequent action, including the final callback.
    private final class InventoryMove {
        private final EntityPlayerSP player = mc.thePlayer;
        private final Module module;
        private final GuiContainer gui;
        private final Slot source, target;
        private final ItemStack incoming, original;
        private final int hotbar, interval, settle;
        private final Runnable completed;
        private final boolean allowedGameInput;
        private int nextClick, deadline;
        private MoveState state = MoveState.START;
        private boolean recovering;

        InventoryMove(Module module, GuiContainer gui, Slot source, Slot target, int hotbar, Runnable completed) {
            this.module = module;
            this.gui = gui;
            this.source = source;
            this.target = target;
            this.hotbar = hotbar;
            this.completed = completed;
            allowedGameInput = gui.allowUserInput;
            gui.allowUserInput = false;
            incoming = ItemStack.copyItemStack(source.getStack());
            original = ItemStack.copyItemStack(target.getStack());
            int pingTicks = pingTicks(player);
            interval = clickInterval(controls.swapSpeed(module), pingTicks);
            settle = Math.max(Math.max(3, interval), pingTicks + 2);
            waitTicks(gui == openedInventory ? Math.min(3, interval) : 1);
        }

        private boolean ownsScreen() {
            return player == mc.thePlayer && mc.currentScreen == gui && player.openContainer == gui.inventorySlots
                && player.isEntityAlive();
        }

        void tick() {
            if (!ownsScreen()) {
                finish(false);
                return;
            }
            if (clientTick < nextClick) return;
            ItemStack cursor = player.inventory.getItemStack();
            if (state != MoveState.START && matches(original, incoming, null)) {
                if (state == MoveState.VERIFY || state == MoveState.RECOVER) finish(true);
                else transition(MoveState.VERIFY);
                return;
            }
            switch (state) {
                case START:
                    if (matches(incoming, original, null)) {
                        if (hotbar >= 0) advance(source, hotbar, HOTBAR_SWAP, MoveState.VERIFY);
                        else advance(source, 0, PICKUP, MoveState.CARRYING);
                        return;
                    }
                    break;
                case CARRYING:
                    if (matches(null, original, incoming) && fits(target, cursor)) {
                        advance(target, 0, PICKUP, original == null ? MoveState.VERIFY : MoveState.RETURNING);
                        return;
                    }
                    break;
                case RETURNING:
                    if (matches(null, incoming, original) && fits(source, cursor)) {
                        advance(source, 0, PICKUP, MoveState.VERIFY);
                        return;
                    }
                    break;
                default: break;
            }
            // Partial slot corrections can arrive several ticks apart. Never
            // replay a click against an unknown cursor or a different stack.
            if (clientTick >= deadline) recover(cursor);
        }

        private void waitTicks(int ticks) {
            nextClick = clientTick + ticks;
            deadline = nextClick + settle;
        }

        private void transition(MoveState next) {
            state = next;
            waitTicks(next == MoveState.VERIFY || next == MoveState.RECOVER ? settle : interval);
        }

        private boolean matches(ItemStack from, ItemStack to, ItemStack cursor) {
            return sameStack(source.getStack(), from) && sameStack(target.getStack(), to)
                && sameStack(player.inventory.getItemStack(), cursor);
        }

        private void advance(Slot slot, int button, int mode, MoveState nextStep) {
            if (!click(gui, slot, button, mode)) {
                recover(player.inventory.getItemStack());
                return;
            }
            transition(nextStep);
        }

        private void recover(ItemStack cursor) {
            // A rejected click can leave our item on the cursor. Return it to its
            // vacated slot when that is still safe and leave other items alone.
            if (!recovering && state != MoveState.START && cursor != null && !source.getHasStack()
                && (sameStack(cursor, incoming) || sameStack(cursor, original)) && fits(source, cursor)
                && click(gui, source, 0, PICKUP)) {
                recovering = true;
                transition(MoveState.RECOVER);
                return;
            }
            if (cursor != null) {
                openedInventory = null;
                inventoryOwner = null;
                recoveryScreen = gui;
                mod.notice("Swap interrupted. Place the item on your cursor in an empty slot.");
            }
            finish(false);
        }

        private void releaseInput() {
            gui.allowUserInput = allowedGameInput;
        }

        private void finish(boolean success) {
            releaseInput();
            inventoryMove = null;
            if (success) completed.run();
            else {
                retryAfter = clientTick + Math.max(10, settle);
                if (ownsScreen() && player.inventory.getItemStack() == null)
                    mod.notice(module.label + " interrupted • inventory changed");
            }
        }
    }

    static boolean sameGear(ItemStack one, ItemStack two) {
        if (one == null || two == null) {
            return one == two;
        }
        return one.getItem() == two.getItem() && (!one.getHasSubtypes() || one.getMetadata() == two.getMetadata())
            && Objects.equals(one.getEnchantmentTagList(), two.getEnchantmentTagList())
            && itemId(one).equals(itemId(two)) && name(one).equals(name(two)) && enchants(one).equals(enchants(two));
    }

    boolean rightSwap() {
        ItemStack stack = mc.thePlayer.getHeldItem();
        if (!active(Module.RIGHT_SWAP) || stack == null || !(stack.getItem() instanceof ItemArmor)) {
            return false;
        }
        int armor = 3 - ((ItemArmor) stack.getItem()).armorType;
        if (mc.thePlayer.getCurrentArmor(armor) == null || !canSwap()) return false;
        int slot = mc.thePlayer.inventory.currentItem;
        ItemStack worn = ItemStack.copyItemStack(mc.thePlayer.getCurrentArmor(armor));
        ItemStack incoming = stack.copy();
        return scheduleSwap(Module.RIGHT_SWAP, () -> !mod.combat.paused()
            && ItemStack.areItemStacksEqual(worn, mc.thePlayer.getCurrentArmor(armor))
            && ItemStack.areItemStacksEqual(incoming, mc.thePlayer.inventory.getStackInSlot(slot)) && equip(Module.RIGHT_SWAP, slot, armor, ignored -> {}));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void protectSwapScreen(GuiOpenEvent event) {
        if (!inventoryInputLocked() && !cursorNeedsPlacement()) return;
        GuiScreen next = event.gui;
        // Other clients can request a local menu directly, bypassing GuiContainer.keyTyped.
        // Let server containers, death screens and disconnects follow vanilla behavior.
        if (next instanceof GuiIngameMenu || next instanceof GuiChat || next instanceof ConsoleScreen
            || next instanceof HudScreen || next instanceof GuiInventory
            || next == null && (inventoryInputLocked() || mc.thePlayer.inventory.getItemStack() != null)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onInventoryMouse(GuiScreenEvent.MouseInputEvent.Pre event) {
        if (!(event.gui instanceof GuiContainer)) return;
        GuiContainer gui = (GuiContainer) event.gui;
        int button = Mouse.getEventButton();
        boolean pressed = Mouse.getEventButtonState();
        if (inventoryInputLocked() && gui == inventoryMove.gui) {
            if (button >= 0) {
                blockedMouseButtons.set(button, pressed);
                if (pressed && button - 100 == controls.venomPanicKey) {
                    mod.combat.requestVenomRestore();
                }
            }
            event.setCanceled(true);
            return;
        }
        if (button >= 0 && blockedMouseButtons.get(button)) {
            blockedMouseButtons.clear(button);
            if (!pressed) {
                event.setCanceled(true);
                return;
            }
        }
        if (recoveringCursor(gui) && button >= 0 && mouseSlot(gui) == null && !insideContainer(gui)) {
            if (!pressed) resetMouseGesture(gui);
            event.setCanceled(true);
            return;
        }
        if (gui == openedInventory && (button >= 0 && Mouse.getEventButtonState() || Mouse.getEventDWheel() != 0)) {
            openedInventory = null;
            inventoryOwner = null;
        }
        if (button >= 0 && Mouse.getEventButtonState() && inventorySwapBind(gui, button - 100)
            && swapHoveredInventorySlot(mouseSlot(gui), false)) {
            event.setCanceled(true);
            return;
        }
        if (!mod.engine.inPitWorld()) return;
        Slot slot = mouseSlot(gui);
        if (!Mouse.getEventButtonState()) {
            if (button < 0) {
                event.setCanceled(locked(slot));
            } else if (protectRelease(gui, slot, button)) {
                event.setCanceled(true);
            }
            return;
        }
        if (button == 2 && slot != null && slot.getHasStack()) {
            ownerStack = slot.getStack();
            ownerUntil = System.currentTimeMillis() + 4200;
            event.setCanceled(true);
            return;
        }
        if (locked(slot) || ((button == 0 || button == 1) && GuiContainer.isShiftKeyDown()
            && shiftCouldFillLocked(gui, slot))) {
            event.setCanceled(true);
            return;
        }
        if (active(Module.HOTBAR_SWAP) && button == 0 && slot != null && slot.getHasStack()
            && slot.inventory == mc.thePlayer.inventory && slot.getSlotIndex() >= 9 && slot.getSlotIndex() < 36
            && (Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) || Keyboard.isKeyDown(Keyboard.KEY_RCONTROL))) {
            int hotbar = slot.getSlotIndex() % 9;
            if (!locked(hotbar) && mc.thePlayer.inventory.getItemStack() == null) {
                scheduleHotbarSwap(Module.HOTBAR_SWAP, slot.getSlotIndex(), hotbar, () -> clickHotbarSwap(Module.HOTBAR_SWAP, gui, slot, hotbar, () -> {}));
            }
            event.setCanceled(true);
        } else if (button == 0 || button == 1) {
            boolean outside = slot == null && !insideContainer(gui);
            ItemStack cursor = mc.thePlayer.inventory.getItemStack();
            if (outside && protectedDrop(cursor)) {
                event.setCanceled(true);
            }
        }
    }

    private ItemStack ownerStack;
    private long ownerUntil;

    boolean manualFill() {
        if (!(mc.currentScreen instanceof GuiContainer) || mc.thePlayer == null
            || mc.thePlayer.inventory.getItemStack() != null || inventoryInputLocked()) return false;
        GuiContainer gui = (GuiContainer) mc.currentScreen;
        int x = Mouse.getX() * gui.width / mc.displayWidth;
        int y = gui.height - Mouse.getY() * gui.height / mc.displayHeight - 1;
        Slot hovered = mouseSlot(gui, x, y);
        if (hovered != null && hovered.getHasStack() && hovered.canTakeStack(mc.thePlayer)
            && allowsRepeatedShiftClick(gui, x, y)) click(gui, hovered, 0, 1);
        return true;
    }

    boolean allowsRepeatedShiftClick(GuiContainer gui, int mouseX, int mouseY) {
        if (inventoryInputLocked() || blockedMouseButtons.get(0)) return false;
        if (recoveringCursor(gui) && mouseSlot(gui, mouseX, mouseY) == null && !insideContainer(gui, mouseX, mouseY)) {
            return false;
        }
        if (!active(Module.SLOT_LOCK) && !active(Module.DROP_FIX)) {
            return true;
        }
        Slot slot = mouseSlot(gui, mouseX, mouseY);
        return !locked(slot) && !shiftCouldFillLocked(gui, slot)
            && (slot != null || insideContainer(gui, mouseX, mouseY)
                || !protectedDrop(mc.thePlayer.inventory.getItemStack()));
    }

    private boolean locked(Slot slot) {
        return slot != null && slot.inventory == mc.thePlayer.inventory && locked(slot.getSlotIndex());
    }

    private boolean shiftCouldFillLocked(GuiContainer gui, Slot source) {
        if (!active(Module.SLOT_LOCK) || source == null || !source.getHasStack()) {
            return false;
        }
        if (source.inventory == mc.thePlayer.inventory) {
            if (!(gui.inventorySlots instanceof ContainerPlayer) || source.getSlotIndex() < 9) {
                return false;
            }
        }
        ItemStack moving = source.getStack();
        for (Slot slot : gui.inventorySlots.inventorySlots) {
            if (locked(slot) && slot.isItemValid(moving) && Container.canAddItemToSlot(slot, moving, true)) {
                return true;
            }
        }
        return false;
    }

    private boolean protectRelease(GuiContainer gui, Slot slot, int button) {
        boolean lockedSlot = locked(slot);
        boolean outside = slot == null && !insideContainer(gui);
        if (!lockedSlot && !active(Module.SLOT_LOCK) && !outside) {
            return false;
        }
        try {
            inventoryGestureFields();
            Set<?> drag = (Set<?>) dragSlots.get(gui);
            drag.removeIf(candidate -> candidate instanceof Slot && locked((Slot) candidate));
            ItemStack cursor = mc.thePlayer.inventory.getItemStack();
            Slot touched = (Slot) touchSlot.get(gui);
            if ((lockedSlot && (drag.isEmpty() || touched != null))
                || (outside && drag.isEmpty() && (protectedDrop(cursor) || touched != null && protectedDrop(touched.getStack())))
                || GuiContainer.isShiftKeyDown() && shiftCouldFillLocked(gui, slot)) {
                clearInventoryGesture(gui, drag);
            }
            if (button == 0 && doubleClick.getBoolean(gui)) {
                boolean shift = GuiContainer.isShiftKeyDown();
                ItemStack matching = shift ? (ItemStack) shiftClicked.get(gui) : cursor;
                if (lockedSlot || matching != null && wouldCollectLocked(gui, matching, shift)) {
                    doubleClick.setBoolean(gui, false);
                    lastClickTime.setLong(gui, 0);
                }
            }
        } catch (ReflectiveOperationException | RuntimeException error) {
            return lockedSlot || outside && protectedDrop(mc.thePlayer.inventory.getItemStack());
        }
        return false;
    }

    private void inventoryGestureFields() {
        if (dragSlots == null) {
            doubleClick = guiField("doubleClick", "field_146993_M");
            lastClickTime = guiField("lastClickTime", "field_146997_J");
            shiftClicked = guiField("shiftClickedSlot", "field_146994_N");
            touchSlot = guiField("clickedSlot", "field_147005_v");
            ignoreMouseUp = guiField("ignoreMouseUp", "field_146995_H");
            dragging = guiField("dragSplitting", "field_147007_t");
            dragSlots = guiField("dragSplittingSlots", "field_147008_s");
        }
    }

    private void clearInventoryGesture(GuiContainer gui, Set<?> drag) throws IllegalAccessException {
        drag.clear();
        dragging.setBoolean(gui, false);
        doubleClick.setBoolean(gui, false);
        lastClickTime.setLong(gui, 0);
        touchSlot.set(gui, null);
        ignoreMouseUp.setBoolean(gui, true);
    }

    private boolean wouldCollectLocked(GuiContainer gui, ItemStack stack, boolean shift) {
        for (Slot slot : gui.inventorySlots.inventorySlots) {
            if (shift && shiftCouldFillLocked(gui, slot) && Container.canAddItemToSlot(slot, stack, true)
                || locked(slot) && slot.getHasStack() && Container.canAddItemToSlot(slot, stack, true)) {
                return true;
            }
        }
        return false;
    }

    private Slot mouseSlot(GuiContainer gui) {
        int mouseX = Mouse.getEventX() * gui.width / mc.displayWidth;
        int mouseY = gui.height - Mouse.getEventY() * gui.height / mc.displayHeight - 1;
        return mouseSlot(gui, mouseX, mouseY);
    }

    Slot mouseSlot(GuiContainer gui, int mouseX, int mouseY) {
        try {
            inventoryFields();
            int x = mouseX - guiLeft.getInt(gui);
            int y = mouseY - guiTop.getInt(gui);
            for (Slot slot : gui.inventorySlots.inventorySlots) {
                if (x >= slot.xDisplayPosition - 1 && x < slot.xDisplayPosition + 17
                    && y >= slot.yDisplayPosition - 1 && y < slot.yDisplayPosition + 17) {
                    return slot;
                }
            }
            return null;
        } catch (ReflectiveOperationException | RuntimeException error) {
            return gui.getSlotUnderMouse();
        }
    }

    private boolean insideContainer(GuiContainer gui) {
        int x = Mouse.getEventX() * gui.width / mc.displayWidth;
        int y = gui.height - Mouse.getEventY() * gui.height / mc.displayHeight - 1;
        return insideContainer(gui, x, y);
    }

    private boolean insideContainer(GuiContainer gui, int x, int y) {
        try {
            inventoryFields();
            int left = guiLeft.getInt(gui);
            int top = guiTop.getInt(gui);
            return x >= left && x < left + guiWidth.getInt(gui) && y >= top && y < top + guiHeight.getInt(gui);
        } catch (ReflectiveOperationException | RuntimeException error) {
            return true;
        }
    }

    private void inventoryFields() {
        if (guiLeft == null) {
            guiTop = guiField("guiTop", "field_147009_r");
            guiWidth = guiField("xSize", "field_146999_f");
            guiHeight = guiField("ySize", "field_147000_g");
            guiLeft = guiField("guiLeft", "field_147003_i");
        }
    }

    private static java.lang.reflect.Field guiField(String name, String mapped) {
        return net.minecraftforge.fml.relauncher.ReflectionHelper.findField(GuiContainer.class, name, mapped);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onInventoryKey(GuiScreenEvent.KeyboardInputEvent.Pre event) {
        if (!(event.gui instanceof GuiContainer)) return;
        GuiContainer gui = (GuiContainer) event.gui;
        if (inventoryInputLocked() && gui == inventoryMove.gui) {
            if (controls.venomPanicKey != 0 && Keyboard.getEventKey() == controls.venomPanicKey
                && Keyboard.getEventKeyState() && !Keyboard.isRepeatEvent()) {
                mod.combat.requestVenomRestore();
            }
            event.setCanceled(true);
            return;
        }
        if (!Keyboard.getEventKeyState()) return;
        int key = Keyboard.getEventKey();
        if (recoveringCursor(gui) && (key == Keyboard.KEY_ESCAPE || key == mc.gameSettings.keyBindInventory.getKeyCode()
            || key == mc.gameSettings.keyBindDrop.getKeyCode())) {
            event.setCanceled(true);
            return;
        }
        if (gui == openedInventory) {
            openedInventory = null;
            inventoryOwner = null;
        }
        Slot slot = gui.getSlotUnderMouse();
        if (inventorySwapBind(gui, key) && swapHoveredInventorySlot(slot, Keyboard.isRepeatEvent())) {
            event.setCanceled(true);
            return;
        }
        if (!mod.engine.inPitWorld()) return;
        for (int i = 0; i < 9; i++) {
            if (key == mc.gameSettings.keyBindsHotbar[i].getKeyCode()
                && (locked(i) || slot != null && slot.inventory == mc.thePlayer.inventory && locked(slot.getSlotIndex()))) {
                event.setCanceled(true);
                return;
            }
        }
        ItemStack cursor = mc.thePlayer.inventory.getItemStack();
        if (key == mc.gameSettings.keyBindDrop.getKeyCode() && slot != null
            && (protectedDrop(slot.getStack()) || slot.inventory == mc.thePlayer.inventory && locked(slot.getSlotIndex()))) {
            event.setCanceled(true);
        } else if ((key == Keyboard.KEY_ESCAPE || key == mc.gameSettings.keyBindInventory.getKeyCode())
            && protectedDrop(cursor)) {
            mod.notice("Place the mystic in a slot before closing");
            event.setCanceled(true);
        }
    }

    private boolean inventorySwapBind(GuiContainer gui, int key) {
        return gui instanceof GuiInventory && key != 0 && controls.keys.get(Module.INVENTORY_SWAP) == key
            && mod.engine.inventorySwapEnabled() && mod.engine.canPlay() && canSwap()
            && mc.thePlayer.isEntityAlive() && !mc.thePlayer.isSpectator() && !mod.overlay.cameraActive();
    }

    private boolean swapHoveredInventorySlot(Slot slot, boolean repeat) {
        if (slot == null || slot.inventory != mc.thePlayer.inventory) return false;
        int source = slot.getSlotIndex();
        if (source < 9 || source >= 36) return false;
        if (!repeat) scheduleHotbarSwap(Module.INVENTORY_SWAP, source, source % 9,
            () -> mod.engine.inventorySwapEnabled() && swapInventorySlotToHotbar(Module.INVENTORY_SWAP, source, source % 9));
        return true;
    }

    @SubscribeEvent
    public void onInventoryRender(GuiScreenEvent.DrawScreenEvent.Post event) {
        GuiScreen screen = event.gui;
        boolean swapping = inventoryInputLocked() && screen == inventoryMove.gui;
        if (swapping || screen == recoveryScreen && cursorNeedsPlacement()) {
            String message = swapping ? "Swapping items…" : "Place the item on your cursor in a slot";
            screen.drawCenteredString(mc.fontRendererObj, message, screen.width / 2, screen.height / 2 - 100, 0xffffff);
        }
        boolean highlight = active(Module.LOW_LIFE);
        if (!(event.gui instanceof GuiContainer) || mc.thePlayer == null || (!highlight && !active(Module.SLOT_LOCK))) {
            return;
        }
        GuiContainer gui = (GuiContainer) event.gui;
        try {
            inventoryFields();
            int left = guiLeft.getInt(gui);
            int top = guiTop.getInt(gui);
            for (Slot slot : gui.inventorySlots.inventorySlots) {
                int x = left + slot.xDisplayPosition;
                int y = top + slot.yDisplayPosition;
                if (locked(slot)) {
                    Gui.drawRect(x, y, x + 16, y + 1, controls.accentColor());
                }
                if (highlight && lowLife(slot.getStack(), controls.value(Option.MYSTIC_LIVES))) markLowLife(x, y);
            }
        } catch (ReflectiveOperationException | RuntimeException error) {
            mod.warn("Inventory highlights unavailable", error);
            controls.enabled.put(Module.LOW_LIFE, false);
        }
    }

    @SubscribeEvent
    public void onHotbarRender(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.HOTBAR || mc.thePlayer == null
            || mc.thePlayer.isSpectator() || mc.gameSettings.hideGUI || mc.currentScreen instanceof GuiContainer
            || !active(Module.LOW_LIFE)) return;
        int x = event.resolution.getScaledWidth() / 2 - 90;
        int y = event.resolution.getScaledHeight() - 19;
        int threshold = controls.value(Option.MYSTIC_LIVES);
        for (int slot = 0; slot < 9; slot++) {
            if (lowLife(mc.thePlayer.inventory.getStackInSlot(slot), threshold)) markLowLife(x + 2 + slot * 20, y);
        }
    }

    private static void markLowLife(int x, int y) {
        Gui.drawRect(x, y, x + 16, y + 16, 0x36ff3636);
        RangeUi.corners(x, y, 16, 16, 5, 1, 0xffff5555);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void beforeItemHighlight(RenderGameOverlayEvent.Pre event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL) return;
        restoreHighlightedItem();
        if (highlightUnavailable || !controls.active(Module.ITEM_NAMES) || !mc.gameSettings.heldItemTooltips
            || mc.gameSettings.hideGUI || !mod.engine.inPitWorld() || mc.thePlayer.isSpectator()) return;
        try {
            if (highlightedItem == null) {
                highlightedItem = ReflectionHelper.findField(GuiIngame.class, "highlightingItemStack", "field_92016_l");
                highlightTicks = ReflectionHelper.findField(GuiIngame.class, "remainingHighlightTicks", "field_92017_k");
            }
            GuiIngame hud = mc.ingameGUI;
            if (highlightTicks.getInt(hud) <= 0) return;
            ItemStack original = (ItemStack) highlightedItem.get(hud);
            if (original == null) return;
            if (original != preparedSource) {
                preparedSource = original;
                String alias = itemAlias(controls.pitPreferences, original);
                preparedHighlight = alias.isEmpty() ? null : labelStack(original, alias);
            }
            if (preparedHighlight == null) return;
            highlightedItem.set(hud, preparedHighlight);
            aliasHud = hud;
            originalHighlight = original;
            renderedHighlight = preparedHighlight;
        } catch (IllegalAccessException | RuntimeException error) {
            highlightUnavailable = true;
            mod.warn("Held item aliases are unavailable", error);
        }
    }

    static ItemStack labelStack(ItemStack original, String alias) {
        ItemStack copy = original.copy();
        copy.setStackDisplayName(aliasTitle(alias));
        return copy;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void afterItemHighlight(RenderGameOverlayEvent.Post event) {
        if (event.type == RenderGameOverlayEvent.ElementType.ALL) restoreHighlightedItem();
    }

    private void restoreHighlightedItem() {
        if (aliasHud == null) return;
        try {
            if (highlightedItem.get(aliasHud) == renderedHighlight) highlightedItem.set(aliasHud, originalHighlight);
        } catch (IllegalAccessException | RuntimeException error) {
            highlightUnavailable = true;
            mod.warn("Couldn't restore the held item label", error);
        } finally {
            aliasHud = null;
            originalHighlight = renderedHighlight = null;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onTooltip(ItemTooltipEvent event) {
        if (!mod.engine.inPitWorld() || event.toolTip.isEmpty()) {
            return;
        }
        ItemStack stack = event.itemStack;
        if (protectedDrop(stack)) {
            event.toolTip.add("§7Drop protected");
        }
        if (stack == ownerStack && System.currentTimeMillis() < ownerUntil) {
            boolean found = false;
            for (String line : lore(stack)) {
                if (line.toLowerCase(Locale.ROOT).startsWith("owner")) {
                    event.toolTip.add("§7" + line);
                    found = true;
                }
            }
            if (!found) {
                event.toolTip.add("§7No owner history supplied");
            }
        }
        String alias = controls.active(Module.ITEM_NAMES) ? itemAlias(controls.pitPreferences, stack) : "";
        if (!alias.isEmpty()) {
            event.toolTip.set(0, aliasTitle(alias));
        }
        if (mystic(stack) && name(stack).toLowerCase(Locale.ROOT).startsWith("fresh ")) {
            for (String line : lore(stack)) {
                Matcher required = TIER_COLOR.matcher(line);
                if (required.find()) {
                    event.toolTip.add("§7Tier III color: " + required.group(1));
                    break;
                }
            }
        }
    }

    private boolean active(Module module) {
        return mod.engine.inPitWorld() && controls.active(module);
    }

    static final class Swap {
        final Module module;
        final int source;
        final int destination;
        final ItemStack equipped;
        final ItemStack original;

        Swap(Module module, int source, int destination, ItemStack equipped, ItemStack original) {
            this.module = module;
            this.source = source;
            this.destination = destination;
            this.equipped = equipped.copy();
            this.original = original == null ? null : original.copy();
        }
    }
}
