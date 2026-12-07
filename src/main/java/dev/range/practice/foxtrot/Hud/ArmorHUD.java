package dev.range.practice.foxtrot.Hud;

import dev.range.practice.foxtrot.RangePracticeHooks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class ArmorHUD extends DraggableHUD {
    public static ArmorHUD instance = new ArmorHUD();
    public static boolean enabled = true;
    public static int durabilityColor = 0xFFFFFF;

    private Minecraft mc = Minecraft.getMinecraft();

    @Override
    public void draw(boolean isEditing) {
        if (!RangePracticeHooks.featureEnabled.test("HUD_ARMOR", enabled) || mc.thePlayer == null) return;

        List<ItemStack> items = new ArrayList<>();
        if (mc.thePlayer.getHeldItem() != null) items.add(mc.thePlayer.getHeldItem());
        for (int i = 3; i >= 0; i--) {
            if (mc.thePlayer.inventory.armorInventory[i] != null) items.add(mc.thePlayer.inventory.armorInventory[i]);
        }

        if (isEditing && items.isEmpty()) {
            items.add(new ItemStack(net.minecraft.init.Items.diamond_sword));
            items.add(new ItemStack(net.minecraft.init.Items.diamond_helmet));
            items.add(new ItemStack(net.minecraft.init.Items.diamond_chestplate));
            items.add(new ItemStack(net.minecraft.init.Items.diamond_leggings));
            items.add(new ItemStack(net.minecraft.init.Items.diamond_boots));
        }

        if (items.isEmpty()) { this.width = 0; this.height = 0; return; }

        FontRenderer fr = hudFont;
        int maxDurabilityWidth = 0;
        for (ItemStack item : items) {
            if (item.isItemStackDamageable()) {
                int damage = item.getMaxDamage() - item.getItemDamage();
                int w = fr.getStringWidth(String.valueOf(damage));
                if (w > maxDurabilityWidth) maxDurabilityWidth = w;
            }
        }

        int currentX = isHorizontal ? 2 : maxDurabilityWidth + 6;
        int currentY = 2;
        int maxW = 0;
        int maxH = 0;

        for (ItemStack item : items) {
            int x = currentX;
            int y = currentY;
            drawContent(() -> {
                RenderHelper.enableGUIStandardItemLighting();
                GlStateManager.color(1f, 1f, 1f, 1f);
                mc.getRenderItem().renderItemAndEffectIntoGUI(item, x, y);
                RenderHelper.disableStandardItemLighting();
            });

            if (item.isItemStackDamageable()) {
                String durability = String.valueOf(item.getMaxDamage() - item.getItemDamage());
                int textWidth = fr.getStringWidth(durability);
                if (isHorizontal) drawText(fr, durability, x + 8 - textWidth / 2, y + 18, durabilityColor);
                else drawText(fr, durability, x - textWidth - 4, y + 4, durabilityColor);
            }

            if (isHorizontal) { currentX += 24; maxH = 28; }
            else { currentY += 20; maxW = Math.max(maxW, currentX + 18); }
        }
        this.width = isHorizontal ? currentX : maxW;
        this.height = isHorizontal ? maxH : currentY + 2;
    }
}
