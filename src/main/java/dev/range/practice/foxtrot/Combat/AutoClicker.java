package dev.range.practice.foxtrot.Combat;

import dev.range.practice.foxtrot.RangePracticeHooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.init.Blocks;
import net.minecraft.item.*;
import net.minecraft.util.MovingObjectPosition;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.awt.Point;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

public class AutoClicker {
    public static final AutoClicker instance = new AutoClicker();
    private final Minecraft mc = Minecraft.getMinecraft();
    private final Random rand = new Random();

    // --- Reflection Fields & Methods ---
    private Field leftClickCounterField;
    private Field isHittingBlockField;
    private Method mouseClickedMethod;

    // --- Toggles ---
    public static boolean enabled = false;
    public static boolean leftClick = true;
    public static boolean fastPlaceEnabled = false;
    public static boolean holdToClick = true;

    // --- Inventory Fill ---
    public static boolean inventoryFill = true;
    public static float inventoryFillCps = 15.0F;
    private long lastInvClick = 0L;

    // --- Settings ---
    public static float minCps = 9.0F;
    public static float maxCps = 13.0F;
    public static int randomMode = 1;
    public static boolean breakBlocks = true;

    // --- Whitelist (Strictly for Left Click) ---
    public static boolean limitItems = false;
    public static List<String> itemWhitelist = new ArrayList<>(Arrays.asList("swords", "axes", "pickaxes"));

    public static boolean weaponOnly, targetOnly;
    public static int miningDelay;
    public static int rightCakes;
    public static boolean rightHold = true, rightBlocksOnly = true;
    public static float rightMin = 7, rightMax = 13;
    public static int rightMode = 2;
    private long blockSince;
    private boolean syntheticAttack, syntheticUse;

    private long lastLeftClickTime = 0L;
    private long nextLeftDelay = 0L;
    private long lastRightClickTime = 0L;
    private long nextRightDelay = 0L;

    public AutoClicker() {
        try {
            leftClickCounterField = ReflectionHelper.findField(Minecraft.class, "leftClickCounter", "field_71429_W");
        } catch (RuntimeException ignored) {}

        try {
            isHittingBlockField = ReflectionHelper.findField(PlayerControllerMP.class, "isHittingBlock", "field_78778_j");
        } catch (RuntimeException ignored) {}

        // NATIVE GUI CLICKING SETUP
        try {
            mouseClickedMethod = ReflectionHelper.findMethod(GuiScreen.class, (GuiScreen) null,
                new String[] {"mouseClicked", "func_73864_a"}, int.class, int.class, int.class);
        } catch (RuntimeException ignored) {}
    }

    private boolean getIsActivelyMining() {
        if (mc.playerController == null || isHittingBlockField == null) return false;
        try {
            return isHittingBlockField.getBoolean(mc.playerController);
        } catch (Exception e) {
            return false;
        }
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.START) releaseSyntheticKeys();
        if (mc.thePlayer == null || mc.theWorld == null) return;

        // INV FILL
        if (mc.currentScreen instanceof GuiContainer) {
            boolean isShiftDown = Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT);

