package dev.madebyfelipe.iceagesurvival.client.firearm;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.biotech.SilencerItem;
import dev.madebyfelipe.iceagesurvival.client.GlowLayer;
import dev.madebyfelipe.iceagesurvival.core.firearms.Firearm;
import dev.madebyfelipe.iceagesurvival.firearm.FirearmItem;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.util.RenderUtils;

/**
 * Uma arma de fogo em 3D (mão, chão, moldura), com o clarão do cano e as partes que brilham acesas no escuro (camada
 * {@code _glowmask}), também na GUI (inclinado, de lado). Arte de {@code tools/gen_dc2_weapons.py}.
 *
 * <p>Na primeira pessoa desenha também os braços do jogador, nos ossos {@code hand_right} (a mão do gatilho) e
 * {@code hand_left} (a de apoio, que é quem recarrega), e anota onde a boca do cano ficou na tela.
 */
public class FirearmRenderer extends GeoItemRenderer<FirearmItem> {
    /** Tamanho do braço em relação ao do jogador; igual a {@code ARM_SCALE} em {@code tools/gen_dc2_weapons.py}. */
    private static final float ARM_SCALE = 0.72F;
    /** O punho do braço do modelo do jogador, em px a partir do ombro: o ponto que segura a arma. */
    private static final float FIST_DOWN = 10.0F;

    private final Model paths;
    @Nullable
    private Grip trigger;
    @Nullable
    private Grip support;
    @Nullable
    private Vector3f muzzle;

    /** A pose de um osso na hora em que foi desenhado. */
    private record Grip(Matrix4f pose, Matrix3f normal) {
    }

    public FirearmRenderer(Firearm gun) {
        this(new Model(gun));
    }

    private FirearmRenderer(Model paths) {
        super(paths);
        this.paths = paths;
        addRenderLayer(new GlowLayer<>(this));
        // Na GUI, a luz das entidades no inventário: o modelo 3D com sombra, não chapado.
        useAlternateGuiLighting();
    }

    /** A linha da mira, em blocos na arma parada, ou {@code null} antes de o modelo carregar. */
    @Nullable
    Vector3f sight() {
        BakedGeoModel model = GeckoLibCache.getBakedModels().get(paths.geo);
        return model == null ? null : model.getBone("sight").map(bone -> new Vector3f(bone.getPivotX() / 16.0F,
                bone.getPivotY() / 16.0F + 0.01F, bone.getPivotZ() / 16.0F)).orElse(null);
    }

    /** Onde a boca do cano ficou no último quadro da primeira pessoa, no espaço da câmera; {@code null} se não foi vista. */
    @Nullable
    Vector3f muzzle() {
        return muzzle;
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers,
                             int light, int overlay) {
        trigger = null;
        support = null;
        super.renderByItem(stack, context, pose, buffers, light, overlay);
        if (context.firstPerson()) {
            boolean right = context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
            float scale = ARM_SCALE / FirearmClientExtensions.handScale(stack);
            arm(trigger, right ? HumanoidArm.RIGHT : HumanoidArm.LEFT, scale, buffers, light);
            arm(support, right ? HumanoidArm.LEFT : HumanoidArm.RIGHT, scale, buffers, light);
        }
    }

    @Override
    public void renderRecursively(PoseStack pose, FirearmItem animatable, GeoBone bone, RenderType renderType,
                                  MultiBufferSource buffers, VertexConsumer buffer, boolean isReRender, float partialTick,
                                  int light, int overlay, float red, float green, float blue, float alpha) {
        if (bone.getName().equals("silencer")) {
            bone.setHidden(!SilencerItem.on(getCurrentItemStack()));
        } else if (bone.getName().equals("flash")) {
            bone.setHidden(SilencerItem.on(getCurrentItemStack()));
        }
        if (!isReRender && renderPerspective != null && renderPerspective.firstPerson()) {
            switch (bone.getName()) {
                case "hand_right" -> trigger = grip(pose, bone);
                case "hand_left" -> support = grip(pose, bone);
                case "flash" -> muzzle = grip(pose, bone).pose().transformPosition(new Vector3f());
                default -> {
                }
            }
        }
        super.renderRecursively(pose, animatable, bone, renderType, buffers, buffer, isReRender, partialTick, light, overlay,
                red, green, blue, alpha);
    }

    /** A pose no pivô do osso, já com a animação, mas sem o encolhimento de quem está escondido. */
    private static Grip grip(PoseStack pose, GeoBone bone) {
        pose.pushPose();
        RenderUtils.translateMatrixToBone(pose, bone);
        RenderUtils.translateToPivotPoint(pose, bone);
        RenderUtils.rotateMatrixAroundBone(pose, bone);
        Grip grip = new Grip(new Matrix4f(pose.last().pose()), new Matrix3f(pose.last().normal()));
        pose.popPose();
        return grip;
    }

    /** O braço do jogador com o punho no osso e o antebraço vindo para trás. */
    private static void arm(@Nullable Grip grip, HumanoidArm side, float scale, MultiBufferSource buffers, int light) {
        AbstractClientPlayer player = Minecraft.getInstance().player;
        if (grip == null || player == null || player.isInvisible()
                || !(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) {
            return;
        }
        PoseStack pose = new PoseStack();
        pose.last().pose().set(grip.pose());
        pose.last().normal().set(grip.normal());
        pose.scale(scale, scale, scale);
        pose.mulPose(Axis.XP.rotationDegrees(-90.0F));
        // O ombro do modelo fica em (∓5, 2); o meio do antebraço, 1 px para fora dele.
        float shoulder = side == HumanoidArm.RIGHT ? -5.0F : 5.0F;
        float middle = side == HumanoidArm.RIGHT ? -1.0F : 1.0F;
        pose.translate(-(shoulder + middle) / 16.0F, -(FIST_DOWN + 2.0F) / 16.0F, 0.0F);
        if (side == HumanoidArm.RIGHT) {
            renderer.renderRightHand(pose, buffers, light, player);
        } else {
            renderer.renderLeftHand(pose, buffers, light, player);
        }
    }

    /** Caminhos fixos por arma. */
    private static final class Model extends GeoModel<FirearmItem> {
        private final ResourceLocation geo;
        private final ResourceLocation texture;
        private final ResourceLocation animations;

        Model(Firearm gun) {
            geo = IceAgeSurvival.id("geo/item/" + gun.id() + ".geo.json");
            texture = IceAgeSurvival.id("textures/item/" + gun.id() + "_3d.png");
            animations = IceAgeSurvival.id("animations/item/" + gun.id() + ".animation.json");
        }

        @Override
        public ResourceLocation getModelResource(FirearmItem animatable) {
            return geo;
        }

        @Override
        public ResourceLocation getTextureResource(FirearmItem animatable) {
            return texture;
        }

        @Override
        public ResourceLocation getAnimationResource(FirearmItem animatable) {
            return animations;
        }
    }
}
