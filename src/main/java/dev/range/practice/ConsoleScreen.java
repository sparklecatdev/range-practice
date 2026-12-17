package dev.range.practice;

import dev.range.practice.Controls.EspGroup;
import dev.range.practice.Controls.MenuAccent;
import dev.range.practice.Controls.MenuSize;
import dev.range.practice.Controls.Module;
import dev.range.practice.Controls.Option;
import dev.range.practice.Controls.Page;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.MathHelper;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;

final class ConsoleScreen extends GuiScreen {
    private static final int BORDER = RangeUi.OUTLINE_VARIANT;
    private static final int TEXT = RangeUi.TEXT;
    private static final int MUTED = RangeUi.MUTED;
    private static final int FAINT = RangeUi.OUTLINE;
    private static final int AMBER = RangeUi.WARNING;
    private static final int INK = RangeUi.LOW;
    private static final int SIDEBAR = RangeUi.SURFACE;
    private static final int CARD = RangeUi.CONTAINER;
    private static final int HOVER = RangeUi.HIGH;
    private static final int PRESSED = RangeUi.HIGHEST;
    private static final int W = 700;
    private static final int H = 408;
    private static final int SIDEBAR_WIDTH = 148;
    private static final int LEFT = SIDEBAR_WIDTH + 15;
    private static final int RIGHT = W - 16;
    private static final int HEADER_BOTTOM = 46;
    private static final int BODY = 96;
    private static final int BOTTOM = H - 33;
    private static final int SETTING_ROW = 55;
    private static final int SEARCH_X = 171;
    private static final int SEARCH_WIDTH = 288;
    private static final int SEARCH_Y = 11;
    private static final int POWER_COLUMN = RIGHT - 104;
    private static final int BIND_X = (W - 324) / 2;
    private static final int BIND_Y = (H - 132) / 2;
    private static final String NAV_ICONS = "\uE5CA\uE87D\uE871\uE566\uE1B8\uE7FD\uE55C\uE8F4\uE86F\uE2C7\uE8B8";
    private static final Page[] NAVIGATION = {
        Page.ACTIVE, Page.FAVORITES, Page.ALL, Page.COMBAT, Page.MOVEMENT, Page.PLAYER,
        Page.WORLD, Page.RENDER, Page.SCRIPTS, Page.PROFILES, Page.CLIENT
    };

    private final RangePractice mod;
    private final Controls controls;
    private final List<Hit> hits = new ArrayList<>();
    private final UiMotion visibility = new UiMotion(0);
    private final EnumMap<Module, UiMotion> switches = new EnumMap<>(Module.class);
    private final EnumMap<Option, UiMotion> sliders = new EnumMap<>(Option.class);
    private Page page;
    private Module selected;
    private Module selectedBeforeSearch;
    private Module detail;
    private Module detailGroup;
    private Module binding;
    private boolean bindingVenomPanic, bindingManual;
    private String bindError;
    private GuiTextField search;
    private GuiTextField profileName;
    private List<String> profiles = Collections.emptyList();
    private String pendingDelete;
    private String pendingOverwrite;
    private int listScroll;
    private int scrollBeforeSearch;
    private int auxiliaryScroll;
    private int detailScroll;
    private int scrollMax;
    private int scrollStep;
    private boolean draggingScroll;
    private int scrollTop;
    private int scrollTravel;
    private int thumbOffset;
    private int mouseX;
    private int mouseY;
    private String hint;
    private int clipTop = Integer.MIN_VALUE;
    private int clipBottom = Integer.MAX_VALUE;
    private Option dragging;
    private Transparency draggingTransparency;
    private int sliderX;
    private int sliderWidth;
    private float scale;
    private float originX;
    private float originY;
    private float drawOriginY;
    private long frameTime;
    private float menuAmount;
    private boolean entered;
    private boolean closing;
    private boolean showHidden;

    private enum Transparency {
        PANELS("Panel opacity"), BACKDROP("Screen dimming"), HUD("HUD backgrounds");

        final String label;

        Transparency(String label) {
            this.label = label;
        }

        int get(Controls controls) {
            switch (this) {
                case PANELS: return controls.panelOpacity;
                case BACKDROP: return controls.backdropOpacity;
                default: return controls.hudBackgroundOpacity;
            }
        }

        void set(Controls controls, int value) {
            switch (this) {
                case PANELS: controls.panelOpacity = value; break;
                case BACKDROP: controls.backdropOpacity = value; break;
                case HUD: controls.hudBackgroundOpacity = value; break;
            }
        }
    }

    ConsoleScreen(RangePractice mod) {
        this(mod, null);
    }

    ConsoleScreen(RangePractice mod, Module initialModule) {
        this.mod = mod;
        controls = mod.controls;
        selected = detail = initialModule;
        page = initialModule == null ? Page.ACTIVE : initialModule.page;
    }

    @Override
    public void initGui() {
        refreshGuiFont();
        positionMenu();
        drawOriginY = originY;
        if (!entered) {
            long now = System.nanoTime();
            visibility.jump(0);
            visibility.retarget(1, now, 175);
            closing = false;
            entered = true;
        }
        Keyboard.enableRepeatEvents(true);
        if (page == Page.PROFILES) refreshProfiles();
    }

    private void refreshGuiFont() {
        FontRenderer menuFont = RangeUi.menuFont(mc);
        fontRendererObj = controls.minecraftGuiFont ? mc.fontRendererObj : menuFont;
        String query = search == null ? "" : search.getText();
        String name = profileName == null ? "" : profileName.getText();
        search = field(0, SEARCH_X + 28, SEARCH_Y + 5, SEARCH_WIDTH - 58, 17, query, 60);
        profileName = field(1, LEFT + 10, BODY + 30, 251, 17, name, 24);
    }

    private void positionMenu() {
        float fraction = controls.menuSize.fraction;
        scale = Math.min(width * fraction / W, height * (fraction + .03f) / H);
        originX = (width - W * scale) / 2;
        originY = (height - H * scale) / 2;
    }

    private GuiTextField field(int id, int x, int y, int w, int h, String value, int length) {
        GuiTextField field = new GuiTextField(id, fontRendererObj, x, y, w, h);
        field.setEnableBackgroundDrawing(false);
        field.setMaxStringLength(length);
        field.setTextColor(TEXT);
        field.setText(value);
        return field;
    }

    private int accent() {
        return controls.accentColor();
    }

    private int rowHeight() {
        return controls.menuDescriptions ? 40 : 31;
    }