            if (event.phase == TickEvent.Phase.END && RangePracticeHooks.featureEnabled.test("INVENTORY_FILL", inventoryFill) && Mouse.isButtonDown(0) && isShiftDown) {
                long invDelay = inventoryFillCps >= 20.0F ? 20 : (long)(1000.0F / inventoryFillCps);

                if (System.currentTimeMillis() - lastInvClick >= invDelay) {
                    GuiContainer gui = (GuiContainer) mc.currentScreen;

                    int mouseX = Mouse.getX() * gui.width / mc.displayWidth;
                    int mouseY = gui.height - Mouse.getY() * gui.height / mc.displayHeight - 1;

                    try {
                        if (mouseClickedMethod != null && RangePracticeHooks.inventoryClickAllowed.test(gui, new Point(mouseX, mouseY))) {
                            mouseClickedMethod.invoke(gui, mouseX, mouseY, 0);
                        }
                    } catch (Exception e) {}

                    lastInvClick = System.currentTimeMillis();
                }
            }
            return;
        }

        boolean activeLeft = RangePracticeHooks.featureEnabled.test("AUTO_CLICKER", enabled) && leftClick;
        boolean activeRight = RangePracticeHooks.featureEnabled.test("RIGHT_CLICKER", fastPlaceEnabled);
        if (!activeLeft && !activeRight) return;

        int attackKey = mc.gameSettings.keyBindAttack.getKeyCode();
        int useKey = mc.gameSettings.keyBindUseItem.getKeyCode();

        ItemStack held = mc.thePlayer.getHeldItem();
        boolean holdingBlock = (held != null && held.getItem() instanceof ItemBlock);
        boolean isActivelyMining = getIsActivelyMining();
        MovingObjectPosition hit = mc.objectMouseOver;
        boolean block = hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK;
        boolean cake = activeRight && block && mc.theWorld.getBlockState(hit.getBlockPos()).getBlock() == Blocks.cake;
        boolean rightTarget = cake ? rightCakes != 0 : rightCakes != 2 && (!rightBlocksOnly || holdingBlock);
        long now = System.currentTimeMillis();
        if (!block || !physical(attackKey)) blockSince = 0;
        else if (blockSince == 0) blockSince = now;
        boolean sustainedMining = breakBlocks && (isActivelyMining || blockSince != 0 && now - blockSince >= miningDelay);

        if (event.phase == TickEvent.Phase.START) {
            if (activeLeft && holdToClick && physical(attackKey)) {
                if (sustainedMining) {
                    KeyBinding.setKeyBindState(attackKey, true);
                } else {
                    KeyBinding.setKeyBindState(attackKey, false);
                }
            }
            if (activeRight && rightHold && physical(useKey)) {
                if (rightTarget) KeyBinding.setKeyBindState(useKey, false);
            }
            return;
        }

        if (mc.currentScreen != null) return;

        // --- LEFT CLICK LOGIC ---
        if (activeLeft) {
            boolean shouldLeftClick = !holdToClick || physical(attackKey);

            if (sustainedMining) {
                shouldLeftClick = false;
            }

            if (weaponOnly && (held == null || !(held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe))
                || targetOnly && (mc.objectMouseOver == null || !(mc.objectMouseOver.entityHit instanceof net.minecraft.entity.EntityLivingBase))
                || limitItems && !isHoldingWhitelistedItem()) {
                shouldLeftClick = false;
            }

            if (shouldLeftClick && System.currentTimeMillis() - lastLeftClickTime >= nextLeftDelay) {
                try {
                    if (leftClickCounterField != null) leftClickCounterField.set(mc, 0);

                    KeyBinding.setKeyBindState(attackKey, true);
                    syntheticAttack = true;
                    KeyBinding.onTick(attackKey);

                    dev.range.practice.foxtrot.Hud.CPSModule.instance.recordClick();
                } catch (Exception e) {}

                lastLeftClickTime = System.currentTimeMillis();
                nextLeftDelay = generateNextDelay(minCps, maxCps, randomMode);
            }
        }

        // --- RIGHT CLICK LOGIC (FAST PLACE) ---
        if (activeRight) {
            boolean shouldRightClick = (!rightHold || physical(useKey)) && rightTarget && !mc.thePlayer.isUsingItem();
            if (shouldRightClick && System.currentTimeMillis() - lastRightClickTime >= nextRightDelay) {
                KeyBinding.setKeyBindState(useKey, true);
                syntheticUse = true;
                KeyBinding.onTick(useKey);
                lastRightClickTime = System.currentTimeMillis();
                nextRightDelay = generateNextDelay(rightMin, rightMax, rightMode);
            }
        }
    }

    private static boolean physical(int key) {
        return key < 0 ? key >= -100 && key + 100 < Mouse.getButtonCount() && Mouse.isButtonDown(key + 100)
            : key > 0 && key < Keyboard.KEYBOARD_SIZE && Keyboard.isKeyDown(key);
    }

    private void releaseSyntheticKeys() {
        int attack = mc.gameSettings.keyBindAttack.getKeyCode();
        int use = mc.gameSettings.keyBindUseItem.getKeyCode();
        if (syntheticAttack) KeyBinding.setKeyBindState(attack, mc.inGameHasFocus && mc.currentScreen == null && physical(attack));
        if (syntheticUse) KeyBinding.setKeyBindState(use, mc.inGameHasFocus && mc.currentScreen == null && physical(use));
        syntheticAttack = syntheticUse = false;
    }

    private long generateNextDelay(float minCps, float maxCps, int randomMode) {
        float targetCps = minCps + (rand.nextFloat() * (maxCps - minCps));
        long baseDelay = (long) (1000.0F / targetCps);
        long randomOffset = 0;
        switch (randomMode) {
            case -1: randomOffset = rand.nextInt(31) - 15; break;
            case 0: randomOffset = (long) ((rand.nextGaussian() * 15) - 7); break;
            case 1: randomOffset = (long) ((rand.nextGaussian() * 25) - 10); break;
            case 2: randomOffset = (long) ((rand.nextGaussian() * 35) - 15); break;
        }
        return Math.max(20, baseDelay + randomOffset);
    }

    private boolean isHoldingWhitelistedItem() {
        ItemStack held = mc.thePlayer.getHeldItem();
        if (held == null) return false;
        Item item = held.getItem();

        for (String w : itemWhitelist) {
            String check = w.toLowerCase().trim();
            if (check.isEmpty()) continue;

            if (check.equals("swords") || check.equals("sword")) {
                if (item instanceof ItemSword) return true;
            } else if (check.equals("axes") || check.equals("axe")) {
                if (item instanceof ItemAxe) return true;
            } else if (check.equals("pickaxes") || check.equals("pickaxe")) {
                if (item instanceof ItemPickaxe) return true;
            } else if (check.equals("shovels") || check.equals("shovel") || check.equals("spades") || check.equals("spade")) {
                if (item instanceof ItemSpade) return true;
            } else if (check.equals("blocks") || check.equals("block")) {
                if (item instanceof ItemBlock) return true;
            } else if (item.getUnlocalizedName().toLowerCase().contains(check)) {
                return true;
            }
        }
        return false;
    }
}
