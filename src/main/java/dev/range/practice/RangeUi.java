package dev.range.practice;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

import java.awt.FontFormatException;
import java.io.IOException;

/** Shared colors and controls for the menu and HUD. */
final class RangeUi {
    static final int PRIMARY = 0xff799bff;
    static final int PRIMARY_CONTAINER = 0xff345cfa;
    static final int ON_PRIMARY_CONTAINER = 0xfff7f9ff;
    static final int ON_SECONDARY_CONTAINER = 0xffdbe5ff;
    static final int TERTIARY = 0xff9adbd0;
    static final int SURFACE = 0xff10182d;
    static final int LOW = 0xff15213a;
    static final int CONTAINER = 0xff1a2947;
    static final int HIGH = 0xff223459;
    static final int HIGHEST = 0xff2b4274;
    static final int TEXT = 0xfff2f5ff;
    static final int MUTED = 0xffbecbeb;
    static final int OUTLINE = 0xff91a5ce;
    static final int OUTLINE_VARIANT = 0xff364d7a;
    static final int ERROR = 0xffff9d9d;
    static final int WARNING = 0xffffc684;

    private static FontRenderer font;
    private static FontRenderer menuFont;
    private static float opacity = 1f;
    private static final double[] CORNER_X = new double[29];
    private static final double[] CORNER_Y = new double[29];

    static {
        for (int step = 0; step < CORNER_X.length; step++) {
            int corner = step % 28 / 7;
            double angle = (18 - corner * 6 - step % 7) * Math.PI / 12;
            CORNER_X[step] = Math.cos(angle);
            CORNER_Y[step] = Math.sin(angle);
        }
    }

    private RangeUi() {}

    static FontRenderer font(Minecraft mc) {
        if (font == null) font = loadFont(mc, false);
        return font;
    }

    static FontRenderer menuFont(Minecraft mc) {
        if (menuFont == null) menuFont = loadFont(mc, true);
        return menuFont;
    }

    private static FontRenderer loadFont(Minecraft mc, boolean menu) {
        try {
            return new MenuFont(mc, menu);
        } catch (IOException | FontFormatException error) {
            org.apache.logging.log4j.LogManager.getLogger("Range Practice").warn("Unable to load Outfit fonts", error);
            return mc.fontRendererObj;
        }
    }

    static void icon(char icon, float x, float y, int tint) {
        FontRenderer iconFont = menuFont instanceof MenuFont ? menuFont : font;
        if (iconFont instanceof MenuFont) {
            blend();
            ((MenuFont) iconFont).icon(icon, x, y, tint);
            GlStateManager.disableBlend();
        }
    }

    static int alpha(int color, int opacity) {
        return (opacity << 24) | (color & 0x00ffffff);
    }

    static float opacity(float value) {
        float previous = opacity;
        opacity = value;
        return previous;
    }

    static int withOpacity(int color) {
        return alpha(color, Math.round((color >>> 24) * opacity));
    }

    static int mix(int from, int to, float fraction) {
        int a = blendChannel(from >>> 24, to >>> 24, fraction);
        int r = blendChannel(from >> 16 & 255, to >> 16 & 255, fraction);
        int g = blendChannel(from >> 8 & 255, to >> 8 & 255, fraction);
        int b = blendChannel(from & 255, to & 255, fraction);
        return a << 24 | r << 16 | g << 8 | b;
    }

    private static int blendChannel(int from, int to, float fraction) {
        return Math.round(from + (to - from) * fraction);
    }

    static void color(int tint) {
        GlStateManager.color((tint >> 16 & 255) / 255f, (tint >> 8 & 255) / 255f,
            (tint & 255) / 255f, (tint >>> 24) * opacity / 255f);
    }

    static void blend() {
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
    }

    static void glass(float x, float y, float w, float h, float r, int fill) {
        rounded(x - 2, y + 2, w + 4, h + 1, r + 2, alpha(0, 45));
        rounded(x, y, w, h, r, fill);
        outline(x, y, w, h, r, 1f, alpha(OUTLINE, 120));
        outline(x + 1, y + 1, w - 2, h - 2, r - 1, 1f, alpha(OUTLINE_VARIANT, 100));
    }

