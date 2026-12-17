package dev.range.practice;

import dev.range.practice.Controls.Module;
import dev.range.practice.Controls.Option;
import dev.range.practice.foxtrot.Hud.TelebowHUD;
import dev.range.practice.foxtrot.Misc.AutoGhead;
import dev.range.practice.foxtrot.Misc.AutoPantSwap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemSpade;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class PitCombat {
    private static final int FIRST_AID_COOLDOWN_TICKS = 30 * 20;
    private static final int MOOSHROOM_SPAWN_EGG = 96;
    private static final int SKELETON_SPAWN_EGG = 51;
    private static final double MELEE_REACH = 4.5;
    private static final double ARMA_COMBAT_RANGE = 8;
    private static final int HIT_SWING_WINDOW = 3;
    private static final String PERUN = "Combo: Perun's Wrath";
    private static final String VENOM = "Combo: Venom";
    private static final Item[] DIAMOND_ARMOR = {
        Items.diamond_boots, Items.diamond_leggings, Items.diamond_chestplate, Items.diamond_helmet
    };
    private static final Pattern ENCHANT_DAMAGE = Pattern.compile(
        "^(?:\\[DAMAGE\\]|DAMAGE!)\\s+(Perun|Venom|Mind Assault|Pain Focus|Shark|Gamble|Regularity)"
        + "\\s*:\\s*\\+?(\\d{1,5}(?:\\.\\d{1,3})?)\\s*(hp|hearts?)\\s*$", Pattern.CASE_INSENSITIVE);
    private final Minecraft mc;
    private final RangePractice mod;
    private final Controls controls;
    private final PitItems items;
    private final Random random = new Random();
    private final EnumMap<Consumable, Long> cooldowns = new EnumMap<>(Consumable.class);
    private World world;
    private EntityPlayerSP owner;
    private final PitItems.Swap[] venomArmor = new PitItems.Swap[4];
    private PitItems.Swap pants, boots, manualPants, venomWeapon, darkWeapon;
    private PitItems.Swap manualVenomPants, venomDefensePants, autoArmaBoots;
    private VenomStage venomStage = VenomStage.READY;
    private final Map<EntityPlayer, Integer> recentSwings = new HashMap<>();
    private final Map<EntityPlayer, Integer> darkHits = new HashMap<>();
    private final Map<String, Float> incomingDamage = new java.util.LinkedHashMap<>();
    private int incomingDamageAt;
    private float healthBeforeHit, pendingDamage;
    private int selfHurtTime, revengeTimer, pendingHitTick = -1;
    private int venomSlot = -1, venomReturn = -1;
    private boolean paused, venomRestored, restoreRequested, venomStarted, venomAfterPantsRestore;
    private Module pantsOwner;
    private Consumable autoConsumable;
    private boolean darkRestorePending;
    private int swordReturn = -1, darkReturn = -1, darkSlot = -1;
    private ItemStack autoUse, bowStack;
    private int useSlot, useReturn;
    private Module useReturnModule;
    private long useUntil, nextUseAttempt, fireAt, nextDraw, telebowUntil, teleportUntil, lastHitAt, damageAt;
    private PendingUse pendingUse;
    private ItemStack manualBow, perunItem, venomItem;
    private int drawTicks;
    private float shotYaw, shotPitch, hitHealth, damage;
    private double shotX, shotY, shotZ;
    private UUID hitTarget;
    private int perunHits, venomHits, targetHurtTime;
    private int perunCadence, venomCadence, pendingPerunCadence, pendingVenomCadence;
    private boolean countedHit;
    private final Map<String, Float> enchantDamage = new LinkedHashMap<>();
    private long reportedDamageAt;
    private boolean useDown, holdingUse;
    private boolean useQueued, usePressedThisTick;
    private boolean podTriggered, phoenixTriggered, podDamaged;
    private boolean eggOffered, manualUse, singleShot, boundVenom;
    private int bulletReturn = -1, bulletSlot;
    private int eggSlot = -1, eggReturn, eggCount;

    private enum VenomStage { READY, VENOM, DEFENSE }

    enum Consumable {
        GOLDEN_HEAD(Module.AUTO_GHEAD, Option.CONSUMABLE_HEALTH, Items.skull, "Golden Head"),
        STEAK(Module.AUTO_STEAK, Option.STEAK_HEALTH, Items.cooked_beef, "AAA Steak", "Tasty Steak"),
        AURA(Module.AUTO_AURA_ITEM, null, null, "Aura of Protection"),
        EGG(Module.AUTO_HEAL_EGG, Option.HEAL_EGG_HEALTH, Items.spawn_egg, "First-Aid Egg"),
        SOUP(Module.AUTO_SOUP, Option.SOUP_HEALTH, Items.mushroom_stew, "Tasty Soup", "Assist Soup"),
        RAGE_POTATO(Module.AUTO_POTATO, Option.POTATO_HEALTH, Items.baked_potato, "Rage Potato"),
        CHICKEN(null, null, Items.cooked_chicken, "Marvelous Chicken");

        final Module module;
        final Option health;
        private final Item item;
        private final String[] names;

        Consumable(Module module, Option health, Item item, String... names) {
            this.module = module;
            this.health = health;
            this.item = item;
            this.names = names;
        }

        boolean matches(ItemStack stack) {
            if (stack == null || stack.stackSize <= 0 || item != null && stack.getItem() != item) return false;
            if (this == GOLDEN_HEAD && AutoGhead.isGhead(stack)
                || this == EGG && AutoGhead.isEgg(stack)) return true;
            for (String name : names) {
                if (PitItems.named(stack, name)) return true;
            }
            return false;
        }

        boolean ready(ItemStack stack) {
            return matches(stack) && (this != EGG || stack.getMetadata() == MOOSHROOM_SPAWN_EGG);
        }

        boolean onCooldown(ItemStack stack) {
            return this == EGG && matches(stack) && stack.getMetadata() == SKELETON_SPAWN_EGG;
        }
    }

    private static final class PendingUse {
        final Consumable item;
        final int slot;
        final int count;
        final long until;

        PendingUse(Consumable item, int slot, int count, long until) {
            this.item = item;
            this.slot = slot;
            this.count = count;
            this.until = until;
        }

        boolean confirmed(ItemStack stack) {
            if (item == Consumable.EGG) return item.onCooldown(stack);
            return stack == null || item.matches(stack) && stack.stackSize < count
                || item == Consumable.SOUP && stack.getItem() == Items.bowl;
        }
    }

    PitCombat(Minecraft mc, RangePractice mod, PitItems items) {
        this.mc = mc;
        this.mod = mod;
        this.items = items;
        controls = mod.controls;
    }

    void syncWorld() {
        if (world != mc.theWorld || owner != player()) {
            clearUnusedUsePress();
            holdUse(false);
            world = mc.theWorld;
            owner = player();
            manualUse = singleShot = boundVenom = false;
            bulletReturn = -1;
            darkRestorePending = false;
            pants = boots = manualPants = venomWeapon = darkWeapon = null;
            manualVenomPants = venomDefensePants = autoArmaBoots = null;
            venomStage = VenomStage.READY;
            clearDarkHits();
            incomingDamage.clear();
            healthBeforeHit = -1;
            pendingDamage = 0;
            selfHurtTime = revengeTimer = 0;
            Arrays.fill(venomArmor, null);
            venomSlot = venomReturn = -1;
            venomRestored = restoreRequested = venomStarted = venomAfterPantsRestore = false;
            pantsOwner = null;
            swordReturn = darkReturn = -1;
            bowStack = autoUse = null;
            autoConsumable = null;
            useReturnModule = null;
            useQueued = false;
            nextDraw = telebowUntil = teleportUntil = lastHitAt = damageAt = reportedDamageAt = 0;
            manualBow = perunItem = venomItem = null;
            hitTarget = null;
            perunHits = venomHits = 0;
            perunCadence = venomCadence = 0;
            damage = 0;
            enchantDamage.clear();
            useDown = podTriggered = phoenixTriggered = podDamaged = false;
            cooldowns.clear();
            eggOffered = false;
            eggSlot = -1;
            nextUseAttempt = 0;
            pendingUse = null;
        }
    }

    void prepareInput() {
        boolean inPit = mod.engine.inPitWorld();
        restoreConsumableSlot();
        if (!venomActive()) venomStarted = false;
        boolean trackForHud = on(Module.HUD_TARGET) && value(Option.TARGET_HUD_TIMEOUT) > 0;
        boolean trackForArma = inPit && on(Module.AUTO_ARMA) && !paused && !mod.pit.inSpawn();
        boolean trackForDamage = inPit && on(Module.INCOMING_DAMAGE) && player() != null
            && mod.pit.insideRing(new net.minecraft.util.BlockPos(player()));
        if (player() == null || !player().isEntityAlive() || !inPit || !on(Module.INCOMING_DAMAGE)
            || value(Option.INCOMING_DAMAGE_TIMEOUT) > 0
                && player().ticksExisted - incomingDamageAt >= value(Option.INCOMING_DAMAGE_TIMEOUT) * 20) {
            incomingDamage.clear();
        }
        if ((trackForHud || trackForArma || trackForDamage) && player() != null && player().isEntityAlive() && !player().isSpectator()
            && !mod.overlay.cameraActive()) {
            trackIncomingPlayerHit(player());
        } else if (player() != null) {
            recentSwings.clear();
            pendingHitTick = -1;
            selfHurtTime = player().hurtTime;
            healthBeforeHit = player().getHealth() + player().getAbsorptionAmount();
            revengeTimer = player().getRevengeTimer();
        }
        if (inPit && player().isEntityAlive() && !mod.overlay.cameraActive()) {
            updateConsumption();
            updateEggSelection();
            if (mod.pit.venomUntil <= now()) {
                venomRestored = false;
            }
            if (!boundVenom && (!on(Module.VENOM_SWAP) || !controls.manualVenom())) {
                restoreRequested |= venomStage != VenomStage.READY;
            }
            if (restoreRequested || venomStage == VenomStage.READY && hasVenomGear() && !venomActive() && (value(Option.VENOM_RESTORE) == 1
                || !on(Module.VENOM_SWAP) || controls.manualVenom())) {
                restoreVenom();
            }
            if (darkRestorePending && items.canSwap()) {
                darkRestorePending = false;
                if (pantsOwner == Module.DARK_SWAP) action(Module.DARK_SWAP);
            }
            updateAutoArma();
        }
        boolean ready = mod.engine.canPlay() && (inPit ? !paused : autoUse != null && autoConsumable == null)
            && mc.currentScreen == null && mc.inGameHasFocus && player().isEntityAlive() && !player().isSpectator()
            && !mod.overlay.cameraActive();
        KeyBinding use = mc.gameSettings.keyBindUseItem;
        if (useQueued) {
            useQueued = false;
            ItemStack expected = bowStack == null ? autoUse : bowStack;
            boolean allowed = bowStack != null ? (singleShot || on(Module.AUTO_BOW)) && !mod.pit.inSpawn() : autoUseAllowed();
            if (!ready || !allowed || expected == null || owner.getHeldItem() != expected
                || owner.isUsingItem() || RangePractice.physical(use) || use.getKeyCode() == 0) {
                cancelBow();
                endConsumable();
                return;
            }
            if (autoConsumable != null) {
                trackUse(autoConsumable, useSlot, autoUse);
                useUntil = now() + 35;
            }
            KeyBinding.onTick(use.getKeyCode());
            usePressedThisTick = true;
            return;
        }
        if (holdingUse) {
            ItemStack held = owner.getHeldItem();
            if (ready && owner.isUsingItem() && (bowStack != null && held == bowStack && (singleShot || on(Module.AUTO_BOW))
                || autoUse != null && held == autoUse && autoUseAllowed() && now() < useUntil)) {
                holdUse(true);
            } else {
                cancelBow();
                endConsumable();
            }
        }
    }

    void finishInput() {
        if (!usePressedThisTick) return;
        clearUnusedUsePress();
        if (bowStack != null) {
            if (owner.getHeldItem() == bowStack && owner.isUsingItem()) {
                fireAt = now() + value(Option.BOW_DRAW) + random.nextInt(value(Option.BOW_VARIATION) + 1);
                holdUse(true);
            } else {
                singleShot = false;
                bowStack = null;
                nextDraw = now() + 10;
            }
        } else if (autoUse != null) {
            if (autoConsumable != null && owner.getHeldItem() == autoUse && owner.isUsingItem()) {
                holdUse(true);
            } else {
                endConsumable();
            }
        }
    }

    private void clearUnusedUsePress() {
        if (usePressedThisTick && !RangePractice.physical(mc.gameSettings.keyBindUseItem)) {
            // A screen can take focus after the press was queued.
            mc.gameSettings.keyBindUseItem.isPressed();
        }
        usePressedThisTick = false;
    }

    boolean paused() {
        return paused;
    }

    void togglePause() {
        paused = !paused;
        if (paused) {
            podDamaged = false;
            cancelBow();
            endConsumable();
        }
        mod.chat(paused ? "Combat automation paused" : "Combat automation resumed");
    }

    private void holdUse(boolean hold) {
        if (hold || holdingUse) {
            KeyBinding use = mc.gameSettings.keyBindUseItem;
            KeyBinding.setKeyBindState(use.getKeyCode(), hold || RangePractice.physical(use));
        }
        holdingUse = hold;
    }

    boolean usePressed() {
        if (paused || useDown || !player().isEntityAlive() || bowStack != null || autoUse != null) {
            return false;
        }
        boolean swapped = items.rightSwap();
        if (!swapped) {
            observeConsumable(player().getHeldItem());
        }
        useDown = true;
        return swapped;
    }

    boolean tick(EntityLivingBase target, boolean damaged) {
        EntityPlayerSP player = player();
        long now = now();
        boolean right = RangePractice.physical(mc.gameSettings.keyBindUseItem);
        if (right && usePressed()) {
            return true;
        }
        useDown = right;

        trackTelebow(right);
        if (teleportUntil > now) {
            if (player.getDistanceSq(shotX, shotY, shotZ) >= 64) {
                if (on(Module.TELEBOW_ROTATION)) {
                    player.rotationYaw = shotYaw;
                    player.rotationPitch = shotPitch;
                }
                teleportUntil = 0;
            }
            shotX = player.posX;
            shotY = player.posY;
            shotZ = player.posZ;
        }
        // Input events may queue a use after START, before this END tick.
        if (useQueued) return true;
        if (autoUse != null) {
            if (now < useUntil && player.getHeldItem() == autoUse && player.isUsingItem()) {
                return true;
            }
            endConsumable();
        }
        autoArmor(target, damaged);
        if (mc.currentScreen != null) {
            return true;
        }
        boolean eggEligible = eggEligible();
        if (!eggEligible) eggOffered = false;
        if (eggOffered && Consumable.EGG.ready(player.getHeldItem())) return true;
        if (!right && !holdingBow() && !player.isUsingItem() && !mod.pit.inSpawn()
            && pendingUse == null && now >= nextUseAttempt) {
            for (Consumable item : Consumable.values()) {
                if (item == Consumable.EGG) {
                    if (eggEligible && offerEgg()) return true;
                } else if (item.module != null && on(item.module)
                    && (item == Consumable.AURA || player.getHealth() < player.getMaxHealth() && atHealth(player, value(item.health)))
                    && useConsumable(item)) {
                    return true;
                }
            }
        }
        return bow(right);
    }

    private boolean offerEgg() {
        if (eggOffered) return false;
        if (!Consumable.EGG.ready(player().getHeldItem())) {
            int slot = items.find(9, Consumable.EGG::ready);
            if (slot < 0 || !items.swapReady(Module.AUTO_HEAL_EGG, slot)) return false;
            int previous = player().inventory.currentItem;
            if (!items.selectHotbar(Module.AUTO_HEAL_EGG, slot)) return false;
            eggReturn = previous;
            eggSlot = slot;
            eggCount = player().getHeldItem().stackSize;
        }
        eggOffered = true;
        return true;
    }

    private boolean eggEligible() {
        return on(Module.AUTO_HEAL_EGG) && !mod.pit.pauseDuringBeast(Option.EGG_PAUSE_BEAST)
            && player().getHealth() < player().getMaxHealth()
            && atHealth(player(), value(Option.HEAL_EGG_HEALTH));
    }

    private void updateEggSelection() {
        if (eggSlot < 0) return;
        ItemStack held = player().getHeldItem();
        if (player().inventory.currentItem != eggSlot) {
            eggSlot = -1;
        } else if ((paused || !eggEligible() || mod.pit.inSpawn() || !Consumable.EGG.ready(held) || held.stackSize < eggCount)
            && mc.currentScreen == null && mc.inGameHasFocus && !RangePractice.physical(mc.gameSettings.keyBindUseItem)
            && items.swapReady(Module.AUTO_HEAL_EGG, Boolean.FALSE)
            && (eggReturn == eggSlot || items.selectHotbar(Module.AUTO_HEAL_EGG, eggReturn))) {
            eggSlot = -1;
        }
    }

    boolean useSoup() {
        return !mod.pit.inSpawn() && !holdingBow() && !player().isUsingItem() && !useDown
            && player().getHealth() < player().getMaxHealth()
            && useConsumable(Consumable.SOUP);
    }

    boolean manualScriptUse(boolean soup) {
        if (pendingUse != null || now() < nextUseAttempt) return false;
        int slot = items.find(9, stack -> soup ? Consumable.SOUP.ready(stack) : stack.getItem() == Items.egg);
        if (!queueItemUse(slot, soup ? Consumable.SOUP : null)) return false;
        manualUse = true;
        return true;
    }

    boolean throwPracticeEgg(int slot) {
        return queueItemUse(slot, null);
    }

    private boolean useConsumable(Consumable item) {
        if (item == Consumable.EGG || pendingUse != null || now() < nextUseAttempt || item == Consumable.AURA
            && now() < cooldowns.getOrDefault(item, 0L)) {
            return false;
        }
        int slot = items.find(9, item::ready);
        return slot >= 0 && (slot == player().inventory.currentItem || items.swapReady(item.module, slot))
            && queueItemUse(slot, item);
    }

    private boolean queueItemUse(int slot, Consumable item) {
        if (slot < 0 || autoUse != null || useReturnModule != null || bowStack != null || useQueued
            || mc.gameSettings.keyBindUseItem.getKeyCode() == 0
            || RangePractice.physical(mc.gameSettings.keyBindUseItem)) return false;
        int previous = player().inventory.currentItem;
        Module module = item == null || item.module == null ? Module.SCRIPTS : item.module;
        if (slot != previous && !items.selectHotbar(module, slot)) return false;
        useSlot = slot;
        useReturn = previous;
        autoUse = player().getHeldItem();
        autoConsumable = item;
        useQueued = true;
        return true;
    }

    private boolean autoUseAllowed() {
        if (manualUse) return true;
        if (autoConsumable == null) return on(Module.SCRIPTS);
        if (!mod.engine.inPitWorld()) return false;
        return !mod.pit.inSpawn()
            && (autoConsumable == Consumable.SOUP ? on(Module.SCRIPTS) : on(autoConsumable.module));
    }

    private void endConsumable() {
        if (autoUse != null) {
            if (owner.getHeldItem() == autoUse && owner.isUsingItem()) {
                owner.clearItemInUse();
            }
            if (useSlot != useReturn && owner.inventory.currentItem == useSlot) {
                useReturnModule = autoConsumable == null || autoConsumable.module == null ? Module.SCRIPTS : autoConsumable.module;
                restoreConsumableSlot();
            }
            autoUse = null;
            manualUse = false;
            autoConsumable = null;
            useQueued = false;
            holdUse(false);
        }
    }

    private void restoreConsumableSlot() {
        if (useReturnModule != null && (owner.inventory.currentItem != useSlot
            || owner.isEntityAlive() && mc.currentScreen == null && items.selectHotbar(useReturnModule, useReturn))) {
            useReturnModule = null;
        }
    }

    private void observeConsumable(ItemStack held) {
        if (pendingUse == null) {
            for (Consumable item : Consumable.values()) {
                if (item.ready(held)) {
                    trackUse(item, player().inventory.currentItem, held);
                    return;
                }
            }
        }
    }

    private void trackUse(Consumable item, int slot, ItemStack stack) {
        pendingUse = new PendingUse(item, slot, stack.stackSize, now() + 40);
        nextUseAttempt = now() + 10;
    }

    private void updateConsumption() {
        if (pendingUse != null) {
            ItemStack stack = player().inventory.getStackInSlot(pendingUse.slot);
            if (pendingUse.confirmed(stack)) {
                switch (pendingUse.item) {
                    case EGG:
                        cooldowns.put(Consumable.EGG, now() + FIRST_AID_COOLDOWN_TICKS);
                        break;
                    case AURA: cooldowns.put(Consumable.AURA, now() + value(Option.AURA_DURATION) * 20L); break;
                    case CHICKEN: cooldowns.put(Consumable.CHICKEN, now() + 120 * 20); break;
                    default: break;
                }
                pendingUse = null;
            } else if (now() >= pendingUse.until) {
                pendingUse = null;
            }
        }
    }

    void eggKills(int count) {
        updateConsumption();
        cooldowns.computeIfPresent(Consumable.EGG, (item, until) -> Math.max(now(), until - 5L * 20 * count));
    }

    private void autoArmor(EntityLivingBase target, boolean damaged) {
        if (player().isUsingItem() || !items.canSwap()) {
            return;
        }
        if (venomActive()) {
            if (venomStarted || items.swapReady(Module.VENOM_SWAP, Boolean.TRUE)) {
                venomStarted = true;
                equipVenom();
            }
            return;
        }
        if (venomArmor[1] != null || venomStage != VenomStage.READY || manualPants != null || pantsOwner == Module.DARK_SWAP) {
            return;
        }
        float health = player().getHealth();
        float maxHealth = player().getMaxHealth();
        boolean usePod = defensivePantsNeeded(health, maxHealth, value(Option.POD_HEALTH), value(Option.POD_RESTORE_HEALTH),
            pantsOwner == Module.AUTO_POD);
        boolean usePhoenix = defensivePantsNeeded(health, maxHealth, value(Option.PHOENIX_HEALTH), value(Option.PHOENIX_RESTORE_HEALTH),
            pantsOwner == Module.AUTO_PHOENIX);
        boolean podEligible = on(Module.AUTO_POD) && usePod && !podTriggered
            && (pantsOwner == Module.AUTO_POD || podSlot() >= 0);
        podDamaged = podEligible && pantsOwner != Module.AUTO_POD
            && (damaged || podDamaged);
        ItemStack worn = player().getCurrentArmor(1);
        boolean spentArmor = (pantsOwner == Module.AUTO_PHOENIX || pantsOwner == Module.AUTO_CHECKOUT) && pants != null
            && PitItems.lives(pants.equipped) == 1 && worn == null;
        boolean spentPhoenix = pantsOwner == Module.AUTO_PHOENIX && spentArmor;
        if (pantsOwner == Module.AUTO_PHOENIX && pants != null) {
            int before = PitItems.lives(pants.equipped);
            int after = PitItems.lives(worn);
            phoenixTriggered |= spentPhoenix || before >= 0 && after >= 0 && after < before
                && PitItems.sameGear(worn, pants.equipped);
        }
        Module wanted = null;
        if (on(Module.AUTO_PHOENIX) && usePhoenix && !phoenixTriggered
            && (pantsOwner == Module.AUTO_PHOENIX || pantsWith("Phoenix") >= 0)) {
            wanted = Module.AUTO_PHOENIX;
        } else if (podEligible && (pantsOwner == Module.AUTO_POD || value(Option.POD_TRIGGER) == 0 || podDamaged)) {
            wanted = Module.AUTO_POD;
        } else if (on(Module.AUTO_CHECKOUT) && !mod.pit.inSpawn() && mod.pit.bounty() >= 5000
            && (pantsOwner == Module.AUTO_CHECKOUT || pantsWith("Self-checkout") >= 0)) {
            wanted = Module.AUTO_CHECKOUT;
        } else if (on(Module.AUTO_DARK) && target instanceof EntityPlayer
            && atHealth(target, value(Option.DARK_HEALTH))
            && (PitItems.pantsEnchant((EntityPlayer) target, "Escape Pod") || PitItems.pantsEnchant((EntityPlayer) target, "Phoenix"))) {
            wanted = Module.AUTO_DARK;
        } else if (on(Module.AUTO_MISERY) && target instanceof EntityPlayer
            && ((EntityPlayer) target).getCurrentArmor(1) != null
            && ((EntityPlayer) target).getCurrentArmor(1).getItem() == Items.leather_leggings
            && (pantsOwner == Module.AUTO_MISERY || value(Option.MISERY_TRIGGER) == 0 || mc.gameSettings.keyBindAttack.isKeyDown())) {
            wanted = Module.AUTO_MISERY;
        } else if (on(Module.PAPARAZZI) && value(Option.PAPARAZZI_EQUIP) == 1
            && mod.pit.paparazziWindow()) {
            wanted = Module.PAPARAZZI;
        }
        if (pants != null && wanted != pantsOwner) {
            if (items.swapReady(pantsOwner, Boolean.FALSE)) {
                items.restore(pants, spentArmor, () -> {
                    pants = null;
                    pantsOwner = null;
                });
            }
            return;
        }
        if (wanted == null || pants != null) {
            return;
        }
        int slot = pantsSlot(wanted);
        if (slot < 0 || !items.swapReady(wanted, slot)) return;
        Module owner = wanted;
        items.equip(owner, slot, 1, swapped -> {
            pants = swapped;
            pantsOwner = owner;
        });
    }

    private int pantsSlot(Module wanted) {
        int slot;
        switch (wanted) {
            case AUTO_POD: slot = podSlot(); break;
            case AUTO_CHECKOUT: slot = pantsWith("Self-checkout"); break;
            case AUTO_PHOENIX: slot = pantsWith("Phoenix"); break;
            case PAPARAZZI: slot = pantsWith("Paparazzi"); break;
            case AUTO_MISERY:
                slot = items.find(36, stack -> PitItems.nonVenomDarks(stack) && PitItems.hasEnchant(stack, "Misery"));
                break;
            default: slot = items.find(36, PitItems::nonVenomDarks); break;
        }
        return slot;
    }

    static boolean atHealth(EntityLivingBase player, int tenths) {
        return player.getHealth() <= healthLimit(player.getMaxHealth(), tenths);
    }

    static float healthLimit(float maxHealth, int tenths) {
        return maxHealth * tenths / 10f;
    }

    static boolean defensivePantsNeeded(float health, float maxHealth, int switchAt, int restoreAt, boolean equipped) {
        if (equipped && restoreAt > switchAt) {
            return health < healthLimit(maxHealth, restoreAt);
        }
        return health <= healthLimit(maxHealth, switchAt);
    }

    boolean venomActive() {
        return world != null && !venomRestored && !restoreRequested && !controls.manualVenom() && !boundVenom
            && on(Module.VENOM_SWAP) && mod.pit.venomUntil > now();
    }

    private void equipVenom() {
        for (int armor = 0; armor < venomArmor.length; armor++) {
            if (armor == 0 && (boots != null || autoArmaBoots != null)) continue;
            Item item = DIAMOND_ARMOR[armor];
            ItemStack worn = player().getCurrentArmor(armor);
            if (venomArmor[armor] == null && (worn == null || worn.getItem() != item)) {
                int piece = armor;
                if (items.equip(Module.VENOM_SWAP, items.find(36, stack -> stack.getItem() == item), piece,
                    swapped -> venomArmor[piece] = swapped)) return;
            }
        }
        if (venomSlot < 0 && bowStack == null) {
            int destination = venomWeapon == null ? value(Option.VENOM_SLOT) - 1 : venomWeapon.destination - 36;
            if (items.locked(destination)) {
                return;
            }
            ItemStack stored = player().inventory.getStackInSlot(destination);
            int slot = PitItems.combatSpade(stored) ? destination : items.find(36, PitItems::combatSpade);
            if (venomWeapon == null && slot != destination) {
                items.weapon(Module.VENOM_SWAP, slot, destination, swapped -> venomWeapon = swapped);
                return;
            }
            if (venomWeapon != null && PitItems.sameGear(venomWeapon.equipped, player().inventory.getStackInSlot(destination))
                || slot == destination) {
                int previous = player().inventory.currentItem;
                if (destination == previous || items.selectHotbar(Module.VENOM_SWAP, destination)) {
                    venomReturn = previous;
                    venomSlot = destination;
                }
            }
        }
    }

    private boolean hasVenomGear() {
        if (venomSlot >= 0 || venomWeapon != null) {
            return true;
        }
        for (PitItems.Swap armor : venomArmor) {
            if (armor != null) {
                return true;
            }
        }
        return false;
    }

    boolean cycleVenom() {
        if (restoreRequested || venomStage == VenomStage.READY && hasVenomGear() || !items.canSwap() || player().isUsingItem()) return false;
        if (pantsOwner == Module.DARK_SWAP || manualPants != null) {
            mod.chat("Restore your other manual pants swap before starting Venom Swap");
            return false;
        }
        if (venomStage == VenomStage.DEFENSE) {
            requestVenomRestore();
            return true;
        }
        ItemStack worn = player().getCurrentArmor(1);
        if (venomStage == VenomStage.READY) {
            if (pants == null) return equipManualVenom();
            venomAfterPantsRestore = true;
            if (items.restore(pants, () -> {
                pants = null;
                pantsOwner = null;
                boolean proceed = venomAfterPantsRestore;
                venomAfterPantsRestore = false;
                if (proceed && !restoreRequested && (boundVenom || on(Module.VENOM_SWAP) && controls.manualVenom())) equipManualVenom();
            })) return true;
            venomAfterPantsRestore = false;
            mod.chat("Unlock the original pants slot before starting Venom Swap");
            return false;
        }
        if (!PitItems.venomPants(worn) || manualVenomPants != null && !PitItems.sameGear(worn, manualVenomPants.equipped)) {
            requestVenomRestore();
            return false;
        }
        boolean protection = value(Option.VENOM_LEGGINGS) == 1;
        int slot = items.find(36, stack -> PitItems.venomDefense(stack, protection));
        if (slot < 0) slot = items.find(36, stack -> PitItems.venomDefense(stack, !protection));
        if (items.equip(Module.VENOM_SWAP, slot, 1, swapped -> {
            venomDefensePants = swapped;
            venomStage = VenomStage.DEFENSE;
        })) return true;
        mod.chat("No available diamond or Protection I leggings");
        return false;
    }

    private boolean equipManualVenom() {
        if (PitItems.venomPants(player().getCurrentArmor(1))) {
            venomStage = VenomStage.VENOM;
            equipSpade(Module.VENOM_SWAP, value(Option.VENOM_SLOT) - 1);
            return true;
        }
        if (items.equip(Module.VENOM_SWAP, items.find(36, PitItems::venomPants), 1, swapped -> {
            manualVenomPants = swapped;
            venomStage = VenomStage.VENOM;
            if (!restoreRequested) equipSpade(Module.VENOM_SWAP, value(Option.VENOM_SLOT) - 1);
        })) return true;
        mod.chat("No available Combo: Venom pants");
        return false;
    }

    void requestVenomRestore() {
        items.cancelScheduledSwap(Module.VENOM_SWAP);
        venomAfterPantsRestore = false;
        if (!hasVenomGear() && venomStage == VenomStage.READY && !items.movingGear(Module.VENOM_SWAP)) {
            mod.chat("No Venom gear to restore");
            return;
        }
        venomRestored |= venomActive();
        restoreRequested = true;
        restoreVenom();
        mod.chat(restoreRequested ? "Venom restore queued"
            : "Venom gear restored");
    }

    private void restoreVenom() {
        if (player().isUsingItem() || !items.canSwap()) return;
        if (venomDefensePants != null) {
            items.restore(venomDefensePants, () -> venomDefensePants = null);
            return;
        }
        if (manualVenomPants != null) {
            items.restore(manualVenomPants, () -> manualVenomPants = null);
            return;
        }
        venomStage = VenomStage.READY;
        boundVenom = false;
        if (venomWeapon != null) {
            items.restore(venomWeapon, () -> venomWeapon = null);
            return;
        }
        if (venomSlot >= 0 && (player().inventory.currentItem != venomSlot || venomSlot == venomReturn
            || items.selectHotbar(Module.VENOM_SWAP, venomReturn))) {
            venomSlot = venomReturn = -1;
        }
        for (int armor = 0; armor < venomArmor.length; armor++) {
            if (venomArmor[armor] != null) {
                int piece = armor;
                items.restore(venomArmor[piece], () -> venomArmor[piece] = null);
                return;
            }
        }
        restoreRequested = hasVenomGear();
    }

    private void updateAutoArma() {
        EntityPlayerSP self = player();
        boolean enabled = on(Module.AUTO_ARMA) && !paused && !self.isSpectator() && !mod.pit.inSpawn();
        if (enabled) {
            int tick = self.ticksExisted;
            int timeout = value(Option.AUTO_ARMA_TIMEOUT) * 20;
            darkHits.entrySet().removeIf(hit -> tick - hit.getValue() >= timeout
                || !nearbyPlayer(self, hit.getKey(), ARMA_COMBAT_RANGE)
                || !PitItems.nonVenomDarks(hit.getKey().getCurrentArmor(1)));
        } else {
            darkHits.clear();
        }
        boolean needed = !darkHits.isEmpty() && !venomActive() && venomArmor[0] == null;
        if (self.isUsingItem() || !items.canSwap()) return;
        if (autoArmaBoots != null) {
            if (!needed && (!enabled || venomActive() || items.swapReady(Module.AUTO_ARMA, Boolean.FALSE))) {
                items.restore(autoArmaBoots, () -> autoArmaBoots = null);
            }
        } else if (needed && boots == null && !PitItems.armaBoots(self.getCurrentArmor(0))) {
            int slot = items.find(36, PitItems::armaBoots);
            if (slot >= 0 && items.swapReady(Module.AUTO_ARMA, slot)) {
                items.equip(Module.AUTO_ARMA, slot, 0, swapped -> autoArmaBoots = swapped);
            }
        }
    }

    private void clearDarkHits() {
        recentSwings.clear();
        darkHits.clear();
        pendingHitTick = -1;
    }

    private void trackIncomingPlayerHit(EntityPlayerSP self) {
        int tick = self.ticksExisted;
        recentSwings.entrySet().removeIf(swing -> tick - swing.getValue() > HIT_SWING_WINDOW + 1
            || !nearbyPlayer(self, swing.getKey(), MELEE_REACH));
        AxisAlignedBB hitbox = self.getEntityBoundingBox().expand(.55, .4, .55);
        for (EntityPlayer other : world.getEntitiesWithinAABB(EntityPlayer.class,
            self.getEntityBoundingBox().expand(MELEE_REACH, MELEE_REACH, MELEE_REACH))) {
            if (!nearbyPlayer(self, other, MELEE_REACH) || !other.isSwingInProgress || other.swingProgressInt > 1) continue;
            Vec3 eyes = other.getPositionEyes(1);
            Vec3 look = other.getLook(1);
            Vec3 end = eyes.addVector(look.xCoord * MELEE_REACH, look.yCoord * MELEE_REACH, look.zCoord * MELEE_REACH);
            if ((hitbox.isVecInside(eyes) || hitbox.calculateIntercept(eyes, end) != null) && other.canEntityBeSeen(self)) {
                recentSwings.put(other, tick);
            }
        }
        int latestRevenge = self.getRevengeTimer();
        float effectiveHealth = self.getHealth() + self.getAbsorptionAmount();
        float lost = healthBeforeHit < 0 ? 0 : Math.max(0, healthBeforeHit - effectiveHealth);
        healthBeforeHit = effectiveHealth;
        if (pendingHitTick >= 0) pendingDamage += lost;
        if (self.hurtTime > selfHurtTime) {
            pendingDamage = lost;
            // A remote hurt animation usually has no source. Allow one tick for adjacent swing packets.
            EntityLivingBase source = self.getAITarget();
            if (source != null && latestRevenge != revengeTimer) {
                if (source instanceof EntityPlayer) recordIncomingPlayerHit(self, (EntityPlayer) source, tick);
                pendingHitTick = -1;
                recentSwings.clear();
            } else {
                pendingHitTick = tick;
            }
        }
        selfHurtTime = self.hurtTime;
        revengeTimer = latestRevenge;
        if (pendingHitTick >= 0 && tick > pendingHitTick) {
            EntityPlayer attacker = uniqueSwing(recentSwings, pendingHitTick);
            if (attacker != null) recordIncomingPlayerHit(self, attacker, tick);
            pendingHitTick = -1;
            recentSwings.clear();
        }
    }

    static <T> T uniqueSwing(Map<T, Integer> recentSwings, int hitTick) {
        T attacker = null;
        for (Map.Entry<T, Integer> swing : recentSwings.entrySet()) {
            if (swing.getValue() < hitTick - HIT_SWING_WINDOW || swing.getValue() > hitTick + 1) continue;
            if (attacker != null) return null;
            attacker = swing.getKey();
        }
        return attacker;
    }

    private void recordIncomingPlayerHit(EntityPlayerSP self, EntityPlayer attacker, int tick) {
        if (!nearbyPlayer(self, attacker, ARMA_COMBAT_RANGE)) return;
        mod.hud.recordCombat(attacker);
        if (on(Module.INCOMING_DAMAGE) && pendingDamage > 0 && !mod.engine.isSimulated(attacker)
            && mod.pit.insideRing(new net.minecraft.util.BlockPos(self))) {
            incomingDamage.merge(attacker.getName(), pendingDamage / 2, Float::sum);
            incomingDamageAt = tick;
        }
        if (mod.engine.inPitWorld() && on(Module.AUTO_ARMA) && !paused && !mod.pit.inSpawn()
            && PitItems.nonVenomDarks(attacker.getCurrentArmor(1))) {
            darkHits.put(attacker, tick);
        }
    }

    void addIncomingDamage(java.util.List<String> lines) {
        incomingDamage.entrySet().stream().sorted(Map.Entry.<String, Float>comparingByValue().reversed()).limit(5)
            .forEach(hit -> lines.add(String.format(java.util.Locale.ROOT, "%s  %.1f hearts taken", hit.getKey(), hit.getValue())));
    }

    private boolean nearbyPlayer(EntityPlayerSP self, EntityPlayer other, double range) {
        return other != self && other.isEntityAlive() && !other.isSpectator()
            && world.getEntityByID(other.getEntityId()) == other && self.getDistanceSqToEntity(other) <= range * range;
    }

    private int podSlot() {
        return items.find(36, stack -> PitItems.armor(stack, 1)
            && (PitItems.hasEnchant(stack, "Escape Pod") || AutoPantSwap.isEscapePod(stack)));
    }

    private int pantsWith(String enchant) {
        return items.find(36, stack -> PitItems.armor(stack, 1) && PitItems.hasEnchant(stack, enchant));
    }

    private void equipSpade(Module module, int destination) {
        if (items.locked(destination)) return;
        if (PitItems.combatSpade(player().inventory.getStackInSlot(destination))) {
            selectSpade(module, destination);
        } else {
            items.weapon(module, items.find(36, PitItems::combatSpade), destination, move -> {
                if (module == Module.DARK_SWAP) darkWeapon = move;
                else venomWeapon = move;
                selectSpade(module, destination);
            });
        }
    }

    private void selectSpade(Module module, int slot) {
        int previous = player().inventory.currentItem;
        player().inventory.currentItem = slot;
        if (module == Module.DARK_SWAP) {
            darkReturn = previous;
            darkSlot = slot;
        } else {
            venomReturn = previous;
            venomSlot = slot;
        }
    }

    boolean manual(Module module) {
        if (player().isUsingItem() || !items.canSwap()) return false;
        for (Consumable item : Consumable.values()) {
            if (module != item.module) continue;
            if (pendingUse != null || now() < nextUseAttempt || now() < cooldowns.getOrDefault(item, 0L)) return false;
            if (!queueItemUse(items.find(9, item::ready), item)) return false;
            manualUse = true;
            return true;
        }
        switch (module) {
            case AUTO_ARMA: return action(Module.ARMA_SWAP);
            case AUTO_DARK: return action(Module.DARK_SWAP);
            case VENOM_SWAP:
                if (!cycleVenom()) return false;
                boundVenom = venomStage != VenomStage.READY || items.movingGear(module);
                return true;
            case AUTO_BOW:
                singleShot = true;
                if (bow(false) && bowStack != null) return true;
                singleShot = false;
                return false;
            case BULLET_TIME:
                if (bulletReturn >= 0 && player().inventory.currentItem == bulletSlot) {
                    if (items.locked(bulletReturn) || !items.selectHotbar(module, bulletReturn)) return false;
                    bulletReturn = -1;
                    return true;
                }
                int slot = items.find(9, dev.range.practice.foxtrot.Misc.AutoBulletTime::hasBulletTime);
                int previous = player().inventory.currentItem;
                if (slot < 0 || !items.selectHotbar(module, slot)) return false;
                bulletSlot = slot;
                bulletReturn = previous;
                return true;
            case AUTO_MISERY: case AUTO_POD: case AUTO_PHOENIX: case AUTO_CHECKOUT: case PAPARAZZI:
                if (venomStage != VenomStage.READY || venomArmor[1] != null || pants != null) return false;
                if (manualPants != null) return items.restore(manualPants, true, () -> manualPants = null);
                return items.equip(module, pantsSlot(module), 1, swapped -> manualPants = swapped);
            default: return false;
        }
    }

    boolean action(Module module) {
        switch (module) {
            case ARMA_SWAP:
                if (venomArmor[0] != null || autoArmaBoots != null) {
                    return true;
                }
                if (boots != null) {
                    items.restore(boots, () -> boots = null);
                } else {
                    boolean arma = PitItems.armaBoots(player().getCurrentArmor(0));
                    items.equip(module, items.find(36, stack -> PitItems.armor(stack, 0)
                        && (arma ? stack.getItem() == Items.diamond_boots && !PitItems.armaBoots(stack)
                        : PitItems.armaBoots(stack))), 0, swapped -> boots = swapped);
                }
                return true;
            case PANT_SWAP:
                if (venomArmor[1] != null || venomStage != VenomStage.READY || pants != null) {
                    return true;
                }
                if (manualPants == null) {
                    items.equip(module, value(Option.PANT_SLOT) - 1, 1, swapped -> manualPants = swapped);
                } else {
                    items.restore(manualPants, () -> manualPants = null);
                }
                return true;
            case DARK_SWAP:
                if (venomArmor[1] != null || venomStage != VenomStage.READY || manualPants != null) {
                    return true;
                }
                if (pantsOwner == Module.DARK_SWAP) {
                    if (darkWeapon != null && !items.restore(darkWeapon, () -> darkWeapon = null)) return true;
                    if (items.inventoryInputLocked()) {
                        darkRestorePending = true;
                        return true;
                    }
                    items.restore(pants, () -> {
                        pants = null;
                        pantsOwner = null;
                        if (darkReturn >= 0 && player().inventory.currentItem == darkSlot) {
                            player().inventory.currentItem = darkReturn;
                        }
                        darkReturn = -1;
                    });
                } else if (pants == null) {
                    items.equip(module, items.find(36, PitItems::nonVenomDarks), 1, swapped -> {
                        pants = swapped;
                        pantsOwner = Module.DARK_SWAP;
                        equipSpade(module, value(Option.DARK_SPADE_SLOT) - 1);
                    });
                }
                return true;
            case SWORD_SWAP:
                int sword = value(Option.SWORD_SLOT) - 1;
                ItemStack weapon = player().inventory.getStackInSlot(sword);
                if (player().inventory.currentItem == sword && swordReturn >= 0 && !items.locked(swordReturn)) {
                    if (items.selectHotbar(module, swordReturn)) swordReturn = -1;
                } else if (player().inventory.currentItem != sword && !items.locked(sword)
                    && weapon != null && weapon.getItem() instanceof ItemSword) {
                    int previous = player().inventory.currentItem;
                    if (items.selectHotbar(module, sword)) swordReturn = previous;
                }
                return true;
            default: return false;
        }
    }

    private boolean bow(boolean right) {
        if (right || !(singleShot || on(Module.AUTO_BOW)) || !holdingBow() || mod.pit.inSpawn()) {
            cancelBow();
            return false;
        }
        int range = value(Option.BOW_RANGE);
        EntityLivingBase target = mod.engine.nearestTarget(range, entity -> player().getDistanceSqToEntity(entity) >= 16);
        if (bowStack != null && player().getHeldItem() == bowStack && player().isUsingItem()) {
            if (target == null) {
                cancelBow();
                nextDraw = now() + value(Option.BOW_PAUSE);
            } else {
                face(target, true, 180);
                if (now() >= fireAt) {
                    releaseTelebow(bowStack, player().getItemInUseDuration());
                    singleShot = false;
                    bowStack = null;
                    holdUse(false);
                    nextDraw = now() + value(Option.BOW_PAUSE);
                }
            }
            return true;
        }
        cancelBow();
        if (target == null || player().isUsingItem() || now() < nextDraw
            || mc.gameSettings.keyBindUseItem.getKeyCode() == 0) {
            return false;
        }
        face(target, true, 180);
        bowStack = player().getHeldItem();
        useQueued = true;
        return true;
    }

    private void cancelBow() {
        if (bowStack == null) return;
        if (owner.getHeldItem() == bowStack && owner.isUsingItem()
            && !RangePractice.physical(mc.gameSettings.keyBindUseItem)) {
            owner.clearItemInUse();
        }
        singleShot = false;
        bowStack = null;
        useQueued = false;
        holdUse(false);
    }

    private void trackTelebow(boolean useHeld) {
        if (bowStack != null) {
            manualBow = null;
        } else if (holdingBow() && player().isUsingItem() && useHeld) {
            manualBow = player().getHeldItem();
            drawTicks = player().getItemInUseDuration();
        } else if (manualBow != null) {
            if (!useHeld && player().getHeldItem() == manualBow) releaseTelebow(manualBow, drawTicks);
            manualBow = null;
        }
    }

    static int telebowSeconds(ItemStack stack, int fallback) {
        if (stack == null || !(stack.getItem() instanceof ItemBow)) return 0;
        int tier = PitItems.enchantTier(stack, "Telebow");
        if (tier == 0) return 0;
        int estimate = tier == 1 ? 90 : tier == 2 ? 45 : tier == 3 ? 20 : fallback;
        int seconds = PitItems.enchantCooldown(stack, "Telebow", estimate);
        return seconds > 0 && seconds <= 180 ? seconds : estimate;
    }

    private void releaseTelebow(ItemStack stack, int charge) {
        if (charge < 3 || !player().isSneaking() || now() < telebowUntil) return;
        int seconds = telebowSeconds(stack, value(Option.TELEBOW_SECONDS));
        if (seconds == 0) return;
        TelebowHUD.instance.onArrowLoose(stack);
        telebowUntil = now() + 20L * seconds;
        teleportUntil = now() + 80;
        shotX = player().posX;
        shotY = player().posY;
        shotZ = player().posZ;
        shotYaw = player().rotationYaw;
        shotPitch = player().rotationPitch;
    }

    void face(EntityLivingBase target, boolean bow, int step) {
        float[] angles = angles(target, bow);
        player().rotationYaw += MathHelper.clamp_float(MathHelper.wrapAngleTo180_float(angles[0] - player().rotationYaw),
            -step, step);
        player().rotationPitch = MathHelper.clamp_float(player().rotationPitch
            + MathHelper.clamp_float(angles[1] - player().rotationPitch, -step, step), -90, 90);
    }

    private float[] angles(EntityLivingBase target, boolean bow) {
        double dx = target.posX - player().posX;
        double dz = target.posZ - player().posZ;
        double distance = Math.hypot(dx, dz);
        double dy = target.posY + target.getEyeHeight() * .75 - player().posY - player().getEyeHeight();
        if (bow) {
            double flight = Math.min(18, distance / 2.7);
            dx += MathHelper.clamp_double(target.posX - target.prevPosX, -.4, .4) * flight;
            dz += MathHelper.clamp_double(target.posZ - target.prevPosZ, -.4, .4) * flight;
            dy += .025 * flight * flight;
        }
        return new float[] {(float) Math.toDegrees(Math.atan2(dz, dx)) - 90,
            (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))};
    }

    boolean blocks(Entity target) {
        return mirrorOpponent(target) && holdingGamble();
    }

    boolean blocksManualAttack() {
        if (!holdingGamble()) return false;
        MovingObjectPosition originalHit = mc.objectMouseOver;
        if (originalHit != null && mirrorOpponent(originalHit.entityHit)) return true;
        if (mc.entityRenderer == null || mc.getRenderViewEntity() != player()) return false;

        // Input can arrive between frames. Refresh the vanilla pick for the guard only.
        Entity originalPointed = mc.pointedEntity;
        try {
            mc.entityRenderer.getMouseOver(1f);
            return mc.objectMouseOver != null && mirrorOpponent(mc.objectMouseOver.entityHit);
        } finally {
            mc.objectMouseOver = originalHit;
            mc.pointedEntity = originalPointed;
        }
    }

    private boolean holdingGamble() {
        ItemStack held = player() == null ? null : player().getHeldItem();
        return on(Module.GAMBLE_CHECK) && held != null && held.getItem() instanceof ItemSword
            && PitItems.hasEnchant(held, "Gamble!");
    }

    private boolean mirrorOpponent(Entity target) {
        return target instanceof EntityPlayer && target != player() && PitItems.pantsEnchant((EntityPlayer) target, "Mirror");
    }

    void attack(Entity target) {
        if (!(target instanceof EntityPlayer)) {
            return;
        }
        EntityPlayer opponent = (EntityPlayer) target;
        updateDamage();
        ItemStack sword = player().getHeldItem();
        ItemStack pants = player().getCurrentArmor(1);
        if (!PitItems.sameGear(perunItem, sword)) {
            perunHits = 0;
            perunItem = sword == null ? null : sword.copy();
        }
        if (!PitItems.sameGear(venomItem, pants)) {
            venomHits = 0;
            venomItem = pants == null ? null : pants.copy();
        }
        if (!opponent.getUniqueID().equals(hitTarget) || countedHit && now() - lastHitAt >= 7) {
            hitTarget = opponent.getUniqueID();
            hitHealth = opponent.getHealth() + opponent.getAbsorptionAmount();
            targetHurtTime = opponent.hurtTime;
            lastHitAt = now();
            countedHit = false;
            pendingPerunCadence = perunCadence();
            pendingVenomCadence = venomCadence();
        }
    }

    void updateDamage() {
        if (hitTarget == null || world == null) {
            return;
        }
        EntityPlayer target = world.getPlayerEntityByUUID(hitTarget);
        if (target == null || now() - lastHitAt > 14) {
            hitTarget = null;
            return;
        }
        float lost = Math.max(0, hitHealth - target.getHealth() - target.getAbsorptionAmount());
        if (!countedHit && (lost > 0 || target.hurtTime > targetHurtTime)) {
            countedHit = true;
            if (pendingPerunCadence > 0) {
                perunHits = ((perunCadence == pendingPerunCadence ? perunHits : 0) + 1) % pendingPerunCadence;
                perunCadence = pendingPerunCadence;
            }
            if (pendingVenomCadence > 0) {
                venomHits = ((venomCadence == pendingVenomCadence ? venomHits : 0) + 1) % pendingVenomCadence;
                venomCadence = pendingVenomCadence;
            }
        }
        if (lost > 0) {
            damage = lost;
            damageAt = now();
            hitTarget = null;
        }
    }

    void status(String message) {
        String lower = message.toLowerCase(java.util.Locale.ROOT);
        if (lower.startsWith("your escape pod") || lower.startsWith("escape pod! you ")
            || lower.startsWith("escape pods! you ")) {
            podTriggered = true;
        }
        if (lower.startsWith("your phoenix") || lower.startsWith("phoenix! you ")) {
            phoenixTriggered = true;
        }
        Matcher report = ENCHANT_DAMAGE.matcher(message);
        if (world != null && report.matches()) {
            if (now() - reportedDamageAt > 120) {
                enchantDamage.clear();
            }
            float amount = Float.parseFloat(report.group(2));
            enchantDamage.merge(report.group(1).toLowerCase(Locale.ROOT),
                report.group(3).equalsIgnoreCase("hp") ? amount : amount * 2, Float::sum);
            reportedDamageAt = now();
        }
    }

    void addHud(java.util.List<String> lines) {
        long now = now();
        if (paused) {
            lines.add("Combat automation paused");
        }
        if (on(Module.COOLDOWNS)) {
            for (int slot = 0; slot < player().inventory.mainInventory.length; slot++) {
                if (Consumable.EGG.onCooldown(player().inventory.getStackInSlot(slot))) {
                    long remaining = cooldowns.getOrDefault(Consumable.EGG, 0L) - now;
                    lines.add("First-Aid Egg " + (remaining > 0 ? "~" + PitGameplay.seconds(remaining) : "on cooldown"));
                    break;
                }
            }
            long aura = cooldowns.getOrDefault(Consumable.AURA, 0L) - now;
            if (aura > 0) lines.add("Next Aura in " + PitGameplay.seconds(aura));
            long chicken = cooldowns.getOrDefault(Consumable.CHICKEN, 0L) - now;
            if (chicken > 0) lines.add("Marvelous Chicken ~" + PitGameplay.seconds(chicken));
        }

        if (on(Module.DAMAGE_COUNTER) && now - damageAt <= 120 && damage > 0) {
            lines.add(String.format(Locale.ROOT, "Observed hit %.1f HP", damage));
        }
        if (on(Module.DAMAGE_COUNTER) && now - reportedDamageAt <= 120) {
            enchantDamage.forEach((enchant, amount) -> lines.add(String.format(Locale.ROOT,
                "%s (reported) %.1f HP", Character.toUpperCase(enchant.charAt(0)) + enchant.substring(1), amount)));
        }
        if (on(Module.PROC_TICKS)) {
            int perun = perunCadence();
            if (perun > 0) {
                lines.add("Perun proc in ~" + (perun - (perunCadence == perun
                    && PitItems.sameGear(perunItem, player().getHeldItem()) ? perunHits : 0)) + " hits");
            }
            int venom = venomCadence();
            if (venom > 0) {
                lines.add("Venom proc in ~" + (venom - (venomCadence == venom
                    && PitItems.sameGear(venomItem, player().getCurrentArmor(1)) ? venomHits : 0)) + " hits");
            }
        }
    }

    private int perunCadence() {
        ItemStack stack = player().getHeldItem();
        if (stack == null || !(stack.getItem() instanceof ItemSword) || !PitItems.hasEnchant(stack, PERUN)) return 0;
        int tier = PitItems.enchantTier(stack, PERUN);
        return PitItems.procHits(stack, PERUN, tier == 1 ? 5 : tier == 2 || tier == 3 ? 4 : value(Option.PROC_HITS));
    }

    private int venomCadence() {
        ItemStack pants = player().getCurrentArmor(1);
        return PitItems.darkPants(pants) && PitItems.hasEnchant(pants, VENOM)
            ? PitItems.procHits(pants, VENOM, value(Option.VENOM_PROC_HITS)) : 0;
    }

    boolean holdingBow() {
        ItemStack held = player().getHeldItem();
        return held != null && held.getItem() instanceof ItemBow;
    }

    boolean holdingMeleeWeapon() {
        ItemStack held = player().getHeldItem();
        Item item = held == null ? null : held.getItem();
        return item instanceof ItemSword || item instanceof ItemAxe || item instanceof ItemSpade;
    }

    private long now() {
        return world.getTotalWorldTime();
    }

    private EntityPlayerSP player() {
        return mc.thePlayer;
    }

    private boolean on(Module module) {
        return controls.active(module);
    }

    private int value(Option option) {
        return controls.value(option);
    }
}
