package dev.range.practice;

import dev.range.practice.Controls.Module;
import dev.range.practice.Controls.Option;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

import java.lang.reflect.Field;
import java.util.Locale;
import java.util.Random;
import java.util.UUID;
import java.util.function.Predicate;

final class PracticeEngine {
    private static final int TICKS_PER_SECOND = 20;
    private static final double REACH = 3.0;
    private final Minecraft mc;
    private final RangePractice mod;
    private final Controls controls;
    private final Random random = new Random();
    private EntityPlayerSP player;
    private World world;
    private boolean activeSession;
    private boolean pit;
    private UUID lastTarget, lockedTarget;
    private boolean openerUsed;
    private boolean finisherUsed;
    private boolean lowHealth;
    private float lastHealth;
    private boolean wasSprinting;
    private volatile UUID sprintJumpPlayer;
    private int previousSlot = -1;
    private int tick;
    private double nextAttack;
    private int nextEgg;
    private int nextSoup;
    private int nextRefill;
    private int killsPending;
    private int streak;
    private int best;
    private long lastKillTime;
    private long pitNoticeUntil;
    private String pitNotice = "";
    private Field missedSwing;
    private boolean swingFieldUnavailable;

    PracticeEngine(Minecraft mc, RangePractice mod) {
        this.mc = mc;
        this.mod = mod;
        this.controls = mod.controls;
    }

    boolean inPrivateWorld() {
        IntegratedServer server = mc.getIntegratedServer();
        return mc.isSingleplayer() && server != null && !server.getPublic()
            && mc.theWorld != null && mc.thePlayer != null;
    }

    String currentPitServer() {
        ServerData server = mc.getCurrentServerData();
        return mc.isSingleplayer() || mc.theWorld == null || mc.thePlayer == null || server == null
            ? "" : server.serverIP.trim().toLowerCase(Locale.ROOT);
    }

    boolean inPitWorld() {
        return !controls.pitServer.isEmpty() && controls.pitServer.equals(currentPitServer());
    }

    boolean canPlay() {
        return inPrivateWorld() || inPitWorld();
    }

    void tick() {
        boolean pitWorld = inPitWorld();
        boolean available = pitWorld || inPrivateWorld();
        if (player != mc.thePlayer || world != mc.theWorld || activeSession != available || pit != pitWorld) {
            resetSession(available, pitWorld);
        }
        if (player != null && (player.onGround || !player.isEntityAlive() || !guardsSprintJumps())) {
            sprintJumpPlayer = null;
        }
        if (lockedTarget != null) {
            lockedPlayer();
        }
        expireStreak();
        if (pit) {
            mod.combat.updateDamage();
        }
        if (!ready()) {
            wasSprinting = false;
            return;
        }
        tick++;
        if (pit) {
            if (mod.combat.paused()) {
                lastHealth = player.getHealth();
                killsPending = 0;
                lastTarget = null;
                lowHealth = wasSprinting = false;
                return;
            }
            mod.combat.aimAssist();
        }
        EntityLivingBase aimed = aimedTarget();
        int auraReach = controls.value(Option.AIM_RANGE);
        EntityLivingBase auraTarget = null;
        boolean aura = pit && controls.active(Module.KILLAURA) && !mod.combat.holdingBow();
        if ((aura || controls.active(Module.AUTO_AURA)) && (!pit || !mod.pit.inSpawn())) {
            auraTarget = aimed != null && player.getDistanceSqToEntity(aimed) <= auraReach * auraReach
                ? aimed : nearestTarget(auraReach);
        }
        EntityLivingBase target = aimed != null ? aimed : auraTarget;
        UUID targetId = target == null ? null : target.getUniqueID();
        boolean newTarget = targetId != null && !targetId.equals(lastTarget);
        if (newTarget || targetId == null) {
            openerUsed = finisherUsed = false;
        }
        lastTarget = targetId;
        float health = player.getHealth();
        boolean damaged = health < lastHealth;
        lastHealth = health;
        if (pit && mod.combat.tick(target, damaged)) {
            return;
        }
        boolean wounded = health <= controls.value(Option.SOUP_HEALTH) * 2;
        boolean defensive = controls.active(Module.AUTO_POD)
            && health <= controls.value(Option.POD_HEALTH) * 2;
        if (controls.active(Module.KEEP_SPRINT)) {
            keepSprint();
        } else {
            wasSprinting = false;
        }
        if (aimed != null && controls.active(Module.NO_HIT_DELAY)) {
            clearMissedSwing();
        }
        boolean usingVenomGear = pit && mod.combat.venomActive();
        boolean scriptActed = !usingVenomGear && runScripts(aimed, newTarget, wounded, killsPending > 0);
        killsPending = 0;
        if (!scriptActed) {
            boolean attacking = target != null && !player.isUsingItem() && sprintJumpPlayer == null
                && (target == auraTarget || (target == aimed && mc.gameSettings.keyBindAttack.isKeyDown()));
            if (!usingVenomGear) {
                applySwaps(target, newTarget, defensive, damaged, attacking);
            }
            lowHealth = defensive;
        }
        boolean canConsume = !pit || !mod.combat.holdingBow();
        if (!scriptActed && canConsume && wounded && controls.active(Module.AUTO_SOUP) && healWithSoup()) {
            return;
        }
        if (!scriptActed && canConsume && aimed != null && controls.active(Module.AUTO_EGG) && throwEgg()) {
            return;
        }
        if (!scriptActed && tick >= nextRefill) {
            nextRefill = tick + 12;
            if (controls.active(Module.POT_REFILLER) && refillPotion()) {
                return;
            }
            if (controls.active(Module.AUTO_OBI) && refillObsidian()) {
                return;
            }
        }
        if (!scriptActed) {
            attack(aimed, auraTarget, aura);
        }
    }

