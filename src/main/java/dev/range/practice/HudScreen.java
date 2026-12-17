package dev.range.practice;

import dev.range.practice.Controls.HudAccent;
import dev.range.practice.Controls.HudFont;
import dev.range.practice.Controls.HudLayout;
import dev.range.practice.Controls.Module;
import dev.range.practice.Controls.TargetPart;
import dev.range.practice.PracticeHud.Box;
import dev.range.practice.PracticeHud.Widget;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.MathHelper;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;

import java.util.ArrayList;
import java.util.List;

final class HudScreen extends GuiScreen {
    private static final int PANEL_WIDTH = 294;
    private static final int RESET_X = 176;
    private static final int DONE_X = 242;
    private static final int FIELD_X = 96;
    private static final int TRACK_WIDTH = 138;
    private static final int SIZE_Y = 25;
    private static final int BACKGROUND_Y = 46;
    private static final int ACCENT_Y = 68;
    private static final int CUSTOM_ACCENT_X = 211;
    private static final int CUSTOM_ACCENT_WIDTH = 69;
    private static final int VISIBILITY_Y = 87;
    private static final int BORDER_Y = 107;
    private static final int TITLE_X = 187;
    private static final int FONT_Y = 127;
    private static final int ENTRY_TOP = 49;
    private static final int ENTRY_STEP = 19;
    private static final int ENTRY_MENU_X = 157;
    private static final int ENTRY_HUD_X = 225;
    private static final int ENTRY_TOGGLE_WIDTH = 59;
    private static final int TOGGLE_WIDTH = 85;
    private static final int WIDGETS_X = 109;
    private static final int WIDGETS_WIDTH = 61;
    private static final int PICKER_COLUMNS = 3;
    private static final int PICKER_WIDTH = 88;
    private static final int PICKER_GAP = 5;
    private static final int PICKER_TOP = 27;
    private static final int PICKER_ROW = 19;
    private static final int DETAILS_X = 10;
    private static final int DETAILS_WIDTH = 61;
    private static final int PARTS_Y = 49;
    private static final int PART_WIDTH = 131;
    private static final int PART_STEP_X = 142;
    private static final int PART_STEP_Y = 20;
    private static final int HANDLE_SIZE = 8;
    private static final Widget[] WIDGETS = Widget.values();
    private static final TargetPart[] TARGET_PARTS = TargetPart.values();
    private static final HudFont[] FONTS = HudFont.values();

    private enum Drag { MOVE, RESIZE, SIZE, BACKGROUND, AVATAR_FRAME }

    private final RangePractice mod;
    private final ConsoleScreen parent;
    private final Box[] preview = new Box[WIDGETS.length];
    private final List<Widget> enabledWidgets = new ArrayList<>();
    private final List<Module> entries = new ArrayList<>();
    private int entryPage;
    private boolean editingEntries;
    private boolean activeEntriesOnly = true;
    private Widget selected;
    private Drag dragging;
    private Box resizeStart;
    private int anchorX;
    private int anchorY;
    private int startSize;
    private boolean confirmReset;
    private boolean targetDetails;
    private boolean choosingWidget;
    private boolean dirty;

    HudScreen(RangePractice mod, ConsoleScreen parent) {
        this.mod = mod;
        this.parent = parent;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawRect(0, 0, width, height, RangeUi.alpha(0x090a0e, mod.controls.backdropOpacity * 123 / 100));
        if (dragging != null) {
            int guide = RangeUi.alpha(mod.controls.accentColor(), 100);
            drawRect(width / 2, 0, width / 2 + 1, height, guide);
            drawRect(0, height / 2, width, height / 2 + 1, guide);
        }
        enabledWidgets.clear();
        for (Widget widget : WIDGETS) {
            if (mod.hud.enabled(widget)) enabledWidgets.add(widget);
        }
        if (!enabledWidgets.contains(selected)) {
            selected = null;
            dragging = null;
            targetDetails = false;
        }
        if (editingEntries) refreshEntries();
        mod.hud.draw(width, height, preview, selected);
        if (selected != null) {
            Box box = preview[selected.ordinal()];
            RangeUi.corners(box.x, box.y, box.width, box.height, 5, 1, mod.controls.accentColor());
            int x = box.x + box.width - HANDLE_SIZE;
            int y = box.y + box.height - HANDLE_SIZE;
            RangeUi.rounded(x, y, HANDLE_SIZE, HANDLE_SIZE, 2, mod.controls.accentColor());
            RangeUi.rounded(x + 2, y + 5, 4, 1, 0, RangeUi.SURFACE);
            RangeUi.rounded(x + 5, y + 2, 1, 4, 0, RangeUi.SURFACE);
        }
        if (!choosingWidget && !editingEntries && dragging == null && !inPanel(mouseX, mouseY)) {
            Widget hovered = widgetAt(mouseX, mouseY);
            if (hovered != null && hovered != selected) {
                Box box = preview[hovered.ordinal()];
                RangeUi.corners(box.x, box.y, box.width, box.height, 5, 1, RangeUi.alpha(mod.controls.accentColor(), 145));
            }
        }
        drawPanel(mod.controls.minecraftGuiFont ? mc.fontRendererObj : RangeUi.font(mc), mouseX, mouseY);
    }