    @Override
    public void updateScreen() {
        search.updateCursorCounter();
        profileName.updateCursorCounter();
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        entered = false;
        draggingScroll = false;
        if (dragging != null || draggingTransparency != null) {
            dragging = null;
            draggingTransparency = null;
            mod.save();
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return true;
    }

    @Override
    public void drawScreen(int x, int y, float partialTicks) {
        frameTime = System.nanoTime();
        menuAmount = visibility.value(frameTime);
        if (closing && menuAmount <= 0) {
            mc.displayGuiScreen(null);
            return;
        }
        drawOriginY = originY + 8 * scale * (1 - menuAmount);
        mouseX = localX(x);
        mouseY = localY(y);
        hint = null;
        scrollMax = 0;
        hits.clear();
        drawRect(0, 0, width, height, RangeUi.alpha(0x101116, Math.round(255 * controls.backdropOpacity / 100f * menuAmount)));
        float previousOpacity = RangeUi.opacity(menuAmount);
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.01f);
        GlStateManager.pushMatrix();
        GlStateManager.translate(originX, drawOriginY, 0);
        GlStateManager.scale(scale, scale, 1);
        try {
            rounded(-2, 2, W + 4, H + 2, 11, 0x37000000);
            rounded(0, 0, W, H, 10, INK);
            rounded(1, 1, SIDEBAR_WIDTH + 8, H - 2, 9, SIDEBAR);
            box(SIDEBAR_WIDTH, 1, 9, H - 2, INK);
            box(SIDEBAR_WIDTH, 1, 1, H - 2, BORDER);
            box(SIDEBAR_WIDTH, HEADER_BOTTOM, W - SIDEBAR_WIDTH - 1, 1, BORDER);
            RangeUi.outline(0, 0, W, H, 10, 1, BORDER);
            navigation();
            header();
            body();
            footer();
            if (binding != null) bindDialog();
        } finally {
            if (clipTop != Integer.MIN_VALUE) endClip();
            GlStateManager.popMatrix();
            GlStateManager.alphaFunc(GL11.GL_GREATER, .1f);
            RangeUi.opacity(previousOpacity);
        }
    }

    private void navigation() {
        rounded(13, 13, 23, 23, 7, accent());
        RangeUi.diamond(24.5f, 24.5f, 7, SIDEBAR);
        RangeUi.diamond(24.5f, 24.5f, 3, accent());
        text("§lRange", 43, 10, TEXT);
        text("Practice", 43, 25, FAINT);
        int y = 54;
        for (int i = 0; i < NAVIGATION.length; i++) {
            if (i == 3 || i == 8) {
                box(18, y + 3, SIDEBAR_WIDTH - 36, 1, BORDER);
                y += 11;
            }
            Page item = NAVIGATION[i];
            boolean current = item == page && !searching();
            if (current || over(9, y, SIDEBAR_WIDTH - 18, 25)) {
                rounded(9, y, SIDEBAR_WIDTH - 18, 25, 5,
                    current ? RangeUi.mix(SIDEBAR, accent(), .19f) : HOVER);
            }
            RangeUi.icon(NAV_ICONS.charAt(i), 22, y + 12, current ? RangeUi.accentText(accent()) : FAINT);
            text(current ? "§l" + item.label : item.label, 36, y + 5, current ? RangeUi.accentText(accent()) : MUTED);
            hit(9, y, SIDEBAR_WIDTH - 18, 25, () -> changePage(item));
            y += 27;
        }
    }

    private void header() {
        rounded(SEARCH_X, SEARCH_Y, SEARCH_WIDTH, 25, 5, SIDEBAR);
        RangeUi.outline(SEARCH_X, SEARCH_Y, SEARCH_WIDTH, 25, 5, 1, search.isFocused() ? accent() : BORDER);
        RangeUi.icon('\uE8B6', SEARCH_X + 14, SEARCH_Y + 13, MUTED);
        hit(SEARCH_X, SEARCH_Y, SEARCH_WIDTH, 25, this::focusSearch);
        textField(search);
        if (search.getText().isEmpty()) {
            if (!search.isFocused()) {
                text("Search modules", SEARCH_X + 28, SEARCH_Y + 5, MUTED);
                right("Ctrl+F", SEARCH_X + SEARCH_WIDTH - 8, SEARCH_Y + 5, FAINT);
            }
        } else {
            closeControl(SEARCH_X + SEARCH_WIDTH - 25, SEARCH_Y + 1, this::clearSearch);
        }
        button(RIGHT - 116, SEARCH_Y, 80, 25, "Edit HUD", () -> mc.displayGuiScreen(new HudScreen(mod, this)));
        closeControl(RIGHT - 23, SEARCH_Y + 1, this::closeMenu);
    }

    private void closeControl(int x, int y, Runnable action) {
        boolean hover = over(x, y, 24, 24);
        if (hover) rounded(x, y, 24, 24, 5, HOVER);
        center("×", x + 12, y + 5, hover ? TEXT : MUTED);
        hit(x, y, 24, 24, action);
    }

    private void body() {
        if (detail != null) {
            moduleDetail(detail);
        } else if (searching()) {
            moduleList();
        } else if (page == Page.PROFILES) {
            profilePage();
        } else if (page == Page.CLIENT) {
            clientPage();
        } else if (page == Page.SCRIPTS) {
            scriptsPage();
        } else {
            moduleList();
        }
    }

    private void heading(String name, String subtitle) {
        pageTitle(name, LEFT);
        if (!subtitle.isEmpty()) text(fit(subtitle, RIGHT - LEFT), LEFT, 82, MUTED);
    }

    private void pageTitle(String name, int x) {
        title(name, x, 51, .60f);
    }

    private void moduleList() {
        List<Module> modules = modules();
        heading(searching() ? "Search results" : page.label, "");
        String count = modules.size() + (modules.size() == 1 ? " module" : " modules");
        right(count, RIGHT - (controls.hiddenMenuEntries.isEmpty() ? 9 : 135), 64, MUTED);
        if (!controls.hiddenMenuEntries.isEmpty()) hiddenModulesButton(59);
        if (modules.isEmpty()) {
            String message = searching() ? "No matching modules."
                : page == Page.FAVORITES ? "Add a favorite from any module's settings."
                : page == Page.ACTIVE ? "No modules enabled." : "No modules available in this category.";
            text(message, LEFT, BODY + 9, MUTED);
            if (searching()) button(LEFT, BODY + 36, 103, 24, "Clear search", this::clearSearch);
            else if (page != Page.ALL) button(LEFT, BODY + 36, 121, 24, "Browse all modules", () -> changePage(Page.ALL));
            return;
        }
        if (!modules.contains(selected)) selected = modules.get(0);
        int rowHeight = rowHeight();
        int content = modules.size() * rowHeight;
        listScroll = MathHelper.clamp_int(listScroll, 0, Math.max(0, content - (BOTTOM - BODY)));
        beginClip(BODY, BOTTOM);
        for (int index = listScroll / rowHeight; index < modules.size(); index++) {
            int y = BODY + index * rowHeight - listScroll;
            if (y >= BOTTOM) break;
            Module module = modules.get(index);
            moduleRow(module, y, true, () -> openDetail(module, null));
        }
        endClip();
        scrollbar(BODY, BOTTOM, content, listScroll, rowHeight);
    }

