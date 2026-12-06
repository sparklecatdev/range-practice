package dev.range.practice;

import dev.range.practice.Controls.Module;
import dev.range.practice.Controls.Option;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

import java.awt.Point;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

final class PracticeHud {
    enum Widget {
        STATS(Module.HUD_STATS, "stats", 15, 25),
        MODULES(Module.HUD_MODULES, "modules", 980, 25),
        PLAYERS(Module.HUD_PLAYERS, "players", 360, 25),
        PICKED(Module.HUD_PICKED, "picked", 630, 25),
        TARGET(Module.HUD_TARGET, "target", 610, 600),
        PIT(null, "pit", 15, 310);

        final Module module;
        final String key;
        final int defaultX;
        final int defaultY;

        Widget(Module module, String key, int defaultX, int defaultY) {
            this.module = module;
            this.key = key;
            this.defaultX = defaultX;
            this.defaultY = defaultY;
        }
    }

    private final Minecraft mc;
    private final RangePractice mod;
    private final Controls controls;
    private final Set<UUID> picked = new HashSet<>();
    private World pickWorld;
    private EntityPlayer animatedTarget;
    private float animatedHealth, trailHealth, animatedArmor;
    private long targetFrame;

    PracticeHud(Minecraft mc, RangePractice mod) {
        this.mc = mc;
        this.mod = mod;
        this.controls = mod.controls;
    }

    void draw(int width, int height, boolean edit) {
        FontRenderer font = RangeUi.font(mc);
        for (Widget widget : Widget.values()) {
            boolean gameplay = widget == Widget.STATS || widget == Widget.MODULES;
            boolean visible = widget == Widget.PIT ? mod.engine.inPitWorld() : controls.active(widget.module);
            if (!edit && (!visible || (gameplay && !mod.engine.canPlay()))) {
                continue;
            }
            Box box = box(widget, width, height, edit);
            if (!edit && (widget == Widget.TARGET && box.target == null || widget == Widget.PIT && box.lines.size() == 1)) {
                continue;
            }
            if (widget == Widget.MODULES) {
                drawModules(font, box);
            } else if (widget == Widget.TARGET && box.target != null) {
                drawTarget(font, box);
            } else {
                drawInfo(font, widget, box);
            }
        }
    }

    private void drawInfo(FontRenderer font, Widget widget, Box box) {
        RangeUi.hudCard(box.x, box.y, box.width, box.height, 9);
        char icon;
        switch (widget) {
            case STATS: icon = '\uE1B8'; break;
            case PLAYERS: case PICKED: icon = '\uF233'; break;
            case TARGET: icon = '\uE55C'; break;
            default: icon = '\uE8B5';
        }
        RangeUi.rounded(box.x + 6, box.y + 5, 16, 16, 6, RangeUi.PRIMARY_CONTAINER);
        RangeUi.icon(icon, box.x + 14, box.y + 13, RangeUi.ON_PRIMARY_CONTAINER);
        text(font, "§l" + box.lines.get(0), box.x + 27, box.y + 7, RangeUi.TEXT);
        if (box.lines.size() > 1) {
            RangeUi.rounded(box.x + 7, box.y + 25, box.width - 14, .65f, 0, RangeUi.alpha(RangeUi.OUTLINE_VARIANT, 155));
        }
        for (int i = 1; i < box.lines.size(); i++) {
            text(font, box.lines.get(i), box.x + 8, box.y + 16 + 13 * i, RangeUi.MUTED);
        }
    }