    private void drawPanel(FontRenderer font, int mouseX, int mouseY) {
        int left = panelLeft();
        int top = panelTop();
        RangeUi.panel(left, top, PANEL_WIDTH, panelHeight(), mod.controls.panelOpacity, mod.controls.accentColor());
        String title = confirmReset ? "Reset all HUD settings?"
            : editingEntries ? "Module visibility"
            : choosingWidget ? "Choose a widget" : selected == null ? "HUD Editor" : selected.label();
        int titleWidth = confirmReset ? RESET_X - 15 : WIDGETS_X - 12;
        PracticeHud.text(font, font.trimStringToWidth(title, titleWidth), left + 10, top + 8, RangeUi.TEXT);
        if (editingEntries) {
            button(font, left + DONE_X, top + 4, 46, "Back", mouseX, mouseY, true);
            drawEntries(font, left, top, mouseX, mouseY);
            return;
        }
        if (!confirmReset) {
            button(font, left + WIDGETS_X, top + 4, WIDGETS_WIDTH, choosingWidget ? "Back" : "Widgets", mouseX, mouseY, false);
        }
        button(font, left + RESET_X, top + 4, 61,
            confirmReset ? "Confirm" : choosingWidget ? "Reset all" : selected == null ? "Modules" : "Reset widget", mouseX, mouseY, false);
        button(font, left + DONE_X, top + 4, 46, confirmReset ? "Cancel" : "Done", mouseX, mouseY, true);
        if (confirmReset) return;
        if (choosingWidget) {
            for (int i = 0; i < enabledWidgets.size(); i++) {
                Widget widget = enabledWidgets.get(i);
                int x = left + pickerX(i);
                int y = top + pickerY(i);
                String label = widget.label();
                if (!mod.controls.hudLayouts.get(widget).visible) label = "× " + label;
                button(font, x, y, PICKER_WIDTH, font.trimStringToWidth(label, PICKER_WIDTH - 8),
                    mouseX, mouseY, selected == widget);
            }
            if (enabledWidgets.isEmpty()) {
                PracticeHud.text(font, "Enable a HUD module in Render.", left + 10, top + PICKER_TOP + 4, RangeUi.MUTED);
            }
            return;
        }
        if (selected == null) return;
        if (selected == Widget.TARGET) {
            button(font, left + DETAILS_X, top + detailsToggleY(), DETAILS_WIDTH, targetDetails ? "Style" : "Parts", mouseX, mouseY, false);
        } else if (selected == Widget.MODULES) {
            button(font, left + DETAILS_X, top + VISIBILITY_Y, DETAILS_WIDTH, "Entries", mouseX, mouseY, false);
        }

        HudLayout layout = layout();
        RangeUi.rounded(left + 10, top + 24, PANEL_WIDTH - 20, 1, 0, RangeUi.OUTLINE_VARIANT);
        if (targetDetails) {
            slider(font, "Avatar frame", left, top + SIZE_Y, layout.avatarFrame, 0, 100);
            for (TargetPart part : TARGET_PARTS) {
                toggle(font, left + partX(part), top + partY(part), PART_WIDTH, part.label,
                    layout.targetParts.contains(part), mouseX, mouseY);
            }
            return;
        }
        slider(font, "Size", left, top + SIZE_Y, layout.size, HudLayout.MIN_SIZE, HudLayout.MAX_SIZE);
        slider(font, "Background", left, top + BACKGROUND_Y, layout.background, 0, 100);
        for (HudAccent accent : HudAccent.values()) {
            int x = left + FIELD_X + accent.ordinal() * 23;
            RangeUi.rounded(x, top + ACCENT_Y + 1, 17, 14, 3, RangeUi.OUTLINE_VARIANT);
            int tint = accent == HudAccent.DEFAULT ? mod.controls.accentColor() : accent.color;
            RangeUi.rounded(x + 3, top + ACCENT_Y + 4, 11, 8, 2, tint);
            if ((layout.customAccent == null && accent == layout.accent) || over(mouseX, mouseY, x, top + ACCENT_Y, 17, 17)) {
                RangeUi.outline(x, top + ACCENT_Y + 1, 17, 14, 3, 1, RangeUi.TEXT);
            }
        }
        int hoveredAccent = accentAt(mouseX - left, mouseY - top);
        button(font, left + CUSTOM_ACCENT_X, top + ACCENT_Y, CUSTOM_ACCENT_WIDTH, "Custom", mouseX, mouseY,
            layout.customAccent != null);
        if (layout.customAccent != null) {
            RangeUi.rounded(left + CUSTOM_ACCENT_X + 6, top + ACCENT_Y + 5, 7, 7, 2, layout.customAccent);
        }
        String accentLabel = hoveredAccent >= 0 ? HudAccent.values()[hoveredAccent].label
            : layout.customAccent == null ? layout.accent.label : "Custom";
        PracticeHud.text(font, "Accent · " + accentLabel, left + 10, top + ACCENT_Y + 2, RangeUi.TEXT);
        toggle(font, left + FIELD_X, top + VISIBILITY_Y, TOGGLE_WIDTH, selected == Widget.TARGET ? "Show avatar" : "Show icon",
            layout.showIcon, mouseX, mouseY);
        if (selected != Widget.MODULES) {
            toggle(font, left + TITLE_X, top + VISIBILITY_Y, TOGGLE_WIDTH, selected == Widget.TARGET ? "Show name" : "Show title",
                layout.showTitle, mouseX, mouseY);
        }
        toggle(font, left + FIELD_X, top + BORDER_Y, TOGGLE_WIDTH, "Show border", layout.showBorder, mouseX, mouseY);
        toggle(font, left + TITLE_X, top + BORDER_Y, TOGGLE_WIDTH, "Show in game", layout.visible, mouseX, mouseY);
        PracticeHud.text(font, "Font", left + 10, top + FONT_Y + 4, RangeUi.TEXT);
        for (HudFont choice : FONTS) {
            button(font, left + fontX(choice), top + FONT_Y, 59, choice.label, mouseX, mouseY, layout.font == choice);
        }
    }

