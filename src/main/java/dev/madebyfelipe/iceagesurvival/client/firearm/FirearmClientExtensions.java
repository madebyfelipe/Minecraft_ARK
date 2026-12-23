package dev.madebyfelipe.iceagesurvival.client.firearm;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.madebyfelipe.iceagesurvival.client.control.GunInput;
import dev.madebyfelipe.iceagesurvival.core.firearms.Firearm;
import dev.madebyfelipe.iceagesurvival.firearm.FirearmItem;
import dev.madebyfelipe.iceagesurvival.item.GunKinematics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * As armas de fogo na mão (D58): o modelo GeckoLib, a pose de mira com os dois braços (terceira pessoa) e, na primeira
 * pessoa, o coice por arma e a mira de verdade: a alça e a massa se alinham no meio da tela.
 */
public final class FirearmClientExtensions implements IClientItemExtensions {
    /** Pose de mira: a da besta carregada, com os braços erguidos pelo coice do tiro. */
    private static final HumanoidModel.ArmPose AIM = HumanoidModel.ArmPose.create("ICEAGESURVIVAL_FIREARM_AIM", true,
            FirearmClientExtensions::aim);
    /** Mirando, a distância do olho ao osso {@code sight}; igual à de {@code tools/gen_dc2_weapons.py}. */
    private static final float SIGHT_DISTANCE = 0.36F;
    /** O ombro, em relação ao olho: é em volta dele que o coice gira a arma. */
    private static final float SHOULDER_SIDE = 0.30F;
    private static final float SHOULDER_DROP = 0.35F;
    private static final float SHOULDER_BACK = 0.10F;
    /** Quanto do coice sobra com a arma no olho. */
    private static final float AIMED_KICK = 0.22F;
    /** Recarregando, a arma vem para o meio da tela (a inclinação é da animação dela). */
    private static final float RELOAD_SIDE = 0.10F;
    private static final float RELOAD_LIFT = 0.10F;
    private static final int RELOAD_CURVE = 40;

    private final FirearmItem item;
    private FirearmRenderer renderer;

    /** Criada no construtor do item, antes da arma estar definida: tudo daqui lê a arma só na hora de desenhar. */
    public FirearmClientExtensions(FirearmItem item) {
        this.item = item;
    }

    @Override
    public BlockEntityWithoutLevelRenderer getCustomRenderer() {
        if (renderer == null) {
            renderer = new FirearmRenderer(item.gun());
        }
        return renderer;
    }

    @Override
    public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
        return AIM;
    }

    private static void aim(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
        AnimationUtils.animateCrossbowHold(model.rightArm, model.leftArm, model.head, arm == HumanoidArm.RIGHT);
        float kick = FirearmsClient.thirdPersonKick(entity);
        if (kick > 0.0F) {
            model.rightArm.xRot -= kick;
            model.leftArm.xRot -= kick;
        }
    }

    /** A escala da arma na primeira pessoa, do modelo do item. */
    static float handScale(ItemStack stack) {
        return handTransform(stack, false).getScale(new Vector3f()).x();
    }

    /** O que o modelo do item faz na primeira pessoa: põe no lugar, gira e escala. */
    private static Matrix4f handTransform(ItemStack stack, boolean left) {
        PoseStack pose = new PoseStack();
        Minecraft.getInstance().getItemRenderer().getItemModelShaper().getItemModel(stack).applyTransform(
                left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, pose, left);
        return pose.last().pose();
    }

    @Override
    public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack,
                                           float partialTick, float equipProcess, float swingProcess) {
        Firearm gun = item.gun();
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        InteractionHand hand = arm == player.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        double reload = FirearmsClient.reloadProgress(player, hand, partialTick);
        float equip = player.getCooldowns().isOnCooldown(item) ? 0.0F : equipProcess;
        float aim = hand == player.getUsedItemHand() ? GunInput.aim(partialTick) : 0.0F;

        // Coice, em volta do ombro: recuo, cano para cima e uma torção que muda de lado. No olho ele quase só recua,
        // para a mira não sair do alvo.
        float kick = (float) FirearmsClient.firstPersonKick(hand, partialTick);
        FirearmsClient.Recoil recoil = FirearmsClient.recoil(gun);
        float loose = Mth.lerp(aim, 1.0F, AIMED_KICK);
        pose.translate(side * SHOULDER_SIDE * (1.0F - aim), -SHOULDER_DROP, SHOULDER_BACK);
        pose.mulPose(Axis.XP.rotationDegrees(kick * recoil.pitch() * loose));
        pose.mulPose(Axis.ZP.rotationDegrees(kick * recoil.roll() * loose * FirearmsClient.kickSide(hand)));
        pose.translate(-side * SHOULDER_SIDE * (1.0F - aim), SHOULDER_DROP + kick * recoil.up() * loose,
                -SHOULDER_BACK + kick * recoil.back() * Mth.lerp(aim, 1.0F, 0.6F));

        // Guardar e sacar; e, recarregando, a arma vem para o meio, para se ver a mão trabalhar.
        float busy = reload >= 0.0 ? (float) GunKinematics.lowered(reload * RELOAD_CURVE, RELOAD_CURVE) : 0.0F;
        pose.translate(-side * busy * RELOAD_SIDE, equip * -0.6F + busy * RELOAD_LIFT, 0.0F);
        pose.mulPose(Axis.XP.rotationDegrees(-equip * 25.0F));

        // O gatilho não balança o braço; outra coisa (abrir uma porta) balança como no vanilla.
        float swing = Mth.sin(Mth.sqrt(swingProcess) * Mth.PI);
        pose.translate(side * -0.12F * swing, -0.10F * swing, -0.12F * swing);

        Placement hip = new Placement(new Vector3f(side * 0.56F, -0.52F, -0.72F), new Quaternionf());
        Placement placement = aim > 0.0F ? hip.towards(atTheEye(stack, side), aim) : hip;
        pose.translate(placement.at().x(), placement.at().y(), placement.at().z());
        pose.mulPose(placement.turn());
        return true;
    }

    /** Onde a mão fica, antes da transformação do próprio item. */
    private record Placement(Vector3f at, Quaternionf turn) {
        Placement towards(Placement other, float amount) {
            return new Placement(at.lerp(other.at, amount, new Vector3f()), turn.slerp(other.turn, amount, new Quaternionf()));
        }
    }

    /**
     * A pose que põe a linha da mira ({@code sight}, no modelo) no meio da tela e a arma reta: desfaz a transformação que o
     * item vai receber em seguida e encosta a mira no olho.
     */
    private Placement atTheEye(ItemStack stack, int side) {
        Matrix4f item = handTransform(stack, side < 0);
        Quaternionf back = item.getUnnormalizedRotation(new Quaternionf()).conjugate();
        Vector3f at = back.transform(item.getTranslation(new Vector3f()).negate());
        Vector3f sight = ((FirearmRenderer) getCustomRenderer()).sight();
        if (sight != null) {
            at.sub(sight.mul(item.getScale(new Vector3f()).x()));
        }
        return new Placement(at.sub(0.0F, 0.0F, SIGHT_DISTANCE), back);
    }
}
