package dev.range.practice;

import dev.range.practice.Controls.Module;
import dev.range.practice.Controls.Option;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovementInput;
import net.minecraft.util.MouseHelper;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;

import java.util.HashMap;
import java.util.Map;

public final class PitOverlay {
    private final Minecraft mc;
    private final RangePractice mod;
    private final Controls controls;
    private final Map<BlockPos, Integer> blocks = new HashMap<>();
    private final ModelPlayer silhouette = new ModelPlayer(0, false);
    private World world;
    private long nextScan;
    private EntityOtherPlayerMP camera;
    private EntityPlayerSP cameraOwner;
    private MovementInput savedInput, suspendedInput;
    private MouseHelper savedMouse, cameraMouse;
    private boolean savedSmoothCamera;
    private int savedView;
    private boolean boosted;
    private int originalDistance, originalParticles;
    private boolean originalGraphics;

    PitOverlay(Minecraft mc, RangePractice mod) {
        this.mc = mc;
        this.mod = mod;
        controls = mod.controls;
    }

    void tick() {
        boolean available = mod.engine.inPitWorld();
        if (world != mc.theWorld) {
            world = mc.theWorld;
            blocks.clear();
            nextScan = 0;
        }
        graphics(available && on(Module.FPS_BOOSTER));
        if (!mod.engine.canPlay() || !on(Module.FREE_CAM) || !mc.thePlayer.isEntityAlive()
            || camera != null && (cameraOwner != mc.thePlayer || camera.worldObj != world)) {
            releaseCamera();
        } else if (camera == null && mc.currentScreen == null) {
            takeCamera();
        }
        if (camera != null && mc.currentScreen == null && mc.inGameHasFocus) {
            moveCamera();
        }
        if (available && (on(Module.BARRIER_ESP) || on(Module.BLOCK_ESP))
            && world.getTotalWorldTime() >= nextScan) {
            nextScan = world.getTotalWorldTime() + 14;
            scan();
        }
    }

    private void takeCamera() {
        camera = new EntityOtherPlayerMP(world, mc.thePlayer.getGameProfile());
        camera.copyLocationAndAnglesFrom(mc.thePlayer);
        camera.prevPosX = camera.lastTickPosX = camera.posX;
        camera.prevPosY = camera.lastTickPosY = camera.posY;
        camera.prevPosZ = camera.lastTickPosZ = camera.posZ;
        camera.prevRotationYaw = camera.rotationYaw;
        camera.prevRotationPitch = camera.rotationPitch;
        camera.noClip = true;
        cameraOwner = mc.thePlayer;
        savedInput = mc.thePlayer.movementInput;
        suspendedInput = new MovementInput();
        mc.thePlayer.movementInput = suspendedInput;
        savedMouse = mc.mouseHelper;
        cameraMouse = new MouseHelper() {
            @Override public void mouseXYChange() {
                savedMouse.mouseXYChange();
                float sensitivity = mc.gameSettings.mouseSensitivity * .6f + .2f;
                float scale = sensitivity * sensitivity * sensitivity * 8;
                camera.setAngles(savedMouse.deltaX * scale,
                    savedMouse.deltaY * scale * (mc.gameSettings.invertMouse ? -1 : 1));
                deltaX = deltaY = 0;
            }

            @Override public void grabMouseCursor() {
                savedMouse.grabMouseCursor();
            }

            @Override public void ungrabMouseCursor() {
                savedMouse.ungrabMouseCursor();
            }
        };
        mc.mouseHelper = cameraMouse;
        savedSmoothCamera = mc.gameSettings.smoothCamera;
        mc.gameSettings.smoothCamera = false;
        savedView = mc.gameSettings.thirdPersonView;
        mc.gameSettings.thirdPersonView = 0;
        mc.setRenderViewEntity(camera);
    }

    private void releaseCamera() {
        if (camera == null) {
            return;
        }
        if (cameraOwner.movementInput == suspendedInput) {
            cameraOwner.movementInput = savedInput;
        }
        if (mc.getRenderViewEntity() == camera) {
            mc.setRenderViewEntity(mc.thePlayer);
        }
        if (mc.mouseHelper == cameraMouse) {
            mc.mouseHelper = savedMouse;
        }
        if (!mc.gameSettings.smoothCamera) {
            mc.gameSettings.smoothCamera = savedSmoothCamera;
        }
        mc.gameSettings.thirdPersonView = savedView;
        camera = null;
        cameraOwner = null;
    }

