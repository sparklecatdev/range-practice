package dev.range.practice;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;

import java.awt.Color;
import java.util.function.IntConsumer;

final class AccentPickerScreen extends GuiScreen {
    private static final int WIDTH = 254;
    private static final int HEIGHT = 186;
    private static final int FIELD_X = 14;
    private static final int FIELD_Y = 34;
    private static final int FIELD_WIDTH = 195;
    private static final int FIELD_HEIGHT = 96;
    private static final int HUE_X = 222;
    private static final int HUE_WIDTH = 16;
    private static final int FOOTER_Y = 154;
    private static final int CANCEL_X = 133;
    private static final int APPLY_X = 188;
    private static final int BUTTON_WIDTH = 50;
    private static final int BUTTON_HEIGHT = 19;

    private enum Drag { COLOR, HUE }

    private final GuiScreen parent;
    private final IntConsumer applyColor;
    private final String title;
    private final Controls controls;
    private GuiTextField hex;
    private float hue, saturation, brightness;
    private int color;
    private Drag dragging;

    AccentPickerScreen(GuiScreen parent, Controls controls, int color, IntConsumer applyColor) {
        this(parent, controls, "Accent colour", color, applyColor);
    }

    AccentPickerScreen(GuiScreen parent, Controls controls, String title, int color, IntConsumer applyColor) {
        this.parent = parent;
        this.title = title;
        this.controls = controls;
        this.applyColor = applyColor;
        setColor(color);
    }

    @Override
    public void initGui() {
        String input = hex == null ? RangeUi.hexColor(color) : hex.getText();
        FontRenderer font = controls.minecraftGuiFont ? mc.fontRendererObj : RangeUi.font(mc);
        hex = new GuiTextField(0, font, left() + 53, top() + FOOTER_Y + 4, 67, 12);
        hex.setEnableBackgroundDrawing(false);
        hex.setMaxStringLength(7);
        hex.setText(input);
        Keyboard.enableRepeatEvents(true);
    }

    @Override
    public void updateScreen() {
        hex.updateCursorCounter();
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        int x = left();
        int y = top();
        int fx = x + FIELD_X;
        int fy = y + FIELD_Y;
        FontRenderer font = controls.minecraftGuiFont ? mc.fontRendererObj : RangeUi.font(mc);
        int border = 0xff424750;
        drawRect(0, 0, width, height, RangeUi.alpha(0x090a0e, controls.backdropOpacity * 255 / 100));
        RangeUi.rounded(x, y, WIDTH, HEIGHT, 9, RangeUi.alpha(0x1b1e25, controls.panelOpacity * 255 / 100));
        RangeUi.outline(x, y, WIDTH, HEIGHT, 9, 1, border);
        PracticeHud.text(font, "§l" + title, x + 14, y + 11, RangeUi.TEXT);

        int base = Color.HSBtoRGB(hue, 1, 1);
        RangeUi.gradient(fx, fy, FIELD_WIDTH, FIELD_HEIGHT, 0xffffffff, base, base, 0xffffffff);
        RangeUi.gradient(fx, fy, FIELD_WIDTH, FIELD_HEIGHT, 0, 0, 0xff000000, 0xff000000);
        RangeUi.outline(fx - 1, fy - 1, FIELD_WIDTH + 2, FIELD_HEIGHT + 2, 0, 1, border);
        RangeUi.outline(fx + saturation * FIELD_WIDTH - 3, fy + (1 - brightness) * FIELD_HEIGHT - 3,
            7, 7, 4, 1, 0xff17191e);
        RangeUi.outline(fx + saturation * FIELD_WIDTH - 4, fy + (1 - brightness) * FIELD_HEIGHT - 4,
            9, 9, 5, 1, 0xffffffff);

        for (int i = 0; i < 6; i++) {
            int start = Color.HSBtoRGB(i / 6f, 1, 1);
            int end = Color.HSBtoRGB((i + 1) / 6f, 1, 1);
            RangeUi.gradient(x + HUE_X, fy + i * FIELD_HEIGHT / 6f, HUE_WIDTH, FIELD_HEIGHT / 6f, start, start, end, end);
        }
        RangeUi.outline(x + HUE_X - 1, fy - 1, HUE_WIDTH + 2, FIELD_HEIGHT + 2, 0, 1, border);
        RangeUi.outline(x + HUE_X - 2, fy + hue * FIELD_HEIGHT - 2, HUE_WIDTH + 4, 5, 1, 1, 0xffffffff);

        boolean valid = RangeUi.parseHexColor(hex.getText()) != null;
        int footer = y + FOOTER_Y;
        RangeUi.rounded(x + 14, footer, 26, BUTTON_HEIGHT, 4, color);
        RangeUi.outline(x + 14, footer, 26, BUTTON_HEIGHT, 4, 1, border);
        RangeUi.rounded(x + 47, footer, 76, BUTTON_HEIGHT, 4, 0xff252933);
        int hexBorder = hex.isFocused() ? RangeUi.accentText(color) : border;
        RangeUi.outline(x + 47, footer, 76, BUTTON_HEIGHT, 4, 1, valid ? hexBorder : RangeUi.ERROR);
        RangeUi.blend();
        hex.drawTextBox();
        GlStateManager.disableBlend();
        button(font, CANCEL_X, "Cancel", mouseX, mouseY, true, false);
        button(font, APPLY_X, "Apply", mouseX, mouseY, valid, true);
    }

