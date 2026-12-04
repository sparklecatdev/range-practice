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
import net.minecraft.inventory.Slot;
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
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PitItems {
    private static final Pattern LIVES = Pattern.compile("\\blives?\\s*:?\\s*(\\d{1,3})\\b|\\b(\\d{1,3})/\\d{1,3}\\s+lives?\\b",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern ENCHANT = Pattern.compile("([A-Za-z][A-Za-z '’-]{1,26}) (I{1,3}|IV|V)");
    private static final Pattern TIER_COLOR = Pattern.compile("\\b(?:tier (?:iii|3)|t3)\\b.*?\\b(red|orange|yellow|lime|green|blue|aqua|cyan|purple|pink|white|black|gray|grey|brown|dark|sewer)\\b", Pattern.CASE_INSENSITIVE);
    private final Minecraft mc;
    private final RangePractice mod;
    private final Controls controls;
    private java.lang.reflect.Field guiLeft, guiTop, guiWidth, guiHeight;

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
        return active(Module.SLOT_LOCK) && controls.value(Option.LOCKED_SLOT) == hotbar + 1;
    }

    boolean protectedDrop(ItemStack stack) {
        return active(Module.DROP_FIX) && (lives(stack) >= 0 || has(stack, "mystic")
            || has(stack, "fresh ") || has(stack, "dark pants"));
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
        if (!(event.gui instanceof GuiContainer) || !mod.engine.inPitWorld() || !Mouse.getEventButtonState()) {
            return;
        }
        GuiContainer gui = (GuiContainer) event.gui;
        Slot slot = gui.getSlotUnderMouse();
        int button = Mouse.getEventButton();
        if (button == 2 && slot != null && slot.getHasStack()) {
            ownerStack = slot.getStack();
            ownerUntil = System.currentTimeMillis() + 4200;
            event.setCanceled(true);
            return;
        }
        if (slot != null && slot.inventory == mc.thePlayer.inventory && locked(slot.getSlotIndex())) {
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
            boolean outside = !insideContainer(gui);
            ItemStack cursor = mc.thePlayer.inventory.getItemStack();
            if (outside && protectedDrop(cursor)) {
                event.setCanceled(true);
            }
        }
    }

    private ItemStack ownerStack;
    private long ownerUntil;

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
            int empty = mc.thePlayer.inventory.getFirstEmptyStack();
            if (empty < 0 || locked(empty)) {
                mod.notice("Place the mystic in a slot before closing");
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public void onInventoryRender(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (!(event.gui instanceof GuiContainer) || !active(Module.LOW_LIFE)) {
            return;
        }
        GuiContainer gui = (GuiContainer) event.gui;
        try {
            inventoryFields();
            int left = guiLeft.getInt(gui);
            int top = guiTop.getInt(gui);
            for (Slot slot : gui.inventorySlots.inventorySlots) {
                int remaining = lives(slot.getStack());
                if (remaining >= 0 && remaining <= 2 && slot != gui.getSlotUnderMouse()) {
                    int x = left + slot.xDisplayPosition;
                    int y = top + slot.yDisplayPosition;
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
