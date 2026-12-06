package dev.range.practice;

import dev.range.practice.Controls.HudAccent;
import dev.range.practice.Controls.HudLayout;
import dev.range.practice.PracticeHud.Box;
import dev.range.practice.PracticeHud.Widget;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.MathHelper;
import org.lwjgl.input.Keyboard;

final class HudScreen extends GuiScreen {
    private static final int PANEL_WIDTH = 294;
    private static final int RESET_X = 176;
    private static final int DONE_X = 242;
    private static final int FIELD_X = 96;
    private static final int TRACK_WIDTH = 138;
    private static final int SIZE_Y = 25;
    private static final int BACKGROUND_Y = 46;
    private static final int ACCENT_Y = 68;
    private static final int VISIBILITY_Y = 87;
    private static final int TITLE_X = 187;
    private static final int TOGGLE_WIDTH = 85;
    private static final int HANDLE_SIZE = 8;
    private static final Widget[] WIDGETS = Widget.values();

    private enum Drag { MOVE, RESIZE, SIZE, BACKGROUND }

    private final RangePractice mod;
    private final ConsoleScreen parent;
    private final Box[] preview = new Box[WIDGETS.length];
    private Widget selected;
    private Drag dragging;
    private Box resizeStart;
    private int anchorX;
    private int anchorY;
    private int startSize;
    private boolean confirmReset;
    private boolean dirty;

    HudScreen(RangePractice mod, ConsoleScreen parent) {
        this.mod = mod;
        this.parent = parent;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawRect(0, 0, width, height, 0x42090a0e);
        mod.hud.draw(width, height, preview);
        if (selected != null) {
            Box box = preview[selected.ordinal()];
            RangeUi.corners(box.x, box.y, box.width, box.height, 5, 1, RangeUi.PRIMARY);
            int x = box.x + box.width - HANDLE_SIZE;
            int y = box.y + box.height - HANDLE_SIZE;
            RangeUi.rounded(x, y, HANDLE_SIZE, HANDLE_SIZE, 2, RangeUi.PRIMARY);
            RangeUi.rounded(x + 2, y + 5, 4, 1, 0, RangeUi.SURFACE);
            RangeUi.rounded(x + 5, y + 2, 1, 4, 0, RangeUi.SURFACE);
        }
        if (dragging == null && !inPanel(mouseX, mouseY)) {
            Widget hovered = widgetAt(mouseX, mouseY);
            if (hovered != null && hovered != selected) {
                Box box = preview[hovered.ordinal()];
                RangeUi.corners(box.x, box.y, box.width, box.height, 5, 1, RangeUi.alpha(RangeUi.PRIMARY, 145));
            }
        }
        drawPanel(RangeUi.font(mc), mouseX, mouseY);
    }

    private void drawPanel(FontRenderer font, int mouseX, int mouseY) {
        int left = panelLeft();
        int top = panelTop();
        int panelHeight = height - top - 6;
        RangeUi.rounded(left, top, PANEL_WIDTH, panelHeight, 8, 0xf91b1e25);
        RangeUi.outline(left, top, PANEL_WIDTH, panelHeight, 8, 1, 0xff343843);
        String title = confirmReset ? "Reset all HUD settings?" : selected == null ? "Select a widget to edit" : selected.label();
        PracticeHud.text(font, title, left + 10, top + 8, RangeUi.TEXT);
        button(font, left + RESET_X, top + 4, 61,
            confirmReset ? "Confirm" : selected == null ? "Reset all" : "Reset widget", mouseX, mouseY, false);
        button(font, left + DONE_X, top + 4, 46, confirmReset ? "Cancel" : "Done", mouseX, mouseY, true);
        if (selected == null || confirmReset) return;

        HudLayout layout = layout();
        RangeUi.rounded(left + 10, top + 24, PANEL_WIDTH - 20, 1, 0, 0xff343843);
        slider(font, "Size", left, top + SIZE_Y, layout.size, HudLayout.MIN_SIZE, HudLayout.MAX_SIZE);
        slider(font, "Background", left, top + BACKGROUND_Y, layout.background, 0, 100);
        PracticeHud.text(font, "Accent", left + 10, top + ACCENT_Y + 2, RangeUi.TEXT);
        for (HudAccent accent : HudAccent.values()) {
            int x = left + FIELD_X + accent.ordinal() * 23;
            RangeUi.rounded(x, top + ACCENT_Y + 1, 17, 14, 3, 0xff343843);
            RangeUi.rounded(x + 3, top + ACCENT_Y + 4, 11, 8, 2, accent.color);
            if (accent == layout.accent || over(mouseX, mouseY, x, top + ACCENT_Y, 17, 17)) {
                RangeUi.outline(x, top + ACCENT_Y + 1, 17, 14, 3, 1, RangeUi.TEXT);
            }
        }
        int hoveredAccent = accentAt(mouseX - left, mouseY - top);
        String name = hoveredAccent < 0 ? layout.accent.label : HudAccent.values()[hoveredAccent].label;
        right(font, name, left + PANEL_WIDTH - 10, top + ACCENT_Y + 2);
        toggle(font, left + FIELD_X, top + VISIBILITY_Y, selected == Widget.TARGET ? "Show avatar" : "Show icon",
            layout.showIcon, mouseX, mouseY);
        if (selected != Widget.MODULES) {
            toggle(font, left + TITLE_X, top + VISIBILITY_Y, selected == Widget.TARGET ? "Show name" : "Show title",
                layout.showTitle, mouseX, mouseY);
        }
    }

