package dev.range.practice;

import dev.range.practice.Controls.Module;
import dev.range.practice.Controls.Option;
import dev.range.practice.Controls.Page;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.MathHelper;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

final class ConsoleScreen extends GuiScreen {
    static final int PANEL = 0xF5151515;
    static final int BORDER = 0xFF343434;
    static final int TEXT = 0xFFF1F1F1;
    static final int ACCENT = 0xFFE769A1;
    private static final int MUTED = 0xFFB9B9B9;
    private static final int FAINT = 0xFF9D9D9D;
    private static final int AMBER = 0xFFF2BD70;
    private static final int INK = 0xFF121212;
    private static final int CARD = 0xED1A1A1A;
    private static final int HOVER = 0xF0292929;
    private static final int SELECTED = 0xF8252525;
    private static final int W = 796;
    private static final int H = 467;
    private static final int MAIN_TOP = 47;
    private static final int BODY = 84;
    private static final int BOTTOM = 443;
    private static final int LEFT = 0;
    private static final int RIGHT = 477;
    private static final int INSPECTOR = W - RIGHT;
    private static final int CARD_WIDTH = 230;
    private static final int CARD_STEP = 237;
    private static final int ROW = 65;
    private static final int CARD_ROWS = 3;
    private static final int DETAILS_TOP = 155;
    private static final int DETAILS_BOTTOM = BOTTOM - 6;
    private static final int PART_STEP = 32;

    private static FontRenderer menuFont;

    private final RangePractice mod;
    private final Controls controls;
    private final List<Hit> hits = new ArrayList<>();
    private Page page;
    private Module selected;
    private Module expanded;
    private Module binding;
    private GuiTextField search;
    private GuiTextField profileName;
    private List<String> profiles = Collections.emptyList();
    private String pendingDelete;
    private String pendingOverwrite;
    private int cardScroll;
    private int inspectorScroll;
    private int inspectorMax;
    private int mouseX;
    private int mouseY;
    private String hint;
    private int clipTop = Integer.MIN_VALUE;
    private int clipBottom = Integer.MAX_VALUE;
    private Option dragging;
    private int sliderX;
    private int sliderWidth;
    private float scale;
    private float originX;
    private float originY;

    ConsoleScreen(RangePractice mod) {
        this(mod, Module.SWAPS);
    }

    ConsoleScreen(RangePractice mod, Module selected) {
        this.mod = mod;
        this.controls = mod.controls;
        this.selected = selected;
        this.page = selected.page;
        this.expanded = selected == Module.SWAPS ? Module.SCRIPTS : null;
    }

    @Override
    public void initGui() {
        if (menuFont == null) {
            menuFont = new MenuFont(mc);
        }
        fontRendererObj = menuFont;
        float minimumWidth = Math.min(width - 12f, width * 620f / mc.displayWidth);
        scale = Math.min(Math.max(width * 0.67f, minimumWidth) / W, height * 0.86f / H);
        originX = (width - W * scale) / 2;
        originY = (height - H * scale) * 0.48f;
        String query = search == null ? "" : search.getText();
        String name = profileName == null ? "" : profileName.getText();
        search = field(0, 609, 13, 80, 12, query, 60);
        profileName = field(1, LEFT + 9, BODY + 23, 232, 12, name, 24);
        Keyboard.enableRepeatEvents(true);
        if (page == Page.PROFILES) {
            refreshProfiles();
        }
    }

    private GuiTextField field(int id, int x, int y, int w, int h, String value, int length) {
        GuiTextField field = new GuiTextField(id, fontRendererObj, x, y, w, h);
        field.setEnableBackgroundDrawing(false);
        field.setMaxStringLength(length);
        field.setTextColor(TEXT);
        field.setText(value);
        return field;
    }

