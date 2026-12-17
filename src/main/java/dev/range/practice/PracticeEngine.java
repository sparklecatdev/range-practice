package dev.range.practice;

import dev.range.practice.Controls.Module;
import dev.range.practice.Controls.Option;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Team;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.StringUtils;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

import java.lang.reflect.Field;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.regex.Pattern;

final class PracticeEngine {
    private static final int TICKS_PER_SECOND = 20;
    private static final double REACH = 3.0;
    private static final Pattern NPC_LABEL = Pattern.compile("\\[\\s*(?:npc|simulated)\\s*\\]", Pattern.CASE_INSENSITIVE);
    private final Minecraft mc;
    private final RangePractice mod;
    private final Controls controls;
    private EntityPlayerSP player;
    private World world;
    private boolean activeSession;
    private boolean pit;
    private UUID lastTarget, lockedTarget;
    private boolean openerUsed;
    private float lastHealth;
    private int tick;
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
        // Multiplayer features follow the live world, even before the sidebar loads.
        return !mc.isSingleplayer() && mc.theWorld != null && mc.thePlayer != null;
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
        if (lockedTarget != null) {
            lockedPlayer();
        }
        expireStreak();
        if (pit) {
            mod.combat.updateDamage();
        }
        if (!ready()) {
            return;
        }
        tick++;
        if (pit) {
            if (mod.combat.paused()) {
                lastHealth = player.getHealth();
                killsPending = 0;
                lastTarget = null;
                return;
            }
        }
        EntityLivingBase aimed = aimedTarget();
        float health = player.getHealth();
        boolean damaged = health < Math.min(lastHealth, player.getMaxHealth());
        lastHealth = health;
        if (pit && mod.combat.tick(aimed, damaged)) {
            return;
        }
        UUID targetId = aimed == null ? null : aimed.getUniqueID();
        boolean newTarget = targetId != null && !targetId.equals(lastTarget);
        if (newTarget || targetId == null) {
            openerUsed = false;
        }
        lastTarget = targetId;
        boolean wounded = PitCombat.atHealth(player, controls.value(Option.SOUP_HEALTH));
        if (aimed != null && controls.active(Module.NO_HIT_DELAY)) {
            clearMissedSwing();
        }
        boolean scriptActed = runScripts(aimed, newTarget, wounded, killsPending > 0);
        killsPending = 0;
        if (scriptActed) {
            return;
        }
        if (!pit && aimed != null && controls.active(Module.AUTO_MISERY) && !openerUsed) {
            boolean attacking = !player.isUsingItem() && mc.gameSettings.keyBindAttack.isKeyDown();
            if (controls.value(Option.MISERY_TRIGGER) != 0 ? attacking
                : newTarget || controls.swapDelay(Module.AUTO_MISERY) > 0 || controls.swapSpeed(Module.AUTO_MISERY) > 0) {
                int slot = controls.value(Option.MISERY_SLOT) - 1;
                if (mod.items.swapReady(Module.AUTO_MISERY, targetId)) {
                    openerUsed = player.inventory.currentItem == slot || mod.items.selectHotbar(Module.AUTO_MISERY, slot);
                }
            }
        }
        if (controls.active(Module.AUTO_OBI) && (tick >= nextRefill || controls.swapDelay(Module.AUTO_OBI) > 0 || controls.swapSpeed(Module.AUTO_OBI) > 0)) {
            nextRefill = tick + 12;
            refillObsidian();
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
        if (line.startsWith("MAJOR EVENT! ") || line.startsWith("MINOR EVENT! ")) {
            pitNotice = line;
            pitNoticeUntil = world.getTotalWorldTime() + 15 * TICKS_PER_SECOND;
        }
    }

    String pitNotice() {
        String event = mod.pit.displayedEvent();
        if (inPitWorld() && !event.isEmpty()) return event;
        return pit && world == mc.theWorld && world.getTotalWorldTime() < pitNoticeUntil ? pitNotice : "";
    }

