package dev.madebyfelipe.iceagesurvival.client.control;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraftforge.event.TickEvent;

/**
 * Os movimentos do olhar que não vêm do mouse, quadro a quadro: o coice, que sobe depressa e devolve a maior parte
 * sozinho, e o giro de 180°.
 */
public final class ViewKick {
    /** Segundos até o coice chegar ao alto. */
    private static final double RISE = 0.035;
    /** Quanto o coice devolve por segundo (fração do que falta). */
    private static final double RETURN = 11.0;
    /** Do coice, quanto a mira devolve; o resto é de quem atira. */
    private static final double RECOVERED = 0.7;
    /** Segundos do giro de 180°. */
    private static final double TURN = 0.16;

    private static double pendingPitch;
    private static double pendingYaw;
    private static double owedPitch;
    private static double owedYaw;
    private static double turnLeft;
    private static long lastFrame;

    private ViewKick() {
    }

    /** O coice de um tiro, em graus: para cima e para o lado. */
    public static void add(double pitch, double yaw) {
        pendingPitch += pitch;
        pendingYaw += yaw;
    }

    public static void turnAround() {
        if (turnLeft == 0.0) {
            turnLeft = 180.0;
        }
    }

    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) {
            return;
        }
        long now = System.nanoTime();
        double seconds = Math.min(0.1, (now - lastFrame) / 1.0E9);
        lastFrame = now;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || Minecraft.getInstance().isPaused()) {
            return;
        }
        double rise = Math.min(1.0, seconds / RISE);
        double up = pendingPitch * rise;
        double side = pendingYaw * rise;
        pendingPitch -= up;
        pendingYaw -= side;
        double back = 1.0 - Math.exp(-RETURN * seconds);
        double down = owedPitch * back;
        double returned = owedYaw * back;
        owedPitch += up * RECOVERED - down;
        owedYaw += side * RECOVERED - returned;
        double turn = Math.min(turnLeft, 180.0 * seconds / TURN);
        turnLeft -= turn;
        look(player, down - up, side - returned + turn);
    }

    /** Como {@code Entity#turn}: mexe também no ângulo anterior, para o quadro não voltar. */
    private static void look(LocalPlayer player, double pitch, double yaw) {
        if (pitch == 0.0 && yaw == 0.0) {
            return;
        }
        float before = player.getXRot();
        player.setXRot(Mth.clamp((float) (before + pitch), -90.0F, 90.0F));
        player.xRotO += player.getXRot() - before;
        player.setYRot((float) (player.getYRot() + yaw));
        player.yRotO += (float) yaw;
        if (player.getVehicle() != null) {
            player.getVehicle().onPassengerTurned(player);
        }
    }

    static void clear() {
        pendingPitch = 0.0;
        pendingYaw = 0.0;
        owedPitch = 0.0;
        owedYaw = 0.0;
        turnLeft = 0.0;
    }
}