    private void moveCamera() {
        GameSettings keys = mc.gameSettings;
        int ahead = (keys.keyBindForward.isKeyDown() ? 1 : 0) - (keys.keyBindBack.isKeyDown() ? 1 : 0);
        int side = (keys.keyBindRight.isKeyDown() ? 1 : 0) - (keys.keyBindLeft.isKeyDown() ? 1 : 0);
        int height = (keys.keyBindJump.isKeyDown() ? 1 : 0) - (keys.keyBindSneak.isKeyDown() ? 1 : 0);
        double speed = controls.value(Option.CAM_SPEED) * .1;
        double horizontalSpeed = speed / Math.max(1, Math.hypot(ahead, side));
        double yaw = Math.toRadians(camera.rotationYaw);
        double pitch = Math.toRadians(camera.rotationPitch);
        camera.prevPosX = camera.lastTickPosX = camera.posX;
        camera.prevPosY = camera.lastTickPosY = camera.posY;
        camera.prevPosZ = camera.lastTickPosZ = camera.posZ;
        camera.prevRotationYaw = camera.rotationYaw;
        camera.prevRotationPitch = camera.rotationPitch;
        camera.setPosition(camera.posX + horizontalSpeed * (-ahead * Math.sin(yaw) * Math.cos(pitch) - side * Math.cos(yaw)),
            camera.posY + speed * height - horizontalSpeed * ahead * Math.sin(pitch),
            camera.posZ + horizontalSpeed * (ahead * Math.cos(yaw) * Math.cos(pitch) - side * Math.sin(yaw)));
    }

    boolean cameraActive() {
        return camera != null;
    }

    private void graphics(boolean enabled) {
        if (boosted == enabled) {
            return;
        }
        GameSettings settings = mc.gameSettings;
        if (enabled) {
            originalDistance = settings.renderDistanceChunks;
            originalParticles = settings.particleSetting;
            originalGraphics = settings.fancyGraphics;
            settings.renderDistanceChunks = Math.min(originalDistance, 5);
            settings.particleSetting = 2;
            settings.fancyGraphics = false;
        } else {
            if (settings.renderDistanceChunks == Math.min(originalDistance, 5)) {
                settings.renderDistanceChunks = originalDistance;
            }
            if (settings.particleSetting == 2) {
                settings.particleSetting = originalParticles;
            }
            if (!settings.fancyGraphics) {
                settings.fancyGraphics = originalGraphics;
            }
        }
        boosted = enabled;
        mc.renderGlobal.loadRenderers();
    }

    private void scan() {
        blocks.clear();
        BlockPos center = new BlockPos(mc.getRenderViewEntity() == null ? mc.thePlayer : mc.getRenderViewEntity());
        for (BlockPos pos : BlockPos.getAllInBox(center.add(-10, -5, -10), center.add(10, 5, 10))) {
            if (!world.isBlockLoaded(pos)) {
                continue;
            }
            Block block = world.getBlockState(pos).getBlock();
            if (block == Blocks.barrier) {
                blocks.put(pos, 0xff5e7e);
            } else if (block == Blocks.chest || block == Blocks.trapped_chest || block == Blocks.ender_chest
                || block == Blocks.dragon_egg) {
                blocks.put(pos, block == Blocks.dragon_egg ? 0xc183ff : 0xffbd62);
            }
        }
    }

