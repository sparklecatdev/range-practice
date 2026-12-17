package dev.range.practice.foxtrot.Combat;

import dev.range.practice.foxtrot.RangePracticeHooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.potion.Potion;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.Random;

public class Wtap {
    public static final Wtap instance = new Wtap();
    private static final Minecraft mc = Minecraft.getMinecraft();
    private final Random rand = new Random();

    public static boolean enabled = false;
    public static float chance = 100.0F;
    public static float releaseDelay = 20.0F;
    public static float repressDelay = 20.0F;
    public static boolean selectHits = false;
    public static float maxDistance = 3;

    private boolean manual;

    public void manualTap() {
        if (active || !canTrigger()) return;
        hitTime = System.currentTimeMillis();
        active = manual = true;
    }

    private boolean active = false;
    private boolean releasing = false;
    private long hitTime = 0L;
    private long releaseTime = 0L;

    private boolean canTrigger() {
        return !(mc.thePlayer.movementInput.moveForward < 0.8F)
                && !mc.thePlayer.isCollidedHorizontally
                && (!((float) mc.thePlayer.getFoodStats().getFoodLevel() <= 6.0F) || mc.thePlayer.capabilities.allowFlying) && (mc.thePlayer.isSprinting()
                || !mc.thePlayer.isUsingItem() && !mc.thePlayer.isPotionActive(Potion.blindness) && mc.gameSettings.keyBindSprint.isKeyDown());
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (!active || event.phase != TickEvent.Phase.END) return;
        int key = mc.gameSettings.keyBindForward.getKeyCode();
        boolean forward = physicalKey(key);
        long now = System.currentTimeMillis();

        if (mc.thePlayer == null || mc.currentScreen != null || !manual && !RangePracticeHooks.featureEnabled.test("W_TAP", enabled) || !forward
            || (releasing ? now - releaseTime >= (long) repressDelay : !canTrigger())) {
            if (releasing) KeyBinding.setKeyBindState(key, forward && mc.currentScreen == null && mc.inGameHasFocus);
            active = releasing = manual = false;
        } else if (!releasing && now - hitTime >= (long) releaseDelay) {
            releasing = true;
            releaseTime = now;
            mc.thePlayer.movementInput.moveForward = 0.0F;
            mc.thePlayer.setSprinting(false);
            KeyBinding.setKeyBindState(key, false);
        }
    }

    private static boolean physicalKey(int key) {
        if (key < 0) {
            return key >= -100 && key + 100 < org.lwjgl.input.Mouse.getButtonCount()
                && org.lwjgl.input.Mouse.isButtonDown(key + 100);
        }
        return key > 0 && key < org.lwjgl.input.Keyboard.KEYBOARD_SIZE && org.lwjgl.input.Keyboard.isKeyDown(key);
    }

    @SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.LOW)
    public void onAttack(AttackEntityEvent event) {
        if (RangePracticeHooks.featureEnabled.test("W_TAP", enabled) && !event.isCanceled() && event.entityPlayer == mc.thePlayer
            && event.target != null && mc.thePlayer.getDistanceToEntity(event.target) <= maxDistance
            && RangePracticeHooks.wTapTargetAllowed.test(event.target)) {
            if (active) return;

            if (selectHits && event.target instanceof EntityLivingBase) {
                EntityLivingBase target = (EntityLivingBase) event.target;
                if (target.hurtResistantTime > 10) {
                    return;
                }
            }

            if (rand.nextFloat() * 100.0F < chance) {
                if (mc.thePlayer.isSprinting() || mc.gameSettings.keyBindForward.isKeyDown()) {
                    hitTime = System.currentTimeMillis();
                    active = true;
                    releasing = false;
                }
            }
        }
    }
}