    void recordKill(UUID attacker, World clientWorld) {
        if (world != clientWorld || !inPrivateWorld() || player == null || !player.getUniqueID().equals(attacker)) {
            return;
        }
        recordKill("Mob streak");
    }

    void recordPitMessage(String line) {
        if (!pit || world != mc.theWorld || player != mc.thePlayer) {
            return;
        }
        if (line.startsWith("KILL! on ") && line.length() > 9) {
            recordKill("Pit streak");
        } else if (line.startsWith("MAJOR EVENT! ") || line.startsWith("MINOR EVENT! ")) {
            pitNotice = line;
            pitNoticeUntil = world.getTotalWorldTime() + 15 * TICKS_PER_SECOND;
        }
    }

    String pitNotice() {
        return pit && world == mc.theWorld && world.getTotalWorldTime() < pitNoticeUntil ? pitNotice : "";
    }

    private void recordKill(String label) {
        killsPending++;
        if (controls.active(Module.AUTO_STREAK)) {
            expireStreak();
            lastKillTime = world.getTotalWorldTime();
            streak++;
            best = Math.max(best, streak);
            if (controls.value(Option.STREAK_NOTICE) == 1 && controls.chat
                && streak % controls.value(Option.STREAK_INTERVAL) == 0) {
                mod.chat(label + " " + streak + "  |  Best " + best);
            }
        }
    }

    int streak() {
        return streak;
    }

    int best() {
        return best;
    }

    private void expireStreak() {
        int seconds = controls.value(Option.STREAK_TIMEOUT);
        if (streak > 0 && seconds > 0 && world.getTotalWorldTime() - lastKillTime >= seconds * TICKS_PER_SECOND) {
            streak = 0;
        }
    }

    void recordJump() {
        if (canPlay() && guardsSprintJumps() && mc.thePlayer.isSprinting()) {
            sprintJumpPlayer = mc.thePlayer.getUniqueID();
        }
    }

    boolean blocksSprintAttack(EntityPlayer attacker) {
        UUID jumping = sprintJumpPlayer;
        if (jumping == null || !jumping.equals(attacker.getUniqueID()) || !inPrivateWorld()) {
            return false;
        }
        return attacker == mc.thePlayer
            || (attacker instanceof EntityPlayerMP && ((EntityPlayerMP) attacker).mcServer == mc.getIntegratedServer());
    }

    private boolean guardsSprintJumps() {
        return controls.active(Module.KEEP_SPRINT) && controls.value(Option.SPRINT_JUMP_GUARD) == 1;
    }

    void inventorySwap() {
        if (!ready() || !controls.active(Module.INVENTORY_SWAP) || controls.locked.get(Module.INVENTORY_SWAP)) {
            return;
        }
        int slot = controls.value(Option.INVENTORY_SLOT) - 1;
        if (player.inventory.currentItem == slot && previousSlot >= 0 && previousSlot != slot) {
            select(previousSlot);
            previousSlot = -1;
        } else if (player.inventory.currentItem != slot) {
            previousSlot = player.inventory.currentItem;
            select(slot);
        }
    }