    void recordPitKills(int count) {
        if (pit && world == mc.theWorld && player == mc.thePlayer && controls.active(Module.SCRIPTS)) {
            killsPending += count;
        }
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

    double streak() {
        return inPitWorld() ? mod.pit.streak() : streak;
    }

    double best() {
        return inPitWorld() ? mod.pit.bestStreak() : best;
    }

    private void expireStreak() {
        int seconds = controls.value(Option.STREAK_TIMEOUT);
        if (streak > 0 && seconds > 0 && world.getTotalWorldTime() - lastKillTime >= seconds * TICKS_PER_SECOND) {
            streak = 0;
        }
    }

    void inventorySwap() {
        if (!ready() || !inventorySwapEnabled()) {
            return;
        }
        int hotbar = player.inventory.currentItem;
        int source = 9 * (controls.value(Option.INVENTORY_SWAP_ROW) + 1) + hotbar;
        mod.items.scheduleHotbarSwap(Module.INVENTORY_SWAP, source, hotbar,
            () -> inventorySwapEnabled() && mod.items.swapInventorySlotToHotbar(Module.INVENTORY_SWAP, source, hotbar));
    }

    boolean inventorySwapEnabled() {
        return controls.active(Module.INVENTORY_SWAP) && !controls.locked.get(Module.INVENTORY_SWAP);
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
        nextEgg = nextSoup = nextRefill = killsPending = streak = 0;
        lastTarget = lockedTarget = null;
        lastHealth = player == null ? 0 : player.getHealth();
        openerUsed = false;
        for (ScriptRule rule : controls.scripts) {
            rule.nextTick = 0;
        }
    }

    boolean ready() {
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
        if (target == null || !target.isEntityAlive() || filteredTarget(target, playerInfo(target))) {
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
            NetworkPlayerInfo info = playerInfo(target);
            return !target.isSpectator() && info != null && !filteredTarget(target, info)
                && (lockedTarget == null || lockedTarget.equals(target.getUniqueID()))
                && (controls.value(Option.SKIP_TEAMS) == 0 || !player.isOnSameTeam(target))
                && (controls.value(Option.SKIP_PICKED) == 0 || !mod.hud.isPicked(target.getUniqueID()));
        }
        return true;
    }

    private NetworkPlayerInfo playerInfo(EntityPlayer target) {
        return mc.getNetHandler() == null ? null : mc.getNetHandler().getPlayerInfo(target.getUniqueID());
    }

    private boolean filteredTarget(EntityPlayer target, NetworkPlayerInfo info) {
        if (!controls.active(Module.ANTI_BOT)) return false;
        Team team = scoreboardTeam(target, info);
        if (controls.value(Option.FILTER_BOTS) == 1 && simulatedPlayer(target, team, info)) {
            return true;
        }
        if (controls.value(Option.TEAMS_BY_SERVER) == 1) {
            Team ownTeam = player.getTeam();
            if (ownTeam != null && ownTeam.isSameTeam(team)) return true;
        }
        if (controls.value(Option.TEAMS_BY_COLOR) == 0) return false;
        int ownColor = ownTeamColor();
        return ownColor >= 0 && ownColor == teamColor(target);
    }

    boolean hideBot(EntityPlayer target) {
        return inPitWorld() && filteredBot(target);
    }

    boolean filteredBot(EntityPlayer target) {
        if (!botFilterEnabled()) return false;
        NetworkPlayerInfo info = playerInfo(target);
        return isSimulated(target, info);
    }

    boolean isSimulated(EntityPlayer target) {
        return isSimulated(target, playerInfo(target));
    }

    private static boolean isSimulated(EntityPlayer target, NetworkPlayerInfo info) {
        return simulatedPlayer(target, scoreboardTeam(target, info), info);
    }

    boolean hideBots() {
        return inPitWorld() && botFilterEnabled();
    }

    private boolean botFilterEnabled() {
        return controls.active(Module.ANTI_BOT) && controls.value(Option.FILTER_BOTS) == 1;
    }

    static boolean simulatedPlayer(NetworkPlayerInfo info) {
        return simulatedPlayer(info.getGameProfile().getId(), null, info.getPlayerTeam(), info.getDisplayName());
    }

    private static boolean simulatedPlayer(EntityPlayer target, Team team, NetworkPlayerInfo info) {
        return simulatedPlayer(target.getUniqueID(), target.getDisplayName(), team,
            info == null ? null : info.getDisplayName());
    }

    private static Team scoreboardTeam(EntityPlayer player, NetworkPlayerInfo info) {
        Team team = player.getTeam();
        return team == null && info != null ? info.getPlayerTeam() : team;
    }

    int ownTeamColor() {
        if (controls.value(Option.AUTO_DETECT_TEAM_COLOR) == 0) return controls.value(Option.TEAM_COLOR);
        return mc.thePlayer == null ? -1 : teamColor(mc.thePlayer);
    }

    boolean recolorTeamVisuals() {
        return inPitWorld() && controls.active(Module.ANTI_BOT) && controls.value(Option.TEAMS_BY_COLOR) == 1
            && controls.value(Option.RECOLOR_TEAM_VISUALS) == 1;
    }

    int teamColor(EntityPlayer target) {
        int color = colorBeforeName(target.getName(), target.getDisplayName().getFormattedText());
        return color >= 0 ? color : teamColor(playerInfo(target));
    }

    static int teamColor(NetworkPlayerInfo info) {
        if (info == null) return -1;
        String name = info.getGameProfile().getName();
        IChatComponent displayName = info.getDisplayName();
        int color = displayName == null ? -1 : colorBeforeName(name, displayName.getFormattedText());
        ScorePlayerTeam team = info.getPlayerTeam();
        if (color >= 0 || team == null) return color;
        EnumChatFormatting format = team.getChatFormat();
        return format.isColor() ? format.getColorIndex() : colorBeforeName(name, team.getColorPrefix() + name);
    }

    static int colorBeforeName(String name, String formattedName) {
        int nameStart = formattedName.indexOf(name);
        int color = -1;
        for (int i = 0; i + 1 < nameStart; i++) {
            if (formattedName.charAt(i) != '§') continue;
            char code = Character.toLowerCase(formattedName.charAt(++i));
            int index = "0123456789abcdef".indexOf(code);
            if (index >= 0 || code == 'r') color = index;
        }
        return color;
    }

    static boolean simulatedPlayer(UUID id, IChatComponent displayName, Team team, IChatComponent tabName) {
        // Foxtrot 1.0.3.1's NameTags skips player entities with version 2 UUIDs.
        return (id != null && id.version() == 2) || labeledSimulation(displayName, team, tabName);
    }

    static boolean labeledSimulation(IChatComponent displayName, Team team, IChatComponent tabName) {
        if (hasNpcLabel(displayName == null ? null : displayName.getUnformattedText())
            || hasNpcLabel(tabName == null ? null : tabName.getUnformattedText())) {
            return true;
        }
        if (team instanceof ScorePlayerTeam) {
            ScorePlayerTeam scoreboardTeam = (ScorePlayerTeam) team;
            return hasNpcLabel(scoreboardTeam.getColorPrefix()) || hasNpcLabel(scoreboardTeam.getColorSuffix());
        }
        return false;
    }

    private static boolean hasNpcLabel(String text) {
        return text != null && NPC_LABEL.matcher(StringUtils.stripControlCodes(text)).find();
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

    boolean manual(Module module) {
        if (!ready()) return false;
        if (module == Module.AUTO_OBI) {
            return refill(stack -> stack.getItem() == net.minecraft.item.Item.getItemFromBlock(Blocks.obsidian),
                find(0, 9, stack -> stack.getItem() == net.minecraft.item.Item.getItemFromBlock(Blocks.obsidian)), module, true);
        }
        if (controls.value(Option.SCRIPT_MODE) == 0) return runAction(ScriptRule.Action.MIDDLE_SLOT, aimedTarget());
        for (ScriptRule rule : controls.scripts) {
            if (!rule.enabled || tick < rule.nextTick) continue;
            boolean used;
            if (rule.action == ScriptRule.Action.EGG) used = mod.combat.manualScriptUse(false);
            else if (pit && rule.action == ScriptRule.Action.SOUP) used = mod.combat.manualScriptUse(true);
            else used = runAction(rule.action, aimedTarget());
            if (used) {
                rule.nextTick = tick + rule.cooldown;
                return true;
            }
        }
        return false;
    }

    private boolean runScripts(EntityLivingBase aimed, boolean newTarget, boolean wounded, boolean killed) {
        if (!controls.active(Module.SCRIPTS)) {
            return false;
        }
        boolean advanced = controls.value(Option.SCRIPT_MODE) == 1;
        if (!advanced) {
            int slot = controls.value(Option.MIDDLE_SLOT) - 1;
            return newTarget && player.inventory.currentItem != slot
                && mod.items.scheduleSwap(Module.SCRIPTS,
                    () -> (!pit || !mod.combat.paused()) && aimedTarget() == aimed && mod.items.selectHotbar(Module.SCRIPTS, slot));
        }
        for (ScriptRule rule : controls.scripts) {
            boolean triggered = rule.trigger == ScriptRule.Trigger.TARGET && newTarget
                || rule.trigger == ScriptRule.Trigger.LOW_HEALTH && wounded
                || rule.trigger == ScriptRule.Trigger.KILL && killed;
            if (rule.enabled && triggered && tick >= rule.nextTick) {
                rule.nextTick = tick + rule.cooldown;
                if (mod.items.scheduleSwap(Module.SCRIPTS, () -> runRule(rule, aimed))) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean runRule(ScriptRule rule, EntityLivingBase aimed) {
        if (!rule.enabled || pit && mod.combat.paused()
            || (rule.trigger == ScriptRule.Trigger.TARGET || rule.action == ScriptRule.Action.EGG) && aimedTarget() != aimed
            || rule.trigger == ScriptRule.Trigger.LOW_HEALTH && !PitCombat.atHealth(player, controls.value(Option.SOUP_HEALTH))
            || !runAction(rule.action, aimed)) {
            return false;
        }
        if (controls.value(Option.DEBUG_LOG) == 1 && controls.chat) {
            mod.chat("Script ran: " + rule.action.label);
        }
        return true;
    }

    private boolean runAction(ScriptRule.Action action, EntityLivingBase aimed) {
        switch (action) {
            case MIDDLE_SLOT: return mod.items.selectHotbar(Module.SCRIPTS, controls.value(Option.MIDDLE_SLOT) - 1);
            case SOUP: return pit ? mod.combat.useSoup() : healWithSoup();
            case EGG: return aimed != null && throwEgg();
            case REFILL: return refillPotion();
            default: throw new IllegalArgumentException("Unsupported script action");
        }
    }

    private boolean throwEgg() {
        if (tick < nextEgg || player.isUsingItem()) {
            return false;
        }
        int slot = find(0, 9, stack -> stack.getItem() == Items.egg);
        if (slot < 0 || !mod.combat.throwPracticeEgg(slot)) {
            return false;
        }
        nextEgg = tick + TICKS_PER_SECOND;
        return true;
    }

    private boolean healWithSoup() {
        if (tick < nextSoup || player.getHealth() >= player.getMaxHealth()) {
            return false;
        }
        int slot = find(0, 9, stack -> stack.getItem() == Items.mushroom_stew);
        if (slot < 0) {
            return false;
        }
        nextSoup = tick + 20;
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
            return find(0, 9, PitItems::jumpPotion) < 0 && refill(PitItems::jumpPotion, -1, Module.SCRIPTS);
        }
        return refill(stack -> stack.getItem() == Items.potionitem && ItemPotion.isSplash(stack.getItemDamage()), -1, Module.SCRIPTS);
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
                if (!pit || !mod.items.locked(slot)) low = slot;
            }
        }
        int threshold = controls.value(Option.OBSIDIAN_MIN);
        return refill(stack -> obsidian.test(stack) && stack.stackSize >= threshold, low, Module.AUTO_OBI);
    }

    private boolean refill(Predicate<ItemStack> matcher, int destination, Module module) {
        return refill(matcher, destination, module, false);
    }

    private boolean refill(Predicate<ItemStack> matcher, int destination, Module module, boolean manual) {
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
        if (source < 0 || !mod.items.canSwap()
            || !manual && module == Module.AUTO_OBI && !mod.items.swapReady(module, source * 9 + destination)) {
            return false;
        }
        return mod.items.swapInventorySlotToHotbar(module, source, destination);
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
