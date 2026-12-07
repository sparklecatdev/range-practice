package dev.range.practice.foxtrot.Hud;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

/** Coordinates and bounds for a Foxtrot renderer hosted by the Range Practice HUD editor. */
public abstract class DraggableHUD {
    protected int width, height;
    private int accent = 0xffffff;
    protected FontRenderer hudFont;
    public boolean isHorizontal;
    public abstract void draw(boolean editing);

    public final void render(FontRenderer font, int accent) {
        this.hudFont = font;
        this.accent = accent;
        width = height = 0;
        draw(false);
    }

    public final int width() { return width; }
    public final int height() { return height; }

    protected final int drawText(FontRenderer font, String text, float x, float y, int color) {
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        return font.drawString(text, x, y, (color & 0xffffff) == 0xffffff ? accent : color, true);
    }

    public String truncate(String text, int maxChars) {
        if (text == null) return "";
        String plain = net.minecraft.util.EnumChatFormatting.getTextWithoutFormattingCodes(text);
        if (plain.length() <= maxChars) return text;

        int length = 0;
        StringBuilder sb = new StringBuilder();
        boolean inFormat = false;

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\u00A7') {
                sb.append(c);
                inFormat = true;
                continue;
            }
            if (inFormat) {
                sb.append(c);
                inFormat = false;
                continue;
            }
            if (length < maxChars) {
                sb.append(c);
                length++;
            } else {
                sb.append("..");
                break;
            }
        }
        return sb.toString();
    }
}