    private static int fontX(HudFont font) {
        return FIELD_X + font.ordinal() * 63;
    }

    private void refreshEntries() {
        entries.clear();
        for (Module module : Module.values()) {
            if (module.included() && (!activeEntriesOnly || mod.controls.active(module))) {
                entries.add(module);
            }
        }
        entries.sort((first, second) -> first.label.compareToIgnoreCase(second.label));
        entryPage = Math.min(entryPage, entryPages() - 1);
    }

    private int entryRows() {
        return Math.min(8, Math.max(1, (height - ENTRY_TOP - 16) / ENTRY_STEP));
    }

    private int entryPages() {
        return Math.max(1, (entries.size() + entryRows() - 1) / entryRows());
    }

    private void drawEntries(FontRenderer font, int left, int top, int mouseX, int mouseY) {
        button(font, left + 10, top + 26, 71, activeEntriesOnly ? "Active" : "All modules", mouseX, mouseY, true);
        if (entryPages() > 1) {
            button(font, left + 86, top + 26, 17, "<", mouseX, mouseY, false);
            String page = (entryPage + 1) + "/" + entryPages();
            PracticeHud.text(font, page, left + 116 - font.getStringWidth(page) / 2, top + 30, RangeUi.MUTED);
            button(font, left + 132, top + 26, 17, ">", mouseX, mouseY, false);
        }
        PracticeHud.text(font, "Main menu", left + ENTRY_MENU_X + 29 - font.getStringWidth("Main menu") / 2, top + 31, RangeUi.MUTED);
        PracticeHud.text(font, "HUD list", left + ENTRY_HUD_X + 27 - font.getStringWidth("HUD list") / 2, top + 31, RangeUi.MUTED);
        if (entries.isEmpty()) {
            PracticeHud.text(font, "No active modules", left + 10, top + ENTRY_TOP + 4, RangeUi.MUTED);
        }
        int start = entryPage * entryRows();
        for (int index = start; index < Math.min(entries.size(), start + entryRows()); index++) {
            Module module = entries.get(index);
            int y = top + ENTRY_TOP + (index - start) * ENTRY_STEP;
            PracticeHud.text(font, font.trimStringToWidth(module.label, ENTRY_MENU_X - 16), left + 10, y + 4,
                mod.controls.active(module) ? RangeUi.TEXT : RangeUi.MUTED);
            boolean locked = mod.controls.locked.get(module);
            entryToggle(font, left + ENTRY_MENU_X, y, !mod.controls.hiddenMenuEntries.contains(module), locked, mouseX, mouseY);
            if (module.hasHudEntry()) {
                entryToggle(font, left + ENTRY_HUD_X, y, !mod.controls.hiddenHudEntries.contains(module), locked, mouseX, mouseY);
            }
        }
    }

