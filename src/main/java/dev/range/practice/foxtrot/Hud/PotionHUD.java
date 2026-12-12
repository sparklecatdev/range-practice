package dev.range.practice.foxtrot.Hud;

import dev.range.practice.foxtrot.RangePracticeHooks;

import dev.range.practice.foxtrot.Handler.MapDetectionHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

import java.util.Collection;

public class PotionHUD extends DraggableHUD {
    public static final PotionHUD instance = new PotionHUD();
    private final Minecraft mc = Minecraft.getMinecraft();

    public static boolean enabled = true;
    public static boolean hideNightVision = true;
    public static int nameColor = 0xFFFFFF;
    public static int durationColor = 0xAAAAAA;

    @Override
    public void draw(boolean isEditing) {
        if (!RangePracticeHooks.featureEnabled.test("POTION_HUD", enabled) || mc.theWorld == null || mc.thePlayer == null) return;

        Collection<PotionEffect> effects = mc.thePlayer.getActivePotionEffects();
        if (hideNightVision) {
            effects = effects.stream().filter(effect -> effect.getPotionID() != Potion.nightVision.id)
                .collect(java.util.stream.Collectors.toList());
        }

        if (isEditing && effects.isEmpty()) {
            drawDummyPotions();
            return;
        }

        if (effects.isEmpty()) {
            this.width = 0;
            this.height = 0;
            return;
        }

        MapDetectionHandler.updateMap();
        FontRenderer fr = hudFont;
        int currentY = 5;
        int currentX = 0;
        this.width = 0;
        this.height = isHorizontal ? 25 : effects.size() * 20 + 5;

        for (PotionEffect effect : effects) {
            Potion potion = Potion.potionTypes[effect.getPotionID()];
            String name = net.minecraft.client.resources.I18n.format(potion.getName());
            if (effect.getAmplifier() == 1) name += " II";
            else if (effect.getAmplifier() == 2) name += " III";

            String duration = Potion.getDurationString(effect);

            if (potion.hasStatusIcon()) {
                int icon = potion.getStatusIconIndex();
                int x = currentX + 5;
                int y = currentY;
                drawContent(() -> drawIcon(icon, x, y));
            }

            drawText(fr, name, currentX + 20, currentY, nameColor);
            drawText(fr, duration, currentX + 20, currentY + 9, durationColor);

            int cellWidth = Math.max(80, Math.max(fr.getStringWidth(name), fr.getStringWidth(duration)) + 28);
            this.width = Math.max(this.width, currentX + cellWidth);
            if (isHorizontal) currentX += cellWidth;
            else currentY += 20;
        }
    }

    private void drawDummyPotions() {
        FontRenderer fr = hudFont;
        int currentY = 5;
        int maxWidth = 0;

        String[] names = {"Speed II", "Regeneration I"};
        String[] durations = {"1:30", "0:45"};
        int[] iconIndices = {1, 10}; // Speed and Regen

        for (int i = 0; i < names.length; i++) {
            int w = 18 + fr.getStringWidth(names[i]);
            if (w > maxWidth) maxWidth = w;
        }
        this.width = Math.max(80, maxWidth + 10);
        this.height = (names.length * 20) + 5;

        for (int i = 0; i < names.length; i++) {
            int icon = iconIndices[i];
            int y = currentY;
            drawContent(() -> drawIcon(icon, 5, y));

            drawText(fr, names[i], 20, currentY, nameColor);
            drawText(fr, durations[i], 20, currentY + 9, durationColor);

            currentY += 20;
        }
    }

    private void drawIcon(int icon, int x, int y) {
        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.color(1f, 1f, 1f, 1f);
        mc.getTextureManager().bindTexture(new net.minecraft.util.ResourceLocation("textures/gui/container/inventory.png"));
        GlStateManager.scale(.7f, .7f, 1f);
        new net.minecraft.client.gui.Gui().drawTexturedModalRect((int) (x / .7f), (int) (y / .7f) + 2,
            icon % 8 * 18, 198 + icon / 8 * 18, 18, 18);
        GlStateManager.popMatrix();
    }
}