    private void resetSession(boolean available, boolean pitWorld) {
        if (world != mc.theWorld || !available || pit != pitWorld) {
            best = 0;
            pitNotice = "";
            pitNoticeUntil = 0;
        }
        activeSession = available;
        pit = pitWorld;
        player = mc.thePlayer;
        world = mc.theWorld;
        tick = 0;
        nextAttack = 0;
        nextEgg = nextSoup = nextRefill = killsPending = streak = 0;
        previousSlot = -1;
        lastTarget = lockedTarget = sprintJumpPlayer = null;
        lastHealth = player == null ? 0 : player.getHealth();
        lowHealth = wasSprinting = openerUsed = finisherUsed = false;
        for (ScriptRule rule : controls.scripts) {
            rule.nextTick = 0;
        }
    }

    private boolean ready() {
        return activeSession && canPlay() && world == mc.theWorld && player == mc.thePlayer
            && player != null && !player.isDead && !player.isSpectator()
            && mc.currentScreen == null && mc.inGameHasFocus && !mod.overlay.cameraActive();
    }

    private EntityLivingBase aimedTarget() {
        MovingObjectPosition hit = mc.objectMouseOver;
        Entity entity = hit == null ? null : hit.entityHit;
        return eligible(entity) && player.getDistanceSqToEntity(entity) <= REACH * REACH
            ? (EntityLivingBase) entity : null;
    }

    EntityPlayer lockedPlayer() {
        if (lockedTarget == null) {
            return null;
        }
        EntityPlayer target = world == mc.theWorld && world != null && player != null && player == mc.thePlayer
            && player.isEntityAlive() ? world.getPlayerEntityByUUID(lockedTarget) : null;
        if (target == null || !target.isEntityAlive()) {
            lockedTarget = null;
            return null;
        }
        return target;
    }

    void toggleTargetLock() {
        if (lockedPlayer() != null) {
            lockedTarget = null;
            mod.chat("Target lock cleared");
            return;
        }
        if (player != mc.thePlayer || !pit) {
            return;
        }
        Entity target = mc.objectMouseOver == null ? null : mc.objectMouseOver.entityHit;
        if (eligible(target)) {
            lockedTarget = target.getUniqueID();
            mod.chat("Locked target " + target.getName());
        } else {
            mod.chat("Aim at an eligible player to lock a target");
        }
    }

    private EntityLivingBase nearestTarget(double range) {
        return nearestTarget(range, entity -> true);
    }

    EntityLivingBase nearestTarget(double range, Predicate<EntityLivingBase> filter) {
        double closest = range * range;
        EntityLivingBase target = null;
        for (EntityLivingBase entity : world.getEntitiesWithinAABB(EntityLivingBase.class,
            player.getEntityBoundingBox().expand(range, range, range))) {
            double distance = player.getDistanceSqToEntity(entity);
            if (distance <= closest && eligible(entity) && filter.test(entity)) {
                target = entity;
                closest = distance;
            }
        }
        return target;
    }

    private boolean eligible(Entity entity) {
        if (!(entity instanceof EntityLivingBase) || entity == player || (pit ? !(entity instanceof EntityPlayer)
            : !(entity instanceof IMob))
            || entity.isInvisible() || !entity.isEntityAlive() || !player.canEntityBeSeen(entity)) {
            return false;
        }
        if (pit) {
            EntityPlayer target = (EntityPlayer) entity;
            return !target.isSpectator()
                && (lockedTarget == null || lockedTarget.equals(target.getUniqueID()))
                && (controls.value(Option.SKIP_TEAMS) == 0 || !player.isOnSameTeam(target))
                && (controls.value(Option.SKIP_PICKED) == 0 || !mod.hud.isPicked(target.getUniqueID()))
                && (!controls.active(Module.ANTI_BOT) || (mc.getNetHandler() != null
                    && mc.getNetHandler().getPlayerInfo(target.getUniqueID()) != null));
        }
        if (!controls.active(Module.ANTI_BOT)) {
            return true;
        }
        int names = controls.value(Option.TARGET_NAMES);
        return (controls.value(Option.TARGET_GROUNDED) == 0 || entity.onGround)
            && (names == 0 || entity.hasCustomName() == (names == 2));
    }

    private void keepSprint() {
        if (player.isSprinting()) {
            wasSprinting = true;
        }
        if (!mc.gameSettings.keyBindForward.isKeyDown() || player.isSneaking()
            || player.isCollidedHorizontally || player.isUsingItem()
            || (player.getFoodStats().getFoodLevel() <= 6 && !player.capabilities.allowFlying)) {
            wasSprinting = false;
            return;
        }
        if (wasSprinting && (player.onGround || controls.value(Option.LANDING) == 0)) {
            player.setSprinting(true);
        }
    }

