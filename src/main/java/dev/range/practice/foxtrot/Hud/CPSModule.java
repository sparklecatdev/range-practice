package dev.range.practice.foxtrot.Hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.ArrayList;
import java.util.List;

public class CPSModule extends DraggableHUD {
    public static final CPSModule instance = new CPSModule();
    private final Minecraft mc = Minecraft.getMinecraft();

    // --- GUI Settings ---
    public static boolean enabled = true;
    public static boolean showBackground = false;
    public static int textColor = -1; // White
    public static int backgroundColor = 0x6F000000;

    private final List<Long> clicks = new ArrayList<>();


    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (!clicks.isEmpty() && event.phase == TickEvent.Phase.END) {
            // Remove any clicks that are older than 1000ms (1 second)
            clicks.removeIf(time -> time < System.currentTimeMillis() - 1000L);
        }
    }

    @SubscribeEvent
    public void onClick(MouseEvent event) {
        // Detects Left Clicks (button == 0) and only when pressed down (buttonstate == true)
        if (event.buttonstate && event.button >= 0 && event.button - 100 == mc.gameSettings.keyBindAttack.getKeyCode()) {
            recordClick();
        }
    }

    public void recordClick() {
        if (enabled && mc.currentScreen == null && mc.inGameHasFocus) clicks.add(System.currentTimeMillis());
    }

    @Override
    public void draw(boolean isEditing) {
        if ((!enabled || clicks.isEmpty()) && !isEditing) return;

        FontRenderer fr = hudFont;

        if (showBackground) {
            this.width = 56;
            this.height = 16;

            drawContent(() -> Gui.drawRect(0, 0, this.width, this.height, backgroundColor));

            String text = clicks.size() + " CPS";
            int textWidth = fr.getStringWidth(text);

            // Draw centered string without shadow (CheatBreaker style)
            drawText(fr, text, (this.width - textWidth) / 2f, 4, textColor);
        } else {
            String text = clicks.size() + " CPS";
            this.width = fr.getStringWidth(text);
            this.height = fr.FONT_HEIGHT + 2;

            // Draw text with shadow when background is disabled
            drawText(fr, text, 0, 2, textColor);
        }
    }
}
