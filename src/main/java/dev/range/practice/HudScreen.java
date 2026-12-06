package dev.range.practice;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;

import java.io.IOException;

final class HudScreen extends GuiScreen {
    private static final int TOOLBAR_WIDTH = 260;
    private static final int RESET_X = 138;
    private static final int DONE_X = 207;
    private final RangePractice mod;
    private final ConsoleScreen parent;
    private PracticeHud.Widget dragging;
    private int offsetX;
    private int offsetY;
    private boolean confirmReset;

    HudScreen(RangePractice mod, ConsoleScreen parent) {
        this.mod = mod;
        this.parent = parent;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawRect(0, 0, width, height, 0x42090a0e);
        mod.hud.draw(width, height, true);
        for (PracticeHud.Widget widget : PracticeHud.Widget.values()) {
            PracticeHud.Box box = mod.hud.editBox(widget, width, height);
            if (widget == dragging || box.contains(mouseX, mouseY)) {
                int tint = RangeUi.alpha(RangeUi.PRIMARY, widget == dragging ? 255 : 150);
                RangeUi.corners(box.x, box.y, box.width, box.height, 6, 1, tint);
            }
        }
        FontRenderer font = RangeUi.font(mc);
        int left = toolbarLeft();
        int top = height - 33;
        RangeUi.hudCard(left, top, TOOLBAR_WIDTH, 27, 10);
        PracticeHud.text(font, confirmReset ? "Reset all positions?" : "Drag widgets to move", left + 8, top + 7, RangeUi.MUTED);
        toolbarButton(font, left + RESET_X, top + 3, 65, confirmReset ? "Confirm" : "Reset", mouseX, mouseY, false);
        toolbarButton(font, left + DONE_X, top + 3, 49, confirmReset ? "Cancel" : "Done", mouseX, mouseY, true);
    }

    private void toolbarButton(FontRenderer font, int x, int y, int w, String text, int mouseX, int mouseY, boolean primary) {
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 21;
        RangeUi.rounded(x, y, w, 21, 7, hover ? RangeUi.HIGHEST : primary ? RangeUi.PRIMARY_CONTAINER : RangeUi.HIGH);
        PracticeHud.text(font, text, x + (w - font.getStringWidth(text)) / 2, y + (21 - font.FONT_HEIGHT) / 2,
            primary ? RangeUi.ON_PRIMARY_CONTAINER : RangeUi.TEXT);
    }

    private int toolbarLeft() { return (width - TOOLBAR_WIDTH) / 2; }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
        if (button != 0) {
            return;
        }
        int localX = mouseX - toolbarLeft();
        if (mouseY >= height - 33 && mouseY < height - 6 && localX >= 0 && localX < TOOLBAR_WIDTH) {
            if (localX >= DONE_X) finishOrCancel();
            else if (localX >= RESET_X) reset();
            return;
        }
        confirmReset = false;
        PracticeHud.Widget[] widgets = PracticeHud.Widget.values();
        for (int i = widgets.length - 1; i >= 0; i--) {
            PracticeHud.Box box = mod.hud.editBox(widgets[i], width, height);
            if (box.contains(mouseX, mouseY)) {
                dragging = widgets[i];
                offsetX = mouseX - box.x;
                offsetY = mouseY - box.y;
                return;
            }
        }
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int button, long elapsed) {
        if (dragging != null) {
            mod.hud.move(dragging, width, height, mouseX - offsetX, mouseY - offsetY);
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        if (dragging != null) {
            dragging = null;
            mod.save();
        }
    }

    @Override
    protected void keyTyped(char character, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE) {
            finishOrCancel();
        } else if (key == Keyboard.KEY_R && !Keyboard.isRepeatEvent()) {
            reset();
        }
    }

    private void finishOrCancel() {
        if (confirmReset) confirmReset = false;
        else mc.displayGuiScreen(parent);
    }

    private void reset() {
        if (confirmReset) {
            mod.controls.resetHudPositions();
            mod.save();
        }
        confirmReset = !confirmReset;
    }

    @Override
    public void onGuiClosed() {
        mod.save();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return true;
    }
}