    private void entryToggle(FontRenderer font, int x, int y, boolean shown, boolean locked, int mouseX, int mouseY) {
        String label = shown ? "Shown" : "Hidden";
        if (locked) {
            PracticeHud.text(font, label, x + (ENTRY_TOGGLE_WIDTH - font.getStringWidth(label)) / 2, y + 4, RangeUi.MUTED);
        } else {
            button(font, x, y, ENTRY_TOGGLE_WIDTH, label, mouseX, mouseY, shown);
        }
    }

    private void entryClick(int x, int y) {
        if (over(x, y, DONE_X, 4, 46, 17)) {
            editingEntries = false;
        } else if (over(x, y, 10, 26, 71, 17)) {
            activeEntriesOnly = !activeEntriesOnly;
            entryPage = 0;
        } else if (entryPages() > 1 && over(x, y, 86, 26, 17, 17)) {
            entryPage = Math.max(0, entryPage - 1);
        } else if (entryPages() > 1 && over(x, y, 132, 26, 17, 17)) {
            entryPage = Math.min(entryPages() - 1, entryPage + 1);
        } else if (y >= ENTRY_TOP) {
            int row = (y - ENTRY_TOP) / ENTRY_STEP;
            int index = entryPage * entryRows() + row;
            if (row >= entryRows() || index >= entries.size()) return;
            Module module = entries.get(index);
            if (mod.controls.locked.get(module)) return;
            int rowY = ENTRY_TOP + row * ENTRY_STEP;
            if (over(x, y, ENTRY_MENU_X, rowY, ENTRY_TOGGLE_WIDTH, 17)) {
                if (!mod.controls.hiddenMenuEntries.remove(module)) mod.controls.hiddenMenuEntries.add(module);
                dirty = true;
            } else if (module.hasHudEntry() && over(x, y, ENTRY_HUD_X, rowY, ENTRY_TOGGLE_WIDTH, 17)) {
                if (!mod.controls.hiddenHudEntries.remove(module)) mod.controls.hiddenHudEntries.add(module);
                dirty = true;
            }
        }
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        if (!editingEntries) return;
        int wheel = Mouse.getEventDWheel();
        int x = Mouse.getEventX() * width / mc.displayWidth;
        int y = height - Mouse.getEventY() * height / mc.displayHeight - 1;
        if (wheel != 0 && inPanel(x, y)) {
            entryPage = MathHelper.clamp_int(entryPage - Integer.signum(wheel), 0, entryPages() - 1);
        }
    }

    private int detailsToggleY() {
        return targetDetails ? 128 : VISIBILITY_Y;
    }

    private static int pickerX(int index) {
        return 10 + index % PICKER_COLUMNS * (PICKER_WIDTH + PICKER_GAP);
    }

    private static int pickerY(int index) {
        return PICKER_TOP + index / PICKER_COLUMNS * PICKER_ROW;
    }

    private static int partX(TargetPart part) {
        return 10 + (part.ordinal() % 2) * PART_STEP_X;
    }

