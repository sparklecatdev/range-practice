package dev.range.practice.foxtrot.Hud;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/** Coordinates and bounds for a Foxtrot renderer hosted by the Range Practice HUD editor. */
public abstract class DraggableHUD {
    protected int width, height;
    private int accent = 0xffffff;
    private final List<Runnable> content = new ArrayList<>();
    protected FontRenderer hudFont;
    public boolean isHorizontal;
    public abstract void draw(boolean editing);

    public final void prepare(FontRenderer font, int accent) {
        this.hudFont = font;
        this.accent = accent;
        width = height = 0;
        content.clear();
        draw(false);
    }

    public final void render() {
        for (Runnable draw : content) draw.run();
    }

    // Measure and collect content before placing the widget, so empty widgets draw no chrome.
    protected final void drawContent(Runnable draw) {
        content.add(draw);
    }

    public final int width() { return width; }
    public final int height() { return height; }

    protected final void drawText(FontRenderer font, String text, float x, float y, int color) {
        drawContent(() -> {
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            font.drawString(dev.range.practice.foxtrot.RangePracticeHooks.displayText.apply(text), x, y, (color & 0xffffff) == 0xffffff ? accent : color, true);
        });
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
