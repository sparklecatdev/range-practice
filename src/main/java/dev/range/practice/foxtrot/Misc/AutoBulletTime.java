package dev.range.practice.foxtrot.Misc;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.Random;

public class AutoBulletTime {
    public static final AutoBulletTime instance = new AutoBulletTime();
    private static final Minecraft mc = Minecraft.getMinecraft();

    public static boolean enabled = false;

    public static boolean restoreSlot = true;
    public static int minDelay = 100, maxDelay = 250;
    private int oldSlot = -1;
    private int selectedSlot = -1;
    private long restoreAfter;
    private EntityPlayer owner;
    private final Random random = new Random();

    /**
     * Checks if the given item contains the Bullet Time (blocking_cancels_projectiles) enchant.
     */
    public static boolean hasBulletTime(ItemStack item) {
        if (item == null || !item.hasTagCompound()) return false;
        NBTTagCompound extra = item.getTagCompound().getCompoundTag("ExtraAttributes");
        if (extra == null || !extra.hasKey("CustomEnchants")) return false;

        NBTTagList enchants = extra.getTagList("CustomEnchants", 10);
        for (int i = 0; i < enchants.tagCount(); i++) {
            String key = enchants.getCompoundTagAt(i).getString("Key");
            if ("blocking_cancels_projectiles".equals(key)) {
                return true;
            }
        }
        return false;
    }

    @SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.LOW)
    public void onMouse(MouseEvent event) {
        int useKey = mc.gameSettings.keyBindUseItem.getKeyCode();
        if (event.buttonstate && event.button >= 0 && event.button - 100 == useKey) select();
    }

    @SubscribeEvent
    public void onKey(net.minecraftforge.fml.common.gameevent.InputEvent.KeyInputEvent event) {
        int useKey = mc.gameSettings.keyBindUseItem.getKeyCode();
        if (useKey > 0 && org.lwjgl.input.Keyboard.getEventKeyState()
            && org.lwjgl.input.Keyboard.getEventKey() == useKey && mc.gameSettings.keyBindUseItem.isKeyDown()) select();
    }

    private void select() {
        if (!enabled || mc.currentScreen != null || mc.thePlayer == null || !mc.inGameHasFocus) return;
        EntityPlayer player = mc.thePlayer;
        ItemStack held = player.getHeldItem();
        if (held == null || !(held.getItem() instanceof ItemSword) || hasBulletTime(held)) return;
        for (int slot = 0; slot < 9; slot++) {
            ItemStack item = player.inventory.getStackInSlot(slot);
            if (item == null || !(item.getItem() instanceof ItemSword) || !hasBulletTime(item)
                || dev.range.practice.foxtrot.RangePracticeHooks.hotbarLocked.test(slot)) continue;
            oldSlot = player.inventory.currentItem;
            selectedSlot = slot;
            owner = player;
            player.inventory.currentItem = slot;
            int minimum = Math.min(minDelay, maxDelay);
            restoreAfter = System.currentTimeMillis() + minimum + random.nextInt(Math.abs(maxDelay - minDelay) + 1);
            return;
        }
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || owner == null) return;
        if (owner != mc.thePlayer || owner.inventory.currentItem != selectedSlot || !restoreSlot) {
            reset();
        } else if (!enabled || mc.currentScreen != null
            || !physicalUse() && System.currentTimeMillis() >= restoreAfter) {
            owner.inventory.currentItem = oldSlot;
            reset();
        }
    }

    private boolean physicalUse() {
        int key = mc.gameSettings.keyBindUseItem.getKeyCode();
        return key < 0 ? key >= -100 && key + 100 < org.lwjgl.input.Mouse.getButtonCount()
            && org.lwjgl.input.Mouse.isButtonDown(key + 100)
            : key > 0 && key < org.lwjgl.input.Keyboard.KEYBOARD_SIZE && org.lwjgl.input.Keyboard.isKeyDown(key);
    }

    public void reset() {
        owner = null;
        oldSlot = selectedSlot = -1;
    }
}
