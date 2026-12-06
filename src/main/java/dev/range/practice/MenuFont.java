package dev.range.practice;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.GlyphVector;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

final class MenuFont extends FontRenderer {
    private static final String COLORS = "0123456789abcdef";
    private static final int COLUMNS = 16;
    private static final int DENSITY = 4;
    private static final String ICONS = "\uE8B6\uE5CC\uE5CF\uF889\uE566\uE7FD\uE8F4\uE8B8\uE429\uE2C7\uE871"
        + "\uEA0B\uE5C3\uE5CD\uE8E8\uE897\uE898\uE86F\uE1B8\uE55C\uE425\uE5CA\uE5D5\uE5C4\uE8B5"
        + "\uF233\uE87D\uEA23\uE9E0\uE0C8\uE153\uE80B";

    private final FontRenderer fallback;
    private final TextureManager textures;
    private final Atlas regular;
    private final Atlas bold;
    private final Atlas heading;
    private final Atlas icons;

    MenuFont(Minecraft mc, boolean menu) throws IOException, FontFormatException {
        super(mc.gameSettings, new ResourceLocation("textures/font/ascii.png"), mc.getTextureManager(), false);
        textures = mc.getTextureManager();
        fallback = mc.fontRendererObj;
        FONT_HEIGHT = menu ? 15 : 12;
        StringBuilder letters = new StringBuilder();
        for (char c = ' '; c <= '\u017f'; c++) if (!Character.isISOControl(c)) letters.append(c);
        letters.append("–—‘’“”…•♥✓");
        int size = menu ? 13 : 10;
        int baseline = menu ? 12 : 10;
        regular = new Atlas(mc, "Outfit-Regular.ttf", letters.toString(), size, baseline);
        bold = new Atlas(mc, "Outfit-SemiBold.ttf", letters.toString(), size, baseline);
        heading = menu ? new Atlas(mc, "Outfit-SemiBold.ttf", letters.substring(0, 95) + "–—…", 36, 33) : null;
        icons = new Atlas(mc, "MaterialIcons-Regular.ttf", ICONS, 13, 12);
    }

    @Override
    public int getCharWidth(char character) {
        return character == '§' ? -1 : Math.round(advance(character, false));
    }

    @Override
    public int getStringWidth(String text) {
        return text == null ? 0 : Math.round(layout(text, 0, 0, 0, false, false));
    }

    @Override
    public int drawString(String text, float x, float y, int color, boolean shadow) {
        if (text == null) return 0;
        if ((color & 0xfc000000) == 0) color |= 0xff000000;
        GlStateManager.enableAlpha();
        if (shadow) layout(text, x + 1, y + 1, color, true, true);
        int end = Math.round(layout(text, x, y, color, false, true));
        GlStateManager.color(1f, 1f, 1f, 1f);
        return end;
    }

    @Override
    public void drawSplitString(String text, int x, int y, int width, int color) {
        for (String line : listFormattedStringToWidth(text, width)) {
            drawString(line, x, y, color);
            y += FONT_HEIGHT;
        }
    }

    @Override
    public String trimStringToWidth(String text, int width, boolean reverse) {
        if (reverse && text.indexOf('§') >= 0) return super.trimStringToWidth(text, width, true);
        float size = 0;
        boolean weight = false;
        int length = text.length();
        for (int i = 0; i < length; i++) {
            char c = text.charAt(reverse ? length - i - 1 : i);
            if (c == '§') {
                if (i + 1 >= length) return text.substring(0, i);
                char code = Character.toLowerCase(text.charAt(++i));
                if (code == 'l') weight = true;
                else if (code == 'r' || COLORS.indexOf(code) >= 0) weight = false;
                continue;
            }
            size += advance(c, weight);
            if (Math.round(size) > width) return reverse ? text.substring(length - i) : text.substring(0, i);
        }
        return text;
    }

