package dev.range.practice;

import dev.range.practice.Controls.HudLayout;
import dev.range.practice.Controls.Module;
import dev.range.practice.Controls.Option;
import dev.range.practice.Controls.TargetPart;
import dev.range.practice.foxtrot.Hud.DraggableHUD;
import dev.range.practice.foxtrot.Hud.CoordsHUD;
import dev.range.practice.foxtrot.Hud.PlayerCounterHUD;
import dev.range.practice.foxtrot.Hud.PotionHUD;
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
import java.util.Collections;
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
        PIT(null, "pit", 15, 310),
        FOX_ARMOR(Module.HUD_ARMOR, "fox-armor", 270, 975),
        FOX_BOSS(Module.HUD_BOSS, "fox-boss", 500, 10),
        FOX_CPS(Module.HUD_CPS, "fox-cps", 15, 590),
        FOX_COORDS(Module.HUD_COORDS, "fox-coords", 185, 706),
        FOX_DARKS(Module.HUD_DARKS, "fox-darks", 300, 510),
        FOX_ENEMIES(Module.HUD_ENEMIES, "fox-enemies", 510, 490),
        FOX_EVENTS(Module.EVENT_LIST, "fox-events", 760, 465),
        FOX_FPS(Module.HUD_FPS, "fox-fps", 15, 704),
        FOX_FRIENDS(Module.HUD_FRIENDS, "fox-friends", 300, 345),
        FOX_NICKED(Module.HUD_NICKED, "fox-nicked", 510, 335),
        FOX_COUNT(Module.LOBBY_COUNT, "fox-count", 305, 170),
        FOX_POTIONS(Module.POTION_HUD, "fox-potions", 980, 670),
        FOX_REGS(Module.HUD_REGS, "fox-regs", 785, 325),
        FOX_SESSION(Module.STAT_TRACKER, "fox-session", 15, 965),
        FOX_TELEBOW(Module.TELEBOW_TIMER, "fox-telebow", 790, 690),
        FOX_SPRINT(Module.HUD_SPRINT, "fox-sprint", 15, 175),
        FOX_VENOM(Module.VENOM_TIMER, "fox-venom", 530, 820);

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

        boolean enabled(Controls controls, boolean pit, boolean combatPaused) {
            return this == PIT ? pit && (combatPaused || PitGameplay.hasHudModules(controls))
                : controls.active(module) && (!module.pitOnly() || pit);
        }

        String idleText() {
            switch (this) {
                case TARGET: return "No target";
                case FOX_ARMOR: return "No armor equipped";
                case FOX_BOSS: return "No boss active";
                case FOX_DARKS: return "No dark users tracked";
                case FOX_ENEMIES: return "No enemies tracked";
                case FOX_EVENTS: return "No upcoming events";
                case FOX_FRIENDS: return "No friends tracked";
                case FOX_NICKED: return "No nicked players tracked";
                case FOX_POTIONS: return "No active effects";
                case FOX_REGS: return "No Regularity users tracked";
                case FOX_TELEBOW: return "Ready";
                case FOX_SPRINT: return "Not sprinting";
                case FOX_VENOM: return "No venom effect";
                case PICKED: return "No picked players";
                case PIT: return "No active readouts";
                default: return "No data yet";
            }
        }

        boolean imported() {
            return ordinal() > PIT.ordinal();
        }

        String label() {
            return module == null ? "Pit Tools" : module.label;
        }
    }

    private static final int BODY_ROW_HEIGHT = 13;
    private static final int BODY_WITH_HEADER = 29;
    private static final int BODY_WITHOUT_HEADER = 7;
    private static final int TARGET_PADDING = 7;
    private static final int AVATAR_SIZE = 28;
    private static final Widget[] WIDGETS = Widget.values();

    private final Minecraft mc;
    private final RangePractice mod;
    private final Controls controls;
    private final Set<UUID> picked = new HashSet<>();
    private final Box[] liveBoxes = new Box[WIDGETS.length];
    private int liveWidth, liveHeight;
    private EntityPlayer solitudeCenter;
    private World pickWorld;
    private EntityPlayer combatTarget;
    private long lastCombatTick;
    private EntityPlayer animatedTarget;
    private float animatedHealth, trailHealth, animatedArmor;
    private long targetFrame;
    private float labeledHealth = Float.NaN;
    private String healthLabel;
    private int healthLabelWidth;
    private FontRenderer healthLabelFont;

    PracticeHud(Minecraft mc, RangePractice mod) {
        this.mc = mc;
        this.mod = mod;
        this.controls = mod.controls;
    }

    void invalidate() {
        Arrays.fill(liveBoxes, null);
        solitudeCenter = null;
    }

    boolean enabled(Widget widget) {
        return widget.enabled(controls, mod.engine.inPitWorld(), mod.combat.paused());
    }

    void draw(int width, int height, Box[] previewBoxes, Widget selected) {
        boolean edit = previewBoxes != null;
        if (!edit && (liveWidth != width || liveHeight != height)) {
            invalidate();
            liveWidth = width;
            liveHeight = height;
        }
        if (edit) Arrays.fill(previewBoxes, null);
        boolean pit = mod.engine.inPitWorld();
        boolean paused = mod.combat.paused();
        for (Widget widget : WIDGETS) {
            if (!widget.enabled(controls, pit, paused)) continue;
            HudLayout layout = controls.hudLayouts.get(widget);
            if (!layout.visible && widget != selected) continue;
            DraggableHUD imported = mod.foxtrot.widget(widget);
            if (imported != null) {
                Box box = drawImported(widget, imported, width, height, edit);
                if (edit) previewBoxes[widget.ordinal()] = box;
                continue;
            }
            Box box = box(widget, width, height, edit);
            if (edit) previewBoxes[widget.ordinal()] = box;
            if (box == null) continue;
            FontRenderer font = font(layout);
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
                    drawBackground(box, layout);
                    if (widget == Widget.TARGET && box.targetReadout != null && box.targetReadout.height > 0) {
                        drawTarget(font, box, layout);
                    } else {
                        drawInfo(font, widget, box, layout);
                    }
                }
            } finally {
                if (scaled) GlStateManager.popMatrix();
            }
        }
        if (!edit) drawFeatherWarning(width, height, mod.pit.featherWarning());
    }

    private void drawFeatherWarning(int width, int height, int alert) {
        if (alert == 0) return;
        int opacity = 38 + (int) (25 * Math.sin(System.currentTimeMillis() * Math.PI / 600));
        Gui.drawRect(0, 0, width, height, RangeUi.alpha(0xff121c, opacity));
        String message = alert > 0 ? "Funky Feather missing from hotbar" : "Put your Funky Feather away";
        FontRenderer font = controls.minecraftGuiFont ? mc.fontRendererObj : RangeUi.font(mc);
        int x = (width - font.getStringWidth(message)) / 2, y = height / 3;
        RangeUi.rounded(x - 8, y - 5, width - 2 * x + 16, font.FONT_HEIGHT + 10, 4, 0xe0731019);
        font.drawStringWithShadow(message, x, y, RangeUi.TEXT);
    }

    private FontRenderer font(HudLayout layout) {
        return layout.font.minecraft(controls.minecraftGuiFont) ? mc.fontRendererObj : RangeUi.font(mc);
    }

    private Box drawImported(Widget widget, DraggableHUD imported, int width, int height, boolean edit) {
        HudLayout layout = controls.hudLayouts.get(widget);
        FontRenderer font = font(layout);
        applyImportedColors(widget);
        imported.prepare(font, RangeUi.accentText(layout.accentColor(controls)));
        boolean hasContent = imported.height() > 0;
        if (!edit && !hasContent) return null;

        Box box = importedBox(widget, imported, font, width, height);
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(box.x, box.y, 0);
            GlStateManager.scale(box.scale, box.scale, 1);
            GlStateManager.translate(-box.x, -box.y, 0);
            drawBackground(box, layout);
            drawInfo(font, widget, box, layout);
            int bodyY = layout.hasHeader() ? BODY_WITH_HEADER : BODY_WITHOUT_HEADER;
            GlStateManager.translate(box.x + 8, box.y + bodyY, 0);
            if (hasContent) {
                imported.render();
                GlStateManager.disableBlend();
                GlStateManager.color(1, 1, 1, 1);
            } else {
                hudText(font, widget.idleText(), 0, 0, RangeUi.MUTED, layout);
            }
        } finally {
            GlStateManager.popMatrix();
        }
        return box;
    }

    private void applyImportedColors(Widget widget) {
        switch (widget) {
            case FOX_COORDS:
                CoordsHUD.axisColor = controls.foxtrotColor("coordsAxisColor", 0xffff5555);
                return;
            case FOX_COUNT:
                PlayerCounterHUD.countColor = controls.foxtrotColor("playerCounterCountColor", 0xffaaaaaa);
                return;
            case FOX_POTIONS:
                PotionHUD.durationColor = controls.foxtrotColor("potionDurationColor", 0xffaaaaaa);
                return;
            default:
        }
    }

    private Box importedBox(Widget widget, DraggableHUD imported, FontRenderer font, int width, int height) {
        HudLayout layout = controls.hudLayouts.get(widget);
        int heading = layout.showTitle ? font.getStringWidth(widget.label()) + (layout.showIcon ? 36 : 16)
            : layout.showIcon ? 28 : 0;
        int bodyWidth = imported.height() > 0 ? imported.width() : font.getStringWidth(widget.idleText());
        int contentWidth = Math.max(heading, bodyWidth + 16);
        int contentHeight = (layout.hasHeader() ? BODY_WITH_HEADER : BODY_WITHOUT_HEADER)
            + Math.max(BODY_ROW_HEIGHT, imported.height()) + 4;
        float scale = Math.min(layout.size / 100f, Math.min(width / (float) contentWidth, height / (float) contentHeight));
        int scaledWidth = (int) Math.ceil(contentWidth * scale);
        int scaledHeight = (int) Math.ceil(contentHeight * scale);
        return new Box((width - scaledWidth) * layout.x / 1000, (height - scaledHeight) * layout.y / 1000,
            scaledWidth, scaledHeight, contentWidth, contentHeight, scale,
            Collections.singletonList(widget.label()), null, false, null);
    }

    private void drawBackground(Box box, HudLayout layout) {
        int background = layout.background * controls.hudBackgroundOpacity / 100;
        if (background == 0) return;
        int accent = layout.accentColor(controls);
        float previous = RangeUi.opacity(background / 100f);
        try {
            RangeUi.hudCard(box.x, box.y, box.contentWidth, box.contentHeight, 7, accent, layout.showBorder);
        } finally {
            RangeUi.opacity(previous);
        }
    }

    private int hudFill(HudLayout layout, int tint) {
        return layout.backgroundTint(tint, controls.hudBackgroundOpacity);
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
            RangeUi.rounded(box.x + 6, box.y + 5, 16, 16, 6, hudFill(layout, RangeUi.accentFill(RangeUi.CONTAINER, layout.accentColor(controls))));
            RangeUi.icon(icon, box.x + 14, box.y + 13, RangeUi.ON_PRIMARY_CONTAINER);
        }
        if (layout.showTitle) {
            hudText(font, "§l" + box.lines.get(0), box.x + (layout.showIcon ? 27 : 8), box.y + 7, RangeUi.accentText(layout.accentColor(controls)), layout);
        }
        if (layout.hasHeader() && (box.lines.size() > 1 || widget.imported()) && layout.showBorder) {
            RangeUi.rounded(box.x + 7, box.y + 25, box.contentWidth - 14, .65f, 0,
                hudFill(layout, RangeUi.alpha(RangeUi.mix(RangeUi.OUTLINE_VARIANT, layout.accentColor(controls), .5f), 155)));
        }
        int y = box.y + (layout.hasHeader() ? BODY_WITH_HEADER : BODY_WITHOUT_HEADER);
        for (int i = 1; i < box.lines.size(); i++, y += BODY_ROW_HEIGHT) {
            hudText(font, box.lines.get(i), box.x + 8, y, RangeUi.MUTED, layout);
        }
    }

    private void drawModules(FontRenderer font, Box box, HudLayout layout) {
        int right = box.x + box.contentWidth;
        int accent = layout.accentColor(controls);
        int textAccent = RangeUi.accentText(accent);
        for (int i = 0; i < box.lines.size(); i++) {
            String label = box.lines.get(i);
            int size = font.getStringWidth(label) + modulePadding(layout);
            int y = box.y + i * 14;
            RangeUi.rounded(right - size, y, size, 13, 4, hudFill(layout, RangeUi.alpha(RangeUi.mix(RangeUi.CONTAINER, accent, .10f), 223)));
            if (layout.showBorder) {
                RangeUi.outline(right - size, y, size, 13, 4, 1, hudFill(layout, RangeUi.alpha(accent, 115)));
            }
            if (layout.showIcon) RangeUi.diamond(right - 3, y + 6.5f, 2, accent);
            int split = label.indexOf(" §7");
            if (split < 0) {
                hudText(font, label, right - size + 6, y + 1, textAccent, layout);
            } else {
                String name = label.substring(0, split);
                hudText(font, name, right - size + 6, y + 1, textAccent, layout);
                hudText(font, label.substring(split + 3), right - size + 10 + font.getStringWidth(name), y + 1, RangeUi.MUTED, layout);
            }
        }
    }

    private static int modulePadding(HudLayout layout) {
        return layout.showIcon ? 15 : 12;
    }

    private void drawTarget(FontRenderer font, Box box, HudLayout layout) {
        EntityPlayer target = box.target;
        TargetReadout readout = box.targetReadout;
        long now = System.nanoTime();
        float health = target.getHealth();
        float armor = target.getTotalArmorValue();
        if (animatedTarget != target) {
            animatedTarget = target;
            animatedHealth = trailHealth = health;
            animatedArmor = armor;
        } else {
            double elapsed = Math.max(0, (now - targetFrame) * 1e-9);
            double change = 1 - Math.exp(-elapsed * 13);
            animatedHealth += (health - animatedHealth) * change;
            animatedArmor += (armor - animatedArmor) * change;
            if (readout.healthBar >= 0) trailHealth += (health - trailHealth) * (1 - Math.exp(-elapsed * 4));
            else trailHealth = health;
        }
        targetFrame = now;
        if (layout.showIcon) {
            drawTargetAvatar(target, box.x + TARGET_PADDING, box.y + TARGET_PADDING, layout);
        }
        int start = box.x + TARGET_PADDING + (layout.showIcon ? AVATAR_SIZE + 7 : 0);
        int end = box.x + box.contentWidth - TARGET_PADDING;
        int nameEnd = end;
        if (readout.healthValue) {
            if (animatedHealth != labeledHealth || healthLabelFont != font) {
                healthLabelFont = font;
                labeledHealth = animatedHealth;
                healthLabel = String.format(Locale.ROOT, "%.1f HP", animatedHealth);
                healthLabelWidth = font.getStringWidth(healthLabel) + 8;
            }
            int hpX = layout.showTitle ? end - healthLabelWidth : start;
            int hpY = box.y + readout.heading;
            RangeUi.rounded(hpX, hpY - 1, healthLabelWidth, 13, 4, hudFill(layout, RangeUi.accentFill(RangeUi.CONTAINER, layout.accentColor(controls))));
            hudText(font, healthLabel, hpX + 4, hpY, RangeUi.ON_PRIMARY_CONTAINER, layout);
            nameEnd = hpX - 5;
        }
        if (layout.showTitle) {
            hudText(font, fit(font, "§l" + box.lines.get(0), nameEnd - start),
                start, box.y + readout.heading, readout.nameTint, layout);
        }
        if (readout.distance != null) {
            hudText(font, readout.distance, start, box.y + readout.metadata, RangeUi.MUTED, layout);
        }
        if (readout.defense != null) {
            int x = readout.distance == null ? start : end - readout.defenseWidth;
            hudText(font, readout.defense, x, box.y + readout.metadata, readout.defenseTint, layout);
        }
        int track = hudFill(layout, RangeUi.HIGHEST);
        if (readout.healthBar >= 0) {
            float maximum = Math.max(1, target.getMaxHealth());
            float healthFraction = unit(animatedHealth / maximum);
            int healthColor = RangeUi.mix(RangeUi.ERROR, layout.accentColor(controls), unit((healthFraction - .25f) * 4));
            bar(start, box.y + readout.healthBar, end - start, 5, healthFraction, unit(trailHealth / maximum), healthColor, track);
        }
        if (readout.armorBar >= 0) {
            bar(start, box.y + readout.armorBar, end - start, 2, unit(animatedArmor / 20), 0, RangeUi.TERTIARY, track);
        }
        int detailY = box.y + readout.details;
        for (int i = 1; i < box.lines.size(); i++, detailY += BODY_ROW_HEIGHT) {
            hudText(font, box.lines.get(i), box.x + TARGET_PADDING, detailY, RangeUi.MUTED, layout);
        }
    }

    private void drawTargetAvatar(EntityPlayer target, int x, int y, HudLayout layout) {
        int frame = layout.avatarFrame * layout.background * controls.hudBackgroundOpacity / 10000;
        if (frame > 0) RangeUi.rounded(x, y, AVATAR_SIZE, AVATAR_SIZE, 5, RangeUi.alpha(RangeUi.HIGH, 255 * frame / 100));
        if (target instanceof AbstractClientPlayer) {
            mc.getTextureManager().bindTexture(((AbstractClientPlayer) target).getLocationSkin());
            RangeUi.blend();
            Gui.drawScaledCustomSizeModalRect(x + 2, y + 2, 8, 8, 8, 8, AVATAR_SIZE - 4, AVATAR_SIZE - 4, 64, 64);
            Gui.drawScaledCustomSizeModalRect(x + 2, y + 2, 40, 8, 8, 8, AVATAR_SIZE - 4, AVATAR_SIZE - 4, 64, 64);
            GlStateManager.disableBlend();
        }
        if (frame > 0 && layout.showBorder) {
            RangeUi.outline(x, y, AVATAR_SIZE, AVATAR_SIZE, 5, 1, RangeUi.alpha(layout.accentColor(controls), 150 * frame / 100));
        }
    }

    private static void bar(int x, int y, int width, int height, float value, float trail, int tint, int track) {
        RangeUi.rounded(x, y, width, height, height / 2f, track);
        if (trail > value) RangeUi.rounded(x, y, width * trail, height, height / 2f, RangeUi.alpha(RangeUi.ERROR, 155));
        if (value > 0) RangeUi.rounded(x, y, width * value, height, height / 2f, tint);
    }

    private static float unit(float value) { return Math.max(0f, Math.min(value, 1f)); }

    static void text(FontRenderer font, String value, int x, int y, int tint) {
        text(font, value, x, y, tint, false);
    }

    private void hudText(FontRenderer font, String value, int x, int y, int tint, HudLayout layout) {
        text(font, mod.pit.maskHudText(value), x, y, tint, layout.background * controls.hudBackgroundOpacity <= 1500);
    }

    private static void text(FontRenderer font, String value, int x, int y, int tint, boolean shadow) {
        RangeUi.blend();
        font.drawString(value, x, y, tint, shadow);
        GlStateManager.disableBlend();
    }

    private static String fit(FontRenderer font, String value, int width) {
        return font.getStringWidth(value) <= width ? value
            : font.trimStringToWidth(value, Math.max(0, width - font.getStringWidth("…"))) + "…";
    }

    Box editBox(Widget widget, int width, int height) {
        DraggableHUD imported = mod.foxtrot.widget(widget);
        return imported == null ? box(widget, width, height, true)
            : importedBox(widget, imported, font(controls.hudLayouts.get(widget)), width, height);
    }

    private Box box(Widget widget, int width, int height, boolean edit) {
        EntityPlayer displayedTarget = null;
        boolean locked = false;
        if (widget == Widget.TARGET) {
            displayedTarget = mod.engine.lockedPlayer();
            locked = displayedTarget != null;
            if (!locked) {
                displayedTarget = recentCombatTarget();
                if (displayedTarget == null) displayedTarget = aimedPlayer();
            }
            if (edit && (displayedTarget == null || !displayedTarget.isEntityAlive())) displayedTarget = mc.thePlayer;
            if (displayedTarget != null && !displayedTarget.isEntityAlive()) displayedTarget = null;
            if (!edit && displayedTarget == null) return null;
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

        HudLayout layout = controls.hudLayouts.get(widget);
        FontRenderer font = font(layout);
        float requestedScale = layout.size / 100f;
        int availableWidth = (int) (width / requestedScale);
        int availableHeight = (int) (height / requestedScale);
        int targetWidth = layout.showIcon ? 178 : 150;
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
                if (!module.pitOnly() || mod.engine.inPitWorld()) lines.add(moduleLabel(module));
            }
            if (lines.isEmpty()) {
                if (!edit) return null;
                lines.add("No active modules");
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
                int textWidth = Math.max(10, Math.min(targetWidth, availableWidth) - 2 * TARGET_PADDING);
                if (layout.targetParts.contains(TargetPart.BOUNTY) && mod.engine.inPitWorld()) {
                    double bounty = PitDisplay.playerBounty(mc, displayedTarget);
                    if (bounty > 0) lines.add(fit(font, String.format(Locale.ROOT, "Bounty %,.0fg", bounty), textWidth));
                }
                if (layout.targetParts.contains(TargetPart.EQUIPMENT)) {
                    String equipment = PitItems.equipment(displayedTarget);
                    if (!equipment.isEmpty()) lines.add(fit(font, equipment, textWidth));
                }
                readout = new TargetReadout(mc, mod, displayedTarget, layout, font, lines.size() - 1);
            }
        } else {
            playerLines(widget, Math.max(1, availableHeight / 33), lines);
        }
        boolean modules = widget == Widget.MODULES;
        if (!modules && lines.size() == 1) {
            if (!edit && (widget == Widget.PIT || widget == Widget.PICKED || widget == Widget.PLAYERS
                || (readout != null && readout.height == 0))) return null;
            if (edit && readout != null && readout.height == 0) lines.add("No target details selected");
            else if (edit && (widget == Widget.PIT || displayedTarget == null
                && (widget == Widget.TARGET || widget == Widget.PICKED || !layout.hasHeader()))) {
                lines.add(widget.idleText());
            }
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
        } else if (readout != null && readout.height > 0) {
            boxWidth = readout.avatarOnly ? AVATAR_SIZE + 2 * TARGET_PADDING : targetWidth;
            boxHeight = readout.height;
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

    void recordCombat(EntityPlayer opponent) {
        if (!controls.active(Module.HUD_TARGET) || opponent == mc.thePlayer || !opponent.isEntityAlive()
            || opponent.isSpectator() || opponent.worldObj != mc.theWorld || mod.engine.filteredBot(opponent)) return;
        combatTarget = opponent;
        lastCombatTick = mc.theWorld.getTotalWorldTime();
        liveBoxes[Widget.TARGET.ordinal()] = null;
    }

    private EntityPlayer recentCombatTarget() {
        if (combatTarget == null) return null;
        if (mc.theWorld == null || !mc.thePlayer.isEntityAlive() || combatTarget.worldObj != mc.theWorld
            || mc.theWorld.getEntityByID(combatTarget.getEntityId()) != combatTarget || !combatTarget.isEntityAlive()
            || combatTarget.isSpectator() || mod.engine.filteredBot(combatTarget)
            || !combatTargetRecent(mc.theWorld.getTotalWorldTime(), lastCombatTick, controls.value(Option.TARGET_HUD_TIMEOUT))) {
            combatTarget = null;
        }
        return combatTarget;
    }

    static boolean combatTargetRecent(long now, long lastHit, int timeoutSeconds) {
        long elapsed = now - lastHit;
        return elapsed >= 0 && elapsed < timeoutSeconds * 20L;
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
        final boolean healthValue, avatarOnly;
        final int heading, metadata, healthBar, armorBar, details, height;

        TargetReadout(Minecraft mc, RangePractice mod, EntityPlayer target, HudLayout layout, FontRenderer font, int detailRows) {
            distance = layout.targetParts.contains(TargetPart.DISTANCE)
                ? String.format(Locale.ROOT, "%.1f m", mc.thePlayer.getDistanceToEntity(target)) : null;
            float absorption = layout.targetParts.contains(TargetPart.ABSORPTION) ? target.getAbsorptionAmount() : 0;
            if (absorption > .1f) {
                defense = String.format(Locale.ROOT, "+%.1f ABS", absorption);
                defenseTint = RangeUi.TERTIARY;
            } else {
                defense = layout.targetParts.contains(TargetPart.ARMOR_VALUE)
                    ? Math.round(target.getTotalArmorValue() * 5f) + "% ARM" : null;
                defenseTint = RangeUi.MUTED;
            }
            defenseWidth = defense == null ? 0 : font.getStringWidth(defense);
            int teamColor = layout.showTitle && mod.engine.recolorTeamVisuals() ? mod.engine.teamColor(target) : -1;
            nameTint = teamColor < 0 ? RangeUi.TEXT
                : 0xff000000 | mc.fontRendererObj.getColorCode(Character.forDigit(teamColor, 16));

            int y = TARGET_PADDING;
            healthValue = layout.targetParts.contains(TargetPart.HEALTH_VALUE);
            heading = layout.showTitle || healthValue ? y : -1;
            if (heading >= 0) y += 14;
            metadata = distance != null || defense != null ? y : -1;
            if (metadata >= 0) y += 12;
            healthBar = layout.targetParts.contains(TargetPart.HEALTH_BAR) ? y : -1;
            if (healthBar >= 0) y += 8;
            armorBar = layout.targetParts.contains(TargetPart.ARMOR_BAR) ? y : -1;
            if (armorBar >= 0) y += 4;
            avatarOnly = layout.showIcon && y == TARGET_PADDING && detailRows == 0;
            if (layout.showIcon) y = Math.max(y, TARGET_PADDING + AVATAR_SIZE);
            details = y + (detailRows > 0 && y > TARGET_PADDING ? 3 : 0);
            height = y > TARGET_PADDING || detailRows > 0 ? details + detailRows * BODY_ROW_HEIGHT + TARGET_PADDING : 0;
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
