package dev.range.practice.foxtrot.Hud;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

public class VenomTimer extends DraggableHUD {

    public static final VenomTimer instance = new VenomTimer();
    private final Minecraft mc = Minecraft.getMinecraft();

    public static boolean enabled = false;

    private EntityPlayer lastAttackedPlayer = null;
    private EntityPlayer targetPlayer = null;
    private long venomEndTime = 0;


    @SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.LOW)
    public void onAttack(AttackEntityEvent event) {
        if (!enabled || event.entityPlayer != mc.thePlayer || !(event.target instanceof EntityPlayer)) return;
        // Just remember who we are hitting
        lastAttackedPlayer = (EntityPlayer) event.target;
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START || mc.thePlayer == null || !enabled) return;

        net.minecraft.potion.PotionEffect effect = mc.thePlayer.getActivePotionEffect(net.minecraft.potion.Potion.poison);

        if (effect != null) {
            targetPlayer = lastAttackedPlayer;
            // Get exact time left in milliseconds from the potion effect (ticks * 50ms)
            venomEndTime = System.currentTimeMillis() + (effect.getDuration() * 50L);
        }

        if (targetPlayer != null && System.currentTimeMillis() > venomEndTime) {
            targetPlayer = null;
            lastAttackedPlayer = null;
        }
    }

    @Override
    public void draw(boolean isEditing) {
        long timeLeft = Math.max(venomEndTime - System.currentTimeMillis(),
            dev.range.practice.foxtrot.RangePracticeHooks.venomRemaining.getAsLong());
        String text;

        if (isEditing) {
            text = EnumChatFormatting.DARK_PURPLE + "Venomed: " + EnumChatFormatting.RED + "20.0s";
        } else if (timeLeft > 0) {
            double seconds = Math.round((timeLeft / 1000.0) * 10.0) / 10.0;
            text = EnumChatFormatting.DARK_PURPLE + "Venomed: " + EnumChatFormatting.RED + seconds + "s";
        } else {
            return;
        }

        mc.fontRendererObj.drawStringWithShadow(text, 0, 0, 0xFFFFFF);
        this.width = mc.fontRendererObj.getStringWidth(text);
        this.height = mc.fontRendererObj.FONT_HEIGHT;
    }

    public void reset() {
        venomEndTime = 0;
        targetPlayer = lastAttackedPlayer = null;
    }

}