    private List<Module> modules() {
        String query = search.getText().trim().toLowerCase(Locale.ROOT);
        List<Module> modules = new ArrayList<>();
        Comparator<Module> byName = Comparator.comparing(module -> module.label, String.CASE_INSENSITIVE_ORDER);
        if (!query.isEmpty()) {
            String[] words = query.split("\\s+");
            for (Module module : Module.values()) {
                if (!module.included() || menuHidden(module)) continue;
                String group = module.parent == null ? "" : module.parent.label;
                String haystack = (module.label + " " + group + " " + module.description + " " + module.page.label)
                    .toLowerCase(Locale.ROOT);
                boolean matches = true;
                for (String word : words) matches &= haystack.contains(word);
                if (matches) modules.add(module);
            }
            modules.sort(Comparator.<Module>comparingInt(module -> searchRank(module, query)).thenComparing(byName));
            return modules;
        }
        for (Module module : Module.values()) {
            if (!module.included() || menuHidden(module)) continue;
            if (visibleOnPage(module)) modules.add(module);
        }
        modules.sort(byName);
        return modules;
    }

    private boolean menuHidden(Module module) {
        return !showHidden && controls.hiddenMenuEntries.contains(module);
    }

    private void hiddenModulesButton(int y) {
        button(RIGHT - 113, y, 113, 21, showHidden ? "Hide hidden" : "Show hidden", () -> {
            showHidden = !showHidden;
            listScroll = detailScroll = 0;
        });
    }

    private boolean visibleOnPage(Module module) {
        switch (page) {
            case ACTIVE: return controls.active(module);
            case FAVORITES: return controls.favorites.contains(module);
            case ALL: return module.parent == null;
            default: return module.page == page && (module.parent == null || page == Page.PLAYER);
        }
    }

    private static int searchRank(Module module, String query) {
        String label = module.label.toLowerCase(Locale.ROOT);
        if (label.equals(query)) return 0;
        if (label.startsWith(query)) return 1;
        if (label.contains(query)) return 2;
        return 3;
    }

    private boolean searching() {
        return !search.getText().trim().isEmpty();
    }

    private void moduleRow(Module module, int y, boolean browsing, Runnable open) {
        int height = rowHeight();
        int width = RIGHT - LEFT - 11;
        boolean focused = browsing && module == selected;
        boolean hover = over(LEFT, y, width, height);
        boolean active = controls.active(module);
        int fill = hover ? HOVER : active ? RangeUi.mix(CARD, accent(), .055f) : CARD;
        rounded(LEFT, y + 2, width, height - 4, 6, RangeUi.alpha(fill, controls.panelOpacity * 255 / 100));
        if (focused) RangeUi.outline(LEFT, y + 2, width, height - 4, 6, 1, RangeUi.mix(BORDER, accent(), .45f));
        int centerY = y + height / 2;
        int marker = active ? RangeUi.accentText(accent()) : FAINT;
        if (controls.favorites.contains(module)) RangeUi.icon('\uE87D', LEFT + 14, centerY, marker);
        else rounded(LEFT + 12, centerY - 2, 4, 4, 2, marker);
        int x = LEFT + 27;
        int textWidth = POWER_COLUMN - x - 15;
        int labelY = y + (controls.menuDescriptions ? 4 : (height - fontRendererObj.FONT_HEIGHT) / 2);
        boolean hidden = controls.hiddenMenuEntries.contains(module);
        text(fit(module.label + (hidden ? " (hidden)" : ""), textWidth), x, labelY, hidden ? MUTED : active ? RangeUi.accentText(accent()) : TEXT);
        if (controls.menuDescriptions) {
            String description = module.parent == null ? module.description : module.parent.label + "  ·  " + module.description;
            text(fit(description, textWidth), x, y + 20, MUTED);
        }
        hit(LEFT, y, width, height, open);
        power(module, POWER_COLUMN, y + (height - 21) / 2, 72);
        RangeUi.icon('\uE5CC', RIGHT - 24, y + height / 2, hover ? TEXT : FAINT);
    }

    private void openDetail(Module module, Module group) {
        if (group == null && browsingModules()) selected = module;
        detail = module;
        detailGroup = group;
        detailScroll = 0;
        draggingScroll = false;
        search.setFocused(false);
    }

    private void backFromDetail() {
        detail = detailGroup;
        detailGroup = null;
        detailScroll = 0;
        draggingScroll = false;
    }

    private void moduleDetail(Module module) {
        int navY = 55;
        boolean backHover = over(LEFT, navY, 25, 24);
        if (backHover) rounded(LEFT, navY, 25, 24, 5, HOVER);
        RangeUi.icon('\uE5C4', LEFT + 12, navY + 12, backHover ? TEXT : MUTED);
        hit(LEFT, navY, 25, 24, this::backFromDetail);
        boolean locked = controls.locked.get(module);
        title(fit(module.label, 235), LEFT + 33, 51, .60f);
        boolean hiddenInMenu = controls.hiddenMenuEntries.contains(module);
        button(RIGHT - 113, navY, 113, 24, hiddenInMenu ? "Show in menu" : "Hide from menu", locked ? null : () -> {
            if (hiddenInMenu) controls.hiddenMenuEntries.remove(module);
            else controls.hiddenMenuEntries.add(module);
            mod.save();
        });
        if (module.hasHudEntry()) {
            boolean hidden = controls.hiddenHudEntries.contains(module);
            button(RIGHT - 233, navY, 113, 24, hidden ? "Show in HUD" : "Hide from HUD", locked ? null : () -> {
                if (hidden) controls.hiddenHudEntries.remove(module);
                else controls.hiddenHudEntries.add(module);
                mod.save();
            });
        }
        int descriptionY = 82;
        for (String line : fontRendererObj.listFormattedStringToWidth(module.description, RIGHT - LEFT)) {
            text(line, LEFT, descriptionY, MUTED);
            descriptionY += fontRendererObj.FONT_HEIGHT;
        }
        if (module.pitOnly() && !mod.engine.inPitWorld()) {
            text("Available in multiplayer.", LEFT, descriptionY, AMBER);
            descriptionY += fontRendererObj.FONT_HEIGHT;
        }

        int y = descriptionY + 11;
        boolean favorite = controls.favorites.contains(module);
        button(LEFT, y, 126, 24, favorite ? "Remove favorite" : "Add to favorites", () -> {
            if (favorite) controls.favorites.remove(module);
            else controls.favorites.add(module);
            mod.save();
        });

        button(LEFT + 134, y, 113, 24, "Key: " + keyLabel(module), locked ? null : () -> beginBind(module));
        button(LEFT + 255, y, 112, 24, locked ? "Unlock settings" : "Lock settings", () -> {
            controls.locked.put(module, !locked);
            mod.notice(module.label + (locked ? " unlocked" : " locked"));
            mod.save();
        });
        power(module, RIGHT - 79, y + 1, 79);

        int top = y + 43;
        if (!module.parts.isEmpty()) {
            text("§lParts", LEFT, top, TEXT);
            if (module.parts.stream().anyMatch(controls.hiddenMenuEntries::contains)) hiddenModulesButton(top - 5);
            else if (!controls.active(module)) right("Group is off", RIGHT - 10, top, AMBER);
            top += 21;
            int rowHeight = rowHeight();
            int content = (int) module.parts.stream().filter(part -> !menuHidden(part)).count() * rowHeight;
            detailScroll = MathHelper.clamp_int(detailScroll, 0, Math.max(0, content - (BOTTOM - top)));
            beginClip(top, BOTTOM);
            int rowY = top - detailScroll;
            for (Module part : module.parts) {
                if (menuHidden(part)) continue;
                if (rowY + rowHeight > top && rowY < BOTTOM) {
                    moduleRow(part, rowY, false, () -> openDetail(part, module));
                }
                rowY += rowHeight;
            }
            if (content == 0) text("All parts are hidden.", LEFT, top + 8, MUTED);
            endClip();
            scrollbar(top, BOTTOM, content, detailScroll, rowHeight);
            return;
        }

        if (module.parent != null && !controls.active(module.parent)) {
            rounded(LEFT, top, RIGHT - LEFT, 32, 5, CARD);
            text(module.parent.label + " is off.", LEFT + 10, top + 9, AMBER);
            button(RIGHT - 112, top + 4, 104, 24, "Enable group", controls.locked.get(module.parent)
                ? null : () -> mod.toggle(module.parent, false));
            top += 42;
        }
        if (module.options.isEmpty() && !module.manualAction()) {
            box(LEFT, top - 5, RIGHT - LEFT, 1, BORDER);
            text("No additional settings for this module.", LEFT, top + 6, MUTED);
            return;
        }
        boolean scriptActions = module == Module.SCRIPTS;
        boolean manageScripts = scriptActions && (page != Page.SCRIPTS || searching());
        int content = module.options.size() * SETTING_ROW + (scriptActions ? (manageScripts ? 58 : 30) : 0)
            + (module.manualAction() ? SETTING_ROW : 0) + (module == Module.VENOM_SWAP ? SETTING_ROW : 0);
        detailScroll = MathHelper.clamp_int(detailScroll, 0, Math.max(0, content - (BOTTOM - top)));
        beginClip(top, BOTTOM);
        options(module, top - detailScroll);
        endClip();
        scrollbar(top, BOTTOM, content, detailScroll, SETTING_ROW);
    }

