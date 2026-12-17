package dev.range.practice;

import dev.range.practice.Controls.EspGroup;
import dev.range.practice.Controls.HudAccent;
import dev.range.practice.Controls.HudFont;
import dev.range.practice.Controls.HudLayout;
import dev.range.practice.Controls.Module;
import dev.range.practice.Controls.MenuAccent;
import dev.range.practice.Controls.MenuSize;
import dev.range.practice.Controls.Option;
import dev.range.practice.Controls.TargetPart;
import dev.range.practice.PracticeHud.Widget;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class SettingsStore {
    private static final String PIT_SERVER = "pit.server";
    private final Path root;

    SettingsStore(Path root) {
        this.root = root;
    }

    void load(Controls controls) throws IOException {
        Properties data = read(root.resolve("settings.properties"));
        controls.pitServer = data.getProperty(PIT_SERVER, "");
        controls.menuSize = choice(MenuSize.class, data.getProperty("menu.size"), MenuSize.STANDARD);
        controls.menuAccent = choice(MenuAccent.class, data.getProperty("menu.accent"), MenuAccent.BLUE);
        controls.customMenuAccent = RangeUi.parseHexColor(data.getProperty("menu.accent_custom"));
        controls.minecraftGuiFont = bool(data, "menu.minecraft_font", false);
        controls.menuDescriptions = bool(data, "menu.descriptions", false);
        controls.panelOpacity = number(data, "menu.panel_opacity", 100, 0, 100);
        controls.backdropOpacity = number(data, "menu.backdrop_opacity", 54, 0, 100);
        controls.hudBackgroundOpacity = number(data, "menu.hud_background_opacity", 100, 0, 100);
        controls.checkForUpdates = bool(data, "updates.auto_check", true);
        controls.favorites.clear();
        for (String name : data.getProperty("menu.favorites", "").split(",")) {
            Module module = choice(Module.class, name, null);
            if (module != null && module.included()) controls.favorites.add(module);
        }
        apply(data, controls);
    }

    void save(Controls controls) throws IOException {
        writeSettings(snapshot(controls), controls);
    }

    String loadStreaks(String server) throws IOException {
        return read(root.resolve("streaks.properties")).getProperty(server, "");
    }

    void saveStreaks(String server, String records) throws IOException {
        Path path = root.resolve("streaks.properties");
        Properties data = read(path);
        data.setProperty(server, records);
        write(path, data);
    }

    List<String> profiles() throws IOException {
        Path directory = root.resolve("profiles");
        if (!Files.isDirectory(directory)) {
            return Collections.emptyList();
        }
        List<String> profiles = new ArrayList<>();
        try (Stream<Path> files = Files.list(directory)) {
            files.filter(Files::isRegularFile).map(file -> file.getFileName().toString())
                .filter(name -> name.endsWith(".properties"))
                .map(name -> name.substring(0, name.length() - ".properties".length()))
                .filter(SettingsStore::validName).sorted(String.CASE_INSENSITIVE_ORDER)
                .forEach(profiles::add);
        }
        return profiles;
    }

    void saveProfile(String name, Controls controls) throws IOException {
        write(profile(name), snapshot(controls));
    }

    void loadProfile(String name, Controls controls) throws IOException {
        Path profile = profile(name);
        if (!Files.isRegularFile(profile)) {
            throw new IOException("Profile is unavailable");
        }
        Properties data = read(profile);
        writeSettings(data, controls);
        apply(data, controls);
    }

    void deleteProfile(String name) throws IOException {
        Files.delete(profile(name));
    }

    private Path profile(String name) {
        if (!validName(name)) {
            throw new IllegalArgumentException("Use 1–24 letters, numbers, spaces, hyphens or underscores");
        }
        return root.resolve("profiles").resolve(name + ".properties");
    }

    private static boolean validName(String name) {
        return name.matches("[A-Za-z0-9][A-Za-z0-9 _-]{0,23}") && name.equals(name.trim());
    }

    void reloadScripts(Controls controls) throws IOException {
        applyScripts(read(root.resolve("settings.properties")), controls);
    }

    private void writeSettings(Properties data, Controls controls) throws IOException {
        data.setProperty(PIT_SERVER, controls.pitServer);
        data.setProperty("menu.size", controls.menuSize.name());
        data.setProperty("menu.accent", controls.menuAccent.name());
        if (controls.customMenuAccent == null) data.remove("menu.accent_custom");
        else data.setProperty("menu.accent_custom", RangeUi.hexColor(controls.customMenuAccent));
        data.setProperty("menu.minecraft_font", Boolean.toString(controls.minecraftGuiFont));
        data.setProperty("menu.descriptions", Boolean.toString(controls.menuDescriptions));
        data.setProperty("menu.panel_opacity", Integer.toString(controls.panelOpacity));
        data.setProperty("menu.backdrop_opacity", Integer.toString(controls.backdropOpacity));
        data.setProperty("menu.hud_background_opacity", Integer.toString(controls.hudBackgroundOpacity));
        data.setProperty("updates.auto_check", Boolean.toString(controls.checkForUpdates));
        data.setProperty("menu.favorites", controls.favorites.stream().map(Module::name).collect(Collectors.joining(",")));
        write(root.resolve("settings.properties"), data);
    }

    private static Properties snapshot(Controls controls) {
        Properties data = new Properties();
        data.setProperty("chat", Boolean.toString(controls.chat));
        data.setProperty("click_whitelist", controls.clickWhitelist);
        data.setProperty("venom_swap.panic_key", Integer.toString(controls.venomPanicKey));
        data.setProperty("scripts.independent", "true");
        for (String key : controls.pitPreferences.stringPropertyNames()) {
            data.setProperty("pit.preference." + key, controls.pitPreferences.getProperty(key));
        }
        for (Widget widget : Widget.values()) {
            HudLayout layout = controls.hudLayouts.get(widget);
            data.setProperty(widget.key + ".x", Integer.toString(layout.x));
            data.setProperty(widget.key + ".y", Integer.toString(layout.y));
            data.setProperty(widget.key + ".size", Integer.toString(layout.size));
            data.setProperty(widget.key + ".background", Integer.toString(layout.background));
            data.setProperty(widget.key + ".visible", Boolean.toString(layout.visible));
            data.setProperty(widget.key + ".font", layout.font.name());
            data.setProperty(widget.key + ".show_border", Boolean.toString(layout.showBorder));
            data.setProperty(widget.key + ".show_icon", Boolean.toString(layout.showIcon));
            data.setProperty(widget.key + ".show_title", Boolean.toString(layout.showTitle));
            data.setProperty(widget.key + ".accent", layout.accent.name());
            if (layout.customAccent != null) data.setProperty(widget.key + ".accent_custom", RangeUi.hexColor(layout.customAccent));
        }
        HudLayout target = controls.hudLayouts.get(Widget.TARGET);
        data.setProperty("target.avatar_frame", Integer.toString(target.avatarFrame));
        for (TargetPart part : TargetPart.values()) {
            data.setProperty("target.show_" + part.name().toLowerCase(Locale.ROOT), Boolean.toString(target.targetParts.contains(part)));
        }
        for (Module module : Module.values()) {
            String name = module.name().toLowerCase(Locale.ROOT);
            data.setProperty(name + ".enabled", controls.enabled.get(module).toString());
            data.setProperty(name + ".locked", controls.locked.get(module).toString());
            if (module.manualAction()) data.setProperty(name + ".manual_key", controls.manualKeys.get(module).toString());
            data.setProperty(name + ".key", controls.keys.get(module).toString());
            if (controls.hiddenMenuEntries.contains(module)) {
                data.setProperty(name + ".show_in_menu", "false");
            }
            if (controls.hiddenHudEntries.contains(module)) {
                data.setProperty(name + ".show_in_hud", "false");
            }
        }
        for (Option option : Option.values()) {
            data.setProperty(option.name().toLowerCase(Locale.ROOT), option.displayValue(controls.value(option)));
        }
        for (EspGroup group : controls.espColors.keySet()) {
            data.setProperty(espColorKey(group), RangeUi.hexColor(controls.espColor(group)));
        }
        recordScripts(controls, data);
        return data;
    }

    private static void apply(Properties data, Controls controls) {
        controls.chat = bool(data, "chat", true);
        controls.clickWhitelist = data.getProperty("click_whitelist", "swords,axes,pickaxes");
        controls.venomPanicKey = number(data, "venom_swap.panic_key", 0, -100, 255);
        controls.pitPreferences.clear();
        for (String key : data.stringPropertyNames()) {
            if (key.startsWith("pit.preference.")) {
                controls.pitPreferences.setProperty(key.substring("pit.preference.".length()), data.getProperty(key));
            }
        }
        for (Widget widget : Widget.values()) {
            HudLayout layout = controls.hudLayouts.get(widget);
            HudLayout defaults = new HudLayout(widget);
            layout.x = number(data, widget.key + ".x", widget.defaultX, 0, 1000);
            layout.y = number(data, widget.key + ".y", widget.defaultY, 0, 1000);
            layout.size = number(data, widget.key + ".size", 100, HudLayout.MIN_SIZE, HudLayout.MAX_SIZE);
            layout.background = number(data, widget.key + ".background", defaults.background, 0, 100);
            layout.visible = bool(data, widget.key + ".visible", true);
            layout.font = choice(HudFont.class, data.getProperty(widget.key + ".font"), HudFont.DEFAULT);
            layout.showBorder = bool(data, widget.key + ".show_border", true);
            layout.showIcon = bool(data, widget.key + ".show_icon", defaults.showIcon);
            layout.showTitle = bool(data, widget.key + ".show_title", defaults.showTitle);
            layout.accent = choice(HudAccent.class, data.getProperty(widget.key + ".accent"), HudAccent.DEFAULT);
            layout.customAccent = RangeUi.parseHexColor(data.getProperty(widget.key + ".accent_custom"));
        }
        HudLayout target = controls.hudLayouts.get(Widget.TARGET);
        target.avatarFrame = number(data, "target.avatar_frame", 100, 0, 100);
        target.targetParts.clear();
        for (TargetPart part : TargetPart.values()) {
            if (bool(data, "target.show_" + part.name().toLowerCase(Locale.ROOT), true)) target.targetParts.add(part);
        }
        controls.hiddenHudEntries.clear();
        controls.hiddenMenuEntries.clear();
        for (Module module : Module.values()) {
            String name = module.name().toLowerCase(Locale.ROOT);
            controls.enabled.put(module, bool(data, name + ".enabled", module == Module.HUD_STATS));
            controls.locked.put(module, bool(data, name + ".locked", false));
            controls.manualKeys.put(module, module.manualAction() ? number(data, name + ".manual_key", 0, -100, 255) : 0);
            controls.keys.put(module, number(data, name + ".key", 0, -100, 255));
            if (module.included() && !bool(data, name + ".show_in_menu", true)) controls.hiddenMenuEntries.add(module);
            if (module.hasHudEntry() && !bool(data, name + ".show_in_hud", true)) {
                controls.hiddenHudEntries.add(module);
            }
        }
        if (!bool(data, "scripts.independent", false) && !controls.enabled.get(Module.SWAPS)) {
            controls.enabled.put(Module.SCRIPTS, false);
        }
        for (Option option : Option.values()) {
            String key = option.name().toLowerCase(Locale.ROOT);
            int value = option.decimals == 0 ? number(data, key, option.initial, option.min, option.max)
                : decimal(data.getProperty(key), option);
            controls.values.put(option, value);
        }
        if (!data.containsKey("right_cakes") && bool(data, "cake_clicker.enabled", false)) {
            boolean rightClickerEnabled = controls.enabled.get(Module.RIGHT_CLICKER);
            controls.enabled.put(Module.RIGHT_CLICKER, true);
            controls.values.put(Option.RIGHT_CAKES, rightClickerEnabled ? 1 : 2);
            if (!rightClickerEnabled) {
                controls.values.put(Option.RIGHT_HOLD, 1);
                if (controls.keys.get(Module.RIGHT_CLICKER) == 0) {
                    controls.keys.put(Module.RIGHT_CLICKER, number(data, "cake_clicker.key", 0, -100, 255));
                }
            }
        }
        controls.espColors.clear();
        for (EspGroup group : EspGroup.values()) {
            Integer color = RangeUi.parseHexColor(data.getProperty(espColorKey(group)));
            if (color != null) controls.espColors.put(group, color);
        }
        applyScripts(data, controls);
    }

    private static String espColorKey(EspGroup group) {
        return group.toggle.name().toLowerCase(Locale.ROOT) + "_color";
    }

    private static void recordScripts(Controls controls, Properties data) {
        data.setProperty("scripts.count", Integer.toString(controls.scripts.size()));
        for (int index = 0; index < controls.scripts.size(); index++) {
            ScriptRule rule = controls.scripts.get(index);
            String prefix = "script." + index + ".";
            data.setProperty(prefix + "enabled", Boolean.toString(rule.enabled));
            data.setProperty(prefix + "trigger", rule.trigger.name());
            data.setProperty(prefix + "action", rule.action.name());
            data.setProperty(prefix + "cooldown", Integer.toString(rule.cooldown));
        }
    }

    private static void applyScripts(Properties data, Controls controls) {
        controls.scripts.clear();
        int count = number(data, "scripts.count", 0, 0, ScriptRule.LIMIT);
        for (int index = 0; index < count; index++) {
            String prefix = "script." + index + ".";
            ScriptRule rule = new ScriptRule();
            rule.enabled = bool(data, prefix + "enabled", true);
            rule.trigger = choice(ScriptRule.Trigger.class, data.getProperty(prefix + "trigger"), rule.trigger);
            rule.action = choice(ScriptRule.Action.class, data.getProperty(prefix + "action"), rule.action);
            rule.cooldown = number(data, prefix + "cooldown", ScriptRule.DEFAULT_COOLDOWN, 5, 120);
            controls.scripts.add(rule);
        }
    }

    private static <T extends Enum<T>> T choice(Class<T> type, String name, T fallback) {
        try {
            return name == null ? fallback : Enum.valueOf(type, name);
        } catch (IllegalArgumentException ignored) {
            return fallback;
        }
    }

    private static boolean bool(Properties data, String key, boolean fallback) {
        String raw = data.getProperty(key);
        if ("true".equalsIgnoreCase(raw)) {
            return true;
        }
        return "false".equalsIgnoreCase(raw) ? false : fallback;
    }

    private static int number(Properties data, String key, int fallback, int min, int max) {
        try {
            int value = Integer.parseInt(data.getProperty(key));
            return Math.max(min, Math.min(max, value));
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static int decimal(String raw, Option option) {
        if (raw == null) {
            return option.initial;
        }
        try {
            BigDecimal value = new BigDecimal(raw).movePointRight(option.decimals);
            return value.max(BigDecimal.valueOf(option.min)).min(BigDecimal.valueOf(option.max))
                .setScale(0, RoundingMode.HALF_UP).intValueExact();
        } catch (NumberFormatException | ArithmeticException invalid) {
            return option.initial;
        }
    }

    private static Properties read(Path path) throws IOException {
        Properties data = new Properties();
        if (Files.isRegularFile(path)) {
            try (InputStream input = Files.newInputStream(path)) {
                data.load(input);
            } catch (IllegalArgumentException malformed) {
                throw new IOException("Invalid settings file", malformed);
            }
        }
        return data;
    }

    private static void write(Path path, Properties properties) throws IOException {
        Files.createDirectories(path.getParent());
        Path temporary = Files.createTempFile(path.getParent(), "range-", ".tmp");
        try {
            try (OutputStream output = Files.newOutputStream(temporary)) {
                properties.store(output, "Range Practice");
            }
            try {
                Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
