package dev.madebyfelipe.iceagesurvival.client.control;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.madebyfelipe.iceagesurvival.firearm.FirearmItem;
import dev.madebyfelipe.iceagesurvival.firearm.HandGun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * A mira das armas: um ponto e quatro riscos finos, afastados na medida do desvio do tiro. Some quando a arma está no
 * olho e não abre. Na câmera do ombro fica onde o tiro chega de verdade, que não é o meio da tela.
 */
public final class Reticle {
    private static final int COLOR = 0xD8E6E1D2;
    private static final int SHADOW = 0x70000000;
    private static final double TOOL_REACH = 20.0;
    private static final Matrix4f VIEW = new Matrix4f();
    private static final Matrix4f PROJECTION = new Matrix4f();
    private static Vec3 cameraAt = Vec3.ZERO;

    private Reticle() {
    }

    /** Guarda as matrizes do quadro, para pôr na tela um ponto do mundo. */
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            VIEW.set(event.getPoseStack().last().pose());
            PROJECTION.set(event.getProjectionMatrix());
            cameraAt = event.getCamera().getPosition();
        }
    }

    private static boolean shown(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        if (player == null || player.isSpectator()) {
            return false;
        }
        return ShoulderCamera.active(minecraft)
                || HandGun.held(player) != null && minecraft.options.getCameraType().isFirstPerson();
    }

    /** A mira do vanilla dá lugar a esta. */
    public static void onOverlay(RenderGuiOverlayEvent.Pre event) {
        if (event.getOverlay() == VanillaGuiOverlay.CROSSHAIR.type() && shown(Minecraft.getInstance())) {
            event.setCanceled(true);
        }
    }

    public static void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui || !shown(minecraft)) {
            return;
        }
        LocalPlayer player = minecraft.player;
        InteractionHand hand = HandGun.held(player);
        double spread = 0.0;
        double range = TOOL_REACH;
        if (hand != null) {
            range = 64.0;
            if (player.getItemInHand(hand).getItem() instanceof FirearmItem firearm) {
                float aim = GunInput.aim(partialTick);
                spread = firearm.gun().spread(false) * (1.0 - aim) + firearm.gun().spread(true) * aim;
                range = firearm.gun().range();
            }
        }
        float x = width / 2.0F;
        float y = height / 2.0F;
        if (ShoulderCamera.active(minecraft)) {
            Vector4f point = project(target(minecraft, player, range, partialTick));
            if (point.w() <= 0.0F) {
                return;
            }
            x += point.x() / point.w() * width / 2.0F;
            y -= point.y() / point.w() * height / 2.0F;
        }
        // m11 da projeção = 1 / tan(meio campo de visão): o desvio em graus vira pontos de tela.
        float gap = (float) (Math.tan(Math.toRadians(spread)) * PROJECTION.m11() * height / 2.0);
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 0.0F);
        // Meio ponto de interface por risco: fino em qualquer escala.
        pose.scale(0.5F, 0.5F, 1.0F);
        box(graphics, -1, -1, 1, 1);
        if (spread > 0.6) {
            int from = Math.round(gap * 2.0F) + 2;
            int to = from + 8;
            box(graphics, -to, -1, -from, 1);
            box(graphics, from, -1, to, 1);
            box(graphics, -1, -to, 1, -from);
            box(graphics, -1, from, 1, to);
        }
        pose.popPose();
    }

    private static void box(GuiGraphics graphics, int x0, int y0, int x1, int y1) {
        graphics.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, SHADOW);
        graphics.fill(x0, y0, x1, y1, COLOR);
    }

    /** Onde o olhar do jogador chega: a criatura ou o bloco. */
    private static Vec3 target(Minecraft minecraft, LocalPlayer player, double range, float partialTick) {
        Vec3 eye = player.getEyePosition(partialTick);
        Vec3 look = player.getViewVector(partialTick);
        HitResult block = player.pick(range, partialTick, false);
        double limit = block.getLocation().distanceToSqr(eye);
        EntityHitResult entity = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(player, eye,
                eye.add(look.scale(range)), player.getBoundingBox().expandTowards(look.scale(range)).inflate(1.0),
                candidate -> !candidate.isSpectator() && candidate.isPickable(), limit);
        return entity != null ? entity.getLocation() : block.getLocation();
    }

    private static Vector4f project(Vec3 point) {
        Vec3 local = point.subtract(cameraAt);
        return new Vector4f((float) local.x, (float) local.y, (float) local.z, 1.0F).mul(VIEW).mul(PROJECTION);
    }
}
