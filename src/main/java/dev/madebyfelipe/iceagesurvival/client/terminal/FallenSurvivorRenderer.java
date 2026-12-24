package dev.madebyfelipe.iceagesurvival.client.terminal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.madebyfelipe.iceagesurvival.terminal.FallenSurvivor;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;

/** O corpo de quem morreu: a pele da própria pessoa, de costas no chão, de braços abertos e uma perna dobrada. */
final class FallenSurvivorRenderer extends EntityRenderer<FallenSurvivor> {
    private final PlayerModel<AbstractClientPlayer> wide;
    private final PlayerModel<AbstractClientPlayer> slim;

    FallenSurvivorRenderer(EntityRendererProvider.Context context) {
        super(context);
        wide = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false);
        slim = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        shadowRadius = 0.0F;
        lie(wide);
        lie(slim);
    }

    private static void lie(PlayerModel<AbstractClientPlayer> model) {
        model.young = false;
        model.head.setRotation(0.05F, 0.65F, 0.12F);
        model.rightArm.setRotation(0.0F, 0.0F, 1.15F);
        model.leftArm.setRotation(-0.12F, 0.0F, -0.55F);
        model.rightLeg.setRotation(0.0F, 0.0F, 0.10F);
        model.leftLeg.setRotation(-0.06F, 0.35F, -0.42F);
        model.hat.copyFrom(model.head);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }

    private static PlayerInfo info(FallenSurvivor body) {
        UUID owner = body.owner();
        var connection = Minecraft.getInstance().getConnection();
        return owner == null || connection == null ? null : connection.getPlayerInfo(owner);
    }

    @Override
    public ResourceLocation getTextureLocation(FallenSurvivor body) {
        PlayerInfo info = info(body);
        return info != null ? info.getSkinLocation()
                : body.owner() != null ? DefaultPlayerSkin.getDefaultSkin(body.owner()) : DefaultPlayerSkin.getDefaultSkin();
    }

    @Override
    public void render(FallenSurvivor body, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        PlayerInfo info = info(body);
        boolean thin = "slim".equals(info != null ? info.getModelName()
                : body.owner() != null ? DefaultPlayerSkin.getSkinModelName(body.owner()) : "default");
        PlayerModel<AbstractClientPlayer> model = thin ? slim : wide;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - body.getYRot()));
        // De costas no chão, com o meio do corpo no meio da entidade.
        pose.mulPose(Axis.XP.rotationDegrees(90.0F));
        pose.scale(-0.9375F, -0.9375F, 0.9375F);
        pose.translate(0.0F, -0.75F, -0.125F);
        model.renderToBuffer(pose, buffers.getBuffer(model.renderType(getTextureLocation(body))), light,
                OverlayTexture.NO_OVERLAY, 0.82F, 0.82F, 0.82F, 1.0F);
        pose.popPose();
        super.render(body, yaw, partialTick, pose, buffers, light);
    }

    @Override
    protected boolean shouldShowName(FallenSurvivor body) {
        return entityRenderDispatcher.crosshairPickEntity == body;
    }
}