    @Override
    public void updateScreen() {
        search.updateCursorCounter();
        profileName.updateCursorCounter();
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        if (dragging != null) {
            dragging = null;
            mod.save();
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return true;
    }

    @Override
    public void drawScreen(int x, int y, float partialTicks) {
        mouseX = localX(x);
        mouseY = localY(y);
        hint = null;
        hits.clear();
        drawRect(0, 0, width, height, 0xA4000000);
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.01f);
        GlStateManager.pushMatrix();
        GlStateManager.translate(originX, originY, 0);
        GlStateManager.scale(scale, scale, 1);
        header();
        body();
        footer();
        if (binding != null) {
            bindDialog();
        }
        GlStateManager.popMatrix();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1f);
    }

    private void header() {
        rounded(0, 0, W, 37, 12, PANEL);
        title("otuka", 16, 10, 1.35f, TEXT);
        int x = 66;
        for (Page item : Page.values()) {
            boolean current = item == page && !searching();
            String count = item == Page.ACTIVE ? Integer.toString(controls.activeModules().size()) : "";
            int labelWidth = fontRendererObj.getStringWidth(item.label);
            int tabWidth = labelWidth + 13 + (count.isEmpty() ? 0 : fontRendererObj.getStringWidth(count) + 4);
            if (current || over(x, 7, tabWidth, 23)) {
                rounded(x, 7, tabWidth, 23, 11, current ? BORDER : HOVER);
            }
            text(item.label, x + 6, 13, current ? TEXT : MUTED);
            if (!count.isEmpty()) {
                text(count, x + 10 + labelWidth, 13, ACCENT);
            }
            hit(x, 7, tabWidth, 23, () -> changePage(item));
            x += tabWidth + 3;
        }
        rounded(592, 7, 105, 23, 11, search.isFocused() ? MUTED : BORDER);
        rounded(593, 8, 103, 21, 10, INK);
        rounded(599, 13, 8, 8, 4, FAINT);
        rounded(600, 14, 6, 6, 3, INK);
        box(605, 19, 3, 1, FAINT);
        hit(592, 7, 105, 23, () -> search.setFocused(true));
        textField(search);
        if (!search.isFocused() && search.getText().isEmpty()) {
            text("Search", 609, 13, FAINT);
        }
        button(703, 7, 57, 23, "Edit HUD", () -> mc.displayGuiScreen(new HudScreen(mod, this)));
        if (over(765, 7, 22, 23)) {
            rounded(765, 7, 22, 23, 11, HOVER);
        }
        center("×", 776, 13, MUTED);
        hit(765, 7, 22, 23, () -> mc.displayGuiScreen(null));
    }

    private void body() {
        if (!searching() && page == Page.PROFILES) {
            profilePage();
            return;
        }
        if (!searching() && page == Page.CLIENT) {
            clientPage();
            return;
        }
        if (!searching() && page == Page.SCRIPTS) {
            scriptsPage();
            inspect(Module.SCRIPTS, page);
            return;
        }
        List<Module> modules = modules();
        if (modules.isEmpty()) {
            text(searching() ? "No modules match your search." : "No modules enabled.", LEFT + 12, MAIN_TOP + 12, MUTED);
            return;
        }
        if (!modules.contains(selected)) {
            selected = modules.get(0);
            expanded = null;
            inspectorScroll = 0;
        }
        int max = Math.max(0, (modules.size() + 1) / 2 - CARD_ROWS);
        cardScroll = MathHelper.clamp_int(cardScroll, 0, max);
        for (int index = cardScroll * 2; index < Math.min(modules.size(), (cardScroll + CARD_ROWS) * 2); index++) {
            int position = index - cardScroll * 2;
            card(modules.get(index), LEFT + (position % 2) * CARD_STEP, MAIN_TOP + position / 2 * ROW);
        }
        if (max > 0) {
            scrollIndicator(RIGHT - 5, MAIN_TOP, MAIN_TOP + CARD_ROWS * ROW - 7, cardScroll, max);
        }
        inspect(selected, page);
    }

    private List<Module> modules() {
        String query = search.getText().trim().toLowerCase(Locale.ROOT);
        List<Module> modules = new ArrayList<>();
        if (query.isEmpty() && page == Page.COMBAT) {
            Collections.addAll(modules, Module.AUTO_USE, Module.SWAPS, Module.REFILLER, Module.KEEP_SPRINT,
                Module.AUTO_STREAK, Module.AIM_ASSIST);
        }
        for (Module module : Module.values()) {
            if (!query.isEmpty()) {
                String match = module.label + " " + module.description + " " + module.page.label;
                if (match.toLowerCase(Locale.ROOT).contains(query)) {
                    modules.add(module);
                }
            } else if (page == Page.ACTIVE ? controls.active(module)
                : module.page == page && (module.parent == null || page == Page.PLAYER) && !modules.contains(module)) {
                modules.add(module);
            }
        }
        return modules;
    }

    private boolean searching() {
        return !search.getText().trim().isEmpty();
    }

    private void card(Module module, int x, int y) {
        boolean hover = over(x, y, CARD_WIDTH, 58);
        if (selected == module) {
            rounded(x, y, CARD_WIDTH, 58, 10, 0xFF565656);
            rounded(x + 1, y + 1, CARD_WIDTH - 2, 56, 9, SELECTED);
        } else {
            rounded(x, y, CARD_WIDTH, 58, 10, hover ? HOVER : CARD);
        }
        int labelX = x + 13;
        text("§l" + module.label, labelX, y + 10, TEXT);
        if (!module.parts.isEmpty()) {
            String count = controls.enabledParts(module) + "/" + module.parts.size();
            int badgeX = labelX + fontRendererObj.getStringWidth("§l" + module.label) + 7;
            int badgeWidth = fontRendererObj.getStringWidth(count) + 9;
            rounded(badgeX, y + 8, badgeWidth, 15, 4, BORDER);
            center(count, badgeX + badgeWidth / 2, y + 10, MUTED);
        }
        List<String> lines = fontRendererObj.listFormattedStringToWidth(module.description, CARD_WIDTH - 26);
        for (int line = 0; line < Math.min(lines.size(), 2); line++) {
            String copy = lines.get(line);
            if (line == 1 && lines.size() > 2) {
                copy = fontRendererObj.trimStringToWidth(copy, CARD_WIDTH - 37) + "...";
            }
            text(copy, labelX, y + 29 + line * 11, MUTED);
        }
        hit(x, y, CARD_WIDTH, 58, () -> choose(module));
        toggle(x + CARD_WIDTH - 37, y + 11, module);
    }

    private void inspect(Module module, Page origin) {
        int x = RIGHT + 16;
        int right = W - 16;
        rounded(RIGHT, MAIN_TOP, INSPECTOR, BOTTOM - MAIN_TOP, 12, PANEL);
        title("§l" + module.label, x, 62, 1.5f, TEXT);
        lock(right - 61, 60, module);
        toggle(right - 34, 62, 34, 18, module);
        paragraph(module.description, x, 86, right - x, MUTED);
        if (module.parts.isEmpty()) {
            button(x, 117, 85, 19, keyLabel(module), () -> beginBind(module));
            if (module.parent != null && !controls.active(module.parent)) {
                button(right - 90, 117, 90, 19, "Enable group", () -> mod.toggle(module.parent, false));
            }
        } else {
            button(right - 111, 62, 48, 18, keyLabel(module), () -> beginBind(module));
            text("Each part has a key and lock", x, 123, FAINT);
            noticeChoice(right - 103, 117, 44, "Chat", controls.chat, () -> setChat(true));
            noticeChoice(right - 54, 117, 54, "Hidden", !controls.chat, () -> setChat(false));
        }
        box(x, 145, right - x, 1, BORDER);
        int top = DETAILS_TOP;
        int bottom = DETAILS_BOTTOM;
        int content = detailsHeight(module, origin);
        inspectorMax = Math.max(0, content - (bottom - top));
        inspectorScroll = MathHelper.clamp_int(inspectorScroll, 0, inspectorMax);
        beginClip(top, bottom);
        int y = top - inspectorScroll;
        if (module.parts.isEmpty()) {
            options(module, x, y, origin);
        } else {
            for (Module part : module.parts) {
                child(part, RIGHT + 9, y, W - 9);
                y += PART_STEP;
                if (expanded == part) {
                    int optionHeight = optionHeight(part, origin);
                    if (optionHeight > 4) {
                        box(x + 3, y, 1, optionHeight - 4, BORDER);
                    }
                    y = options(part, x + 11, y, origin);
                }
            }
        }
        endClip();
        if (inspectorMax > 0) {
            scrollIndicator(W - 5, top, bottom, inspectorScroll, inspectorMax);
        }
    }

    private int detailsHeight(Module module, Page origin) {
        if (module.parts.isEmpty()) {
            return optionHeight(module, origin);
        }
        return module.parts.size() * PART_STEP + (expanded == null ? 0 : optionHeight(expanded, origin));
    }

    private int optionHeight(Module module, Page origin) {
        return module.options.size() * 25 + (module == Module.SCRIPTS ? (origin == Page.SCRIPTS && !searching() ? 20 : 46) : 0);
    }

    private void child(Module part, int x, int y, int right) {
        rounded(x, y, right - x, 27, 5, over(x, y, right - x, 27) ? HOVER : CARD);
        chevron(x + 11, y + 13, expanded == part);
        text(part.label, x + 21, y + 9, TEXT);
        hit(x, y, right - x, 27, () -> {
            expanded = expanded == part ? null : part;
            if (expanded != null) {
                inspectorScroll = Math.max(inspectorScroll, y + PART_STEP + optionHeight(part, page) - DETAILS_BOTTOM + inspectorScroll);
            }
        });
        button(right - 108, y + 5, 41, 17, keyLabel(part), () -> beginBind(part));
        lock(right - 66, y + 3, part);
        toggle(right - 33, y + 7, part);
    }

    private int options(Module module, int x, int y, Page origin) {
        int right = W - 16;
        boolean locked = controls.locked.get(module);
        for (Option option : module.options) {
            if (option == Option.SCRIPT_MODE) {
                rounded(x + 1, y + 8, 4, 4, 2, ACCENT);
            }
            text(option.label, x + 10, y + 6, locked ? FAINT : MUTED);
            if (option.choices.length == 0) {
                slider(option, right - 149, y + 1, 98, locked);
            } else if (option == Option.DEBUG_LOG) {
                boolean enabled = controls.value(option) == 1;
                switchTrack(right - 26, y + 4, 26, 14, enabled, locked, ACCENT);
                hit(right - 28, y + 2, 30, 18, locked ? null : () -> changeOption(option, enabled ? 0 : 1));
            } else {
                int lastX = right;
                int value = controls.value(option);
                for (int i = option.choices.length - 1; i >= 0; i--) {
                    int choice = i;
                    String caption = option.choices[i];
                    int w = fontRendererObj.getStringWidth(caption) + 14;
                    choice(lastX - w, y, w, caption, value == i,
                        locked ? null : () -> changeOption(option, choice));
                    lastX -= w + 1;
                }
            }
            y += 25;
        }
        if (module == Module.SCRIPTS) {
            if (origin != Page.SCRIPTS || searching()) {
                button(x, y, right - x, 21, "Manage Scripts", () -> changePage(Page.SCRIPTS));
                y += 26;
            }
            button(x, y, right - x, 20, "Reload Scripts", this::reloadScripts);
            y += 20;
        }
        return y;
    }

    private void slider(Option option, int x, int y, int w, boolean locked) {
        int value = controls.value(option);
        int delta = Math.round(w * (value - option.min) / (float) (option.max - option.min));
        rounded(x, y + 8, w, 3, 1, BORDER);
        rounded(x, y + 8, delta, 3, 1, locked ? FAINT : ACCENT);
        rounded(x + delta - 5, y + 5, 10, 10, 5, TEXT);
        rounded(x + delta - 3, y + 7, 6, 6, 3, locked ? FAINT : ACCENT);
        rounded(x + w + 9, y + 1, 42, 17, 5, CARD);
        right(Integer.toString(value), x + w + 45, y + 5, TEXT);
        if (!locked) {
            hit(x - 4, y, w + 8, 21, () -> {
                dragging = option;
                sliderX = x;
                sliderWidth = w;
                dragSlider(mouseX);
            });
        }
    }

    private void dragSlider(int x) {
        float position = Math.max(0f, Math.min(1f, (x - sliderX) / (float) sliderWidth));
        controls.values.put(dragging, dragging.min + Math.round(position * (dragging.max - dragging.min)));
    }

    private void changeOption(Option option, int value) {
        controls.values.put(option, value);
        mod.save();
    }

    private void clientPage() {
        title("Client", LEFT, MAIN_TOP + 8, 1.55f, TEXT);
        rounded(LEFT, BODY, RIGHT - 10, 110, 10, CARD);
        text("Notifications", LEFT + 12, BODY + 16, TEXT);
        noticeChoice(LEFT + 12, BODY + 34, 56, "Chat", controls.chat, () -> setChat(true));
        noticeChoice(LEFT + 71, BODY + 34, 56, "Hidden", !controls.chat, () -> setChat(false));
        text("Open menu key: " + keyName(mod.menuKey()), LEFT + 12, BODY + 72, MUTED);
        text("Change this key in Minecraft Controls under Range Practice.", LEFT + 12, BODY + 91, MUTED);

        int y = BODY + 118;
        String server = mod.engine.currentPitServer();
        boolean enabled = mod.engine.inPitWorld();
        rounded(LEFT, y, RIGHT - 10, 56, 10, CARD);
        text("Pit Multiplayer", LEFT + 12, y + 13, TEXT);
        String state = server.isEmpty() ? "Join a multiplayer server to enable Pit modules."
            : (enabled ? "On for " : "Off for ") + server;
        text(fontRendererObj.trimStringToWidth(state, RIGHT - 34), LEFT + 12, y + 32, MUTED);
        switchTrack(RIGHT - 49, y + 11, 26, 14, enabled, false, ACCENT);
        if (!server.isEmpty()) {
            hit(LEFT, y, RIGHT - 10, 56, mod::togglePitServer);
        }
    }

    private void setChat(boolean enabled) {
        controls.chat = enabled;
        mod.save();
    }

    private void scriptsPage() {
        title("Scripts", LEFT, MAIN_TOP + 8, 1.55f, TEXT);
        boolean advanced = controls.value(Option.SCRIPT_MODE) == 1;
        boolean locked = controls.locked.get(Module.SCRIPTS);
        if (!advanced) {
            paragraph("Simple mode selects the Middle Hotbar slot when you acquire a new target. Advanced mode runs the rules below.",
                LEFT, BODY + 3, 389, MUTED);
        } else {
            text("Choose a trigger and action for each practice rule.", LEFT, BODY + 3, MUTED);
        }
        button(LEFT, BODY + 26, 78, 20, "+ Add rule", locked || controls.scripts.size() >= ScriptRule.LIMIT ? null : () -> {
            controls.scripts.add(new ScriptRule());
            cardScroll = Math.max(0, controls.scripts.size() - 6);
            saveScripts();
        });
        if (locked) {
            text("Scripts are locked", LEFT + 89, BODY + 33, AMBER);
        }
        if (controls.scripts.isEmpty()) {
            text("No saved rules.", LEFT, BODY + 62, FAINT);
        }
        int max = Math.max(0, controls.scripts.size() - 6);
        cardScroll = MathHelper.clamp_int(cardScroll, 0, max);
        for (int i = cardScroll; i < Math.min(controls.scripts.size(), cardScroll + 6); i++) {
            scriptRow(controls.scripts.get(i), BODY + 53 + (i - cardScroll) * 37, locked);
        }
        if (max > 0) {
            scrollIndicator(LEFT + 391, BODY + 53, BOTTOM - 16, cardScroll, max);
        }
    }

    private void scriptRow(ScriptRule rule, int y, boolean locked) {
        rounded(LEFT, y, 389, 32, 6, CARD);
        button(LEFT + 5, y + 6, 36, 20, rule.enabled ? "On" : "Off", locked ? null : () -> {
            rule.enabled = !rule.enabled;
            saveScripts();
        });
        button(LEFT + 45, y + 6, 87, 20, rule.trigger.label, locked ? null : () -> {
            ScriptRule.Trigger[] triggers = ScriptRule.Trigger.values();
            rule.trigger = triggers[(rule.trigger.ordinal() + 1) % triggers.length];
            saveScripts();
        });
        button(LEFT + 136, y + 6, 122, 20, rule.action.label, locked ? null : () -> {
            ScriptRule.Action[] actions = ScriptRule.Action.values();
            rule.action = actions[(rule.action.ordinal() + 1) % actions.length];
            saveScripts();
        });
        button(LEFT + 262, y + 6, 76, 20, rule.cooldown + " ticks", locked ? null : () -> {
            rule.cooldown = rule.cooldown > 115 ? 5 : rule.cooldown + 5;
            saveScripts();
        });
        button(LEFT + 342, y + 6, 41, 20, "Remove", locked ? null : () -> {
            controls.scripts.remove(rule);
            saveScripts();
        });
    }

    private void profilePage() {
        title("Profiles", LEFT, MAIN_TOP + 8, 1.55f, TEXT);
        text("Save or restore your modules, key bindings, HUD and scripts.", LEFT, BODY + 1, MUTED);
        rounded(LEFT, BODY + 16, 246, 25, 6, profileName.isFocused() ? BORDER : CARD);
        textField(profileName);
        if (!profileName.isFocused() && profileName.getText().isEmpty()) {
            text("Profile name", LEFT + 9, BODY + 23, FAINT);
        }
        hit(LEFT, BODY + 16, 246, 25, () -> profileName.setFocused(true));
        button(LEFT + 256, BODY + 16, 94, 25,
            profileName.getText().equals(pendingOverwrite) ? "Overwrite" : "Save profile", this::saveProfile);
        if (profiles.isEmpty()) {
            text("No saved profiles.", LEFT, BODY + 60, FAINT);
        }
        int max = Math.max(0, profiles.size() - 8);
        cardScroll = MathHelper.clamp_int(cardScroll, 0, max);
        for (int i = cardScroll; i < Math.min(profiles.size(), cardScroll + 8); i++) {
            String name = profiles.get(i);
            int y = BODY + 51 + (i - cardScroll) * 30;
            rounded(LEFT, y, W, 26, 5, CARD);
            text(name, LEFT + 10, y + 9, TEXT);
            button(W - 127, y + 3, 43, 20, "Load", () -> loadProfile(name));
            button(W - 79, y + 3, 68, 20, name.equals(pendingDelete) ? "Confirm" : "Delete", () -> deleteProfile(name));
        }
        if (max > 0) {
            scrollIndicator(W - 5, BODY + 51, BOTTOM - 12, cardScroll, max);
        }
    }

    private void refreshProfiles() {
        try {
            profiles = mod.store.profiles();
        } catch (IOException error) {
            mod.warn("Couldn't list profiles", error);
        }
    }

    private void saveProfile() {
        String name = profileName.getText().trim();
        String existing = profiles.stream().filter(name::equalsIgnoreCase).findFirst().orElse(null);
        if (existing != null && !existing.equals(pendingOverwrite)) {
            pendingOverwrite = existing;
            profileName.setText(existing);
            mod.notice("Click Overwrite to replace " + existing);
            return;
        }
        try {
            mod.store.saveProfile(name, controls);
            refreshProfiles();
            pendingOverwrite = null;
            mod.notice("Saved profile " + name);
        } catch (IllegalArgumentException error) {
            mod.notice(error.getMessage());
        } catch (IOException error) {
            mod.warn("Couldn't save profile", error);
        }
    }

    private void loadProfile(String name) {
        try {
            mod.store.loadProfile(name, controls);
            pendingDelete = pendingOverwrite = null;
            mod.notice("Loaded profile " + name);
        } catch (IOException error) {
            mod.warn("Couldn't load profile", error);
        }
    }

    private void deleteProfile(String name) {
        if (!name.equals(pendingDelete)) {
            pendingDelete = name;
            mod.notice("Click Confirm to delete " + name);
            return;
        }
        try {
            mod.store.deleteProfile(name);
            pendingDelete = null;
            refreshProfiles();
            mod.notice("Deleted profile " + name);
        } catch (IOException error) {
            mod.warn("Couldn't delete profile", error);
        }
    }

    private void saveScripts() {
        try {
            mod.store.save(controls);
            mod.notice("Saved scripts");
        } catch (IOException error) {
            mod.warn("Couldn't save scripts", error);
        }
    }

    private void reloadScripts() {
        try {
            mod.store.reloadScripts(controls);
            mod.notice("Reloaded " + controls.scripts.size() + " saved rules");
        } catch (IOException error) {
            mod.warn("Couldn't reload scripts", error);
        }
    }

    private void footer() {
        String shortcuts = "Ctrl+F search   Tab category   Arrows select   Enter toggle   Esc close";
        float factor = 0.83f;
        int shortcutX = W - 5 - Math.round(fontRendererObj.getStringWidth(shortcuts) * factor);
        int x = 5;
        int y = BOTTOM + 9;
        boolean inactive = !mod.engine.currentPitServer().isEmpty() && !mod.engine.inPitWorld();
        if (inactive) {
            String action = "Pit Multiplayer off  /  Enable in Client";
            int width = fontRendererObj.getStringWidth(action);
            text(action, x, y, AMBER);
            hit(0, y - 4, width + 10, 17, () -> changePage(Page.CLIENT));
            x += width + 12;
        }
        String status = System.currentTimeMillis() < mod.statusUntil ? mod.status : hint;
        if (status != null) {
            text(fontRendererObj.trimStringToWidth(status, Math.min(330, shortcutX - x - 10)), x, y, ACCENT);
        } else if (!inactive) {
            text("v" + RangePractice.VERSION, x, y, MUTED);
        }
        title(shortcuts, shortcutX, y, factor, MUTED);
    }

    private void choose(Module module) {
        if (selected != module) {
            selected = module;
            expanded = null;
            inspectorScroll = 0;
        }
    }

    private void changePage(Page target) {
        page = target;
        cardScroll = inspectorScroll = 0;
        expanded = target == Page.COMBAT && selected == Module.SWAPS ? Module.SCRIPTS : null;
        search.setText("");
        search.setFocused(false);
        profileName.setFocused(false);
        pendingDelete = pendingOverwrite = null;
        if (page == Page.PROFILES) {
            refreshProfiles();
        }
    }

    private void beginBind(Module module) {
        if (!controls.locked.get(module)) {
            binding = module;
            search.setFocused(false);
        }
    }

    private void bindDialog() {
        int x = (W - 324) / 2;
        box(0, 0, W, H, 0xA5000000);
        rounded(x, 154, 324, 132, 10, BORDER);
        rounded(x + 1, 155, 322, 130, 9, INK);
        title("Bind " + binding.label, x + 17, 172, 1.5f, TEXT);
        text("Press a key or mouse button.", x + 17, 207, MUTED);
        text("Delete clears  |  Esc cancels", x + 17, 229, MUTED);
        hits.clear();
        button(x + 232, 246, 74, 24, "Cancel", () -> binding = null);
    }

    private String keyLabel(Module module) {
        return keyName(controls.keys.get(module));
    }

    private static String keyName(int key) {
        String name = key == 0 ? null : key < 0 ? "Mouse " + (key + 101) : Keyboard.getKeyName(key);
        return name == null ? "none" : name;
    }

    private void bind(int key) {
        if (key == Keyboard.KEY_ESCAPE) {
            binding = null;
            return;
        }
        if (key == 0 || mod.isMenuKey(key)) {
            mod.notice("Choose a key other than the menu key");
            return;
        }
        if (key == Keyboard.KEY_DELETE || key == Keyboard.KEY_BACK) {
            key = 0;
        }
        for (Module module : Module.values()) {
            if (key != 0 && module != binding && controls.keys.get(module) == key) {
                mod.notice(keyName(key) + " is assigned to " + module.label);
                return;
            }
        }
        controls.keys.put(binding, key);
        mod.notice(binding.label + "  |  " + keyName(key));
        binding = null;
        mod.save();
    }

    private void lock(int x, int y, Module module) {
        boolean locked = controls.locked.get(module);
        boolean hover = over(x, y, 25, 20);
        int tint = locked ? AMBER : FAINT;
        if (hover) {
            rounded(x, y, 25, 20, 6, HOVER);
        }
        rounded(x + 9, y + 8, 7, 7, 1, tint);
        box(x + 12, y + 11, 1, 2, INK);
        int shackle = x + 10;
        box(shackle + 1, y + 5, 3, 1, tint);
        box(shackle, y + 6, 1, 3, tint);
        box(shackle + 4, y + 6, 1, locked ? 3 : 2, tint);
        hit(x, y, 25, 20, () -> {
            boolean wasLocked = controls.locked.get(module);
            controls.locked.put(module, !wasLocked);
            mod.notice(module.label + (wasLocked ? " unlocked" : " locked"));
            mod.save();
        });
        if (hover) {
            hint = locked ? "Unlock " + module.label : "Lock " + module.label;
        }
    }

    private void toggle(int x, int y, Module module) {
        toggle(x, y, 26, 14, module);
    }

    private void toggle(int x, int y, int w, int h, Module module) {
        switchTrack(x, y, w, h, controls.enabled.get(module), controls.locked.get(module),
            controls.active(module) ? ACCENT : AMBER);
        hit(x - 2, y - 2, w + 4, h + 4, () -> mod.toggle(module, false));
    }

    private void switchTrack(int x, int y, int w, int h, boolean enabled, boolean locked, int on) {
        int knob = h - 4;
        rounded(x, y, w, h, h / 2, enabled ? on : BORDER);
        rounded(x + (enabled ? w - knob - 2 : 2), y + 2, knob, knob, knob / 2, locked ? AMBER : enabled ? INK : FAINT);
    }

    private void button(int x, int y, int w, int h, String caption, Runnable action) {
        int color = action != null && over(x, y, w, h) ? BORDER : HOVER;
        rounded(x, y, w, h, h == 23 ? 11 : 5, color);
        center(fontRendererObj.trimStringToWidth(caption, w - 4), x + w / 2, y + (h - 10) / 2, action == null ? FAINT : TEXT);
        hit(x, y, w, h, action);
    }

    private void choice(int x, int y, int w, String caption, boolean active, Runnable action) {
        if (active) {
            rounded(x, y, w, 20, 4, ACCENT);
            center(caption, x + w / 2, y + 5, INK);
            hit(x, y, w, 20, action);
        } else {
            button(x, y, w, 20, caption, action);
        }
    }

    private void noticeChoice(int x, int y, int w, String caption, boolean active, Runnable action) {
        rounded(x, y, w, 19, 9, active || over(x, y, w, 19) ? BORDER : CARD);
        rounded(x + 7, y + 7, 5, 5, 2, active ? 0xFF8BDFAD : FAINT);
        if (!active) {
            rounded(x + 8, y + 8, 3, 3, 1, CARD);
        }
        text(caption, x + 17, y + 4, active ? TEXT : MUTED);
        hit(x, y, w, 19, action);
    }

    private void scrollIndicator(int x, int top, int bottom, int value, int max) {
        int range = bottom - top;
        box(x, top, 2, range, BORDER);
        int size = Math.max(12, range / 4);
        box(x, top + (range - size) * value / max, 2, size, FAINT);
    }

    private void chevron(int x, int y, boolean expanded) {
        GlStateManager.disableTexture2D();
        GlStateManager.color(.6f, .6f, .6f, 1f);
        GL11.glBegin(GL11.GL_LINE_STRIP);
        GL11.glVertex2f(x - 3, y - 2);
        GL11.glVertex2f(x, y + 1);
        GL11.glVertex2f(expanded ? x + 3 : x - 3, expanded ? y - 2 : y + 4);
        GL11.glEnd();
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.enableTexture2D();
    }

    private void beginClip(int top, int bottom) {
        clipTop = top;
        clipBottom = bottom;
        float pixelScale = mc.displayHeight / (float) height;
        int low = Math.round(mc.displayHeight - (originY + bottom * scale) * pixelScale);
        int high = Math.round(mc.displayHeight - (originY + top * scale) * pixelScale);
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(0, low, mc.displayWidth, high - low);
    }

    private void endClip() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        clipTop = Integer.MIN_VALUE;
        clipBottom = Integer.MAX_VALUE;
    }

    private void box(int x, int y, int w, int h, int color) {
        drawRect(x, y, x + w, y + h, color);
    }

    private void rounded(int x, int y, int w, int h, int radius, int color) {
        if (w <= 0 || h <= 0) {
            return;
        }
        int r = Math.min(radius, Math.min(w, h) / 2);
        if (r == 0) {
            box(x, y, w, h, color);
            return;
        }
        blend();
        GlStateManager.disableTexture2D();
        GlStateManager.color((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f,
            (color & 255) / 255f, (color >>> 24) / 255f);
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glVertex2f(x + w / 2f, y + h / 2f);
        for (int corner = 0; corner < 4; corner++) {
            int cx = corner < 2 ? x + r : x + w - r;
            int cy = corner == 1 || corner == 2 ? y + h - r : y + r;
            for (int step = 0; step <= 6; step++) {
                double angle = (18 - corner * 6 - step) * (Math.PI / 12);
                GL11.glVertex2d(cx + r * Math.cos(angle), cy + r * Math.sin(angle));
            }
        }
        GL11.glVertex2f(x + r, y);
        GL11.glEnd();
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
    }

    private void blend() {
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
    }

    private void text(String value, int x, int y, int color) {
        blend();
        fontRendererObj.drawString(value, x, y, color);
        GlStateManager.disableBlend();
    }

    private void paragraph(String value, int x, int y, int w, int color) {
        blend();
        fontRendererObj.drawSplitString(value, x, y, w, color);
        GlStateManager.disableBlend();
    }

    private void textField(GuiTextField field) {
        blend();
        field.drawTextBox();
        GlStateManager.disableBlend();
    }

    private void title(String value, int x, int y, float factor, int color) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0);
        GlStateManager.scale(factor, factor, 1);
        text(value, 0, 0, color);
        GlStateManager.popMatrix();
    }

    private void right(String value, int x, int y, int color) {
        text(value, x - fontRendererObj.getStringWidth(value), y, color);
    }

    private void center(String value, int x, int y, int color) {
        text(value, x - fontRendererObj.getStringWidth(value) / 2, y, color);
    }

    private boolean over(int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= Math.max(y, clipTop) && mouseY < Math.min(y + h, clipBottom);
    }

    private void hit(int x, int y, int w, int h, Runnable action) {
        int top = Math.max(y, clipTop);
        int bottom = Math.min(y + h, clipBottom);
        if (action != null && bottom > top) {
            hits.add(new Hit(x, top, x + w, bottom, action));
        }
    }

    private int localX(int x) {
        return (int) Math.floor((x - originX) / scale);
    }

    private int localY(int y) {
        return (int) Math.floor((y - originY) / scale);
    }

    @Override
    protected void mouseClicked(int screenX, int screenY, int button) throws IOException {
        mouseX = localX(screenX);
        mouseY = localY(screenY);
        if (binding != null && button >= 0 && button < 16) {
            if (button == 0 && over((W - 324) / 2 + 232, 246, 74, 24)) {
                binding = null;
                return;
            }
            bind(button - 100);
            return;
        }
        if (button != 0) {
            return;
        }
        if (binding == null) {
            search.mouseClicked(mouseX, mouseY, button);
            if (page == Page.PROFILES && !searching()) {
                profileName.mouseClicked(mouseX, mouseY, button);
            }
        }
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (mouseX >= hit.left && mouseX < hit.right && mouseY >= hit.top && mouseY < hit.bottom) {
                hit.action.run();
                return;
            }
        }
    }

    @Override
    protected void mouseClickMove(int x, int y, int button, long elapsed) {
        if (dragging != null) {
            dragSlider(localX(x));
        }
    }

    @Override
    protected void mouseReleased(int x, int y, int state) {
        if (dragging != null) {
            dragging = null;
            mod.save();
        }
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0 || binding != null || mouseY < MAIN_TOP || mouseY >= BOTTOM) {
            return;
        }
        int direction = wheel < 0 ? 1 : -1;
        if ((searching() || page != Page.PROFILES) && mouseX >= RIGHT && mouseX < RIGHT + INSPECTOR) {
            inspectorScroll = MathHelper.clamp_int(inspectorScroll + direction * 25, 0, inspectorMax);
        } else if (mouseX >= LEFT && mouseX < W) {
            cardScroll = Math.max(0, cardScroll + direction);
        }
    }

    @Override
    protected void keyTyped(char character, int key) throws IOException {
        if (binding != null) {
            bind(key);
            return;
        }
        if (key == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(null);
            return;
        }
        if (key == Keyboard.KEY_F && isCtrlKeyDown()) {
            profileName.setFocused(false);
            search.setFocused(true);
            return;
        }
        if (key == Keyboard.KEY_TAB) {
            Page[] pages = Page.values();
            int direction = isShiftKeyDown() ? -1 : 1;
            changePage(pages[(page.ordinal() + direction + pages.length) % pages.length]);
            return;
        }
        if (search.isFocused()) {
            if (key == Keyboard.KEY_RETURN) {
                search.setFocused(false);
            } else if (search.textboxKeyTyped(character, key)) {
                cardScroll = inspectorScroll = 0;
            }
            return;
        }
        if (profileName.isFocused() && page == Page.PROFILES && !searching()) {
            if (key == Keyboard.KEY_RETURN) {
                saveProfile();
            } else if (profileName.textboxKeyTyped(character, key)) {
                pendingOverwrite = null;
            }
            return;
        }
        if (mod.isMenuKey(key)) {
            mc.displayGuiScreen(null);
            return;
        }
        if (page == Page.SCRIPTS && !searching()) {
            if (key == Keyboard.KEY_RETURN) {
                mod.toggle(Module.SCRIPTS, false);
            }
            return;
        }
        List<Module> modules = modules();
        if (modules.isEmpty()) {
            return;
        }
        int index = Math.max(0, modules.indexOf(selected));
        switch (key) {
            case Keyboard.KEY_UP: index -= 2; break;
            case Keyboard.KEY_DOWN: index += 2; break;
            case Keyboard.KEY_LEFT: index--; break;
            case Keyboard.KEY_RIGHT: index++; break;
            case Keyboard.KEY_RETURN:
                mod.toggle(modules.get(index), false);
                return;
            default: return;
        }
        index = MathHelper.clamp_int(index, 0, modules.size() - 1);
        choose(modules.get(index));
        cardScroll = Math.min(index / 2, Math.max(cardScroll, index / 2 - CARD_ROWS + 1));
    }

    private static final class Hit {
        final int left;
        final int top;
        final int right;
        final int bottom;
        final Runnable action;

        Hit(int left, int top, int right, int bottom, Runnable action) {
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
            this.action = action;
        }
    }
}
