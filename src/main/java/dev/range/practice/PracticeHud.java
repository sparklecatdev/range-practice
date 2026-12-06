package dev.range.practice;

import dev.range.practice.Controls.HudLayout;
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

import java.util.ArrayList;
import java.util.Arrays;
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

        String label() {
            return module == null ? "Pit Tools" : module.label;
        }
    }

    private static final int BODY_ROW_HEIGHT = 13;
    private static final int BODY_WITH_HEADER = 29;
    private static final int BODY_WITHOUT_HEADER = 7;
    private static final Widget[] WIDGETS = Widget.values();

    private final Minecraft mc;
    private final RangePractice mod;
    private final Controls controls;
    private final Set<UUID> picked = new HashSet<>();
    private final Box[] liveBoxes = new Box[WIDGETS.length];
    private int liveWidth, liveHeight;
    private EntityPlayer solitudeCenter;
    private World pickWorld;
    private EntityPlayer animatedTarget;
    private float animatedHealth, trailHealth, animatedArmor;
    private long targetFrame;
    private float labeledHealth = Float.NaN;
    private String healthLabel;
    private int healthLabelWidth;

    PracticeHud(Minecraft mc, RangePractice mod) {
        this.mc = mc;
        this.mod = mod;
        this.controls = mod.controls;
    }

    void invalidate() {
        Arrays.fill(liveBoxes, null);
        solitudeCenter = null;
    }

    void draw(int width, int height, Box[] previewBoxes) {
        boolean edit = previewBoxes != null;
        if (!edit && (liveWidth != width || liveHeight != height)) {
            invalidate();
            liveWidth = width;
            liveHeight = height;
        }
        FontRenderer font = null;
        for (Widget widget : WIDGETS) {
            boolean gameplay = widget == Widget.STATS || widget == Widget.MODULES;
            boolean visible = widget == Widget.PIT ? mod.engine.inPitWorld() : controls.active(widget.module);
            if (!edit && (!visible || (gameplay && !mod.engine.canPlay()))) {
                continue;
            }
            Box box = box(widget, width, height, edit);
            if (edit) previewBoxes[widget.ordinal()] = box;
            if (box == null) continue;
            HudLayout layout = controls.hudLayouts.get(widget);
            if (!edit && widget == Widget.PIT && box.lines.size() == 1) {
                continue;
            }
            if (!edit && widget != Widget.MODULES && box.target == null && box.lines.size() == 1 && !layout.hasHeader()) {
                continue;
            }
            if (font == null) font = RangeUi.font(mc);
            boolean scaled = box.scale != 1f;
            if (scaled) GlStateManager.pushMatrix();
            try {
                if (scaled) {
                    GlStateManager.translate(box.x, box.y, 0);
                    GlStateManager.scale(box.scale, box.scale, 1);
                    GlStateManager.translate(-box.x, -box.y, 0);
                }
                if (widget == Widget.MODULES) {
                    drawModules(font, box, layout);
                } else {
                    drawBackground(box, layout.background);
                    if (widget == Widget.TARGET && box.target != null) {
                        drawTarget(font, box, layout);
                    } else {
                        drawInfo(font, widget, box, layout);
                    }
                }
            } finally {
                if (scaled) GlStateManager.popMatrix();
            }
        }
    }

    private static void drawBackground(Box box, int opacity) {
        if (opacity == 0) return;
        float previous = RangeUi.opacity(opacity / 100f);
        try {
            RangeUi.hudCard(box.x, box.y, box.contentWidth, box.contentHeight, 9);
        } finally {
            RangeUi.opacity(previous);
        }
    }

    private void drawInfo(FontRenderer font, Widget widget, Box box, HudLayout layout) {
        if (layout.showIcon) {
            char icon;
            switch (widget) {
                case STATS: icon = '\uE1B8'; break;
                case PLAYERS: case PICKED: icon = '\uF233'; break;
                case TARGET: icon = '\uE55C'; break;
                default: icon = '\uE8B5';
            }
            RangeUi.rounded(box.x + 6, box.y + 5, 16, 16, 6, layout.accent.chip());
            RangeUi.icon(icon, box.x + 14, box.y + 13, RangeUi.ON_PRIMARY_CONTAINER);
        }
        if (layout.showTitle) {
            text(font, "§l" + box.lines.get(0), box.x + (layout.showIcon ? 27 : 8), box.y + 7, RangeUi.TEXT);
        }
        if (layout.hasHeader() && box.lines.size() > 1 && layout.background > 0) {
            RangeUi.rounded(box.x + 7, box.y + 25, box.contentWidth - 14, .65f, 0,
                RangeUi.alpha(RangeUi.OUTLINE_VARIANT, 155 * layout.background / 100));
        }
        int y = box.y + (layout.hasHeader() ? BODY_WITH_HEADER : BODY_WITHOUT_HEADER);
        for (int i = 1; i < box.lines.size(); i++, y += BODY_ROW_HEIGHT) {
            text(font, box.lines.get(i), box.x + 8, y, RangeUi.MUTED);
        }
    }

    private void drawModules(FontRenderer font, Box box, HudLayout layout) {
        int right = box.x + box.contentWidth;
        for (int i = 0; i < box.lines.size(); i++) {
            String label = box.lines.get(i);
            int size = font.getStringWidth(label) + modulePadding(layout);
            int y = box.y + i * 14;
            RangeUi.rounded(right - size, y, size, 13, 3, RangeUi.alpha(RangeUi.SURFACE, 205 * layout.background / 100));
            if (layout.showIcon) RangeUi.diamond(right - 3, y + 6.5f, 2, layout.accent.color);
            int split = label.indexOf(" §7");
            if (split < 0) {
                text(font, label, right - size + 6, y + 1, layout.accent.color);
            } else {
                String name = label.substring(0, split);
                text(font, name, right - size + 6, y + 1, layout.accent.color);
                text(font, label.substring(split + 3), right - size + 10 + font.getStringWidth(name), y + 1, RangeUi.MUTED);
            }
        }
    }

    private static int modulePadding(HudLayout layout) {
        return layout.showIcon ? 15 : 12;
    }

    private void drawTarget(FontRenderer font, Box box, HudLayout layout) {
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
        if (layout.showIcon) {
            drawTargetAvatar(target, box.x + 7, box.y + 7, layout);
        }
        int start = box.x + (layout.showIcon ? 46 : 7);
        int end = box.x + box.contentWidth - 7;
        if (animatedHealth != labeledHealth) {
            labeledHealth = animatedHealth;
            healthLabel = String.format(Locale.ROOT, "%.1f HP", animatedHealth);
            healthLabelWidth = font.getStringWidth(healthLabel) + 9;
        }
        int hpX = layout.showTitle ? end - healthLabelWidth : start;
        RangeUi.rounded(hpX, box.y + 7, healthLabelWidth, 13, 6, layout.accent.chip());
        text(font, healthLabel, hpX + 4, box.y + 8, RangeUi.ON_PRIMARY_CONTAINER);
        if (layout.showTitle) {
            String name = box.lines.get(0);
            int nameWidth = end - start - healthLabelWidth - 6;
            if (font.getStringWidth(name) > nameWidth) {
                name = font.trimStringToWidth(name, Math.max(0, nameWidth - font.getStringWidth("…"))) + "…";
            }
            text(font, name, start, box.y + 8, box.targetReadout.nameTint);
        }
        TargetReadout readout = box.targetReadout;
        text(font, readout.distance, start, box.y + 20, RangeUi.MUTED);
        text(font, readout.defense, end - readout.defenseWidth, box.y + 20, readout.defenseTint);
        float maximum = Math.max(1, target.getMaxHealth());
        float healthFraction = unit(animatedHealth / maximum);
        int healthColor = RangeUi.mix(RangeUi.ERROR, layout.accent.color, unit((healthFraction - .25f) * 4));
        bar(start, box.y + 32, end - start, 5, healthFraction, unit(trailHealth / maximum), healthColor);
        for (int tick = 1; tick < 4; tick++) {
            float tickX = start + (end - start) * tick / 4f;
            RangeUi.rounded(tickX, box.y + 32, .6f, 5, 0, RangeUi.alpha(RangeUi.SURFACE, 150));
        }
        bar(start, box.y + 40, end - start, 2, unit(animatedArmor / 20), 0, RangeUi.TERTIARY);
        if (box.lines.size() > 1) text(font, box.lines.get(1), box.x + 7, box.y + 46, RangeUi.MUTED);
    }

    private void drawTargetAvatar(EntityPlayer target, int x, int y, HudLayout layout) {
        RangeUi.rounded(x, y, 32, 32, 6, RangeUi.HIGHEST);
        if (target instanceof AbstractClientPlayer) {
            mc.getTextureManager().bindTexture(((AbstractClientPlayer) target).getLocationSkin());
            RangeUi.blend();
            Gui.drawScaledCustomSizeModalRect(x + 3, y + 3, 8, 8, 8, 8, 26, 26, 64, 64);
            Gui.drawScaledCustomSizeModalRect(x + 3, y + 3, 40, 8, 8, 8, 26, 26, 64, 64);
            GlStateManager.disableBlend();
        }
        RangeUi.corners(x, y, 32, 32, 6, 1, RangeUi.alpha(layout.accent.color, 169));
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
        EntityPlayer displayedTarget = null;
        boolean locked = false;
        if (widget == Widget.TARGET) {
            displayedTarget = mod.engine.lockedPlayer();
            locked = displayedTarget != null;
            if (!locked) displayedTarget = aimedPlayer();
            if (edit && (displayedTarget == null || !displayedTarget.isEntityAlive())) displayedTarget = mc.thePlayer;
            if (displayedTarget != null && !displayedTarget.isEntityAlive()) displayedTarget = null;
            if (!edit && displayedTarget == null) {
                liveBoxes[widget.ordinal()] = null;
                return null;
            }
        }
        if (!edit && widget == Widget.PIT && controls.active(Module.SOLITUDE)) {
            EntityPlayer center = mod.pit.solitudeCenter();
            if (center != solitudeCenter) {
                solitudeCenter = center;
                liveBoxes[widget.ordinal()] = null;
            }
        }
        Box cached = edit ? null : liveBoxes[widget.ordinal()];
        if (cached != null && cached.target == displayedTarget && cached.locked == locked) return cached;

        FontRenderer font = RangeUi.font(mc);
        HudLayout layout = controls.hudLayouts.get(widget);
        float requestedScale = layout.size / 100f;
        int availableWidth = (int) (width / requestedScale);
        int availableHeight = (int) (height / requestedScale);
        int targetWidth = layout.showIcon ? 170 : 150;
        List<String> lines = new ArrayList<>();
        TargetReadout readout = null;
        if (widget == Widget.PIT) {
            lines.add("Pit Tools");
            if (mod.engine.inPitWorld()) {
                mod.pit.addHud(lines);
            }
            int maxWidth = Math.min(220, Math.max(20, availableWidth - 12));
            lines.replaceAll(line -> font.trimStringToWidth(line, maxWidth));
            int limit = Math.max(2, (availableHeight - 20) / 13);
            if (lines.size() > limit) {
                lines.subList(limit, lines.size()).clear();
            }
        } else if (widget == Widget.STATS) {
            lines.add(mod.engine.inPitWorld() ? "Pit Stats" : "Practice Stats");
            lines.add(Minecraft.getDebugFPS() + " FPS");
            if (mc.thePlayer != null) {
                lines.add(String.format(Locale.ROOT, "%.1f / %.1f hearts",
                    mc.thePlayer.getHealth() / 2, mc.thePlayer.getMaxHealth() / 2));
            }
            if (controls.active(Module.AUTO_STREAK) && controls.value(Option.STREAK_HUD) == 1) {
                String count = mod.engine.inPitWorld() && !mod.pit.knowsStreak() ? "—" : PitGameplay.streakText(mod.engine.streak());
                lines.add("Streak " + count + "  /  Best " + PitGameplay.streakText(mod.engine.best()));
            }
            String announcement = mod.engine.pitNotice();
            if (!announcement.isEmpty()) {
                lines.add(font.trimStringToWidth(announcement, Math.max(10, Math.min(215, availableWidth - 12))));
            }
        } else if (widget == Widget.MODULES) {
            for (Module module : controls.activeHudModules()) {
                lines.add(moduleLabel(module));
            }
            if (edit && lines.isEmpty()) {
                lines.add("Active Modules");
            }
            lines.sort(Comparator.comparingInt(font::getStringWidth).reversed());
            int limit = Math.max(1, availableHeight / 14);
            if (lines.size() > limit) {
                int hidden = lines.size() - limit + 1;
                lines.subList(limit - 1, lines.size()).clear();
                lines.add("+" + hidden + " more");
            }
        } else if (widget == Widget.TARGET) {
            if (displayedTarget == null) {
                lines.add("Target HUD");
            } else {
                lines.add(locked ? "Locked " + displayedTarget.getName() : displayedTarget.getName());
                readout = new TargetReadout(mc, mod, displayedTarget, layout.showTitle, font);
                String equipment = PitItems.equipment(displayedTarget);
                if (mod.engine.inPitWorld()) {
                    double bounty = PitDisplay.playerBounty(mc, displayedTarget);
                    if (bounty > 0) {
                        String value = String.format(Locale.ROOT, "Bounty %,.0fg", bounty);
                        equipment = equipment.isEmpty() ? value : value + " · " + equipment;
                    }
                }
                if (!equipment.isEmpty()) {
                    lines.add(font.trimStringToWidth(equipment, Math.max(10, Math.min(targetWidth - 14, availableWidth - 14))));
                }
            }
        } else {
            playerLines(widget, Math.max(1, availableHeight / 33), lines);
        }
        boolean modules = widget == Widget.MODULES;
        if (edit && !modules && displayedTarget == null && lines.size() == 1 && !layout.hasHeader()) {
            lines.add("Empty widget");
        }
        int maxWidth = 0;
        for (int i = modules ? 0 : 1; i < lines.size(); i++) {
            maxWidth = Math.max(maxWidth, font.getStringWidth(lines.get(i)));
        }
        int boxWidth;
        int boxHeight;
        if (modules) {
            boxWidth = maxWidth + modulePadding(layout);
            boxHeight = lines.size() * 14;
        } else if (displayedTarget != null) {
            boxWidth = targetWidth;
            boxHeight = lines.size() > 1 ? 61 : 46;
        } else {
            int headerWidth = layout.showIcon ? 28 : 0;
            if (layout.showTitle) {
                headerWidth = font.getStringWidth("§l" + lines.get(0)) + (layout.showIcon ? 36 : 16);
            }
            boxWidth = Math.max(headerWidth, maxWidth + 16);
            int bodyTop = layout.hasHeader() ? BODY_WITH_HEADER : BODY_WITHOUT_HEADER;
            boxHeight = lines.size() == 1 && layout.hasHeader() ? 28 : bodyTop + (lines.size() - 1) * BODY_ROW_HEIGHT + 4;
        }
        float scale = Math.min(requestedScale, Math.min(width / (float) boxWidth, height / (float) Math.max(1, boxHeight)));
        int scaledWidth = Math.min(width, (int) Math.ceil(boxWidth * scale));
        int scaledHeight = Math.min(height, (int) Math.ceil(boxHeight * scale));
        Box box = new Box((width - scaledWidth) * layout.x / 1000, (height - scaledHeight) * layout.y / 1000,
            scaledWidth, scaledHeight, boxWidth, boxHeight, scale, lines, displayedTarget, locked, readout);
        if (!edit) liveBoxes[widget.ordinal()] = box;
        return box;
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
        List<NetworkPlayerInfo> players = new ArrayList<>();
        boolean hideBots = mod.engine.hideBots();
        if (mc.getNetHandler() != null) {
            for (NetworkPlayerInfo info : mc.getNetHandler().getPlayerInfoMap()) {
                if ((widget == Widget.PLAYERS || picked.contains(info.getGameProfile().getId()))
                    && (!hideBots || !PracticeEngine.simulatedPlayer(info))) {
                    players.add(info);
                }
            }
        }
        players.sort(Comparator.comparing(info -> info.getGameProfile().getName(), String.CASE_INSENSITIVE_ORDER));
        lines.add(widget.module.label + " " + players.size());
        int visible = players.size() > limit ? limit - 1 : players.size();
        boolean recolor = mod.engine.recolorTeamVisuals();
        for (NetworkPlayerInfo info : players.subList(0, visible)) {
            String name = info.getGameProfile().getName();
            int color = recolor ? PracticeEngine.teamColor(info) : -1;
            lines.add(color < 0 ? name : "§" + Character.forDigit(color, 16) + name);
        }
        if (visible < players.size()) {
            lines.add("+" + (players.size() - visible) + " more");
        }
    }

    void toggleAimedPlayer() {
        resetPicksOnWorldChange();
        EntityPlayer target = aimedPlayer();
        if (target == null) {
            return;
        }
        UUID player = target.getUniqueID();
        invalidate();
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
        if (mc.thePlayer == null || hit == null || !(hit.entityHit instanceof EntityPlayer) || hit.entityHit == mc.thePlayer) {
            return null;
        }
        EntityPlayer target = (EntityPlayer) hit.entityHit;
        return mod.engine.hideBot(target) ? null : target;
    }

    private void resetPicksOnWorldChange() {
        if (pickWorld != mc.theWorld) {
            pickWorld = mc.theWorld;
            picked.clear();
        }
    }

    void move(Widget widget, int width, int height, int x, int y) {
        Box box = editBox(widget, width, height);
        HudLayout layout = controls.hudLayouts.get(widget);
        if (width > box.width) layout.x = normalized(x, width - box.width);
        if (height > box.height) layout.y = normalized(y, height - box.height);
    }

    private static int normalized(int value, int available) {
        return available <= 0 ? 0 : Math.max(0, Math.min(1000, Math.round(value * 1000f / available)));
    }

    private static final class TargetReadout {
        final String distance, defense;
        final int defenseWidth, defenseTint, nameTint;

        TargetReadout(Minecraft mc, RangePractice mod, EntityPlayer target, boolean showName, FontRenderer font) {
            distance = String.format(Locale.ROOT, "%.1f m", mc.thePlayer.getDistanceToEntity(target));
            float absorption = target.getAbsorptionAmount();
            defense = absorption > .1f ? String.format(Locale.ROOT, "+%.1f ABS", absorption)
                : Math.round(target.getTotalArmorValue() * 5f) + "% ARM";
            defenseWidth = font.getStringWidth(defense);
            defenseTint = absorption > .1f ? RangeUi.TERTIARY : RangeUi.MUTED;
            int teamColor = showName && mod.engine.recolorTeamVisuals() ? mod.engine.teamColor(target) : -1;
            nameTint = teamColor < 0 ? RangeUi.TEXT
                : 0xff000000 | mc.fontRendererObj.getColorCode(Character.forDigit(teamColor, 16));
        }
    }

    static final class Box {
        final int x;
        final int y;
        final int width;
        final int height;
        final int contentWidth;
        final int contentHeight;
        final float scale;
        final List<String> lines;
        final EntityPlayer target;
        final boolean locked;
        final TargetReadout targetReadout;

        Box(int x, int y, int width, int height, int contentWidth, int contentHeight, float scale,
            List<String> lines, EntityPlayer target, boolean locked, TargetReadout targetReadout) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.contentWidth = contentWidth;
            this.contentHeight = contentHeight;
            this.scale = scale;
            this.lines = lines;
            this.target = target;
            this.locked = locked;
            this.targetReadout = targetReadout;
        }

        boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }
}