    private void clearMissedSwing() {
        if (swingFieldUnavailable) {
            return;
        }
        try {
            if (missedSwing == null) {
                missedSwing = ReflectionHelper.findField(Minecraft.class, "leftClickCounter", "field_71429_W");
            }
            missedSwing.setInt(mc, 0);
        } catch (IllegalAccessException | RuntimeException error) {
            swingFieldUnavailable = true;
            mod.warn("Missed-swing control is unavailable", error);
        }
    }

    private void applySwaps(EntityLivingBase target, boolean newTarget, boolean defensive, boolean damaged,
        boolean attacking) {
        if (defensive && (!pit || !PitItems.wearing(player, "escape pod"))) {
            boolean thresholdOnly = controls.value(Option.POD_TRIGGER) == 0;
            boolean switchSlots = thresholdOnly ? !lowHealth : damaged;
            if (switchSlots) {
                select(controls.value(Option.POD_SLOT) - 1);
            }
            if (switchSlots || thresholdOnly) {
                return;
            }
        }
        if (target == null || finisherUsed) {
            return;
        }
        if (controls.active(Module.VENOM_SWAP) && (!pit || mod.pit.venomUntil <= world.getTotalWorldTime())
            && (controls.value(Option.VENOM_TRIGGER) == 0 || attacking)
            && target.getHealth() <= controls.value(Option.VENOM_HEALTH) * 2) {
            finisherUsed = true;
            select(controls.value(Option.VENOM_SLOT) - 1);
        } else if (controls.active(Module.AUTO_MISERY) && !openerUsed
            && (controls.value(Option.MISERY_TRIGGER) == 0 ? newTarget : attacking)) {
            openerUsed = true;
            select(controls.value(Option.MISERY_SLOT) - 1);
        }
    }

    private boolean runScripts(EntityLivingBase aimed, boolean newTarget, boolean wounded, boolean killed) {
        if (!controls.active(Module.SCRIPTS)) {
            return false;
        }
        boolean advanced = controls.value(Option.SCRIPT_MODE) == 1;
        if (!advanced) {
            return newTarget && select(controls.value(Option.MIDDLE_SLOT) - 1);
        }
        for (ScriptRule rule : controls.scripts) {
            boolean triggered = rule.trigger == ScriptRule.Trigger.TARGET && newTarget
                || rule.trigger == ScriptRule.Trigger.LOW_HEALTH && wounded
                || rule.trigger == ScriptRule.Trigger.KILL && killed;
            if (rule.enabled && triggered && tick >= rule.nextTick) {
                rule.nextTick = tick + rule.cooldown;
                if (runAction(rule.action, aimed)) {
                    if (controls.value(Option.DEBUG_LOG) == 1 && controls.chat) {
                        mod.chat("Script ran: " + rule.action.label);
                    }
                    return true;
                }
            }
        }
        return false;
    }

    private boolean runAction(ScriptRule.Action action, EntityLivingBase aimed) {
        switch (action) {
            case MIDDLE_SLOT: return select(controls.value(Option.MIDDLE_SLOT) - 1);
            case SOUP: return healWithSoup();
            case EGG: return aimed != null && throwEgg();
            case REFILL: return refillPotion();
            default: throw new IllegalArgumentException("Unsupported script action");
        }
    }

    private void attack(EntityLivingBase aimed, EntityLivingBase auraTarget, boolean aura) {
        if (tick < nextAttack || player.isUsingItem() || sprintJumpPlayer != null) {
            return;
        }
        boolean clicking = aimed != null && controls.active(Module.AUTO_CLICKER)
            && mc.gameSettings.keyBindAttack.isKeyDown();
        if (pit && mod.combat.holdingBow()) {
            return;
        }
        if (clicking) {
            double gap = (double) TICKS_PER_SECOND / controls.value(Option.CLICK_RATE);
            if (controls.value(Option.CLICK_MODE) == 1) {
                gap *= 0.85 + 0.30 * random.nextDouble();
            }
            strike(aimed, gap);
        } else if (auraTarget != null) {
            if (aura) {
                mod.combat.face(auraTarget, false, 180);
            }
            strike(auraTarget, (double) TICKS_PER_SECOND / controls.value(aura ? Option.KILLAURA_RATE : Option.AURA_RATE));
        }
    }

    private void strike(EntityLivingBase target, double gap) {
        double scheduled = nextAttack > tick - 1 ? nextAttack : tick;
        nextAttack = scheduled + gap;
        if (pit && mod.combat.blocks(target)) {
            return;
        }
        player.swingItem();
        mc.playerController.attackEntity(player, target);
    }

