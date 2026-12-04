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
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.Predicate;

final class PitCombat {
    private final Minecraft mc;
    private final RangePractice mod;
    private final Controls controls;
    private final PitItems items;
    private final Random random = new Random();
    private final EnumMap<Module, Long> cooldowns = new EnumMap<>(Module.class);
    private final Map<String, Long> manualCooldowns = new LinkedHashMap<>();
    private World world;
    private EntityPlayerSP owner;
    private PitItems.Swap pants, boots, manualPants, venomBoots, venomWeapon;
    private Module pantsOwner, useModule;
    private int swordReturn = -1, bulletReturn = -1, bulletSlot = -1, darkReturn = -1, darkSlot = -1;
    private ItemStack autoUse, bowStack;
    private int useSlot, useReturn;
    private long useUntil, fireAt, nextDraw, telebowShot, lastHitAt;
    private float shotYaw, shotPitch, hitHealth, damage;
    private double shotX, shotY, shotZ;
    private UUID hitTarget;
    private String damageEnchant = "";
    private int procHits;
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
            pants = boots = manualPants = venomBoots = venomWeapon = null;
            pantsOwner = null;
            swordReturn = bulletReturn = darkReturn = -1;
            bowStack = autoUse = null;
            nextDraw = telebowShot = lastHitAt = 0;
            hitTarget = null;
            procHits = 0;
            damage = 0;
            damageEnchant = "";
            useDown = podTriggered = phoenixTriggered = watchingManualShot = wTapPending = false;
            cooldowns.clear();
            manualCooldowns.clear();
        }
    }

    void prepareInput() {
        boolean ready = mod.engine.inPitWorld() && mc.currentScreen == null && mc.inGameHasFocus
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
        if (!on(Module.AIM_ASSIST) || !mc.gameSettings.keyBindAttack.isKeyDown() || player().isUsingItem()
            || holdingBow() || mod.pit.inSpawn()) {
            return;
        }
        EntityLivingBase target = mod.engine.nearestTarget(3, entity -> {
            float[] angles = angles(entity, false);
            return Math.abs(MathHelper.wrapAngleTo180_float(angles[0] - player().rotationYaw)) <= value(Option.ASSIST_FOV)
                && Math.abs(angles[1] - player().rotationPitch) <= value(Option.ASSIST_FOV);
        });
        if (target != null) {
            face(target, false, value(Option.ASSIST_STEP));
        }
    }

    boolean usePressed() {
        if (useDown || !player().isEntityAlive() || bowStack != null || autoUse != null) {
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
        if (!holdingBow() && !player.isUsingItem()) {
            if (consume(Module.AUTO_GHEAD, Option.CONSUMABLE_HEALTH, stack -> PitItems.has(stack, "golden head"), 120)
                || consume(Module.AUTO_STEAK, Option.STEAK_HEALTH, stack -> PitItems.has(stack, "steak")
                    || PitItems.has(stack, "feast"), 100)
                || consume(Module.AUTO_HEAL_EGG, Option.HEAL_EGG_HEALTH, stack -> PitItems.has(stack, "heal")
                    && stack.getItem() == Items.egg, 100)
                || consume(Module.AUTO_POTATO, Option.POTATO_HEALTH, stack -> PitItems.has(stack, "rage potato"), 120)) {
                return true;
            }
        }
        return bow(right);
    }

    private boolean consume(Module module, Option health, Predicate<ItemStack> matcher, int cooldown) {
        if (!on(module) || player().getHealth() > 2 * value(health)
            || now() < cooldowns.getOrDefault(module, 0L)) {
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
        if (!mc.playerController.sendUseItem(player(), world, autoUse) && !player().isUsingItem()) {
            player().inventory.currentItem = useReturn;
            autoUse = null;
            return false;
        }
        cooldowns.put(module, now() + cooldown);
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
        observe(Module.AUTO_HEAL_EGG, "heal egg", held, 100);
        observe(Module.AUTO_POTATO, "rage potato", held, 120);
        if (held != null && held.getItem() == Items.mushroom_stew) {
            cooldowns.put(Module.AUTO_SOUP, now() + 20);
        }
        if (PitItems.has(held, "aura of protection")) {
            manualCooldowns.put("Aura of Protection", now() + 600);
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
        if (right && !useDown && on(Module.BULLET_TIME) && !holdingBow()) {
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
        boolean venom = on(Module.VENOM_SWAP) && mod.pit.venomUntil > now();
        ItemStack wornBoots = player().getCurrentArmor(0);
        if (venom && venomBoots == null && (wornBoots == null || wornBoots.getItem() != Items.diamond_boots)) {
            venomBoots = items.equip(items.find(36, stack -> stack.getItem() == Items.diamond_boots), 0);
        }
        if (venom && venomWeapon == null && !holdingBow()) {
            int slot = items.find(36, stack -> stack.getItem() == Items.diamond_sword || PitItems.has(stack, "spade"));
            venomWeapon = items.weapon(slot, value(Option.VENOM_SLOT) - 1);
            if (slot >= 0 && (venomWeapon != null || slot == value(Option.VENOM_SLOT) - 1)) {
                player().inventory.currentItem = value(Option.VENOM_SLOT) - 1;
            }
        }
        if (!venom && (value(Option.VENOM_RESTORE) == 1 || !on(Module.VENOM_SWAP))) {
            if (items.restore(venomBoots)) {
                venomBoots = null;
            }
            if (items.restore(venomWeapon)) {
                venomWeapon = null;
            }
        } else if (!venom) {
            venomBoots = venomWeapon = null;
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
        if (venom) {
            wanted = Module.VENOM_SWAP;
        } else if (on(Module.AUTO_POD) && lowPod && !podTriggered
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
            if (pantsOwner == Module.VENOM_SWAP && value(Option.VENOM_RESTORE) == 0 && !venom) {
                pants = null;
            } else if (!items.restore(pants)) {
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
            case VENOM_SWAP: slot = items.find(36, stack -> stack.getItem() == Items.diamond_leggings); break;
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
                if (manualPants == null) {
                    manualPants = items.equip(value(Option.PANT_SLOT) - 1, 1);
                } else if (items.restore(manualPants)) {
                    manualPants = null;
                }
                return true;
            case DARK_SWAP:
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
        return on(Module.GAMBLE_CHECK) && target instanceof EntityPlayer
            && PitItems.has(player().getHeldItem(), "gamble") && PitItems.wearing((EntityPlayer) target, "mirror");
    }

    void attack(Entity target) {
        if (!(target instanceof EntityPlayer)) {
            return;
        }
        EntityPlayer opponent = (EntityPlayer) target;
        hitTarget = opponent.getUniqueID();
        hitHealth = opponent.getHealth() + opponent.getAbsorptionAmount();
        lastHitAt = now();
        damage = 0;
        damageEnchant = "";
        ItemStack weapon = player().getHeldItem();
        for (String enchant : new String[] {"Mind Assault", "Pain Focus", "Shark"}) {
            if (PitItems.has(weapon, enchant.toLowerCase(Locale.ROOT))) {
                damageEnchant = damageEnchant.isEmpty() ? enchant : damageEnchant + ", " + enchant;
            }
        }
        if (opponent.hurtResistantTime <= opponent.maxHurtResistantTime / 2) {
            if (PitItems.has(player().getHeldItem(), "perun") || PitItems.wearing(player(), "venom")) {
                procHits = (procHits + 1) % value(Option.PROC_HITS);
            } else {
                procHits = 0;
            }
        }
        if (on(Module.W_TAP) && player().onGround
            && player().getDistanceSqToEntity(opponent) <= value(Option.WTAP_DISTANCE) * value(Option.WTAP_DISTANCE)) {
            player().setSprinting(false);
            wTapPending = true;
        }
    }

    void updateDamage() {
        if (hitTarget != null && now() - lastHitAt <= 14) {
            EntityPlayer target = world.getPlayerEntityByUUID(hitTarget);
            if (target != null) {
                damage = Math.max(0, hitHealth - target.getHealth() - target.getAbsorptionAmount());
                if (damage > 0) {
                    hitTarget = null;
                    if (on(Module.KILL_EFFECTS)) {
                        player().playSound("random.orb", .22f, 1.7f);
                        player().onCriticalHit(target);
                    }
                }
            }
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
        if (on(Module.DAMAGE_COUNTER) && lastHitAt > 0 && now - lastHitAt <= 120 && damage > 0) {
            lines.add(String.format(Locale.ROOT, "Last hit %.1f damage%s", damage,
                damageEnchant.isEmpty() ? "" : " (" + damageEnchant + ")"));
        }
        if (on(Module.PROC_TICKS) && (PitItems.has(player().getHeldItem(), "perun") || PitItems.wearing(player(), "venom"))) {
            lines.add("Proc in ~" + (value(Option.PROC_HITS) - procHits) + " hits");
        }
    }

    boolean holdingBow() {
        ItemStack held = player().getHeldItem();
        return held != null && held.getItem() instanceof ItemBow;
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
