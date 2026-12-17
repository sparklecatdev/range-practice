package dev.range.practice;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

import java.awt.FontFormatException;
import java.io.IOException;
import java.util.Locale;

/** Shared colors and controls for the menu and HUD. */
final class RangeUi {
    static final int ON_PRIMARY_CONTAINER = 0xfff7f9ff;
    static final int ON_SECONDARY_CONTAINER = 0xffdbe5ff;
    static final int TERTIARY = 0xff9adbd0;
    static final int SURFACE = 0xff101115;
    static final int LOW = 0xff15171c;
    static final int CONTAINER = 0xff1c1e25;
    static final int HIGH = 0xff252831;
    static final int HIGHEST = 0xff343842;
    static final int TEXT = 0xfff6f7fc;
    static final int MUTED = 0xffb1b5c2;
    static final int OUTLINE = 0xff9196a7;
    static final int OUTLINE_VARIANT = 0xff30333c;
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

    static Integer parseHexColor(String value) {
        if (value == null) return null;
        String hex = value.trim();
        if (hex.startsWith("#")) hex = hex.substring(1);
        if (hex.length() != 6) return null;
        for (int i = 0; i < hex.length(); i++) {
            if (Character.digit(hex.charAt(i), 16) < 0) return null;
        }
        return 0xff000000 | Integer.parseInt(hex, 16);
    }

    static String hexColor(int color) {
        return String.format(Locale.ROOT, "#%06X", color & 0xffffff);
    }

    static int accentFill(int surface, int accent) {
        return mix(surface, accent, .42f);
    }

    static int accentText(int accent) {
        int brightness = (accent >> 16 & 255) * 299 + (accent >> 8 & 255) * 587 + (accent & 255) * 114;
        return brightness < 135000 ? mix(accent, TEXT, .60f) : accent;
    }

    static void gradient(float x, float y, float w, float h, int topLeft, int topRight, int bottomRight, int bottomLeft) {
        boolean alphaTest = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        GlStateManager.disableAlpha();
        solid(topLeft);
        GL11.glShadeModel(GL11.GL_SMOOTH);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(x, y);
        color(bottomLeft);
        GL11.glVertex2f(x, y + h);
        color(bottomRight);
        GL11.glVertex2f(x + w, y + h);
        color(topRight);
        GL11.glVertex2f(x + w, y);
        GL11.glEnd();
        GL11.glShadeModel(GL11.GL_FLAT);
        finish();
        if (alphaTest) GlStateManager.enableAlpha();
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

    static void panel(int x, int y, int w, int h, int opacity, int accent) {
        rounded(x - 2, y + 2, w + 4, h + 1, 10, alpha(0, opacity / 2));
        rounded(x, y, w, h, 8, alpha(LOW, opacity * 255 / 100));
        outline(x, y, w, h, 8, 1, OUTLINE_VARIANT);
        rounded(x + 12, y, 28, 2, 1, accent);
    }

    static void hudCard(float x, float y, float w, float h, float r, int accent, boolean border) {
        rounded(x - 2, y + 2, w + 4, h + 1, r + 2, alpha(0, 45));
        rounded(x, y, w, h, r, alpha(mix(LOW, accent, .035f), 231));
        if (border) {
            outline(x, y, w, h, r, 1f, alpha(mix(OUTLINE_VARIANT, accent, .22f), 175));
        }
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