    static void hudCard(float x, float y, float w, float h, float radius) {
        glass(x, y, w, h, radius, alpha(CONTAINER, 223));
    }

    static void switchControl(float x, float y, float w, float h, float progress, boolean hovered, int on) {
        float radius = h / 2;
        int tint = mix(OUTLINE, on, progress);
        int fill = mix(hovered ? HIGHEST : HIGH, mix(PRIMARY_CONTAINER, on, hovered ? .26f : .05f), progress);
        rounded(x, y, w, h, radius, fill);
        outline(x, y, w, h, radius, 1f, alpha(tint, Math.round(115 + 80 * progress)));
        float thumb = h * .64f;
        float center = x + radius + (w - h) * progress;
        rounded(center - thumb / 2, y + radius - thumb / 2, thumb, thumb, thumb / 2, mix(OUTLINE, TEXT, progress));
    }

    static void corners(float x, float y, float w, float h, float length, float stroke, int tint) {
        solid(tint);
        GL11.glBegin(GL11.GL_QUADS);
        for (int column = 0; column < 2; column++) {
            float horizontal = x + column * (w - length);
            float vertical = x + column * (w - stroke);
            rectangle(horizontal, y, length, stroke);
            rectangle(horizontal, y + h - stroke, length, stroke);
            rectangle(vertical, y + stroke, stroke, length - stroke);
            rectangle(vertical, y + h - length, stroke, length - stroke);
        }
        GL11.glEnd();
        finish();
    }

    static void diamond(float x, float y, float radius, int tint) {
        solid(tint);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(x, y - radius);
        GL11.glVertex2f(x - radius, y);
        GL11.glVertex2f(x, y + radius);
        GL11.glVertex2f(x + radius, y);
        GL11.glEnd();
        finish();
    }

    private static void rectangle(float x, float y, float w, float h) {
        GL11.glVertex2f(x, y);
        GL11.glVertex2f(x, y + h);
        GL11.glVertex2f(x + w, y + h);
        GL11.glVertex2f(x + w, y);
    }

    static void rounded(float x, float y, float w, float h, float radius, int tint) {
        if (w <= 0 || h <= 0 || (tint >>> 24) == 0) return;
        float r = Math.max(0f, Math.min(radius, Math.min(w, h) / 2f));
        solid(tint);
        if (r == 0) {
            GL11.glBegin(GL11.GL_QUADS);
            rectangle(x, y, w, h);
        } else {
            GL11.glBegin(GL11.GL_TRIANGLE_FAN);
            GL11.glVertex2f(x + w / 2f, y + h / 2f);
            for (int step = 0; step < CORNER_X.length; step++) vertex(x, y, w, h, r, step);
        }
        GL11.glEnd();
        finish();
    }

    static void outline(float x, float y, float w, float h, float radius, float stroke, int tint) {
        if (w <= 2 * stroke || h <= 2 * stroke || (tint >>> 24) == 0) return;
        float r = Math.max(0f, Math.min(radius, Math.min(w, h) / 2f));
        float inner = Math.max(0f, r - stroke);
        solid(tint);
        GL11.glBegin(GL11.GL_TRIANGLE_STRIP);
        for (int step = 0; step < CORNER_X.length; step++) {
            vertex(x + stroke, y + stroke, w - 2 * stroke, h - 2 * stroke, inner, step);
            vertex(x, y, w, h, r, step);
        }
        GL11.glEnd();
        finish();
    }

    private static void vertex(float x, float y, float w, float h, float r, int step) {
        int corner = step % 28 / 7;
        float cx = corner < 2 ? x + r : x + w - r;
        float cy = corner == 1 || corner == 2 ? y + h - r : y + r;
        GL11.glVertex2d(cx + r * CORNER_X[step], cy + r * CORNER_Y[step]);
    }

    private static void solid(int tint) {
        blend();
        GlStateManager.disableTexture2D();
        color(tint);
    }

    private static void finish() {
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
    }
}