    private boolean select(int slot) {
        if (player.inventory.currentItem == slot) {
            return false;
        }
        player.inventory.currentItem = slot;
        return true;
    }

    private boolean throwEgg() {
        if (tick < nextEgg || player.isUsingItem()) {
            return false;
        }
        int slot = find(0, 9, stack -> stack.getItem() == Items.egg
            && (!pit || !mod.items.locked(player.inventory.currentItem) && !PitItems.has(stack, "heal")));
        if (slot < 0) {
            return false;
        }
        nextEgg = tick + controls.value(Option.EGG_RATE);
        int previous = player.inventory.currentItem;
        select(slot);
        try {
            return mc.playerController.sendUseItem(player, world, player.getHeldItem());
        } finally {
            select(previous);
        }
    }

    private boolean healWithSoup() {
        if (tick < nextSoup || player.getHealth() >= player.getMaxHealth() || (pit && player.isUsingItem())) {
            return false;
        }
        int slot = find(0, 9, stack -> stack.getItem() == Items.mushroom_stew);
        if (slot < 0) {
            return false;
        }
        nextSoup = tick + 20;
        if (pit) {
            int previous = player.inventory.currentItem;
            select(slot);
            try {
                mc.playerController.sendUseItem(player, world, player.getHeldItem());
            } finally {
                select(previous);
            }
            return true;
        }
        UUID id = player.getUniqueID();
        IntegratedServer server = mc.getIntegratedServer();
        server.addScheduledTask(() -> {
            if (server.getPublic()) {
                return;
            }
            EntityPlayerMP host = server.getConfigurationManager().getPlayerByUUID(id);
            if (host == null || !host.isEntityAlive() || host.getHealth() >= host.getMaxHealth()) {
                return;
            }
            ItemStack stack = host.inventory.getStackInSlot(slot);
            if (stack != null && stack.getItem() == Items.mushroom_stew) {
                if (!host.capabilities.isCreativeMode) {
                    host.inventory.setInventorySlotContents(slot, new ItemStack(Items.bowl));
                }
                host.heal(6);
                host.inventoryContainer.detectAndSendChanges();
            }
        });
        return true;
    }

    private boolean refillPotion() {
        if (pit) {
            Predicate<ItemStack> jump = stack -> {
                if (PitItems.has(stack, "jump potion") || PitItems.has(stack, "jump boost")) {
                    return true;
                }
                if (stack.getItem() != Items.potionitem) {
                    return false;
                }
                java.util.List<PotionEffect> effects = Items.potionitem.getEffects(stack);
                return effects != null && effects.stream().anyMatch(effect -> effect.getPotionID() == Potion.jump.id);
            };
            return find(0, 9, jump) < 0 && refill(jump, -1);
        }
        return refill(stack -> stack.getItem() == Items.potionitem && ItemPotion.isSplash(stack.getItemDamage()), -1);
    }

    private boolean refillObsidian() {
        Predicate<ItemStack> obsidian = stack -> stack.getItem() == net.minecraft.item.Item.getItemFromBlock(Blocks.obsidian);
        int low = -1;
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = player.inventory.getStackInSlot(slot);
            if (stack != null && obsidian.test(stack)) {
                if (stack.stackSize >= controls.value(Option.OBSIDIAN_MIN)) {
                    return false;
                }
                low = slot;
            }
        }
        int threshold = controls.value(Option.OBSIDIAN_MIN);
        return refill(stack -> obsidian.test(stack) && stack.stackSize >= threshold, low);
    }

    private boolean refill(Predicate<ItemStack> matcher, int destination) {
        if (player.openContainer != player.inventoryContainer || player.inventory.getItemStack() != null) {
            return false;
        }
        if (destination < 0) {
            for (int slot = 0; slot < 9; slot++) {
                if (player.inventory.getStackInSlot(slot) == null && (!pit || !mod.items.locked(slot))) {
                    destination = slot;
                    break;
                }
            }
        }
        if (destination < 0 || pit && mod.items.locked(destination)) {
            return false;
        }
        int source = find(9, 36, matcher);
        if (source < 0) {
            return false;
        }
        mc.playerController.windowClick(player.inventoryContainer.windowId, source, destination, 2, player);
        return true;
    }

    private int find(int first, int end, Predicate<ItemStack> matcher) {
        for (int slot = first; slot < end; slot++) {
            ItemStack stack = player.inventory.getStackInSlot(slot);
            if (stack != null && stack.stackSize > 0 && matcher.test(stack)) {
                return slot;
            }
        }
        return -1;
    }
}