    void heading(String value, int x, int y, int color) {
        textures.bindTexture(heading.texture);
        RangeUi.color(color);
        float offset = x;
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            Glyph glyph = heading.glyphs.get(character);
            if (glyph == null) {
                drawFallback(String.valueOf(character), offset, y + 6, color);
                textures.bindTexture(heading.texture);
                RangeUi.color(color);
                offset += fallback.getCharWidth(character);
            } else {
                if (character != ' ') quad(glyph, heading, offset, y, false);
                offset += glyph.width;
            }
        }
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    void icon(char character, float centerX, float centerY, int color) {
        Glyph glyph = icons.glyphs.get(character);
        if (glyph == null) return;
        textures.bindTexture(icons.texture);
        RangeUi.color(color);
        quad(glyph, icons, centerX - glyph.width / 2f, centerY - 6f, false);
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    private float layout(String text, float x, float y, int baseColor, boolean shadow, boolean draw) {
        boolean weight = false;
        boolean italic = false;
        int color = baseColor;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§') {
                if (++i >= text.length()) break;
                char code = Character.toLowerCase(text.charAt(i));
                if (code == 'l') weight = true;
                else if (code == 'o') italic = true;
                else if (code == 'r' || COLORS.indexOf(code) >= 0) {
                    weight = italic = false;
                    color = code == 'r' || !draw ? baseColor : (baseColor & 0xff000000) | getColorCode(code);
                }
                continue;
            }
            if (draw && !Character.isWhitespace(c)) {
                int tint = shadow ? ((color & 0xfcfcfc) >> 2) | (color & 0xff000000) : color;
                Atlas atlas = weight ? bold : regular;
                Glyph glyph = atlas.glyphs.get(c);
                if (glyph == null) {
                    drawFallback((weight ? "§l" : "") + (italic ? "§o" : "") + c, x, y + 1, tint);
                } else {
                    textures.bindTexture(atlas.texture);
                    RangeUi.color(tint);
                    quad(glyph, atlas, x, y, italic);
                }
            }
            x += advance(c, weight);
        }
        return x;
    }

    private void drawFallback(String value, float x, float y, int tint) {
        int faded = RangeUi.withOpacity(tint);
        if ((faded >>> 24) >= 4) fallback.drawString(value, x, y, faded, false);
    }

    private float advance(char c, boolean weight) {
        Glyph glyph = (weight ? bold : regular).glyphs.get(c);
        return glyph == null ? Math.max(0, fallback.getCharWidth(c)) : glyph.width;
    }

    private static void quad(Glyph glyph, Atlas atlas, float x, float y, boolean italic) {
        float u = glyph.column / (float) COLUMNS;
        float v = glyph.row / (float) atlas.rows;
        float u2 = (glyph.column + 1) / (float) COLUMNS;
        float v2 = (glyph.row + 1) / (float) atlas.rows;
        float size = atlas.tile / (float) DENSITY;
        float slant = italic ? 1 : 0;
        GL11.glBegin(GL11.GL_TRIANGLE_STRIP);
        GL11.glTexCoord2f(u, v);
        GL11.glVertex2f(x - 1 + slant, y);
        GL11.glTexCoord2f(u, v2);
        GL11.glVertex2f(x - 1 - slant, y + size);
        GL11.glTexCoord2f(u2, v);
        GL11.glVertex2f(x - 1 + size + slant, y);
        GL11.glTexCoord2f(u2, v2);
        GL11.glVertex2f(x - 1 + size - slant, y + size);
        GL11.glEnd();
    }

    private final class Atlas {
        final ResourceLocation texture;
        final int rows;
        final int tile;
        final Map<Character, Glyph> glyphs = new HashMap<>();

        Atlas(Minecraft mc, String file, String characters, int size, int baseline) throws IOException, FontFormatException {
            Font font;
            try (InputStream stream = mc.getResourceManager().getResource(new ResourceLocation("rangepractice", "ui/" + file)).getInputStream()) {
                font = Font.createFont(Font.TRUETYPE_FONT, stream).deriveFont((float) (size * DENSITY));
            }
            tile = (size + 5) * DENSITY;
            rows = (characters.length() + COLUMNS - 1) / COLUMNS;
            BufferedImage image = new BufferedImage(COLUMNS * tile, rows * tile, BufferedImage.TYPE_INT_ARGB);
            Graphics2D drawing = image.createGraphics();
            try {
                drawing.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                drawing.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
                drawing.setColor(Color.WHITE);
                drawing.setFont(font);
                for (int i = 0; i < characters.length(); i++) {
                    char c = characters.charAt(i);
                    if (!font.canDisplay(c)) continue;
                    int column = i % COLUMNS;
                    int row = i / COLUMNS;
                    GlyphVector vector = font.createGlyphVector(drawing.getFontRenderContext(), new char[]{c});
                    float width = vector.getGlyphMetrics(0).getAdvanceX() / DENSITY;
                    drawing.setClip(column * tile, row * tile, tile, tile);
                    drawing.drawGlyphVector(vector, column * tile + DENSITY, row * tile + baseline * DENSITY);
                    glyphs.put(c, new Glyph(column, row, width));
                }
            } finally {
                drawing.dispose();
            }
            DynamicTexture atlas = new DynamicTexture(image);
            atlas.setBlurMipmap(true, false);
            texture = textures.getDynamicTextureLocation("rangepractice-" + file, atlas);
        }
    }

    private static final class Glyph {
        final int column, row;
        final float width;

        Glyph(int column, int row, float width) {
            this.column = column;
            this.row = row;
            this.width = width;
        }
    }
}
