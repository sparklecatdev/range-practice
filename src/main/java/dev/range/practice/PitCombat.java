package dev.range.practice;

import dev.range.practice.Controls.Module;
import dev.range.practice.Controls.Option;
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
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

import java.util.EnumMap;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class PitCombat {
    private static final int AURA_IMMUNITY_TICKS = 15 * 20;
    private static final int FIRST_AID_COOLDOWN_TICKS = 30 * 20;
    private static final int MOOSHROOM_SPAWN_EGG = 96;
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
    private final EnumMap<Module, Long> cooldowns = new EnumMap<>(Module.class);
    private final Map<String, Long> manualCooldowns = new LinkedHashMap<>();
    private World world;
    private EntityPlayerSP owner;
    private final PitItems.Swap[] venomArmor = new PitItems.Swap[4];
    private PitItems.Swap pants, boots, manualPants, venomWeapon;
    private int venomSlot = -1, venomReturn = -1;
    private boolean paused, venomRestored, restoreRequested;
    private Module pantsOwner, useModule;
    private int swordReturn = -1, bulletReturn = -1, bulletSlot = -1, darkReturn = -1, darkSlot = -1;
    private ItemStack autoUse, bowStack;
    private int useSlot, useReturn;
    private long useUntil, nextEggAttempt, fireAt, nextDraw, telebowShot, lastHitAt, damageAt;
    private float shotYaw, shotPitch, hitHealth, damage;
    private double shotX, shotY, shotZ;
    private UUID hitTarget;
    private int perunHits, venomHits, targetHurtTime;
    private int perunCadence, venomCadence, pendingPerunCadence, pendingVenomCadence;
    private boolean countedHit;
    private final Map<String, Float> enchantDamage = new LinkedHashMap<>();
    private long reportedDamageAt;
    private boolean useDown, holdingUse, wTapPending, wTapActive;
    private boolean podTriggered, phoenixTriggered;

    PitCombat(Minecraft mc, RangePractice mod, PitItems items) {
        this.mc = mc;
        this.mod = mod;
        this.items = items;
        controls = mod.controls;
    }

    void syncWorld() {
        if (world != mc.theWorld || owner != player()) {
            holdUse(false);
            finishInput();
            world = mc.theWorld;
            owner = player();
            pants = boots = manualPants = venomWeapon = null;
            Arrays.fill(venomArmor, null);
            venomSlot = venomReturn = -1;
            venomRestored = restoreRequested = false;
            pantsOwner = null;
            swordReturn = bulletReturn = darkReturn = -1;
            bowStack = autoUse = null;
            nextDraw = telebowShot = lastHitAt = damageAt = reportedDamageAt = 0;
            hitTarget = null;
            perunHits = venomHits = 0;
            perunCadence = venomCadence = 0;
            damage = 0;
            enchantDamage.clear();
            useDown = podTriggered = phoenixTriggered = watchingManualShot = wTapPending = false;
            cooldowns.clear();
            nextEggAttempt = 0;
            manualCooldowns.clear();
        }
    }

    void prepareInput() {
        boolean inPit = mod.engine.inPitWorld();
        if (inPit && player().isEntityAlive() && !mod.overlay.cameraActive()) {
            if (mod.pit.venomUntil <= now()) {
                venomRestored = false;
            }
            if (restoreRequested || (hasVenomGear() && !venomActive() && (value(Option.VENOM_RESTORE) == 1
                || !on(Module.VENOM_SWAP)))) {
                restoreVenom();
            }
        }
        boolean ready = inPit && !paused && mc.currentScreen == null && mc.inGameHasFocus
            && player().isEntityAlive() && !mod.overlay.cameraActive();
        if (holdingUse) {
            ItemStack held = owner.getHeldItem();
            if (ready && owner.isUsingItem() && (held == bowStack && on(Module.AUTO_BOW)
                || held == autoUse && useModule != null && on(useModule))) {
                holdUse(true);
            } else {
                if (owner.isUsingItem() && held == bowStack && !RangePractice.physical(mc.gameSettings.keyBindUseItem)) {
                    owner.clearItemInUse();
                }
                bowStack = null;
                endConsumable();
                holdUse(false);
            }
        }
        if (wTapPending) {
            wTapPending = false;
            if (ready && on(Module.W_TAP)) {
                wTapActive = true;
                KeyBinding.setKeyBindState(mc.gameSettings.keyBindForward.getKeyCode(), false);
            }
        }
    }

    boolean paused() {
        return paused;
    }

    void togglePause() {
        paused = !paused;
        if (paused) {
            if (bowStack != null && player().getHeldItem() == bowStack && player().isUsingItem()) {
                player().clearItemInUse();
            }
            bowStack = null;
            endConsumable();
            holdUse(false);
            wTapPending = false;
            finishInput();
            bullet(false);
        }
        mod.chat(paused ? "Combat automation paused" : "Combat automation resumed");
    }

    void finishInput() {
        if (wTapActive) {
            KeyBinding forward = mc.gameSettings.keyBindForward;
            KeyBinding.setKeyBindState(forward.getKeyCode(), RangePractice.physical(forward));
            wTapActive = false;
        }
    }

    private void holdUse(boolean hold) {
        if (hold || holdingUse) {
            KeyBinding use = mc.gameSettings.keyBindUseItem;
            KeyBinding.setKeyBindState(use.getKeyCode(), hold || RangePractice.physical(use));
        }
        holdingUse = hold;
    }

    void aimAssist() {
        if (!on(Module.AIM_ASSIST) || player().isUsingItem() || holdingBow() || mod.pit.inSpawn()
            || (value(Option.ASSIST_INPUT) == 0 && !mc.gameSettings.keyBindAttack.isKeyDown())
            || (value(Option.ASSIST_WEAPON) == 1 && !holdingMeleeWeapon())
            || (value(Option.ASSIST_BLOCK) == 1 && mc.objectMouseOver != null
                && mc.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK)) {
            return;
        }
        EntityLivingBase target = mod.engine.nearestTarget(3, entity -> {
            float[] angles = angles(entity, false);
            return Math.abs(MathHelper.wrapAngleTo180_float(angles[0] - player().rotationYaw)) <= value(Option.ASSIST_FOV)
                && Math.abs(angles[1] - player().rotationPitch) <= value(Option.ASSIST_FOV);
        });
        if (target != null) {
            float[] angles = angles(target, false);
            float step = value(Option.ASSIST_STEP);
            float yaw = MathHelper.wrapAngleTo180_float(angles[0] - player().rotationYaw);
            player().rotationYaw += MathHelper.clamp_float(yaw * .35f, -step, step);
            if (value(Option.ASSIST_VERTICAL) == 1) {
                float pitch = (angles[1] - player().rotationPitch) * .35f;
                player().rotationPitch = MathHelper.clamp_float(player().rotationPitch
                    + MathHelper.clamp_float(pitch, -step, step), -90, 90);
            }
        }
    }

    boolean usePressed() {
        if (paused || useDown || !player().isEntityAlive() || bowStack != null || autoUse != null) {
            return false;
        }
        boolean swapped = items.rightSwap();
        if (!swapped) {
            bullet(true);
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
        if (!right || !on(Module.BULLET_TIME)) {
            bullet(false);
        }
        useDown = right;

        if (holdingBow() && player.isUsingItem() && PitItems.has(player.getHeldItem(), "telebow")
            && (right || bowStack != null)) {
            captureShotOrigin();
        } else {
            detectManualShot();
        }
        if (on(Module.TELEBOW_ROTATION) && telebowShot > 0 && now - telebowShot <= 60
            && player.getDistanceSq(shotX, shotY, shotZ) > 16) {
            player.rotationYaw = shotYaw;
            player.rotationPitch = shotPitch;
            shotX = player.posX;
            shotY = player.posY;
            shotZ = player.posZ;
        }
        if (autoUse != null) {
            if (now < useUntil && player.getHeldItem() == autoUse && player.isUsingItem()) {
                return true;
            }
            endConsumable();
        }
        autoArmor(target, damaged);
        if (!right && !holdingBow() && !player.isUsingItem() && !mod.pit.inSpawn()) {
            if (consume(Module.AUTO_GHEAD, Option.CONSUMABLE_HEALTH, stack -> PitItems.has(stack, "golden head"), 120)
                || consume(Module.AUTO_STEAK, Option.STEAK_HEALTH, stack -> PitItems.has(stack, "steak")
                    || PitItems.has(stack, "feast"), 100)
                || consume(Module.AUTO_AURA_ITEM, Option.AURA_HEALTH, PitCombat::aura, AURA_IMMUNITY_TICKS)
                || consume(Module.AUTO_HEAL_EGG, Option.HEAL_EGG_HEALTH, PitCombat::readyEgg, FIRST_AID_COOLDOWN_TICKS)
                || (on(Module.AUTO_SOUP) && player.getHealth() <= 2 * value(Option.SOUP_HEALTH) && useSoup())
                || consume(Module.AUTO_POTATO, Option.POTATO_HEALTH, stack -> PitItems.has(stack, "rage potato"), 120)) {
                return true;
            }
        }
        return bow(right);
    }

    private boolean consume(Module module, Option health, Predicate<ItemStack> matcher, int cooldown) {
        return on(module) && player().getHealth() <= 2 * value(health) && useConsumable(module, matcher, cooldown);
    }

    boolean useSoup() {
        return !mod.pit.inSpawn() && !holdingBow() && !player().isUsingItem() && !useDown
            && player().getHealth() < player().getMaxHealth()
            && useConsumable(Module.AUTO_SOUP, PitCombat::soup, 20);
    }

    private boolean useConsumable(Module module, Predicate<ItemStack> matcher, int cooldown) {
        // The egg's item variant is authoritative. The longer timer is a HUD estimate.
        long readyAt = module == Module.AUTO_HEAL_EGG ? nextEggAttempt : cooldowns.getOrDefault(module, 0L);
        if (now() < readyAt) {
            return false;
        }
        int slot = items.find(9, matcher);
        if (slot < 0) {
            return false;
        }
        useSlot = slot;
        useReturn = player().inventory.currentItem;
        player().inventory.currentItem = slot;
        autoUse = player().getHeldItem();
        // sendUseItem sends before vanilla checks for a local stack change.
        mc.playerController.sendUseItem(player(), world, autoUse);
        rememberConsumable(module, cooldown);
        useUntil = now() + 35;
        if (player().isUsingItem()) {
            useModule = module;
            holdUse(true);
        } else {
            endConsumable();
        }
        return true;
    }

    private void endConsumable() {
        if (autoUse != null) {
            if (owner.getHeldItem() == autoUse && owner.isUsingItem()) {
                owner.clearItemInUse();
            }
            if (owner.inventory.currentItem == useSlot) {
                owner.inventory.currentItem = useReturn;
            }
            autoUse = null;
            useModule = null;
            holdUse(false);
        }
    }

    private void observeConsumable(ItemStack held) {
        observe(Module.AUTO_GHEAD, "golden head", held, 120);
        observe(Module.AUTO_STEAK, "steak", held, 100);
        observe(Module.AUTO_POTATO, "rage potato", held, 120);
        if (readyEgg(held)) {
            rememberConsumable(Module.AUTO_HEAL_EGG, FIRST_AID_COOLDOWN_TICKS);
        }
        if (soup(held)) {
            rememberConsumable(Module.AUTO_SOUP, 20);
        }
        if (aura(held)) {
            rememberConsumable(Module.AUTO_AURA_ITEM, AURA_IMMUNITY_TICKS);
        }
        if (PitItems.has(held, "chicken")) {
            manualCooldowns.put("Chicken", now() + 100);
        }
        if (held != null && held.getItem() == Items.potionitem) {
            java.util.List<net.minecraft.potion.PotionEffect> effects = Items.potionitem.getEffects(held);
            if (effects != null && effects.stream().anyMatch(effect -> effect.getPotionID() == net.minecraft.potion.Potion.jump.id)) {
                manualCooldowns.put("Jump Potion", now() + 100);
            }
        }
    }

    private void rememberConsumable(Module module, int cooldown) {
        long now = now();
        cooldowns.put(module, now + cooldown);
        if (module == Module.AUTO_HEAL_EGG) {
            nextEggAttempt = now + 20;
        }
    }

    void eggKill() {
        cooldowns.computeIfPresent(Module.AUTO_HEAL_EGG, (module, until) -> Math.max(now(), until - 5 * 20));
    }

    private static boolean aura(ItemStack stack) {
        return "Aura of Protection".equalsIgnoreCase(PitItems.name(stack));
    }

    private static boolean readyEgg(ItemStack stack) {
        return stack != null && stack.getItem() == Items.spawn_egg && stack.getMetadata() == MOOSHROOM_SPAWN_EGG
            && "First-Aid Egg".equalsIgnoreCase(PitItems.name(stack));
    }

    private static boolean soup(ItemStack stack) {
        if (stack == null || stack.getItem() != Items.mushroom_stew) {
            return false;
        }
        String name = PitItems.name(stack);
        return "Tasty Soup".equalsIgnoreCase(name) || "Assist Soup".equalsIgnoreCase(name);
    }

    private void observe(Module module, String phrase, ItemStack stack, int ticks) {
        if (PitItems.has(stack, phrase)) {
            cooldowns.put(module, now() + ticks);
        }
    }

    private void bullet(boolean right) {
        if (bulletReturn >= 0 && (!right || !on(Module.BULLET_TIME)
            || player().inventory.currentItem != bulletSlot)) {
            if (player().inventory.currentItem == bulletSlot) {
                player().inventory.currentItem = bulletReturn;
            }
            bulletReturn = -1;
        }
        if (right && !paused && !useDown && on(Module.BULLET_TIME) && !holdingBow() && venomSlot < 0) {
            int slot = items.find(9, stack -> PitItems.has(stack, "bullet time"));
            if (slot >= 0) {
                bulletReturn = player().inventory.currentItem;
                bulletSlot = slot;
                player().inventory.currentItem = slot;
            }
        }
    }

    private void autoArmor(EntityLivingBase target, boolean damaged) {
        if (player().isUsingItem() || !items.canSwap()) {
            return;
        }
        if (venomActive()) {
            equipVenom();
            return;
        }
        if (venomArmor[1] != null) {
            return;
        }
        boolean lowPod = player().getHealth() <= 2 * value(Option.POD_HEALTH);
        boolean lowPhoenix = player().getHealth() <= 2 * value(Option.PHOENIX_HEALTH);
        if (!lowPod) {
            podTriggered = false;
        }
        if (!lowPhoenix) {
            phoenixTriggered = false;
        }
        Module wanted = null;
        if (on(Module.AUTO_POD) && lowPod && !podTriggered
            && (pantsOwner == Module.AUTO_POD || value(Option.POD_TRIGGER) == 0 || damaged)
            && (pantsOwner == Module.AUTO_POD || available("escape pod"))) {
            wanted = Module.AUTO_POD;
        } else if (on(Module.AUTO_PHOENIX) && lowPhoenix && !phoenixTriggered
            && (pantsOwner == Module.AUTO_PHOENIX || available("phoenix"))) {
            wanted = Module.AUTO_PHOENIX;
        } else if (on(Module.AUTO_DARK) && target instanceof EntityPlayer
            && target.getHealth() <= 2 * value(Option.DARK_HEALTH)
            && (PitItems.wearing((EntityPlayer) target, "escape pod") || PitItems.wearing((EntityPlayer) target, "phoenix"))) {
            wanted = Module.AUTO_DARK;
        } else if (on(Module.PAPARAZZI) && value(Option.PAPARAZZI_EQUIP) == 1
            && mod.pit.paparazziWindow()) {
            wanted = Module.PAPARAZZI;
        }
        if (pantsOwner == Module.DARK_SWAP && wanted == null) {
            return;
        }
        if (pants != null && wanted != pantsOwner) {
            if (!items.restore(pants)) {
                return;
            }
            pants = null;
            pantsOwner = null;
        }
        if (wanted == null || pants != null) {
            return;
        }
        int slot;
        switch (wanted) {
            case AUTO_POD: slot = pantsWith("escape pod"); break;
            case AUTO_PHOENIX: slot = pantsWith("phoenix"); break;
            case PAPARAZZI: slot = pantsWith("paparazzi"); break;
            default: slot = pantsWith("dark"); break;
        }
        pants = items.equip(slot, 1);
        if (pants != null) {
            pantsOwner = wanted;
        }
    }

    boolean venomActive() {
        return world != null && !venomRestored && on(Module.VENOM_SWAP) && mod.pit.venomUntil > now();
    }

    private void equipVenom() {
        for (int armor = 0; armor < venomArmor.length; armor++) {
            Item item = DIAMOND_ARMOR[armor];
            ItemStack worn = player().getCurrentArmor(armor);
            if (venomArmor[armor] == null && (worn == null || worn.getItem() != item)) {
                venomArmor[armor] = items.equip(items.find(36, stack -> stack.getItem() == item), armor);
            }
        }
        if (venomSlot < 0 && bowStack == null) {
            int destination = value(Option.VENOM_SLOT) - 1;
            if (items.locked(destination)) {
                return;
            }
            ItemStack stored = player().inventory.getStackInSlot(destination);
            int slot = venomWeapon(stored) ? destination : items.find(36, PitCombat::venomWeapon);
            venomWeapon = items.weapon(slot, destination);
            if (venomWeapon != null || slot == destination) {
                bullet(false);
                venomReturn = player().inventory.currentItem;
                venomSlot = destination;
                player().inventory.currentItem = venomSlot;
            }
        }
    }

    private static boolean venomWeapon(ItemStack stack) {
        return stack != null && (stack.getItem() == Items.diamond_sword || PitItems.has(stack, "spade"));
    }

    private boolean hasVenomGear() {
        if (venomSlot >= 0) {
            return true;
        }
        for (PitItems.Swap armor : venomArmor) {
            if (armor != null) {
                return true;
            }
        }
        return false;
    }

    void requestVenomRestore() {
        if (!hasVenomGear()) {
            mod.chat("No Venom gear to restore");
            return;
        }
        venomRestored |= venomActive();
        restoreRequested = true;
        restoreVenom();
        mod.chat(restoreRequested ? "Venom restore queued. Empty your cursor and unlock affected slots."
            : "Venom gear restored");
    }

    private void restoreVenom() {
        if (mc.currentScreen != null || player().isUsingItem() || !items.canSwap()) {
            return;
        }
        boolean pending = false;
        if (venomSlot >= 0 && items.restore(venomWeapon)) {
            if (player().inventory.currentItem == venomSlot) {
                player().inventory.currentItem = venomReturn;
            }
            venomWeapon = null;
            venomSlot = venomReturn = -1;
        }
        for (int armor = 0; armor < venomArmor.length; armor++) {
            if (items.restore(venomArmor[armor])) {
                venomArmor[armor] = null;
            } else {
                pending = true;
            }
        }
        restoreRequested &= pending || venomSlot >= 0;
    }

    private boolean available(String enchant) {
        return pantsWith(enchant) >= 0;
    }

    private int pantsWith(String enchant) {
        return items.find(36, stack -> stack.getItem() instanceof net.minecraft.item.ItemArmor
            && ((net.minecraft.item.ItemArmor) stack.getItem()).armorType == 2 && PitItems.has(stack, enchant));
    }

    boolean action(Module module) {
        switch (module) {
            case ARMA_SWAP:
                if (venomArmor[0] != null) {
                    return true;
                }
                if (boots != null) {
                    if (items.restore(boots)) {
                        boots = null;
                    }
                } else {
                    boolean arma = PitItems.has(player().getCurrentArmor(0), "armageddon");
                    boots = items.equip(items.find(36, stack -> arma ? stack.getItem() == Items.diamond_boots
                        : PitItems.has(stack, "armageddon")), 0);
                }
                return true;
            case PANT_SWAP:
                if (venomArmor[1] != null) {
                    return true;
                }
                if (manualPants == null) {
                    manualPants = items.equip(value(Option.PANT_SLOT) - 1, 1);
                } else if (items.restore(manualPants)) {
                    manualPants = null;
                }
                return true;
            case DARK_SWAP:
                if (venomArmor[1] != null) {
                    return true;
                }
                if (pantsOwner == Module.DARK_SWAP) {
                    if (items.restore(pants)) {
                        pants = null;
                        pantsOwner = null;
                        if (darkReturn >= 0 && player().inventory.currentItem == darkSlot) {
                            player().inventory.currentItem = darkReturn;
                        }
                        darkReturn = -1;
                    }
                } else if (pants == null) {
                    pants = items.equip(pantsWith("dark"), 1);
                    if (pants != null) {
                        pantsOwner = Module.DARK_SWAP;
                        darkSlot = items.find(9, stack -> PitItems.has(stack, "spade"));
                        if (darkSlot >= 0) {
                            darkReturn = player().inventory.currentItem;
                            player().inventory.currentItem = darkSlot;
                        }
                    }
                }
                return true;
            case SWORD_SWAP:
                int sword = value(Option.SWORD_SLOT) - 1;
                if (player().inventory.currentItem == sword && swordReturn >= 0) {
                    player().inventory.currentItem = swordReturn;
                    swordReturn = -1;
                } else if (player().inventory.currentItem != sword) {
                    swordReturn = player().inventory.currentItem;
                    player().inventory.currentItem = sword;
                }
                return true;
            default: return false;
        }
    }

    private boolean bow(boolean right) {
        if (right || !on(Module.AUTO_BOW) || !holdingBow() || mod.pit.inSpawn()) {
            if (bowStack != null && player().isUsingItem() && player().getHeldItem() == bowStack && !right) {
                player().clearItemInUse();
            }
            bowStack = null;
            holdUse(false);
            return false;
        }
        int range = value(Option.BOW_RANGE);
        EntityLivingBase target = mod.engine.nearestTarget(range, entity -> player().getDistanceSqToEntity(entity) >= 16);
        if (bowStack != null && player().getHeldItem() == bowStack && player().isUsingItem()) {
            if (target == null) {
                player().clearItemInUse();
                bowStack = null;
                holdUse(false);
                nextDraw = now() + value(Option.BOW_PAUSE);
            } else {
                face(target, true, 180);
                if (now() >= fireAt) {
                    if (PitItems.has(bowStack, "telebow")) {
                        telebowShot = now();
                        saveDirection();
                    }
                    mc.playerController.onStoppedUsingItem(player());
                    bowStack = null;
                    holdUse(false);
                    nextDraw = now() + value(Option.BOW_PAUSE);
                }
            }
            return true;
        }
        bowStack = null;
        holdUse(false);
        if (target == null || player().isUsingItem() || now() < nextDraw) {
            return false;
        }
        face(target, true, 180);
        ItemStack held = player().getHeldItem();
        mc.playerController.sendUseItem(player(), world, held);
        if (player().isUsingItem()) {
            bowStack = player().getHeldItem();
            holdUse(true);
            fireAt = now() + value(Option.BOW_DRAW) + random.nextInt(value(Option.BOW_VARIATION) + 1);
        } else {
            nextDraw = now() + 10;
        }
        return bowStack != null;
    }

    private boolean watchingManualShot;

    private void captureShotOrigin() {
        saveDirection();
        watchingManualShot = bowStack == null;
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
        return !paused && on(Module.GAMBLE_CHECK) && target instanceof EntityPlayer
            && PitItems.has(player().getHeldItem(), "gamble") && PitItems.wearing((EntityPlayer) target, "mirror");
    }

    void attack(Entity target) {
        if (!(target instanceof EntityPlayer)) {
            return;
        }
        EntityPlayer opponent = (EntityPlayer) target;
        updateDamage();
        if (!opponent.getUniqueID().equals(hitTarget) || countedHit && now() - lastHitAt >= 7) {
            hitTarget = opponent.getUniqueID();
            hitHealth = opponent.getHealth() + opponent.getAbsorptionAmount();
            targetHurtTime = opponent.hurtTime;
            lastHitAt = now();
            countedHit = false;
            pendingPerunCadence = perunCadence();
            pendingVenomCadence = venomCadence();
        }
        if (!paused && on(Module.W_TAP) && player().onGround
            && player().getDistanceSqToEntity(opponent) <= value(Option.WTAP_DISTANCE) * value(Option.WTAP_DISTANCE)) {
            player().setSprinting(false);
            wTapPending = true;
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
            if (on(Module.KILL_EFFECTS)) {
                player().playSound("random.orb", .22f, 1.7f);
                player().onCriticalHit(target);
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
        if (lower.startsWith("escape pod!") || lower.startsWith("your escape pod")
            || lower.startsWith("escape pods!")) {
            podTriggered = true;
        }
        if (lower.startsWith("phoenix!") || lower.startsWith("your phoenix")) {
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

    private void saveDirection() {
        shotX = player().posX;
        shotY = player().posY;
        shotZ = player().posZ;
        shotYaw = player().rotationYaw;
        shotPitch = player().rotationPitch;
    }

    void detectManualShot() {
        if (watchingManualShot && !player().isUsingItem()) {
            watchingManualShot = false;
            telebowShot = now();
        }
    }

    void addHud(java.util.List<String> lines) {
        long now = now();
        if (paused) {
            lines.add("Combat automation paused");
        }
        if (on(Module.COOLDOWNS)) {
            cooldowns.forEach((module, until) -> {
                if (until > now) {
                    lines.add(module.label + " ~" + PitGameplay.seconds(until - now));
                }
            });
            manualCooldowns.forEach((label, until) -> {
                if (until > now) {
                    lines.add(label + " ~" + PitGameplay.seconds(until - now));
                }
            });
        }
        long telebow = telebowShot + value(Option.TELEBOW_SECONDS) * 20L - now;
        if (on(Module.TELEBOW_TIMER)) {
            lines.add("Telebow " + (telebowShot > 0 && telebow > 0 ? "~" + PitGameplay.seconds(telebow) : "ready"));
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
                lines.add("Perun proc in ~" + (perun - (perunCadence == perun ? perunHits : 0)) + " hits");
            }
            int venom = venomCadence();
            if (venom > 0) {
                lines.add("Venom proc in ~" + (venom - (venomCadence == venom ? venomHits : 0)) + " hits");
            }
        }
    }

    private int perunCadence() {
        return PitItems.procHits(player().getHeldItem(), "combo: perun's wrath", "perun", value(Option.PROC_HITS));
    }

    private int venomCadence() {
        int fallback = value(Option.VENOM_PROC_HITS);
        int hits = PitItems.procHits(player().getCurrentArmor(1), "combo: venom", "venom", fallback);
        return hits == 0 && PitItems.wearing(player(), "venom") ? fallback : hits;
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