    private void drawModules(FontRenderer font, Box box) {
        int right = box.x + box.width;
        for (int i = 0; i < box.lines.size(); i++) {
            String label = box.lines.get(i);
            int size = font.getStringWidth(label) + 15;
            int y = box.y + i * 14;
            RangeUi.rounded(right - size, y, size, 13, 3, RangeUi.alpha(RangeUi.SURFACE, 205));
            RangeUi.diamond(right - 3, y + 6.5f, 2, RangeUi.PRIMARY);
            int split = label.indexOf(" §7");
            if (split < 0) {
                text(font, label, right - size + 6, y + 1, RangeUi.PRIMARY);
            } else {
                String name = label.substring(0, split);
                text(font, name, right - size + 6, y + 1, RangeUi.PRIMARY);
                text(font, label.substring(split + 3), right - size + 10 + font.getStringWidth(name), y + 1, RangeUi.MUTED);
            }
        }
    }

    private void drawTarget(FontRenderer font, Box box) {
        EntityPlayer target = box.target;
        long now = System.nanoTime();
        float health = target.getHealth();
        float armor = target.getTotalArmorValue();
        if (animatedTarget != target) {
            animatedTarget = target;
            animatedHealth = trailHealth = health;
            animatedArmor = armor;
        } else {
            double elapsed = Math.max(0, (now - targetFrame) * 1e-9);
            animatedHealth += (health - animatedHealth) * (1 - Math.exp(-elapsed * 13));
            animatedArmor += (armor - animatedArmor) * (1 - Math.exp(-elapsed * 13));
            trailHealth += (health - trailHealth) * (1 - Math.exp(-elapsed * 4));
        }
        targetFrame = now;
        RangeUi.hudCard(box.x, box.y, box.width, box.height, 9);
        int faceX = box.x + 7;
        int faceY = box.y + 7;
        RangeUi.rounded(faceX, faceY, 32, 32, 6, RangeUi.HIGHEST);
        if (target instanceof AbstractClientPlayer) {
            mc.getTextureManager().bindTexture(((AbstractClientPlayer) target).getLocationSkin());
            RangeUi.blend();
            Gui.drawScaledCustomSizeModalRect(faceX + 3, faceY + 3, 8, 8, 8, 8, 26, 26, 64, 64);
            Gui.drawScaledCustomSizeModalRect(faceX + 3, faceY + 3, 40, 8, 8, 8, 26, 26, 64, 64);
            GlStateManager.disableBlend();
        }
        RangeUi.corners(faceX, faceY, 32, 32, 6, 1, RangeUi.alpha(RangeUi.PRIMARY, 169));
        int start = box.x + 46;
        int end = box.x + box.width - 7;
        String hp = String.format(Locale.ROOT, "%.1f HP", animatedHealth);
        int hpWidth = font.getStringWidth(hp) + 9;
        RangeUi.rounded(end - hpWidth, box.y + 7, hpWidth, 13, 6, RangeUi.PRIMARY_CONTAINER);
        text(font, hp, end - hpWidth + 4, box.y + 8, RangeUi.ON_PRIMARY_CONTAINER);
        String name = box.lines.get(0);
        int nameWidth = end - start - hpWidth - 6;
        if (font.getStringWidth(name) > nameWidth) {
            name = font.trimStringToWidth(name, Math.max(0, nameWidth - font.getStringWidth("…"))) + "…";
        }
        text(font, name, start, box.y + 8, RangeUi.TEXT);
        text(font, String.format(Locale.ROOT, "%.1f m", mc.thePlayer.getDistanceToEntity(target)), start, box.y + 20, RangeUi.MUTED);
        boolean absorption = target.getAbsorptionAmount() > .1f;
        String defense = absorption ? String.format(Locale.ROOT, "+%.1f ABS", target.getAbsorptionAmount())
            : Math.round(armor * 5f) + "% ARM";
        text(font, defense, end - font.getStringWidth(defense), box.y + 20, absorption ? RangeUi.TERTIARY : RangeUi.MUTED);
        float maximum = Math.max(1, target.getMaxHealth());
        float healthFraction = unit(animatedHealth / maximum);
        int healthColor = RangeUi.mix(RangeUi.ERROR, RangeUi.PRIMARY, unit((healthFraction - .25f) * 4));
        bar(start, box.y + 32, end - start, 5, healthFraction, unit(trailHealth / maximum), healthColor);
        for (int tick = 1; tick < 4; tick++) {
            float tickX = start + (end - start) * tick / 4f;
            RangeUi.rounded(tickX, box.y + 32, .6f, 5, 0, RangeUi.alpha(RangeUi.SURFACE, 150));
        }
        bar(start, box.y + 40, end - start, 2, unit(animatedArmor / 20), 0, RangeUi.TERTIARY);
        if (box.lines.size() > 1) text(font, box.lines.get(1), box.x + 7, box.y + 46, RangeUi.MUTED);
    }

