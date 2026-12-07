package dev.range.practice.foxtrot.Hud;

import net.minecraft.client.gui.FontRenderer;

/** Coordinates and bounds for a Foxtrot renderer hosted by the Range Practice HUD editor. */
public abstract class DraggableHUD {
    protected int width, height;
    private int accent = 0xffffff;
    public boolean isHorizontal;
    public abstract void draw(boolean editing);

    public final void render(boolean editing, int accent) {
        this.accent = accent;
        width = height = 0;
        draw(editing);
    }

    public final int width() { return width; }
    public final int height() { return height; }

    protected final int drawText(FontRenderer font, String text, float x, float y, int color) {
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
