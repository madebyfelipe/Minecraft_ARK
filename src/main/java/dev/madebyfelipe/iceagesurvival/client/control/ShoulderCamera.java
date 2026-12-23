package dev.madebyfelipe.iceagesurvival.client.control;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

/**
 * A câmera por cima do ombro, de escolha do jogador: a terceira pessoa do vanilla trazida para perto e para o lado do
 * braço da arma, e mais perto ainda ao mirar. O tiro continua saindo do olho; quem mostra onde ele chega é o
 * {@link Reticle}.
 */
public final class ShoulderCamera {
    private static final double BACK = 2.7;
    private static final double SIDE = 0.95;
    private static final double UP = 0.3;
    private static final double AIM_BACK = 1.75;
    private static final double AIM_SIDE = 0.8;
    /** Folga entre a câmera e a parede em que ela encostou. */
    private static final double WALL_GAP = 0.25;
    /** {@code Camera#setPosition(Vec3)}, que é protegido. */
    private static final Method SET_POSITION =
            ObfuscationReflectionHelper.findMethod(Camera.class, "m_90581_", Vec3.class);

    private static boolean active;

    private ShoulderCamera() {
    }

    public static void toggle() {
        Minecraft minecraft = Minecraft.getInstance();
        set(minecraft, !active(minecraft));
    }

    static void set(Minecraft minecraft, boolean on) {
        active = on;
        minecraft.options.setCameraType(on ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
        minecraft.gameRenderer.checkEntityPostEffect(on ? null : minecraft.getCameraEntity());
        minecraft.levelRenderer.needsUpdate();
    }

    /** Trocar de visão pelo F5 sai do ombro. Montado, a câmera é a da montaria. */
    static boolean active(Minecraft minecraft) {
        active &= minecraft.options.getCameraType() == CameraType.THIRD_PERSON_BACK;
        return active && minecraft.player != null && !minecraft.player.isPassenger();
    }

    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        Camera camera = event.getCamera();
        if (!active(minecraft) || camera.getEntity() != player || player.isSleeping()) {
            return;
        }
        float partial = (float) event.getPartialTick();
        float aim = GunInput.aim(partial);
        int hand = player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 1 : -1;
        Vec3 eye = player.getEyePosition(partial);
        Vec3 look = new Vec3(camera.getLookVector());
        Vec3 left = new Vec3(camera.getLeftVector());
        Vec3 up = new Vec3(camera.getUpVector());
        // Primeiro para o lado e depois para trás: numa passagem estreita a câmera encosta na parede, sem atravessar.
        Vec3 beside = reach(player, eye, eye.add(left.scale(-hand * Mth.lerp(aim, SIDE, AIM_SIDE)))
                .add(up.scale(UP)));
        Vec3 behind = reach(player, beside, beside.subtract(look.scale(Mth.lerp(aim, BACK, AIM_BACK))));
        try {
            SET_POSITION.invoke(camera, behind);
        } catch (IllegalAccessException | InvocationTargetException e) {
            throw new IllegalStateException("Camera#setPosition mudou", e);
        }
    }

    /** O ponto mais longe a caminho de {@code to} sem entrar num bloco. */
    private static Vec3 reach(LocalPlayer player, Vec3 from, Vec3 to) {
        Vec3 path = to.subtract(from);
        double length = path.length();
        Vec3 direction = path.scale(1.0 / length);
        HitResult hit = player.level().clip(new ClipContext(from, to.add(direction.scale(WALL_GAP)),
                ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
        if (hit.getType() == HitResult.Type.MISS) {
            return to;
        }
        return from.add(direction.scale(Math.max(0.0, hit.getLocation().distanceTo(from) - WALL_GAP)));
    }
}
