package dev.madebyfelipe.iceagesurvival.client.control;

import com.mojang.blaze3d.platform.InputConstants;
import dev.madebyfelipe.iceagesurvival.config.ClientConfig;
import dev.madebyfelipe.iceagesurvival.core.motion.DodgeBreath;
import dev.madebyfelipe.iceagesurvival.firearm.HandGun;
import dev.madebyfelipe.iceagesurvival.network.DodgePayload;
import dev.madebyfelipe.iceagesurvival.network.ModPayloads;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import org.lwjgl.glfw.GLFW;

/**
 * As teclas de corpo: a esquiva (tecla, ou toque duplo para o lado com uma arma na mão), o giro de 180° e a troca de
 * câmera. O passo é do cliente, que é dono do próprio movimento; o servidor só confere o fôlego ({@code Dodge}).
 */
public final class MoveInput {
    private static final KeyMapping DODGE = key("dodge", GLFW.GLFW_KEY_LEFT_ALT);
    private static final KeyMapping TURN = key("turn_around", GLFW.GLFW_KEY_Z);
    private static final KeyMapping CAMERA = key("shoulder_camera", GLFW.GLFW_KEY_N);
    /** Dois toques em até 0,25 s são um só gesto. */
    private static final int DOUBLE_TAP = 5;
    /** Quanto a visão inclina no meio do passo, em graus. */
    private static final double LEAN = 3.5;

    private static final DodgeBreath BREATH = new DodgeBreath();
    private static long clock;
    private static Vec3 step = Vec3.ZERO;
    private static double lean;
    private static double lastLean;
    private static double leanSide;
    private static final long[] TAPPED = {Long.MIN_VALUE / 2, Long.MIN_VALUE / 2};
    private static final boolean[] WAS_DOWN = new boolean[2];

    private MoveInput() {
    }

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.iceagesurvival." + name, KeyConflictContext.IN_GAME,
                InputConstants.Type.KEYSYM.getOrCreate(code), "key.categories.iceagesurvival");
    }

    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(DODGE);
        event.register(TURN);
        event.register(CAMERA);
    }

    /** Passos de esquiva disponíveis, com a fração do próximo. */
    public static double breath() {
        return BREATH.steps(clock);
    }

    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (event.phase != TickEvent.Phase.START || player == null || minecraft.isPaused()) {
            return;
        }
        clock++;
        while (TURN.consumeClick()) {
            ViewKick.turnAround();
        }
        while (CAMERA.consumeClick()) {
            ShoulderCamera.toggle();
        }
        double left = 0.0;
        double forward = 0.0;
        boolean wanted = false;
        while (DODGE.consumeClick()) {
            wanted = true;
            left = axis(minecraft.options.keyLeft, minecraft.options.keyRight);
            forward = axis(minecraft.options.keyUp, minecraft.options.keyDown);
            if (left == 0.0 && forward == 0.0) {
                forward = -1.0; // parado, recua
            }
        }
        for (int side = 0; side < 2; side++) {
            boolean held = (side == 0 ? minecraft.options.keyLeft : minecraft.options.keyRight).isDown();
            if (held && !WAS_DOWN[side]) {
                if (clock - TAPPED[side] <= DOUBLE_TAP && ClientConfig.DOUBLE_TAP_DODGE.get()
                        && HandGun.held(player) != null) {
                    wanted = true;
                    left = side == 0 ? 1.0 : -1.0;
                    forward = 0.0;
                }
                TAPPED[side] = clock;
            }
            WAS_DOWN[side] = held;
        }
        if (wanted && canStep(player) && BREATH.dodge(clock)) {
            begin(player, left, forward);
        }
        lastLean = lean;
        if (BREATH.stepping(clock) && player.isAlive()) {
            // Mantém a velocidade do passo: o atrito do chão a comeria no primeiro tick.
            player.setDeltaMovement(step.x, Math.min(player.getDeltaMovement().y, 0.0), step.z);
            lean += (1.0 - lean) * 0.6;
        } else {
            lean *= 0.55;
        }
    }

    private static double axis(KeyMapping positive, KeyMapping negative) {
        return (positive.isDown() ? 1.0 : 0.0) - (negative.isDown() ? 1.0 : 0.0);
    }

    private static boolean canStep(LocalPlayer player) {
        return Minecraft.getInstance().screen == null && player.onGround() && !player.isPassenger()
                && !player.isInWater() && !player.isSpectator() && player.isAlive() && !player.getAbilities().flying;
    }

    private static void begin(LocalPlayer player, double left, double forward) {
        float yaw = player.getYRot() * Mth.DEG_TO_RAD;
        Vec3 ahead = new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
        Vec3 aside = new Vec3(Mth.cos(yaw), 0.0, Mth.sin(yaw));
        step = ahead.scale(forward).add(aside.scale(left)).normalize().scale(DodgeBreath.SPEED);
        leanSide = left;
        player.setSprinting(false);
        ModPayloads.sendToServer(new DodgePayload());
        player.playSound(net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_SWEEP, 0.25F, 0.6F);
    }

    /** O corpo inclina para o lado do passo. */
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        double now = lastLean + (lean - lastLean) * event.getPartialTick();
        if (leanSide != 0.0 && now > 0.01) {
            event.setRoll((float) (event.getRoll() - leanSide * now * LEAN));
        }
    }

    static void clear() {
        step = Vec3.ZERO;
        lean = 0.0;
        lastLean = 0.0;
    }
}