    private void options(Module module, int y) {
        int x = LEFT + 12;
        int right = RIGHT - 12;
        boolean locked = controls.locked.get(module);
        if (module.manualAction()) {
            rounded(LEFT, y + 1, RIGHT - LEFT - 9, SETTING_ROW - 6, 5, CARD);
            text("Manual action", x, y + 8, TEXT);
            text("Works with automation off", x, y + 25, MUTED);
            button(right - 148, y + 13, 136, 24, "Key: " + keyName(controls.manualKeys.get(module)),
                locked ? null : () -> { beginBind(module); bindingManual = binding != null; });
            y += SETTING_ROW;
        }
        if (module == Module.VENOM_SWAP) {
            rounded(LEFT, y + 1, RIGHT - LEFT - 9, SETTING_ROW - 6, 5, CARD);
            text("Panic restore", x, y + 7, locked ? FAINT : TEXT);
            button(x, y + 23, 116, 22, "Key: " + keyName(controls.venomPanicKey),
                locked ? null : () -> {
                    beginBind(module);
                    bindingVenomPanic = binding != null;
                });
            y += SETTING_ROW;
        }
        for (Option option : module.options) {
            rounded(LEFT, y + 1, RIGHT - LEFT - 9, SETTING_ROW - 6, 5, CARD);
            text(option.label, x, y + 7, locked ? FAINT : TEXT);
            if (option == Option.TEAM_COLOR) {
                teamColors(x, y, locked);
            } else if (option.choices.length == 0) {
                slider(option, x + 3, y + 25, right - x - 95, locked);
            } else {
                int nextX = x;
                int value = controls.value(option);
                for (int i = 0; i < option.choices.length; i++) {
                    int choice = i;
                    String caption = option.choices[i];
                    int w = fontRendererObj.getStringWidth(caption) + 22;
                    choice(nextX, y + 25, w, caption, value == i,
                        locked ? null : () -> changeOption(option, choice));
                    nextX += w + 5;
                }
                EspGroup group = EspGroup.forOption(option);
                if (group != null) espColorButtons(group, nextX + 8, y + 25, locked);
            }
            y += SETTING_ROW;
        }
        if (module == Module.SCRIPTS) {
            if (page != Page.SCRIPTS || searching()) {
                button(LEFT + 10, y + 4, 114, 23, "Manage scripts", () -> changePage(Page.SCRIPTS));
                y += 28;
            }
            button(LEFT + 10, y + 4, 114, 23, "Reload scripts", this::reloadScripts);
        }
    }

    private void espColorButtons(EspGroup group, int x, int y, boolean locked) {
        int color = controls.espColor(group);
        button(x, y, 112, 20, "    " + RangeUi.hexColor(color), locked ? null : () ->
            mc.displayGuiScreen(new AccentPickerScreen(this, controls, group.toggle.label + " colour", color, value -> {
                controls.espColors.put(group, value);
                mod.save();
            })));
        rounded(x + 10, y + 6, 9, 8, 2, color);
        if (controls.espColors.containsKey(group)) {
            button(x + 118, y, 63, 20, "Reset", locked ? null : () -> {
                controls.espColors.remove(group);
                mod.save();
            });
        }
    }

    private void teamColors(int x, int y, boolean locked) {
        boolean automatic = controls.value(Option.AUTO_DETECT_TEAM_COLOR) == 1;
        int selected = mod.engine.ownTeamColor();
        String[] colors = Option.TEAM_COLOR.choices;
        String caption = selected < 0 ? "No name color detected" : colors[selected];
        right(caption, RIGHT - 23, y + 7, MUTED);
        for (int i = 0; i < colors.length; i++) {
            int index = i;
            int swatch = x + i * 28;
            int tint = 0xff000000 | mc.fontRendererObj.getColorCode(Character.forDigit(i, 16));
            rounded(swatch, y + 24, 22, 18, 4, HOVER);
            rounded(swatch + 3, y + 27, 16, 12, 3, tint);
            RangeUi.outline(swatch, y + 24, 22, 18, 4, 1, i == selected ? accent() : BORDER);
            if (over(swatch, y + 24, 22, 18)) hint = colors[i];
            if (!automatic && !locked) hit(swatch, y + 24, 22, 18, () -> changeOption(Option.TEAM_COLOR, index));
        }
    }