    private void slider(FontRenderer font, String label, int left, int y, int value, int min, int max) {
        PracticeHud.text(font, label, left + 10, y + 5, RangeUi.TEXT);
        int track = left + FIELD_X;
        float length = TRACK_WIDTH * (value - min) / (float) (max - min);
        int accent = layout().accent.color;
        RangeUi.rounded(track, y + 10, TRACK_WIDTH, 3, 1.5f, 0xff393f4d);
        RangeUi.rounded(track, y + 10, length, 3, 1.5f, accent);
        RangeUi.rounded(track + length - 3, y + 8, 7, 7, 3.5f, accent);
        right(font, value + "%", left + PANEL_WIDTH - 10, y + 5);
    }

    private void button(FontRenderer font, int x, int y, int w, String label, int mouseX, int mouseY, boolean primary) {
        boolean hover = over(mouseX, mouseY, x, y, w, 17);
        RangeUi.rounded(x, y, w, 17, 4, hover ? 0xff404753 : primary ? 0xff354467 : 0xff2b2f3a);
        PracticeHud.text(font, label, x + (w - font.getStringWidth(label)) / 2, y + (17 - font.FONT_HEIGHT) / 2,
            RangeUi.TEXT);
    }

    private void right(FontRenderer font, String text, int x, int y) {
        PracticeHud.text(font, text, x - font.getStringWidth(text), y, RangeUi.MUTED);
    }

    private void toggle(FontRenderer font, int x, int y, String label, boolean checked, int mouseX, int mouseY) {
        boolean hover = over(mouseX, mouseY, x, y, TOGGLE_WIDTH, 17);
        RangeUi.rounded(x, y, TOGGLE_WIDTH, 17, 4, hover ? 0xff404753 : 0xff2b2f3a);
        RangeUi.outline(x + 6, y + 4, 9, 9, 2, 1, checked ? RangeUi.PRIMARY : RangeUi.MUTED);
        if (checked) RangeUi.rounded(x + 8, y + 6, 5, 5, 1, RangeUi.PRIMARY);
        PracticeHud.text(font, label, x + 20, y + (17 - font.FONT_HEIGHT) / 2, RangeUi.TEXT);
    }

    private int panelLeft() {
        return (width - PANEL_WIDTH) / 2;
    }

    private int panelTop() {
        return height - (selected == null || confirmReset ? 33 : 115);
    }

    private boolean inPanel(int x, int y) {
        return over(x, y, panelLeft(), panelTop(), PANEL_WIDTH, height - panelTop() - 6);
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
        confirmReset = false;
        Widget hit = widgetAt(mouseX, mouseY);
        boolean wasSelected = hit == selected;
        selected = hit;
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
        if (over(x, y, DONE_X, 4, 46, 17)) {
            finishOrCancel();
        } else if (over(x, y, RESET_X, 4, 61, 17)) {
            if (confirmReset || selected == null) {
                resetAll();
            } else {
                mod.controls.hudLayouts.put(selected, new HudLayout(selected));
                dirty = true;
                saveChanges();
            }
        } else if (selected != null && !confirmReset) {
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
            } else {
                int accent = accentAt(x, y);
                if (accent >= 0) {
                    layout().accent = HudAccent.values()[accent];
                    dirty = true;
                    saveChanges();
                }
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
            finishOrCancel();
        } else if (key == Keyboard.KEY_R && !Keyboard.isRepeatEvent()) {
            resetAll();
        } else if (key == Keyboard.KEY_TAB && dragging == null && !confirmReset) {
            int next = selected == null ? 0 : (selected.ordinal() + 1) % WIDGETS.length;
            selected = WIDGETS[next];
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
