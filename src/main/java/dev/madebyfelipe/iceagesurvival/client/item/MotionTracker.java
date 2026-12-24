package dev.madebyfelipe.iceagesurvival.client.item;

import dev.madebyfelipe.iceagesurvival.biotech.Biotech;
import dev.madebyfelipe.iceagesurvival.biotech.MotionTrackerItem;
import dev.madebyfelipe.iceagesurvival.core.biotech.MotionSense;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;

/**
 * O rastreador de movimento na mão: a cada varredura marca quem se mexeu à volta, e apita mais depressa quanto mais perto
 * está o mais próximo. Não diz o que é, só o tamanho; e quem fica parado não aparece.
 */
public final class MotionTracker {
    /** Um ponto na tela: onde estava na hora em que a varredura passou. */
    record Blip(Vec3 at, double size, long seen) {
    }

    private static final List<Blip> BLIPS = new ArrayList<>();
    private static long sweptAt;
    private static long nextBeep;
    private static double nearest = Double.MAX_VALUE;

    private MotionTracker() {
    }

    public static boolean holding(Player player) {
        return player.getMainHandItem().getItem() instanceof MotionTrackerItem
                || player.getOffhandItem().getItem() instanceof MotionTrackerItem;
    }

    static List<Blip> blips() {
        return BLIPS;
    }

    /** O mais próximo na última varredura; {@link Double#MAX_VALUE} sem ninguém. */
    static double nearest() {
        return nearest;
    }

    /** Quanto a varredura já andou, de 0 a 1. */
    static float sweep(long now, float partialTick) {
        return Math.min(1.0F, (now - sweptAt + partialTick) / MotionSense.SWEEP_TICKS);
    }

    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (event.phase != TickEvent.Phase.END || minecraft.isPaused()) {
            return;
        }
        if (player == null || minecraft.level == null || !holding(player)) {
            BLIPS.clear();
            nearest = Double.MAX_VALUE;
            return;
        }
        long now = minecraft.level.getGameTime();
        BLIPS.removeIf(blip -> now - blip.seen() > MotionSense.FADE_TICKS || now < blip.seen());
        if (now - sweptAt >= MotionSense.SWEEP_TICKS || now < sweptAt) {
            sweptAt = now;
            nearest = Double.MAX_VALUE;
            for (LivingEntity entity : minecraft.level.getEntitiesOfClass(LivingEntity.class,
                    player.getBoundingBox().inflate(MotionSense.RANGE))) {
                double distance = entity.position().subtract(player.position()).horizontalDistance();
                double step = entity.position().subtract(entity.xo, entity.yo, entity.zo).length();
                if (entity == player || entity == player.getVehicle() || entity instanceof ArmorStand
                        || !MotionSense.senses(distance, step)) {
                    continue;
                }
                BLIPS.add(new Blip(entity.position(), entity.getBbWidth(), now));
                nearest = Math.min(nearest, distance);
            }
            play(player, Biotech.TRACKER_SWEEP.get(), 0.25F, 1.0F);
        }
        if (nearest < Double.MAX_VALUE && now >= nextBeep) {
            nextBeep = now + MotionSense.beepInterval(nearest);
            play(player, Biotech.TRACKER_BEEP.get(), 0.7F, (float) MotionSense.beepPitch(nearest));
        } else if (nextBeep - now > 200) {
            nextBeep = now; // o relógio do mundo voltou para trás
        }
    }

    private static void play(LocalPlayer player, SoundEvent sound, float volume, float pitch) {
        player.level().playLocalSound(player.getX(), player.getEyeY(), player.getZ(), sound, SoundSource.PLAYERS, volume,
                pitch, false);
    }
}
