package dev.range.practice;

import dev.range.practice.Controls.Module;
import dev.range.practice.Controls.Option;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

import java.awt.Point;
import java.util.ArrayList;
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
        PIT(Module.HEALTH_COUNTER, "pit", 15, 310);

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

    PracticeHud(Minecraft mc, RangePractice mod) {
        this.mc = mc;
        this.mod = mod;
        this.controls = mod.controls;
    }

    void draw(int width, int height, boolean edit) {
        for (Widget widget : Widget.values()) {
            boolean gameplay = widget == Widget.STATS || widget == Widget.MODULES;
            boolean visible = widget == Widget.PIT ? mod.engine.inPitWorld() : controls.active(widget.module);
            if (!edit && (!visible || (gameplay && !mod.engine.canPlay()))) {
                continue;
            }
            Box box = box(widget, width, height);
            if (!edit && (widget == Widget.TARGET || widget == Widget.PIT) && box.lines.size() == 1) {
                continue;
            }
            if (edit || widget == Widget.STATS || widget == Widget.TARGET || widget == Widget.PIT) {
                int border = edit ? ConsoleScreen.ACCENT : ConsoleScreen.BORDER;
                Gui.drawRect(box.x, box.y, box.x + box.width, box.y + box.height, border);
                Gui.drawRect(box.x + 1, box.y + 1, box.x + box.width - 1, box.y + box.height - 1, ConsoleScreen.PANEL);
            }
            for (int i = 0; i < box.lines.size(); i++) {
                String line = box.lines.get(i);
                int x = box.x + 6;
                if (widget == Widget.MODULES) {
                    x = box.x + box.width - 6 - mc.fontRendererObj.getStringWidth(line);
                }
                int color = i == 0 || widget == Widget.MODULES ? ConsoleScreen.ACCENT : ConsoleScreen.TEXT;
                mc.fontRendererObj.drawStringWithShadow(line, x, box.y + 6 + i * 11, color);
            }
        }
    }

    Box box(Widget widget, int width, int height) {
        List<String> lines = new ArrayList<>();
        if (widget == Widget.PIT) {
            lines.add("PIT TOOLS");
            if (mod.engine.inPitWorld()) {
                mod.pit.addHud(lines);
            }
            int maxWidth = Math.min(220, Math.max(20, width - 12));
            lines.replaceAll(line -> mc.fontRendererObj.trimStringToWidth(line, maxWidth));
            if (lines.size() > Math.max(2, (height - 10) / 11)) {
                lines.subList(Math.max(2, (height - 10) / 11), lines.size()).clear();
            }
        } else if (widget == Widget.STATS) {
            lines.add(mod.engine.inPitWorld() ? "PIT STATS" : "PRACTICE STATS");
            lines.add(Minecraft.getDebugFPS() + " FPS");
            if (mc.thePlayer != null) {
                lines.add(String.format(Locale.ROOT, "%.1f hearts", mc.thePlayer.getHealth() / 2));
            }
            if (controls.active(Module.AUTO_STREAK) && controls.value(Option.STREAK_HUD) == 1) {
                lines.add("Streak " + mod.engine.streak() + "  /  Best " + mod.engine.best());
            }
            String announcement = mod.engine.pitNotice();
            if (!announcement.isEmpty()) {
                lines.add(mc.fontRendererObj.trimStringToWidth(announcement, Math.min(215, width - 12)));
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
        } else if (widget == Widget.TARGET) {
            EntityPlayer locked = mod.engine.lockedPlayer();
            EntityPlayer target = locked == null ? aimedPlayer() : locked;
            if (target == null || !target.isEntityAlive()) {
                lines.add("Target HUD");
            } else {
                lines.add(locked == null ? target.getName() : "Locked " + target.getName());
                lines.add(String.format(Locale.ROOT, "%.1f hearts  /  %d armor", target.getHealth() / 2,
                    target.getTotalArmorValue()));
                lines.add(String.format(Locale.ROOT, "%.1f blocks", mc.thePlayer.getDistanceToEntity(target)));
                String equipment = PitItems.equipment(target);
                if (!equipment.isEmpty()) {
                    lines.add(mc.fontRendererObj.trimStringToWidth(equipment, Math.min(215, width - 12)));
                }
            }
        } else {
            playerLines(widget, Math.max(1, height / 33), lines);
        }
        int maxWidth = 0;
        for (String line : lines) {
            maxWidth = Math.max(maxWidth, mc.fontRendererObj.getStringWidth(line));
        }
        int boxWidth = maxWidth + 12;
        int boxHeight = lines.size() * 11 + 10;
        Point position = controls.hudPositions.get(widget);
        return new Box(Math.max(0, width - boxWidth) * position.x / 1000,
            Math.max(0, height - boxHeight) * position.y / 1000, boxWidth, boxHeight, lines);
    }

    private String moduleLabel(Module module) {
        switch (module) {
            case AUTO_CLICKER: return module.label + " §7" + Option.CLICK_MODE.choices[controls.value(Option.CLICK_MODE)];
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
        Box box = box(widget, width, height);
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

        Box(int x, int y, int width, int height, List<String> lines) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.lines = lines;
        }

        boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }
}