    private static int partY(TargetPart part) {
        return PARTS_Y + (part.ordinal() / 2) * PART_STEP_Y;
    }

    private void slider(FontRenderer font, String label, int left, int y, int value, int min, int max) {
        PracticeHud.text(font, label, left + 10, y + 5, RangeUi.TEXT);
        int track = left + FIELD_X;
        float length = TRACK_WIDTH * (value - min) / (float) (max - min);
        int accent = layout().accentColor(mod.controls);
        RangeUi.rounded(track, y + 10, TRACK_WIDTH, 3, 1.5f, RangeUi.HIGHEST);
        RangeUi.rounded(track, y + 10, length, 3, 1.5f, accent);
        RangeUi.rounded(track + length - 3, y + 8, 7, 7, 3.5f, accent);
        right(font, value + "%", left + PANEL_WIDTH - 10, y + 5);
    }

    private void button(FontRenderer font, int x, int y, int w, String label, int mouseX, int mouseY, boolean primary) {
        boolean hover = over(mouseX, mouseY, x, y, w, 17);
        int fill = hover ? RangeUi.HIGHEST : RangeUi.HIGH;
        RangeUi.rounded(x, y, w, 17, 4, surface(primary ? RangeUi.mix(fill, mod.controls.accentColor(), .3f) : fill));
        PracticeHud.text(font, label, x + (w - font.getStringWidth(label)) / 2, y + (17 - font.FONT_HEIGHT) / 2,
            RangeUi.TEXT);
    }

    private void right(FontRenderer font, String text, int x, int y) {
        PracticeHud.text(font, text, x - font.getStringWidth(text), y, RangeUi.MUTED);
    }

    private void toggle(FontRenderer font, int x, int y, int width, String label, boolean checked, int mouseX, int mouseY) {
        boolean hover = over(mouseX, mouseY, x, y, width, 17);
        RangeUi.rounded(x, y, width, 17, 4, surface(hover ? RangeUi.HIGHEST : RangeUi.HIGH));
        RangeUi.outline(x + 6, y + 4, 9, 9, 2, 1, checked ? mod.controls.accentColor() : RangeUi.MUTED);
        if (checked) RangeUi.rounded(x + 8, y + 6, 5, 5, 1, mod.controls.accentColor());
        PracticeHud.text(font, label, x + 20, y + (17 - font.FONT_HEIGHT) / 2, RangeUi.TEXT);
    }

    private int surface(int color) {
        return RangeUi.alpha(color, mod.controls.panelOpacity * 255 / 100);
    }

    private int panelLeft() {
        return (width - PANEL_WIDTH) / 2;
    }

    private int panelTop() {
        int bottom = height - panelHeight() - 6;
        if (selected == null || confirmReset || choosingWidget || editingEntries) return bottom;
        Box box = preview[selected.ordinal()];
        if (box != null && box.y >= panelHeight() + 6 && box.y + box.height > bottom
            && box.x < panelLeft() + PANEL_WIDTH && box.x + box.width > panelLeft()) {
            return 6;
        }
        return bottom;
    }

    private int panelHeight() {
        if (confirmReset) return 27;
        if (editingEntries) return ENTRY_TOP + Math.max(1, Math.min(entries.size(), entryRows())) * ENTRY_STEP + 5;
        if (choosingWidget) return pickerY(Math.max(0, enabledWidgets.size() - 1)) + PICKER_ROW + 5;
        if (selected == null) return 27;
        return targetDetails ? 152 : 150;
    }

    private boolean inPanel(int x, int y) {
        return over(x, y, panelLeft(), panelTop(), PANEL_WIDTH, panelHeight());
    }