    private static void bar(int x, int y, int width, int height, float value, float trail, int tint) {
        RangeUi.rounded(x, y, width, height, height / 2f, RangeUi.HIGHEST);
        if (trail > value) RangeUi.rounded(x, y, width * trail, height, height / 2f, RangeUi.alpha(RangeUi.ERROR, 155));
        if (value > 0) RangeUi.rounded(x, y, width * value, height, height / 2f, tint);
    }

    private static float unit(float value) { return Math.max(0f, Math.min(value, 1f)); }

    static void text(FontRenderer font, String value, int x, int y, int tint) {
        RangeUi.blend();
        font.drawString(value, x, y, tint);
        GlStateManager.disableBlend();
    }

    Box editBox(Widget widget, int width, int height) {
        return box(widget, width, height, true);
    }

    private Box box(Widget widget, int width, int height, boolean edit) {
        FontRenderer font = RangeUi.font(mc);
        List<String> lines = new ArrayList<>();
        EntityPlayer displayedTarget = null;
        if (widget == Widget.PIT) {
            lines.add("Pit Tools");
            if (mod.engine.inPitWorld()) {
                mod.pit.addHud(lines);
            }
            int maxWidth = Math.min(220, Math.max(20, width - 12));
            lines.replaceAll(line -> font.trimStringToWidth(line, maxWidth));
            if (lines.size() > Math.max(2, (height - 10) / 11)) {
                lines.subList(Math.max(2, (height - 10) / 11), lines.size()).clear();
            }
        } else if (widget == Widget.STATS) {
            lines.add(mod.engine.inPitWorld() ? "Pit Stats" : "Practice Stats");
            lines.add(Minecraft.getDebugFPS() + " FPS");
            if (mc.thePlayer != null) {
                lines.add(String.format(Locale.ROOT, "%.1f hearts", mc.thePlayer.getHealth() / 2));
            }
            if (controls.active(Module.AUTO_STREAK) && controls.value(Option.STREAK_HUD) == 1) {
                lines.add("Streak " + mod.engine.streak() + "  /  Best " + mod.engine.best());
            }
            String announcement = mod.engine.pitNotice();
            if (!announcement.isEmpty()) {
                lines.add(font.trimStringToWidth(announcement, Math.max(10, Math.min(215, width - 12))));
            }
        } else if (widget == Widget.MODULES) {
            for (Module module : controls.activeModules()) {
                if (module.page != Controls.Page.RENDER && module.parts.isEmpty()) {
                    lines.add(moduleLabel(module));
                }
            }
            if (lines.isEmpty()) {
                lines.add("No modules active");
            }
            lines.sort(Comparator.comparingInt(font::getStringWidth).reversed());
        } else if (widget == Widget.TARGET) {
            EntityPlayer locked = mod.engine.lockedPlayer();
            EntityPlayer target = locked == null ? aimedPlayer() : locked;
            if (edit && (target == null || !target.isEntityAlive())) target = mc.thePlayer;
            if (target == null || !target.isEntityAlive()) {
                lines.add("Target HUD");
            } else {
                displayedTarget = target;
                lines.add(locked == null ? target.getName() : "Locked " + target.getName());
                String equipment = PitItems.equipment(target);
                if (!equipment.isEmpty()) {
                    lines.add(font.trimStringToWidth(equipment, Math.max(10, Math.min(156, width - 14))));
                }
            }
        } else {
            playerLines(widget, Math.max(1, height / 33), lines);
        }
        int maxWidth = 0;
        for (String line : lines) {
            maxWidth = Math.max(maxWidth, font.getStringWidth(line));
        }
        int boxWidth = Math.max(font.getStringWidth("§l" + lines.get(0)) + 36, maxWidth + 16);
        int boxHeight = lines.size() * 13 + (lines.size() == 1 ? 15 : 20);
        if (widget == Widget.MODULES) {
            boxWidth = maxWidth + 15;
            boxHeight = lines.size() * 14;
        } else if (widget == Widget.TARGET) {
            boxWidth = 170;
            boxHeight = lines.size() > 1 ? 61 : 46;
        }
        Point position = controls.hudPositions.get(widget);
        return new Box(Math.max(0, width - boxWidth) * position.x / 1000,
            Math.max(0, height - boxHeight) * position.y / 1000, boxWidth, boxHeight, lines, displayedTarget);
    }

