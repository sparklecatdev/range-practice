package dev.range.practice.foxtrot.Misc;

import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public class AutoQuickMath {
    public static final AutoQuickMath instance = new AutoQuickMath();

    // GUI Toggles
    public static boolean enabled = true;
    public static int randomMode = 1; // 0 = Normal, 1 = Extra, 2 = Extra+
    public static float baseDelayMs = 1500f; // Slider value (0 to 5000)

    private net.minecraft.client.entity.EntityPlayerSP player;
    private String answer;
    private long due;

    public void schedule(String expression) {
        if (enabled) solve(expression, false);
    }

    public void solveNow(String expression) {
        if (enabled && answer == null) return;
        solve(expression, true);
    }

    private void solve(String expression, boolean immediate) {
        if (expression.length() > 80) return;
        try {
            double number = evaluate(expression);
            if (!Double.isFinite(number) || number < Integer.MIN_VALUE || number > Integer.MAX_VALUE) return;
            int delay = (int) baseDelayMs;
            if (randomMode == 1) delay += (int) (Math.random() * 1000);
            else if (randomMode == 2) delay += (int) (Math.random() * 2000);
            due = System.currentTimeMillis() + delay;
            player = Minecraft.getMinecraft().thePlayer;
            answer = Integer.toString((int) number);
            if (immediate) {
                player.sendChatMessage(answer);
                answer = null;
                player = null;
            }
        } catch (IllegalArgumentException ignored) {
            // The server sent a prompt outside the supported arithmetic format.
        }
    }

    @SubscribeEvent
    public void onTick(net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent event) {
        if (event.phase != net.minecraftforge.fml.common.gameevent.TickEvent.Phase.END || answer == null) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (enabled && player != null && player == mc.thePlayer) {
            if (System.currentTimeMillis() < due) return;
            player.sendChatMessage(answer);
        }
        answer = null;
        player = null;
    }

    public static double evaluate(String expression) {
        return eval(expression.replace('x', '*').replace('X', '*').replace('×', '*')
            .replace('÷', '/').replace('−', '-').trim());
    }

    private static double eval(final String str) {
        return new Object() {
            int pos = -1, ch;
            void nextChar() { ch = (++pos < str.length()) ? str.charAt(pos) : -1; }
            boolean eat(int charToEat) {
                while (ch == ' ') nextChar();
                if (ch == charToEat) { nextChar(); return true; }
                return false;
            }
            double parse() {
                nextChar();
                double x = parseExpression();
                if (pos < str.length()) throw new IllegalArgumentException("Unexpected: " + (char)ch);
                return x;
            }
            double parseExpression() {
                double x = parseTerm();
                for (;;) {
                    if      (eat('+')) x += parseTerm();
                    else if (eat('-')) x -= parseTerm();
                    else return x;
                }
            }
            double parseTerm() {
                double x = parseFactor();
                for (;;) {
                    if      (eat('*')) x *= parseFactor();
                    else if (eat('/')) x /= parseFactor();
                    else if (eat('%')) x %= parseFactor();
                    else return x;
                }
            }
            double parseFactor() {
                if (eat('+')) return parseFactor();
                if (eat('-')) return -parseFactor();

                double x;
                int startPos = this.pos;
                if (eat('(')) {
                    x = parseExpression();
                    if (!eat(')')) throw new IllegalArgumentException("Missing closing parenthesis");
                } else if ((ch >= '0' && ch <= '9') || ch == '.') {
                    while ((ch >= '0' && ch <= '9') || ch == '.') nextChar();
                    x = Double.parseDouble(str.substring(startPos, this.pos));
                } else {
                    throw new IllegalArgumentException("Unexpected: " + (char)ch);
                }
                if (eat('^')) x = Math.pow(x, parseFactor());
                return x;
            }
        }.parse();
    }
}