    private void slider(Option option, int x, int y, int w, boolean locked) {
        int value = controls.value(option);
        float target = (value - option.min) / (float) (option.max - option.min);
        float delta = w * animate(sliders, option, target, dragging == option ? 0 : 125);
        int tint = locked ? FAINT : accent();
        rounded(x, y + 7, w, 4, 2, BORDER);
        rounded(x, y + 7, delta, 4, 2, tint);
        rounded(x + delta - 5, y + 4, 10, 10, 5, locked ? FAINT : TEXT);
        int stepper = x + w + 8;
        int step = Math.max(1, option.scale / 10);
        button(stepper, y + 1, 17, 18, "–", locked || value == option.min
            ? null : () -> changeOption(option, Math.max(option.min, value - step)));
        rounded(stepper + 19, y + 1, 39, 18, 5, CARD);
        center(option.sliderValue(value), stepper + 38, y + 5, locked ? FAINT : TEXT);
        button(stepper + 60, y + 1, 17, 18, "+", locked || value == option.max
            ? null : () -> changeOption(option, Math.min(option.max, value + step)));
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
        if (draggingTransparency != null) draggingTransparency.set(controls, Math.round(position * 100));
        else controls.values.put(dragging, dragging.min + Math.round(position * (dragging.max - dragging.min)));
    }

    private void changeOption(Option option, int value) {
        controls.values.put(option, value);
        mod.save();
    }