    private String moduleLabel(Module module) {
        switch (module) {
            case NO_HIT_DELAY: return module.label + " §7Legit";
            case SCRIPTS: return module.label + " §7" + Option.SCRIPT_MODE.choices[controls.value(Option.SCRIPT_MODE)];
            default: return module.label;
        }
    }

    private void playerLines(Widget widget, int limit, List<String> lines) {
        resetPicksOnWorldChange();
        List<String> names = new ArrayList<>();
        if (mc.getNetHandler() != null) {
            for (NetworkPlayerInfo info : mc.getNetHandler().getPlayerInfoMap()) {
                if (widget == Widget.PLAYERS || picked.contains(info.getGameProfile().getId())) {
                    names.add(info.getGameProfile().getName());
                }
            }
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        lines.add(widget.module.label + " " + names.size());
        int visible = names.size() > limit ? limit - 1 : names.size();
        lines.addAll(names.subList(0, visible));
        if (visible < names.size()) {
            lines.add("+" + (names.size() - visible) + " more");
        }
    }

    void toggleAimedPlayer() {
        resetPicksOnWorldChange();
        EntityPlayer target = aimedPlayer();
        if (target == null) {
            return;
        }
        UUID player = target.getUniqueID();
        if (picked.remove(player)) {
            if (controls.chat) {
                mod.chat("Removed " + target.getName() + " from Picked Players");
            }
        } else {
            picked.add(player);
            if (controls.chat) {
                mod.chat("Picked " + target.getName());
            }
        }
    }

    boolean isPicked(UUID player) {
        resetPicksOnWorldChange();
        return picked.contains(player);
    }

    private EntityPlayer aimedPlayer() {
        MovingObjectPosition hit = mc.objectMouseOver;
        return mc.thePlayer != null && hit != null && hit.entityHit instanceof EntityPlayer && hit.entityHit != mc.thePlayer
            ? (EntityPlayer) hit.entityHit : null;
    }

    private void resetPicksOnWorldChange() {
        if (pickWorld != mc.theWorld) {
            pickWorld = mc.theWorld;
            picked.clear();
        }
    }

    void move(Widget widget, int width, int height, int x, int y) {
        Box box = editBox(widget, width, height);
        controls.hudPositions.get(widget).setLocation(normalized(x, width - box.width),
            normalized(y, height - box.height));
    }

    private static int normalized(int value, int available) {
        return available <= 0 ? 0 : Math.max(0, Math.min(1000, Math.round(value * 1000f / available)));
    }

    static final class Box {
        final int x;
        final int y;
        final int width;
        final int height;
        final List<String> lines;
        final EntityPlayer target;

        Box(int x, int y, int width, int height, List<String> lines, EntityPlayer target) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.lines = lines;
            this.target = target;
        }

        boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }
}