    private static boolean over(int mouseX, int mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    private Widget widgetAt(int x, int y) {
        if (selected != null && contains(preview[selected.ordinal()], x, y)) return selected;
        for (int i = WIDGETS.length - 1; i >= 0; i--) {
            if (contains(preview[i], x, y)) return WIDGETS[i];
        }
        return null;
    }

    private static boolean contains(Box box, int x, int y) {
        return box != null && box.contains(x, y);
    }

    private HudLayout layout() {
        return mod.controls.hudLayouts.get(selected);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        if (button != 0) return;
        if (inPanel(mouseX, mouseY)) {
            panelClick(mouseX - panelLeft(), mouseY - panelTop());
            return;
        }
        if (choosingWidget) {
            choosingWidget = false;
            return;
        }
        if (editingEntries) return;
        confirmReset = false;
        Widget hit = widgetAt(mouseX, mouseY);
        boolean wasSelected = hit == selected;
        selected = hit;
        if (!wasSelected) targetDetails = false;
        if (hit == null) return;
        Box box = preview[hit.ordinal()];
        if (wasSelected && mouseX >= box.x + box.width - HANDLE_SIZE && mouseY >= box.y + box.height - HANDLE_SIZE) {
            dragging = Drag.RESIZE;
            resizeStart = box;
            startSize = layout().size;
            anchorX = mouseX;
            anchorY = mouseY;
        } else {
            dragging = Drag.MOVE;
            anchorX = mouseX - box.x;
            anchorY = mouseY - box.y;
        }
    }

    private void panelClick(int x, int y) {
        if (editingEntries) {
            entryClick(x, y);
        } else if (over(x, y, DONE_X, 4, 46, 17)) {
            finishOrCancel();
        } else if (!confirmReset && over(x, y, WIDGETS_X, 4, WIDGETS_WIDTH, 17)) {
            choosingWidget = !choosingWidget;
        } else if (over(x, y, RESET_X, 4, 61, 17)) {
            if (confirmReset || choosingWidget) {
                choosingWidget = false;
                resetAll();
            } else if (selected == null) {
                editingEntries = true;
            } else {
                mod.controls.hudLayouts.put(selected, new HudLayout(selected));
                dirty = true;
                saveChanges();
            }
        } else if (choosingWidget) {
            for (int i = 0; i < enabledWidgets.size(); i++) {
                if (over(x, y, pickerX(i), pickerY(i), PICKER_WIDTH, 17)) {
                    selected = enabledWidgets.get(i);
                    choosingWidget = targetDetails = false;
                    break;
                }
            }
        } else if (selected != null && !confirmReset) {
            if (selected == Widget.TARGET && over(x, y, DETAILS_X, detailsToggleY(), DETAILS_WIDTH, 17)) {
                targetDetails = !targetDetails;
                return;
            }
            if (selected == Widget.MODULES && over(x, y, DETAILS_X, VISIBILITY_Y, DETAILS_WIDTH, 17)) {
                editingEntries = true;
                return;
            }
            if (targetDetails) {
                targetPartClick(x, y);
                return;
            }
            if (over(x, y, FIELD_X - 5, SIZE_Y, TRACK_WIDTH + 10, 21)) {
                dragging = Drag.SIZE;
                updateSlider(x);
            } else if (over(x, y, FIELD_X - 5, BACKGROUND_Y, TRACK_WIDTH + 10, 21)) {
                dragging = Drag.BACKGROUND;
                updateSlider(x);
            } else if (over(x, y, FIELD_X, VISIBILITY_Y, TOGGLE_WIDTH, 17)) {
                layout().showIcon = !layout().showIcon;
                dirty = true;
            } else if (selected != Widget.MODULES && over(x, y, TITLE_X, VISIBILITY_Y, TOGGLE_WIDTH, 17)) {
                layout().showTitle = !layout().showTitle;
                dirty = true;
            } else if (over(x, y, FIELD_X, BORDER_Y, TOGGLE_WIDTH, 17)) {
                layout().showBorder = !layout().showBorder;
                dirty = true;
            } else if (over(x, y, TITLE_X, BORDER_Y, TOGGLE_WIDTH, 17)) {
                layout().visible = !layout().visible;
                dirty = true;
            } else if (y >= FONT_Y && y < FONT_Y + 17) {
                for (HudFont font : FONTS) {
                    if (over(x, y, fontX(font), FONT_Y, 59, 17)) {
                        layout().font = font;
                        dirty = true;
                        break;
                    }
                }
            } else if (over(x, y, CUSTOM_ACCENT_X, ACCENT_Y, CUSTOM_ACCENT_WIDTH, 17)) {
                HudLayout layout = layout();
                mc.displayGuiScreen(new AccentPickerScreen(this, mod.controls, layout.accentColor(mod.controls), color -> {
                    layout.customAccent = color;
                    mod.save();
                }));
            } else {
                int accent = accentAt(x, y);
                if (accent >= 0) {
                    layout().accent = HudAccent.values()[accent];
                    layout().customAccent = null;
                    dirty = true;
                    saveChanges();
                }
            }
        }
    }

    private void targetPartClick(int x, int y) {
        if (over(x, y, FIELD_X - 5, SIZE_Y, TRACK_WIDTH + 10, 21)) {
            dragging = Drag.AVATAR_FRAME;
            updateSlider(x);
            return;
        }
        for (TargetPart part : TARGET_PARTS) {
            if (over(x, y, partX(part), partY(part), PART_WIDTH, 17)) {
                if (!layout().targetParts.remove(part)) layout().targetParts.add(part);
                dirty = true;
                return;
            }
        }
    }

    private int accentAt(int x, int y) {
        if (y < ACCENT_Y || y >= ACCENT_Y + 17 || x < FIELD_X) return -1;
        int offset = x - FIELD_X;
        int index = offset / 23;
        return index < HudAccent.values().length && offset % 23 < 17 ? index : -1;
    }

    private void updateSlider(int x) {
        float fraction = MathHelper.clamp_float((x - FIELD_X) / (float) TRACK_WIDTH, 0, 1);
        if (dragging == Drag.SIZE) {
            layout().size = HudLayout.MIN_SIZE + Math.round(fraction * (HudLayout.MAX_SIZE - HudLayout.MIN_SIZE));
        } else if (dragging == Drag.AVATAR_FRAME) {
            layout().avatarFrame = Math.round(fraction * 100);
        } else {
            layout().background = Math.round(fraction * 100);
        }
        dirty = true;
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int button, long elapsed) {
        if (dragging == null) return;
        switch (dragging) {
            case MOVE:
                mod.hud.move(selected, width, height, mouseX - anchorX, mouseY - anchorY);
                dirty = true;
                break;
            case RESIZE:
                float w = resizeStart.contentWidth;
                float h = resizeStart.contentHeight;
                float delta = ((mouseX - anchorX) * w + (mouseY - anchorY) * h) / (w * w + h * h);
                layout().size = MathHelper.clamp_int(startSize + Math.round(100 * delta), HudLayout.MIN_SIZE, HudLayout.MAX_SIZE);
                mod.hud.move(selected, width, height, resizeStart.x, resizeStart.y);
                dirty = true;
                break;
            default:
                updateSlider(mouseX - panelLeft());
                break;
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        if (state != 0) return;
        dragging = null;
        resizeStart = null;
        saveChanges();
    }

    @Override
    protected void keyTyped(char character, int key) {
        if (key == Keyboard.KEY_ESCAPE) {
            if (editingEntries) editingEntries = false;
            else if (choosingWidget) choosingWidget = false;
            else if (targetDetails && !confirmReset) targetDetails = false;
            else finishOrCancel();
        } else if (editingEntries) {
            if (key == Keyboard.KEY_LEFT) entryPage = Math.max(0, entryPage - 1);
            if (key == Keyboard.KEY_RIGHT) entryPage = Math.min(entryPages() - 1, entryPage + 1);
        } else if (key == Keyboard.KEY_R && !Keyboard.isRepeatEvent()) {
            choosingWidget = targetDetails = false;
            resetAll();
        } else if (key == Keyboard.KEY_TAB && dragging == null && !confirmReset && !enabledWidgets.isEmpty()) {
            int direction = isShiftKeyDown() ? -1 : 1;
            int current = enabledWidgets.indexOf(selected);
            int next = current < 0 ? direction < 0 ? enabledWidgets.size() - 1 : 0
                : Math.floorMod(current + direction, enabledWidgets.size());
            selected = enabledWidgets.get(next);
            choosingWidget = targetDetails = false;
        }
    }

    private void finishOrCancel() {
        if (confirmReset) confirmReset = false;
        else mc.displayGuiScreen(parent);
    }

    private void resetAll() {
        if (confirmReset) {
            dragging = null;
            mod.controls.resetHudLayouts();
            dirty = true;
            saveChanges();
        }
        confirmReset = !confirmReset;
    }

    private void saveChanges() {
        if (!dirty) return;
        mod.save();
        dirty = false;
    }

    @Override
    public void onGuiClosed() {
        saveChanges();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return true;
    }
}