    private void clientPage() {
        heading("Settings", "");
        int top = 86;
        int contentHeight = 390;
        auxiliaryScroll = MathHelper.clamp_int(auxiliaryScroll, 0, contentHeight - (BOTTOM - top));
        beginClip(top, BOTTOM);
        int offset = auxiliaryScroll;
        text("§lAppearance", LEFT, 88 - offset, TEXT);
        preferenceLabel("Window size", 108 - offset);
        int next = LEFT + 252;
        for (MenuSize size : MenuSize.values()) {
            choice(next, 111 - offset, 79, size.label, controls.menuSize == size, () -> {
                controls.menuSize = size;
                positionMenu();
                mod.save();
            });
            next += 85;
        }

        preferenceLabel("Accent color", 140 - offset);
        next = LEFT + 174;
        for (MenuAccent color : MenuAccent.values()) {
            int x = next;
            choice(x, 143 - offset, 79, "   " + color.label, controls.customMenuAccent == null && controls.menuAccent == color, () -> {
                controls.menuAccent = color;
                controls.customMenuAccent = null;
                mod.save();
            });
            rounded(x + 10, 150 - offset, 6, 6, 3, color.color);
            next += 85;
        }
        choice(next, 143 - offset, 79, "   Custom", controls.customMenuAccent != null, () ->
            mc.displayGuiScreen(new AccentPickerScreen(this, controls, controls.accentColor(), color -> {
                controls.customMenuAccent = color;
                mod.save();
            })));
        rounded(next + 10, 150 - offset, 6, 6, 3, controls.accentColor());

        preferenceLabel("Module descriptions", 172 - offset);
        choice(LEFT + 252, 175 - offset, 79, "Hide", !controls.menuDescriptions, () -> setDescriptions(false));
        choice(LEFT + 337, 175 - offset, 79, "Show", controls.menuDescriptions, () -> setDescriptions(true));

        for (Transparency setting : Transparency.values()) {
            drawTransparency(setting, 202 + setting.ordinal() * 26 - offset);
        }
        preferenceLabel("GUI font", 280 - offset);
        choice(LEFT + 252, 283 - offset, 79, "Outfit", !controls.minecraftGuiFont, () -> setGuiFont(false));
        choice(LEFT + 337, 283 - offset, 94, "Minecraft", controls.minecraftGuiFont, () -> setGuiFont(true));

        text("§lClient", LEFT, 312 - offset, TEXT);
        preferenceLabel("Hotkey notifications", 329 - offset);
        choice(LEFT + 252, 332 - offset, 79, "Chat", controls.chat, () -> setChat(true));
        choice(LEFT + 337, 332 - offset, 79, "Hidden", !controls.chat, () -> setChat(false));
        preferenceLabel("Menu key", 359 - offset);
        right(keyName(mod.menuKey()) + "  ·  Change in Minecraft Controls", RIGHT - 10, 366 - offset, MUTED);

        UpdateChecker.Result update = mod.updates.result();
        rounded(LEFT, 430 - offset, RIGHT - LEFT, 44, 5, CARD);
        text("Updates", LEFT + 10, 436 - offset, TEXT);
        text("Installed " + RangePractice.VERSION + "  ·  " + update.message, LEFT + 10, 456 - offset, MUTED);
        button(RIGHT - 212, 433 - offset, 110, 18, controls.checkForUpdates ? "Auto check on" : "Auto check off", () -> {
            controls.checkForUpdates = !controls.checkForUpdates;
            mod.save();
            if (controls.checkForUpdates) mod.updates.check();
        });
        button(RIGHT - 96, 433 - offset, 86, 18, "Check now", update.checking() ? null : mod.updates::check);
        if (update.tag != null) {
            button(RIGHT - 114, 454 - offset, 104, 17, "View on GitHub", () -> {
                ChatComponentText link = new ChatComponentText(update.releaseUrl());
                link.getChatStyle().setChatClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, update.releaseUrl()));
                if (!handleComponentClick(link)) mod.notice("Enable Web Links in Minecraft Chat Settings to open the release");
            });
        }
        endClip();
        scrollbar(top, BOTTOM, contentHeight, offset, 26);
    }

    private void drawTransparency(Transparency setting, int y) {
        preferenceLabel(setting.label, y);
        int x = LEFT + 233;
        int w = 137;
        int value = setting.get(controls);
        float fill = w * value / 100f;
        rounded(x, y + 12, w, 3, 2, BORDER);
        rounded(x, y + 12, fill, 3, 2, accent());
        rounded(x + fill - 4, y + 9, 8, 8, 4, TEXT);
        right(value + "%", RIGHT - 95, y + 6, MUTED);
        button(RIGHT - 84, y + 4, 72, 18, value == 0 ? "Restore" : "Clear", () -> {
            setting.set(controls, value == 0 ? setting == Transparency.BACKDROP ? 54 : 100 : 0);
            mod.save();
        });
        hit(x - 4, y + 1, w + 8, 24, () -> {
            draggingTransparency = setting;
            sliderX = x;
            sliderWidth = w;
            dragSlider(mouseX);
        });
    }

    private void preferenceLabel(String label, int y) {
        rounded(LEFT, y, RIGHT - LEFT, 26, 5, CARD);
        text(label, LEFT + 10, y + 6, TEXT);
    }

    private void setGuiFont(boolean minecraftFont) {
        controls.minecraftGuiFont = minecraftFont;
        refreshGuiFont();
        mod.save();
    }

    private void setDescriptions(boolean show) {
        if (controls.menuDescriptions == show) return;
        controls.menuDescriptions = show;
        mod.save();
    }

    private void setChat(boolean enabled) {
        controls.chat = enabled;
        mod.save();
    }

    private void scriptsPage() {
        boolean advanced = controls.value(Option.SCRIPT_MODE) == 1;
        heading("Scripts", advanced ? "Advanced mode runs the rules below."
            : "Simple mode selects the Middle Hotbar slot when you acquire a target.");
        int toolbar = BODY + 10;
        int top = BODY + 61;
        int rowHeight = 34;
        boolean locked = controls.locked.get(Module.SCRIPTS);
        button(LEFT, toolbar, 91, 24, "+ Add rule", locked || controls.scripts.size() >= ScriptRule.LIMIT ? null : () -> {
            controls.scripts.add(new ScriptRule());
            auxiliaryScroll = Math.max(0, controls.scripts.size() * rowHeight - (BOTTOM - top));
            saveScripts();
        });
        button(RIGHT - 204, toolbar, 109, 24, "Script settings", () -> openDetail(Module.SCRIPTS, null));
        power(Module.SCRIPTS, RIGHT - 79, toolbar + 1, 79);
        if (locked) text("Scripts are locked", LEFT + 101, toolbar + 5, AMBER);
        text("State", LEFT + 10, top - 19, MUTED);
        text("Trigger", LEFT + 59, top - 19, MUTED);
        text("Action", LEFT + 181, top - 19, MUTED);
        text("Cooldown", LEFT + 342, top - 19, MUTED);

        int content = controls.scripts.size() * rowHeight;
        auxiliaryScroll = MathHelper.clamp_int(auxiliaryScroll, 0, Math.max(0, content - (BOTTOM - top)));
        if (controls.scripts.isEmpty()) text("No saved rules.", LEFT + 10, top + 9, MUTED);
        beginClip(top, BOTTOM);
        for (int index = auxiliaryScroll / rowHeight; index < controls.scripts.size(); index++) {
            int y = top + index * rowHeight - auxiliaryScroll;
            if (y >= BOTTOM) break;
            scriptRow(controls.scripts.get(index), y, locked);
        }
        endClip();
        scrollbar(top, BOTTOM, content, auxiliaryScroll, rowHeight);
    }

    private void scriptRow(ScriptRule rule, int y, boolean locked) {
        rounded(LEFT, y, RIGHT - LEFT - 11, 29, 5, CARD);
        button(LEFT + 6, y + 4, 41, 21, rule.enabled ? "On" : "Off", locked ? null : () -> {
            rule.enabled = !rule.enabled;
            saveScripts();
        });
        button(LEFT + 55, y + 4, 114, 21, rule.trigger.label, locked ? null : () -> {
            ScriptRule.Trigger[] triggers = ScriptRule.Trigger.values();
            rule.trigger = triggers[(rule.trigger.ordinal() + 1) % triggers.length];
            saveScripts();
        });
        button(LEFT + 177, y + 4, 153, 21, rule.action.label, locked ? null : () -> {
            ScriptRule.Action[] actions = ScriptRule.Action.values();
            rule.action = actions[(rule.action.ordinal() + 1) % actions.length];
            saveScripts();
        });
        button(LEFT + 338, y + 4, 74, 21, rule.cooldown + " ticks", locked ? null : () -> {
            rule.cooldown = rule.cooldown > 115 ? 5 : rule.cooldown + 5;
            saveScripts();
        });
        button(LEFT + 420, y + 4, 83, 21, "Remove", locked ? null : () -> {
            controls.scripts.remove(rule);
            saveScripts();
        });
    }

    private void profilePage() {
        heading("Profiles", "Save and restore modules, keybinds, HUD positions and scripts.");
        rounded(LEFT, BODY + 24, 273, 27, 5, SIDEBAR);
        RangeUi.outline(LEFT, BODY + 24, 273, 27, 5, 1, profileName.isFocused() ? accent() : BORDER);
        textField(profileName);
        if (!profileName.isFocused() && profileName.getText().isEmpty()) {
            text("Profile name", LEFT + 10, BODY + 30, FAINT);
        }
        hit(LEFT, BODY + 24, 273, 27, () -> profileName.setFocused(true));
        button(LEFT + 282, BODY + 24, 104, 27,
            profileName.getText().equals(pendingOverwrite) ? "Overwrite" : "Save profile", this::saveProfile);

        int top = BODY + 63;
        int rowHeight = 34;
        int content = profiles.size() * rowHeight;
        auxiliaryScroll = MathHelper.clamp_int(auxiliaryScroll, 0, Math.max(0, content - (BOTTOM - top)));
        if (profiles.isEmpty()) text("No saved profiles.", LEFT + 10, top + 9, MUTED);
        beginClip(top, BOTTOM);
        for (int index = auxiliaryScroll / rowHeight; index < profiles.size(); index++) {
            int y = top + index * rowHeight - auxiliaryScroll;
            if (y >= BOTTOM) break;
            String name = profiles.get(index);
            rounded(LEFT, y, RIGHT - LEFT - 11, 29, 5, CARD);
            text(name, LEFT + 10, y + 7, TEXT);
            button(RIGHT - 156, y + 4, 60, 21, "Load", () -> loadProfile(name));
            button(RIGHT - 88, y + 4, 73, 21, name.equals(pendingDelete) ? "Confirm" : "Delete", () -> deleteProfile(name));
        }
        endClip();
        scrollbar(top, BOTTOM, content, auxiliaryScroll, rowHeight);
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
            mod.foxtrot.refreshRelationships();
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
        box(LEFT, BOTTOM + 5, RIGHT - LEFT, 1, BORDER);
        int y = BOTTOM + 11;
        String keys = detail != null ? "Esc Back"
            : search.isFocused() ? "Up/Down Move   Enter Open"
            : browsingModules() ? "Up/Down Move   Enter Open   Space Toggle" : "Esc Close";
        int keysX = RIGHT - fontRendererObj.getStringWidth(keys);
        right(keys, RIGHT, y, MUTED);
        int x = LEFT;
        String status = System.currentTimeMillis() < mod.statusUntil ? mod.status : hint;
        if (status != null) text(fit(status, keysX - x - 12), x, y, RangeUi.accentText(accent()));
    }

    private boolean browsingModules() {
        return searching() || page != Page.PROFILES && page != Page.CLIENT && page != Page.SCRIPTS;
    }

    private void changePage(Page target) {
        page = target;
        selected = selectedBeforeSearch = detail = detailGroup = null;
        listScroll = detailScroll = auxiliaryScroll = 0;
        draggingScroll = false;
        search.setText("");
        search.setFocused(false);
        profileName.setFocused(false);
        pendingDelete = pendingOverwrite = null;
        if (page == Page.PROFILES) refreshProfiles();
    }

    private void focusSearch() {
        detail = detailGroup = null;
        draggingScroll = false;
        profileName.setFocused(false);
        search.setFocused(true);
    }

    private void clearSearch() {
        boolean hadQuery = searching();
        search.setText("");
        search.setFocused(false);
        detail = detailGroup = null;
        if (hadQuery) restoreSearchSelection();
    }

    private void restoreSearchSelection() {
        selected = selectedBeforeSearch;
        selectedBeforeSearch = null;
        listScroll = scrollBeforeSearch;
        draggingScroll = false;
    }

    private void closeMenu() {
        if (closing) return;
        closing = true;
        visibility.retarget(0, System.nanoTime(), 140);
    }

    private <T extends Enum<T>> float animate(EnumMap<T, UiMotion> animations, T key, float target, int duration) {
        UiMotion motion = animations.get(key);
        if (motion == null) {
            motion = new UiMotion(target);
            animations.put(key, motion);
        } else if (duration == 0) {
            motion.jump(target);
        } else {
            motion.retarget(target, frameTime, duration);
        }
        return motion.value(frameTime);
    }

    private void beginBind(Module module) {
        if (!controls.locked.get(module)) {
            binding = module;
            bindingManual = bindingVenomPanic = false;
            bindError = null;
            search.setFocused(false);
        }
    }

    private String bindingLabel() {
        return bindingManual ? "Manual " + binding.label : bindingVenomPanic ? "Venom Panic Restore" : binding.label;
    }

    private void bindDialog() {
        box(0, 0, W, H, 0xA5000000);
        rounded(BIND_X, BIND_Y, 324, 132, 9, INK);
        RangeUi.outline(BIND_X, BIND_Y, 324, 132, 9, 1, BORDER);
        title("Keybind", BIND_X + 17, BIND_Y + 9, .63f);
        text("Press a key or mouse button for " + bindingLabel() + ".", BIND_X + 17, BIND_Y + 49, MUTED);
        text(bindError == null ? "Delete clears   ·   Esc cancels" : fit(bindError, 290), BIND_X + 17, BIND_Y + 70,
            bindError == null ? MUTED : AMBER);
        hits.clear();
        button(BIND_X + 232, BIND_Y + 94, 74, 24, "Cancel", () -> binding = null);
    }

    private String keyLabel(Module module) {
        return keyName(controls.keys.get(module));
    }

    private static String keyName(int key) {
        String name = key == 0 ? null : key < 0 ? "Mouse " + (key + 101) : Keyboard.getKeyName(key);
        return name == null ? "Unbound" : name;
    }

    private void bind(int key) {
        if (key == Keyboard.KEY_ESCAPE) {
            binding = null;
            return;
        }
        String reserved = mod.reservedKey(key, bindingVenomPanic);
        if (key == 0 || reserved != null) {
            bindError = key == 0 ? "Choose a keyboard key or mouse button." : keyName(key) + " is assigned to " + reserved;
            return;
        }
        if (key == Keyboard.KEY_DELETE || key == Keyboard.KEY_BACK) {
            key = 0;
        }
        for (Module module : Module.values()) {
            if (key != 0 && module.included() && (!bindingManual || module != binding) && controls.manualKeys.get(module) == key) {
                bindError = keyName(key) + " is assigned to manual " + module.label;
                return;
            }
            if (key != 0 && module.included() && (bindingManual || bindingVenomPanic || module != binding) && controls.keys.get(module) == key) {
                bindError = keyName(key) + " is assigned to " + module.label;
                return;
            }
        }
        if (bindingManual) controls.manualKeys.put(binding, key);
        else if (bindingVenomPanic) controls.venomPanicKey = key;
        else controls.keys.put(binding, key);
        mod.notice(bindingLabel() + "  |  " + keyName(key));
        binding = null;
        mod.save();
    }

    private void power(Module module, int x, int y, int w) {
        boolean enabled = controls.enabled.get(module);
        boolean locked = controls.locked.get(module);
        boolean active = controls.active(module);
        int tint = locked || enabled && !active ? AMBER : active ? accent() : MUTED;
        boolean overControl = over(x, y, w, 21);
        if (overControl) rounded(x, y, w, 21, 5, PRESSED);
        String label = locked ? "Lock" : enabled && !active ? "Idle" : "";
        text(label, x + 5, y + 4, tint);
        float progress = animate(switches, module, enabled ? 1 : 0, 145);
        int track = x + w - 31;
        int fill = RangeUi.mix(overControl ? PRESSED : BORDER, tint, progress);
        rounded(track, y + 3, 29, 15, 7.5f, fill);
        rounded(track + 3 + progress * 14, y + 6, 9, 9, 4.5f,
            RangeUi.mix(MUTED, TEXT, progress));
        hit(x, y, w, 21, () -> mod.toggle(module, false));
        if (overControl) {
            hint = locked ? module.label + " is locked"
                : enabled && !active && module.parent != null ? "Enable " + module.parent.label + " to run " + module.label
                : (enabled ? "Turn off " : "Turn on ") + module.label;
        }
    }

    private void button(int x, int y, int w, int h, String caption, Runnable action) {
        boolean hover = action != null && over(x, y, w, h);
        int color = hover ? RangeUi.mix(HOVER, accent(), .19f) : HOVER;
        rounded(x, y, w, h, 5, color);
        RangeUi.outline(x, y, w, h, 5, 1, hover ? RangeUi.alpha(accent(), 170) : BORDER);
        center(fit(caption, w - 8), x + w / 2, y + (h - fontRendererObj.FONT_HEIGHT) / 2, action == null ? FAINT : TEXT);
        hit(x, y, w, h, action);
    }

    private void choice(int x, int y, int w, String caption, boolean active, Runnable action) {
        if (active) {
            RangeUi.rounded(x, y, w, 20, 5, RangeUi.alpha(RangeUi.mix(HOVER, accent(), .16f), controls.panelOpacity * 255 / 100));
            RangeUi.outline(x, y, w, 20, 5, 1, RangeUi.mix(BORDER, accent(), .58f));
            center(caption, x + w / 2, y + (20 - fontRendererObj.FONT_HEIGHT) / 2, TEXT);
            hit(x, y, w, 20, action);
        } else {
            button(x, y, w, 20, caption, action);
        }
    }

    private void scrollbar(int top, int bottom, int content, int offset, int step) {
        scrollStep = step;
        int height = bottom - top;
        scrollMax = Math.max(0, content - height);
        if (scrollMax == 0) return;
        int thumb = Math.max(20, height * height / content);
        int travel = height - thumb;
        int thumbY = top + Math.round(travel * offset / (float) scrollMax);
        int x = RIGHT - 7;
        rounded(x, top, 5, height, 2, CARD);
        rounded(x, thumbY, 5, thumb, 2, over(x - 2, top, 9, height) || draggingScroll ? accent() : FAINT);
        hit(x - 2, top, 9, height, () -> {
            scrollTop = top;
            scrollTravel = travel;
            thumbOffset = mouseY >= thumbY && mouseY < thumbY + thumb ? mouseY - thumbY : thumb / 2;
            draggingScroll = true;
            dragScrollbar(mouseY);
        });
    }

    private void dragScrollbar(int y) {
        if (scrollTravel <= 0) return;
        setScroll(Math.round((y - scrollTop - thumbOffset) * (float) scrollMax / scrollTravel));
    }

    private void setScroll(int offset) {
        int clamped = MathHelper.clamp_int(offset, 0, scrollMax);
        if (detail != null) detailScroll = clamped;
        else if (browsingModules()) listScroll = clamped;
        else auxiliaryScroll = clamped;
    }

    private void beginClip(int top, int bottom) {
        clipTop = top;
        clipBottom = bottom;
        float pixelScale = mc.displayHeight / (float) height;
        int low = Math.round(mc.displayHeight - (drawOriginY + bottom * scale) * pixelScale);
        int high = Math.round(mc.displayHeight - (drawOriginY + top * scale) * pixelScale);
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(0, low, mc.displayWidth, high - low);
    }

    private void endClip() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        clipTop = Integer.MIN_VALUE;
        clipBottom = Integer.MAX_VALUE;
    }

    private void box(int x, int y, int w, int h, int color) {
        drawRect(x, y, x + w, y + h, RangeUi.withOpacity(surface(color)));
    }

    private void rounded(float x, float y, float w, float h, float radius, int color) {
        RangeUi.rounded(x, y, w, h, radius, surface(color));
    }

    private int surface(int color) {
        if (color == INK || color == SIDEBAR || color == CARD || color == HOVER || color == PRESSED) {
            return RangeUi.alpha(color, (color >>> 24) * controls.panelOpacity / 100);
        }
        return color;
    }

    private void text(String value, int x, int y, int color) {
        RangeUi.blend();
        fontRendererObj.drawString(value, x, y, color);
        GlStateManager.disableBlend();
    }

    private void textField(GuiTextField field) {
        RangeUi.blend();
        field.drawTextBox();
        GlStateManager.disableBlend();
    }

    private String fit(String value, int w) {
        if (fontRendererObj.getStringWidth(value) <= w) return value;
        return fontRendererObj.trimStringToWidth(value, Math.max(0, w - fontRendererObj.getStringWidth("…"))) + "…";
    }

    private void title(String value, int x, int y, float size) {
        if (fontRendererObj instanceof MenuFont) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y, 0);
            GlStateManager.scale(size, size, 1);
            RangeUi.blend();
            ((MenuFont) fontRendererObj).heading(value, 0, 0, TEXT);
            GlStateManager.disableBlend();
            GlStateManager.popMatrix();
        } else {
            text("§l" + value, x, y + 6, TEXT);
        }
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
        return (int) Math.floor((y - drawOriginY) / scale);
    }

    @Override
    protected void mouseClicked(int screenX, int screenY, int button) throws IOException {
        if (closing) return;
        mouseX = localX(screenX);
        mouseY = localY(screenY);
        if (binding != null && button >= 0 && button < 16) {
            if (button == 0 && over(BIND_X + 232, BIND_Y + 94, 74, 24)) {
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
            if (page == Page.PROFILES && detail == null && !searching()) {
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
        if (dragging != null || draggingTransparency != null) {
            dragSlider(localX(x));
        } else if (draggingScroll) {
            dragScrollbar(localY(y));
        }
    }

    @Override
    protected void mouseReleased(int x, int y, int state) {
        draggingScroll = false;
        if (dragging != null || draggingTransparency != null) {
            dragging = null;
            draggingTransparency = null;
            mod.save();
        }
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0 || binding != null || closing) return;
        int x = localX(Mouse.getEventX() * width / mc.displayWidth);
        int y = localY(height - Mouse.getEventY() * height / mc.displayHeight - 1);
        if (x < LEFT || x > RIGHT || y < HEADER_BOTTOM || y >= BOTTOM || scrollMax == 0) return;
        int direction = wheel < 0 ? 1 : -1;
        int offset = detail != null ? detailScroll : browsingModules() ? listScroll : auxiliaryScroll;
        setScroll(offset + direction * scrollStep);
    }

    @Override
    protected void keyTyped(char character, int key) throws IOException {
        if (closing) return;
        if (binding != null) {
            bind(key);
            return;
        }
        if (key == Keyboard.KEY_ESCAPE) {
            if (Keyboard.isRepeatEvent()) return;
            if (detail != null) backFromDetail();
            else if (!search.getText().isEmpty() || search.isFocused()) clearSearch();
            else closeMenu();
            return;
        }
        if (key == Keyboard.KEY_F && isCtrlKeyDown()) {
            focusSearch();
            return;
        }
        if (key == Keyboard.KEY_TAB) {
            int current = 0;
            while (NAVIGATION[current] != page) current++;
            int direction = isShiftKeyDown() ? -1 : 1;
            changePage(NAVIGATION[(current + direction + NAVIGATION.length) % NAVIGATION.length]);
            return;
        }
        boolean movingThroughResults = searching() && (key == Keyboard.KEY_UP || key == Keyboard.KEY_DOWN);
        if (search.isFocused() && !movingThroughResults) {
            boolean hadQuery = searching();
            String before = search.getText();
            if (key == Keyboard.KEY_RETURN && !Keyboard.isRepeatEvent()) {
                search.setFocused(false);
                List<Module> matches = hadQuery ? modules() : Collections.emptyList();
                if (!matches.isEmpty()) openDetail(matches.contains(selected) ? selected : matches.get(0), null);
            } else if (search.textboxKeyTyped(character, key) && !before.equals(search.getText())) {
                if (!hadQuery && searching()) {
                    selectedBeforeSearch = selected;
                    scrollBeforeSearch = listScroll;
                }
                if (hadQuery && !searching()) restoreSearchSelection();
                else if (searching()) {
                    selected = null;
                    listScroll = 0;
                }
            }
            return;
        }
        if (profileName.isFocused() && page == Page.PROFILES && detail == null && !searching()) {
            if (key == Keyboard.KEY_RETURN && !Keyboard.isRepeatEvent()) {
                saveProfile();
            } else if (profileName.textboxKeyTyped(character, key)) {
                pendingOverwrite = null;
            }
            return;
        }
        if (mod.isMenuKey(key) && (key != Keyboard.KEY_RETURN || detail != null || !browsingModules())) {
            if (!Keyboard.isRepeatEvent()) closeMenu();
            return;
        }
        if (detail != null) {
            if (key == Keyboard.KEY_UP) setScroll(detailScroll - scrollStep);
            else if (key == Keyboard.KEY_DOWN) setScroll(detailScroll + scrollStep);
            else if (key == Keyboard.KEY_SPACE && !Keyboard.isRepeatEvent()) mod.toggle(detail, false);
            return;
        }
        if (!browsingModules()) return;
        List<Module> modules = modules();
        if (modules.isEmpty()) return;
        int index = modules.indexOf(selected);
        int rowHeight = rowHeight();
        int firstVisible = Math.min(modules.size() - 1, listScroll / rowHeight);
        int lastVisible = (listScroll + BOTTOM - BODY - 1) / rowHeight;
        if (index < firstVisible || index > lastVisible) index = firstVisible;
        switch (key) {
            case Keyboard.KEY_UP:
                index = Math.max(0, index - 1);
                break;
            case Keyboard.KEY_DOWN:
                index = Math.min(modules.size() - 1, index + 1);
                break;
            case Keyboard.KEY_RETURN:
                if (!Keyboard.isRepeatEvent()) openDetail(modules.get(index), null);
                return;
            case Keyboard.KEY_SPACE:
                if (!Keyboard.isRepeatEvent()) mod.toggle(modules.get(index), false);
                return;
            default:
                return;
        }
        selected = modules.get(index);
        int row = index * rowHeight;
        setScroll(Math.min(row, Math.max(listScroll, row + rowHeight - (BOTTOM - BODY))));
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
