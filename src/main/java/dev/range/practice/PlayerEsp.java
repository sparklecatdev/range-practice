package dev.range.practice;

import dev.range.practice.Controls.EspGroup;
import dev.range.practice.Controls.Module;
import dev.range.practice.foxtrot.Hud.EnemyHUD;
import dev.range.practice.foxtrot.Hud.FriendsHUD;
import dev.range.practice.foxtrot.Render.RenderUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;

final class PlayerEsp {
    private final Minecraft mc;
    private final RangePractice mod;

    PlayerEsp(Minecraft mc, RangePractice mod) {
        this.mc = mc;
        this.mod = mod;
    }

    @SubscribeEvent
    public void onRenderWorld(RenderWorldLastEvent event) {
        Controls controls = mod.controls;
        if (!controls.active(Module.PLAYER_ESP) || mc.gameSettings.hideGUI || mc.theWorld == null || mc.thePlayer == null) {
            return;
        }

        boolean rendering = false;
        try {
            for (EntityPlayer player : mc.theWorld.playerEntities) {
                if (player == mc.thePlayer || !player.isEntityAlive() || player.isSpectator() || player.isInvisible()
                    || mod.engine.filteredBot(player)) continue;

                String name = player.getName();
                EspGroup group = classify(FriendsHUD.isFriend(player.getUniqueID().toString(), name),
                    EnemyHUD.isTarget(name), player.isOnSameTeam(mc.thePlayer));
                if (controls.value(group.toggle) == 0) continue;

                if (!rendering) {
                    RenderUtils.setup3D();
                    rendering = true;
                }
                render(player, event.partialTicks, controls.espColor(group), group);
            }
        } finally {
            if (rendering) RenderUtils.end3D();
        }
    }

    static EspGroup classify(boolean friend, boolean enemy, boolean teammate) {
        if (friend) return EspGroup.FRIENDS;
        if (enemy) return EspGroup.ENEMIES;
        return teammate ? EspGroup.TEAMMATES : EspGroup.OTHERS;
    }

    private void render(EntityPlayer player, float partialTicks, int color, EspGroup group) {
        RenderManager camera = mc.getRenderManager();
        double x = player.lastTickPosX + (player.posX - player.lastTickPosX) * partialTicks - camera.viewerPosX;
        double y = player.lastTickPosY + (player.posY - player.lastTickPosY) * partialTicks - camera.viewerPosY;
        double z = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * partialTicks - camera.viewerPosZ;
        double halfWidth = player.width / 2.0 + .13;
        AxisAlignedBB box = new AxisAlignedBB(x - halfWidth, y - .11, z - halfWidth,
            x + halfWidth, y + player.height + .11, z + halfWidth);
        float red = (color >> 16 & 255) / 255f;
        float green = (color >> 8 & 255) / 255f;
        float blue = (color & 255) / 255f;
        if (group != EspGroup.OTHERS) {
            RenderUtils.drawFilledBox(box, red, green, blue, .4f);
        }
        RenderUtils.drawOutlinedBox(box, red, green, blue, 1, 2);
        if (group != EspGroup.OTHERS) {
            // Preserve the existing white skeleton for enemies.
            if (group == EspGroup.ENEMIES) red = green = blue = 1;
            renderSkeleton(x, y, z, red, green, blue);
        }
    }

    private static void renderSkeleton(double x, double y, double z, float red, float green, float blue) {
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glLineWidth(2.5f);
        GlStateManager.color(red, green, blue, 1);
        GL11.glBegin(GL11.GL_LINES);
        GL11.glVertex3d(x, y + .4, z); GL11.glVertex3d(x, y + 1.6, z);
        GL11.glVertex3d(x - .35, y + 1.55, z); GL11.glVertex3d(x + .35, y + 1.55, z);
        GL11.glVertex3d(x - .35, y + 1.55, z); GL11.glVertex3d(x - .35, y + .9, z);
        GL11.glVertex3d(x + .35, y + 1.55, z); GL11.glVertex3d(x + .35, y + .9, z);
        GL11.glVertex3d(x - .2, y + .7, z); GL11.glVertex3d(x + .2, y + .7, z);
        GL11.glVertex3d(x - .2, y + .7, z); GL11.glVertex3d(x - .2, y + .1, z);
        GL11.glVertex3d(x + .2, y + .7, z); GL11.glVertex3d(x + .2, y + .1, z);
        GL11.glEnd();
        GL11.glDisable(GL11.GL_LINE_SMOOTH);
    }
}