    @SubscribeEvent
    public void render(RenderWorldLastEvent event) {
        if (!mod.engine.inPitWorld() || world != mc.theWorld || mc.gameSettings.hideGUI) {
            return;
        }
        boolean itemEsp = on(Module.ITEM_ESP);
        boolean cherries = on(Module.CHERRY_ESP);
        EntityPlayer locked = mod.engine.lockedPlayer();
        boolean bountyHunters = on(Module.BOUNTY_HUNTERS);
        boolean playerEsp = on(Module.PLAYER_ESP);
        boolean chams = on(Module.CHAMS);
        EntityPlayer streak = on(Module.STREAK_HELPER) ? streakTarget() : null;
        boolean players = playerEsp || chams || bountyHunters || locked != null || streak != null;
        boolean ring = on(Module.RING_HELPER) && mod.pit.ring() != null;
        boolean barriers = on(Module.BARRIER_ESP);
        boolean blockEsp = on(Module.BLOCK_ESP);
        if (!itemEsp && !cherries && !players && !ring && (!barriers && !blockEsp || blocks.isEmpty())) {
            return;
        }
        RenderManager view = mc.getRenderManager();
        double x = view.viewerPosX;
        double y = view.viewerPosY;
        double z = view.viewerPosZ;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT
            | GL11.GL_LINE_BIT | GL11.GL_COLOR_BUFFER_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glLineWidth(1.5f);
            if (barriers || blockEsp) {
                blocks.forEach((pos, color) -> {
                    if (color == 0xff5e7e ? barriers : blockEsp) {
                        outline(new AxisAlignedBB(pos, pos.add(1, 1, 1)).offset(-x, -y, -z), color);
                    }
                });
            }
            if (ring) drawRing(x, y, z);
            if (itemEsp || cherries) {
                for (Entity entity : world.loadedEntityList) {
                    if (entity instanceof EntityItem && entity.getDistanceSq(x, y, z) <= 900) {
                        ItemStack stack = ((EntityItem) entity).getEntityItem();
                        if (cherries && PitItems.named(stack, "Cherry")) {
                            outline(position(entity, event.partialTicks, x, y, z), 0xff5577);
                        } else if (itemEsp && (PitItems.mystic(stack)
                            || PitItems.named(stack, "Raffle Ticket") || stack.getItem() == Items.gold_ingot)) {
                            outline(position(entity, event.partialTicks, x, y, z), 0xffcf6e);
                        }
                    }
                }
            }
            if (players) {
                for (EntityPlayer player : world.playerEntities) {
                    if (player == mc.thePlayer || player.getDistanceSq(x, y, z) > 4096 || !show(player)) {
                        continue;
                    }
                    boolean bountyHunter = bountyHunters && mod.pit.bountyHunter(player);
                    boolean outlined = playerEsp || player == streak || player == locked || bountyHunter;
                    if (!chams && !outlined) continue;

                    int color = player == locked ? 0xef6481 : bountyHunter ? 0xffa34d : player == streak ? 0xffdc6b : color(player);
                    if (chams) {
                        silhouette(player, event.partialTicks, x, y, z, color);
                    }
                    if (outlined) {
                        outline(position(player, event.partialTicks, x, y, z), color);
                    }
                }
            }
        } finally {
            GL11.glPopAttrib();
            GlStateManager.resetColor();
        }
    }

    @SubscribeEvent
    public void preRender(RenderLivingEvent.Pre<?> event) {
        if (mod.engine.inPitWorld() && event.entity instanceof EntityPlayer && event.entity != mc.thePlayer
            && (on(Module.FOCUS) || on(Module.NEAR_FOCUS)) && !show((EntityPlayer) event.entity)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void nametag(RenderLivingEvent.Specials.Pre<?> event) {
        if (!mod.engine.inPitWorld() || !(event.entity instanceof EntityPlayer)) {
            return;
        }
        EntityPlayer player = (EntityPlayer) event.entity;
        if (player == mc.thePlayer) {
            String name = player.getDisplayName().getFormattedText();
            String masked = mod.pit.maskText(name, true);
            if (!name.equals(masked)) {
                event.setCanceled(true);
                label(event.x, event.y + player.height + .45, event.z, masked, RangeUi.TEXT);
            }
        } else if (player != mc.thePlayer && show(player) && mc.getRenderViewEntity() != null
            && mc.getRenderViewEntity().getDistanceSqToEntity(player) <= 4096) {
            String status = mod.pit.playerStatus(player);
            String realName = mod.pit.realName(player);
            if (!on(Module.NAMETAGS) && status.isEmpty() && realName.isEmpty()) {
                return;
            }
            event.setCanceled(true);
            label(event.x, event.y + player.height + .40, event.z,
                player.getDisplayName().getFormattedText() + (realName.isEmpty() ? "" : " §a(" + realName + ")")
                    + (on(Module.NAMETAGS) ? " §f" + MathHelper.ceiling_float_int(player.getHealth()) + " HP" : "") + status,
                color(player));
            String equipment = on(Module.NAMETAGS) ? PitItems.equipment(player) : "";
            if (!equipment.isEmpty()) {
                label(event.x, event.y + player.height + .72, event.z,
                    RangeUi.font(mc).trimStringToWidth(equipment, 200), RangeUi.MUTED);
            }
        }
    }

    private void label(double x, double y, double z, String text, int color) {
        RenderManager view = mc.getRenderManager();
        FontRenderer font = RangeUi.font(mc);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_COLOR_BUFFER_BIT);
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(x, y, z);
            GL11.glRotatef(-view.playerViewY, 0, 1, 0);
            GL11.glRotatef(view.playerViewX, 1, 0, 0);
            GL11.glScalef(-.024f, -.024f, .024f);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDepthMask(false);
            int textWidth = font.getStringWidth(text);
            RangeUi.rounded(-textWidth / 2f - 5, -2, textWidth + 10, 15, 6, RangeUi.alpha(RangeUi.LOW, 215));
            RangeUi.outline(-textWidth / 2f - 5, -2, textWidth + 10, 15, 6, 1, RangeUi.alpha(RangeUi.OUTLINE_VARIANT, 160));
            PracticeHud.text(font, text, -textWidth / 2, 0, color | 0xff000000);
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
            GlStateManager.resetColor();
        }
    }

    private void silhouette(EntityPlayer player, float partial, double x, double y, double z, int color) {
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(interpolate(player.lastTickPosX, player.posX, partial) - x,
                interpolate(player.lastTickPosY, player.posY, partial) - y,
                interpolate(player.lastTickPosZ, player.posZ, partial) - z);
            GL11.glRotatef(180 - player.renderYawOffset, 0, 1, 0);
            GL11.glScaled(-1, -1, 1);
            GL11.glTranslated(0, -1.5078, 0);
            GL11.glColor4f((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, .24f);
            silhouette.isSneak = player.isSneaking();
            silhouette.swingProgress = player.getSwingProgress(partial);
            silhouette.render(player, player.limbSwing, player.limbSwingAmount, player.ticksExisted + partial,
                MathHelper.wrapAngleTo180_float(player.rotationYawHead - player.renderYawOffset), player.rotationPitch, .0625f);
        } finally {
            GL11.glPopMatrix();
        }
    }

    private void drawRing(double x, double y, double z) {
        BlockPos center = mod.pit.ring();
        int radius = controls.value(Option.RING_RADIUS);
        GL11.glColor4f(.9f, .39f, .62f, .9f);
        GL11.glBegin(GL11.GL_LINE_LOOP);
        for (int i = 0; i < 72; i++) {
            double angle = i * Math.PI / 36;
            GL11.glVertex3d(center.getX() + .5 + radius * Math.cos(angle) - x, center.getY() + .06 - y,
                center.getZ() + .5 + radius * Math.sin(angle) - z);
        }
        GL11.glEnd();
    }

    private EntityPlayer streakTarget() {
        EntityPlayer best = null;
        for (EntityPlayer player : world.playerEntities) {
            if (mod.pit.enemy(player) && player.isEntityAlive() && show(player) && mod.pit.insideRing(new BlockPos(player))
                && (best == null || player.getHealth() < best.getHealth())) {
                best = player;
            }
        }
        return best;
    }

    private boolean show(EntityPlayer player) {
        if (player.isInvisible() || player.isSpectator() || !player.isEntityAlive()) {
            return false;
        }
        int range = controls.value(Option.FOCUS_DISTANCE);
        if (on(Module.NEAR_FOCUS) && mc.getRenderViewEntity() != null
            && mc.getRenderViewEntity().getDistanceSqToEntity(player) > range * range) {
            return false;
        }
        if (!on(Module.FOCUS)) {
            return true;
        }
        switch (controls.value(Option.FOCUS_GROUP)) {
            case 0: return mod.pit.enemy(player);
            case 1: return !mod.pit.enemy(player);
            default:
                return player.getCurrentArmor(2) != null && player.getCurrentArmor(2).getItem() == Items.diamond_chestplate;
        }
    }

    private int color(EntityPlayer player) {
        if (!mod.pit.enemy(player)) {
            return RangeUi.TERTIARY;
        }
        if (PitItems.pantsEnchant(player, "Combo: Venom")) {
            return RangeUi.ON_PRIMARY_CONTAINER;
        }
        if (PitItems.darkPants(player.getCurrentArmor(1))) {
            return RangeUi.OUTLINE;
        }
        if (PitItems.pantsEnchant(player, "Regularity")) {
            return RangeUi.ON_SECONDARY_CONTAINER;
        }
        return RangeUi.ERROR;
    }

    private AxisAlignedBB position(Entity entity, float partial, double x, double y, double z) {
        return entity.getEntityBoundingBox().offset(interpolate(entity.lastTickPosX, entity.posX, partial) - entity.posX - x,
            interpolate(entity.lastTickPosY, entity.posY, partial) - entity.posY - y,
            interpolate(entity.lastTickPosZ, entity.posZ, partial) - entity.posZ - z);
    }

    private static double interpolate(double start, double end, float partial) {
        return start + (end - start) * partial;
    }

    private static void outline(AxisAlignedBB box, int color) {
        RenderGlobal.drawOutlinedBoundingBox(box, color >> 16 & 255, color >> 8 & 255, color & 255, 230);
    }

    private boolean on(Module module) {
        return controls.active(module);
    }
}
