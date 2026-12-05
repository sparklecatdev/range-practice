package dev.range.practice;

import dev.range.practice.Controls.Module;
import dev.range.practice.Controls.Option;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerPlayer;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.StringUtils;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.nio.charset.StandardCharsets;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PitItems {
    private static final Pattern LIVES = Pattern.compile("\\blives?\\s*:?\\s*(\\d{1,3})\\b|\\b(\\d{1,3})/\\d{1,3}\\s+lives?\\b",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern ENCHANT = Pattern.compile("([A-Za-z][A-Za-z '’-]{1,26}) (I{1,3}|IV|V)");
    private static final Pattern PROC_CADENCE = Pattern.compile("^(?:each|every)\\s+(\\w+)\\s+(?:hit|strike)\\b");
    private static final List<String> ORDINALS = Arrays.asList("first", "second", "third", "fourth",
        "fifth", "sixth", "seventh", "eighth");
    private static final Pattern TIER_COLOR = Pattern.compile("\\b(?:tier (?:iii|3)|t3)\\b.*?\\b(red|orange|yellow|lime|green|blue|aqua|cyan|purple|pink|white|black|gray|grey|brown|dark|sewer)\\b", Pattern.CASE_INSENSITIVE);
    private static final Option[] EXTRA_LOCKS = {Option.LOCK_SLOT_1, Option.LOCK_SLOT_2, Option.LOCK_SLOT_3,
        Option.LOCK_SLOT_4, Option.LOCK_SLOT_5, Option.LOCK_SLOT_6, Option.LOCK_SLOT_7, Option.LOCK_SLOT_8, Option.LOCK_SLOT_9};
    private final Minecraft mc;
    private final RangePractice mod;
    private final Controls controls;
    private java.lang.reflect.Field guiLeft, guiTop, guiWidth, guiHeight;
    private java.lang.reflect.Field dragSlots, dragging, doubleClick, lastClickTime, shiftClicked, touchSlot, ignoreMouseUp;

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

    static boolean has(ItemStack stack, String phrase) {
        String needle = phrase.toLowerCase(Locale.ROOT);
        if (name(stack).toLowerCase(Locale.ROOT).contains(needle)) {
            return true;
        }
        for (String line : lore(stack)) {
            if (line.toLowerCase(Locale.ROOT).contains(needle)) {
                return true;
            }
        }
        return false;
    }

    static int lives(ItemStack stack) {
        for (String line : lore(stack)) {
            Matcher matcher = LIVES.matcher(line);
            if (matcher.find()) {
                return Integer.parseInt(matcher.group(1) == null ? matcher.group(2) : matcher.group(1));
            }
        }
        return -1;
    }

    static int procHits(ItemStack stack, String enchant, String shorthand, int fallback) {
        List<String> lines = lore(stack);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).toLowerCase(Locale.ROOT).replace('’', '\'');
            if (line.startsWith("rare! ")) {
                line = line.substring(6);
            }
            if (line.equals(enchant) || line.equals(enchant + " i") || line.equals(enchant + " ii")
                || line.equals(enchant + " iii")) {
                String description = i + 1 < lines.size() ? lines.get(i + 1) : "";
                if (i + 2 < lines.size()) {
                    description += " " + lines.get(i + 2);
                }
                Matcher cadence = PROC_CADENCE.matcher(description.trim().toLowerCase(Locale.ROOT));
                int hits = cadence.find() ? ORDINALS.indexOf(cadence.group(1)) + 1 : 0;
                return hits >= 2 ? hits : fallback;
            }
        }
        return has(stack, shorthand) ? fallback : 0;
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

    static boolean wearing(EntityPlayer player, String phrase) {
        for (int i = 0; i < 4; i++) {
            if (has(player.getCurrentArmor(i), phrase)) {
                return true;
            }
        }
        return false;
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
        return active(Module.DROP_FIX) && mystic(stack) && (controls.value(Option.DROP_SCOPE) == 0
            || controls.pitPreferences.containsKey(protectionKey(stack)));
    }

    private static boolean mystic(ItemStack stack) {
        return stack != null && (lives(stack) >= 0 || has(stack, "mystic") || has(stack, "fresh ") || has(stack, "dark pants"));
    }

    private static String protectionKey(ItemStack stack) {
        String item = Item.itemRegistry.getNameForObject(stack.getItem()) + ":"
            + (stack.getHasSubtypes() ? stack.getMetadata() : 0);
        if (stack.hasTagCompound()) {
            for (String field : new String[]{"item_uuid", "uuid", "UUID"}) {
                String id = stack.getTagCompound().getString(field);
                if (!id.isEmpty()) {
                    return "protect." + UUID.nameUUIDFromBytes((item + ":" + id).getBytes(StandardCharsets.UTF_8));
                }
            }
        }
        String identity = item + ":" + name(stack) + ":" + String.join("|", enchants(stack));
        return "protect." + UUID.nameUUIDFromBytes(identity.getBytes(StandardCharsets.UTF_8));
    }

    void toggleProtection() {
        ItemStack stack = mc.thePlayer.getHeldItem();
        if (!mystic(stack)) {
            mod.chat("Hold a mystic to change its drop protection");
            return;
        }
        String key = protectionKey(stack);
        boolean selected = controls.pitPreferences.remove(key) == null;
        if (selected) {
            controls.pitPreferences.setProperty(key, "true");
        }
        mod.save();
        mod.chat((selected ? "Added to selected protection: " : "Removed from selected protection: ") + name(stack));
    }

    int find(int limit, Predicate<ItemStack> matches) {
        for (int i = 0; i < limit; i++) {
            ItemStack stack = mc.thePlayer.inventory.getStackInSlot(i);
            if (stack != null && !locked(i) && matches.test(stack)) {
                return i;
            }
        }
        return -1;
    }

    boolean canSwap() {
        EntityPlayerSP player = mc.thePlayer;
        return player != null && player.openContainer == player.inventoryContainer && player.inventory.getItemStack() == null;
    }

    Swap equip(int slot, int armor) {
        return swap(slot, 8 - armor);
    }

    Swap weapon(int slot, int hotbar) {
        return slot == hotbar ? null : swap(slot, 36 + hotbar);
    }

    private Swap swap(int slot, int destination) {
        if (slot < 0 || slot >= 36 || locked(slot) || (destination >= 36 && locked(destination - 36))
            || !canSwap()) {
            return null;
        }
        int source = slot < 9 ? slot + 36 : slot;
        Container inventory = mc.thePlayer.inventoryContainer;
        Slot target = inventory.getSlot(destination);
        ItemStack incoming = inventory.getSlot(source).getStack();
        if (incoming == null || !target.isItemValid(incoming) || incoming.stackSize > target.getItemStackLimit(incoming)) {
            return null;
        }
        Swap record = new Swap(source, destination, incoming, target.getStack());
        exchange(source, destination);
        return record;
    }

    boolean restore(Swap record) {
        if (record == null || !canSwap()) {
            return record == null;
        }
        if ((record.source >= 36 && locked(record.source - 36))
            || (record.destination >= 36 && locked(record.destination - 36))) {
            return false;
        }
        Container inventory = mc.thePlayer.inventoryContainer;
        if (same(inventory.getSlot(record.source).getStack(), record.original)
            && same(inventory.getSlot(record.destination).getStack(), record.equipped)) {
            exchange(record.destination, record.source);
        }
        return true;
    }

    private void exchange(int source, int target) {
        int id = mc.thePlayer.inventoryContainer.windowId;
        mc.playerController.windowClick(id, source, 0, 0, mc.thePlayer);
        mc.playerController.windowClick(id, target, 0, 0, mc.thePlayer);
        if (mc.thePlayer.inventory.getItemStack() != null) {
            mc.playerController.windowClick(id, source, 0, 0, mc.thePlayer);
        }
    }

    private static boolean same(ItemStack one, ItemStack two) {
        if (one == null || two == null) {
            return one == two;
        }
        return one.getItem() == two.getItem() && (!one.getHasSubtypes() || one.getMetadata() == two.getMetadata())
            && name(one).equals(name(two)) && enchants(one).equals(enchants(two));
    }

    boolean rightSwap() {
        ItemStack stack = mc.thePlayer.getHeldItem();
        if (!active(Module.RIGHT_SWAP) || stack == null || !(stack.getItem() instanceof ItemArmor)) {
            return false;
        }
        int armor = 3 - ((ItemArmor) stack.getItem()).armorType;
        return mc.thePlayer.getCurrentArmor(armor) != null && equip(mc.thePlayer.inventory.currentItem, armor) != null;
    }

    @SubscribeEvent
    public void onInventoryMouse(GuiScreenEvent.MouseInputEvent.Pre event) {
        if (!(event.gui instanceof GuiContainer) || !mod.engine.inPitWorld()) {
            return;
        }
        GuiContainer gui = (GuiContainer) event.gui;
        Slot slot = mouseSlot(gui);
        int button = Mouse.getEventButton();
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
                mc.playerController.windowClick(gui.inventorySlots.windowId, slot.slotNumber, hotbar, 2, mc.thePlayer);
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
        if (!lockedSlot && !active(Module.SLOT_LOCK) && !(outside && active(Module.DROP_FIX))) {
            return false;
        }
        try {
            if (dragSlots == null) {
                doubleClick = guiField("doubleClick", "field_146993_M");
                lastClickTime = guiField("lastClickTime", "field_146997_J");
                shiftClicked = guiField("shiftClickedSlot", "field_146994_N");
                touchSlot = guiField("clickedSlot", "field_147005_v");
                ignoreMouseUp = guiField("ignoreMouseUp", "field_146995_H");
                dragging = guiField("dragSplitting", "field_147007_t");
                dragSlots = guiField("dragSplittingSlots", "field_147008_s");
            }
            Set<?> drag = (Set<?>) dragSlots.get(gui);
            drag.removeIf(candidate -> candidate instanceof Slot && locked((Slot) candidate));
            ItemStack cursor = mc.thePlayer.inventory.getItemStack();
            Slot touched = (Slot) touchSlot.get(gui);
            if ((lockedSlot && (drag.isEmpty() || touched != null))
                || (outside && drag.isEmpty() && (protectedDrop(cursor) || touched != null && protectedDrop(touched.getStack())))
                || GuiContainer.isShiftKeyDown() && shiftCouldFillLocked(gui, slot)) {
                drag.clear();
                dragging.setBoolean(gui, false);
                doubleClick.setBoolean(gui, false);
                lastClickTime.setLong(gui, 0);
                touchSlot.set(gui, null);
                ignoreMouseUp.setBoolean(gui, true);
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
        try {
            inventoryFields();
            int x = Mouse.getEventX() * gui.width / mc.displayWidth - guiLeft.getInt(gui);
            int y = gui.height - Mouse.getEventY() * gui.height / mc.displayHeight - 1 - guiTop.getInt(gui);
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

    @SubscribeEvent
    public void onInventoryKey(GuiScreenEvent.KeyboardInputEvent.Pre event) {
        if (!(event.gui instanceof GuiContainer) || !mod.engine.inPitWorld() || !Keyboard.getEventKeyState()) {
            return;
        }
        GuiContainer gui = (GuiContainer) event.gui;
        Slot slot = gui.getSlotUnderMouse();
        int key = Keyboard.getEventKey();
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

    @SubscribeEvent
    public void onInventoryRender(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (!(event.gui instanceof GuiContainer) || (!active(Module.LOW_LIFE) && !active(Module.SLOT_LOCK))) {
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
                    Gui.drawRect(x, y, x + 16, y + 1, 0xff79adfa);
                }
                int remaining = active(Module.LOW_LIFE) ? lives(slot.getStack()) : -1;
                if (remaining >= 0 && remaining <= 2 && slot != gui.getSlotUnderMouse()) {
                    Gui.drawRect(x, y + 15, x + 16, y + 16, 0xffef6481);
                }
            }
        } catch (ReflectiveOperationException | RuntimeException error) {
            mod.warn("Inventory highlights unavailable", error);
            controls.enabled.put(Module.LOW_LIFE, false);
        }
    }

    @SubscribeEvent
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
        String alias = controls.pitPreferences.getProperty("name." + name(stack).toLowerCase(Locale.ROOT));
        if (active(Module.ITEM_NAMES) && alias != null) {
            event.toolTip.set(0, alias);
        } else if (active(Module.ENCHANT_NAMES)) {
            List<String> names = enchants(stack);
            if (!names.isEmpty()) {
                event.toolTip.set(0, "§d" + String.join(", ", names));
            }
        }
        int remaining = lives(stack);
        if (active(Module.LOW_LIFE) && remaining >= 0 && remaining <= 2) {
            event.toolTip.set(0, "§c" + StringUtils.stripControlCodes(event.toolTip.get(0)));
        }
        if (has(stack, "fresh")) {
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
        final int source;
        final int destination;
        final ItemStack equipped;
        final ItemStack original;

        Swap(int source, int destination, ItemStack equipped, ItemStack original) {
            this.source = source;
            this.destination = destination;
            this.equipped = equipped.copy();
            this.original = original == null ? null : original.copy();
        }
    }
}