    private void button(FontRenderer font, int offset, String caption, int mouseX, int mouseY, boolean enabled, boolean accent) {
        int x = left() + offset;
        int y = top() + FOOTER_Y;
        int fill = enabled && in(mouseX - left(), mouseY - top(), offset, FOOTER_Y, BUTTON_WIDTH, BUTTON_HEIGHT)
            ? 0xff3a414d : 0xff2b2f3a;
        RangeUi.rounded(x, y, BUTTON_WIDTH, BUTTON_HEIGHT, 4, enabled && accent ? RangeUi.accentFill(fill, color) : fill);
        PracticeHud.text(font, caption, x + (BUTTON_WIDTH - font.getStringWidth(caption)) / 2,
            y + (BUTTON_HEIGHT - font.FONT_HEIGHT) / 2, enabled ? RangeUi.TEXT : RangeUi.MUTED);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        if (button != 0) return;
        hex.mouseClicked(mouseX, mouseY, button);
        int x = mouseX - left();
        int y = mouseY - top();
        if (in(x, y, FIELD_X, FIELD_Y, FIELD_WIDTH, FIELD_HEIGHT)) dragging = Drag.COLOR;
        else if (in(x, y, HUE_X, FIELD_Y, HUE_WIDTH, FIELD_HEIGHT)) dragging = Drag.HUE;
        else if (in(x, y, CANCEL_X, FOOTER_Y, BUTTON_WIDTH, BUTTON_HEIGHT)) close();
        else if (in(x, y, APPLY_X, FOOTER_Y, BUTTON_WIDTH, BUTTON_HEIGHT)) apply();
        if (dragging != null) updateDrag(x, y);
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int button, long elapsed) {
        if (button == 0 && dragging != null) updateDrag(mouseX - left(), mouseY - top());
    }

    @Override
    protected void mouseReleased(int x, int y, int button) {
        if (button == 0 || button == -1) dragging = null;
    }

    @Override
    protected void keyTyped(char character, int key) {
        if (key == Keyboard.KEY_ESCAPE) close();
        else if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) apply();
        else if (key == Keyboard.KEY_TAB) hex.setFocused(!hex.isFocused());
        else if (hex.textboxKeyTyped(character, key)) {
            Integer input = RangeUi.parseHexColor(hex.getText());
            if (input != null && input != color) setColor(input);
        }
    }

    private void updateDrag(int x, int y) {
        float vertical = fraction(y - FIELD_Y, FIELD_HEIGHT);
        if (dragging == Drag.HUE) {
            hue = vertical;
        } else {
            saturation = fraction(x - FIELD_X, FIELD_WIDTH);
            brightness = 1 - vertical;
        }
        color = Color.HSBtoRGB(hue, saturation, brightness);
        hex.setText(RangeUi.hexColor(color));
    }

    private void setColor(int value) {
        color = value;
        float[] hsb = Color.RGBtoHSB((value >> 16) & 255, (value >> 8) & 255, value & 255, null);
        hue = hsb[0];
        saturation = hsb[1];
        brightness = hsb[2];
    }

    private static float fraction(int position, int span) {
        return Math.max(0, Math.min(1, position / (float) (span - 1)));
    }

    private void apply() {
        Integer value = RangeUi.parseHexColor(hex.getText());
        if (value != null) {
            applyColor.accept(value);
            close();
        }
    }

    private void close() {
        mc.displayGuiScreen(parent);
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    private int top() {
        return (height - HEIGHT) / 2;
    }

    private static boolean in(int mouseX, int mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }
}
