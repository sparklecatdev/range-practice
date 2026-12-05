package dev.range.practice;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.io.DataInputStream;
import java.io.IOException;

final class MenuFont extends FontRenderer {
    private static final ResourceLocation ATLAS = new ResourceLocation("rangepractice", "textures/font/menu.png");
    private static final ResourceLocation WIDTHS = new ResourceLocation("rangepractice", "textures/font/menu.widths");
    private static final String LEADING_GLYPHS = "ÀÁÂÈÊËÍÓÔÕÚßãõğİıŒœŞşŴŵžȇ";
    private static final String EXTENDED_GLYPHS = "ÇüéâäàåçêëèïîìÄÅÉæÆôöòûùÿÖÜø£Ø×ƒáíóúñÑªº¿®¬½¼¡«»";

    private final TextureManager textures;
    private final byte[] widths = new byte[256];

    MenuFont(Minecraft mc) {
        super(mc.gameSettings, new ResourceLocation("textures/font/ascii.png"), mc.getTextureManager(), false);
        textures = mc.getTextureManager();
        FONT_HEIGHT = 11;
        try (DataInputStream input = new DataInputStream(mc.getResourceManager().getResource(WIDTHS).getInputStream())) {
            input.readFully(widths);
        } catch (IOException error) {
            throw new IllegalStateException("Unable to load the menu font widths", error);
        }
    }

    @Override
    public int getCharWidth(char character) {
        int slot = glyph(character);
        return slot >= 0 ? widths[slot] : super.getCharWidth(character);
    }

    @Override
    public int drawString(String value, float x, float y, int color, boolean shadow) {
        if (value == null) return 0;
        if ((color & 0xFC000000) == 0) color |= 0xFF000000;
        GlStateManager.enableAlpha();
        if (shadow) draw(value, x + 1, y + 1, color, true);
        int end = draw(value, x, y, color, false);
        GlStateManager.color(1, 1, 1, 1);
        return end;
    }

    @Override
    public void drawSplitString(String value, int x, int y, int width, int color) {
        for (String line : listFormattedStringToWidth(value, width)) {
            drawString(line, x, y, color);
            y += FONT_HEIGHT;
        }
    }

    private int draw(String value, float x, float y, int baseColor, boolean shadow) {
        int color = baseColor;
        boolean bold = false;
        boolean italic = false;
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            if (character == '§' && i + 1 < value.length()) {
                char format = Character.toLowerCase(value.charAt(++i));
                if (format == 'l') {
                    bold = true;
                } else if (format == 'o') {
                    italic = true;
                } else if (format == 'r' || "0123456789abcdef".indexOf(format) >= 0) {
                    bold = false;
                    italic = false;
                    color = format == 'r' ? baseColor : (baseColor & 0xFF000000) | getColorCode(format);
                }
                continue;
            }

            int width = getCharWidth(character);
            if (width <= 0) continue;
            if (character != ' ') {
                int tint = shadow ? ((color & 0xFCFCFC) >> 2) | (color & 0xFF000000) : color;
                int slot = glyph(character);
                if (slot >= 0) {
                    textures.bindTexture(ATLAS);
                    GlStateManager.color((tint >> 16 & 255) / 255f, (tint >> 8 & 255) / 255f,
                        (tint & 255) / 255f, (tint >>> 24) / 255f);
                    drawGlyph(slot, x, y, italic);
                    if (bold) drawGlyph(slot, x + 1, y, italic);
                } else {
                    String glyph = (bold ? "§l" : "") + (italic ? "§o" : "") + character;
                    super.drawString(glyph, x, y + 1, tint, false);
                }
            }
            x += width + (bold ? 1 : 0);
        }
        return (int) x;
    }

    private static int glyph(char character) {
        if (character >= ' ' && character <= '~') return character;
        int slot = LEADING_GLYPHS.indexOf(character);
        if (slot >= 0) return slot;
        slot = EXTENDED_GLYPHS.indexOf(character);
        return slot >= 0 ? slot + 128 : -1;
    }

    private static void drawGlyph(int glyph, float x, float y, boolean italic) {
        float u = (glyph % 16) / 16f;
        float v = (glyph / 16) / 16f;
        float cell = 1 / 16f;
        int slant = italic ? 1 : 0;
        GL11.glBegin(GL11.GL_TRIANGLE_STRIP);
        GL11.glTexCoord2f(u, v);
        GL11.glVertex2f(x - 1 + slant, y);
        GL11.glTexCoord2f(u, v + cell);
        GL11.glVertex2f(x - 1 - slant, y + 16);
        GL11.glTexCoord2f(u + cell, v);
        GL11.glVertex2f(x + 15 + slant, y);
        GL11.glTexCoord2f(u + cell, v + cell);
        GL11.glVertex2f(x + 15 - slant, y + 16);
        GL11.glEnd();
    }
}
