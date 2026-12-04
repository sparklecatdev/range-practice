package dev.range.practice;

import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;

import java.io.IOException;

final class HudScreen extends GuiScreen {
    private final RangePractice mod;
    private final ConsoleScreen parent;
    private PracticeHud.Widget dragging;
    private int offsetX;
    private int offsetY;

    HudScreen(RangePractice mod, ConsoleScreen parent) {
        this.mod = mod;
        this.parent = parent;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawRect(0, 0, width, height, 0x5500090C);
        drawRect(0, height - 24, width, height, ConsoleScreen.PANEL);
        drawCenteredString(fontRendererObj, "Drag widgets to move them   |   R reset   |   Esc done",
            width / 2, height - 16, ConsoleScreen.TEXT);
        mod.hud.draw(width, height, true);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
        if (button != 0) {
            return;
        }
        PracticeHud.Widget[] widgets = PracticeHud.Widget.values();
        for (int i = widgets.length - 1; i >= 0; i--) {
            PracticeHud.Box box = mod.hud.box(widgets[i], width, height);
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
            mc.displayGuiScreen(parent);
        } else if (key == Keyboard.KEY_R) {
            mod.controls.resetHudPositions();
            mod.save();
        }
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
