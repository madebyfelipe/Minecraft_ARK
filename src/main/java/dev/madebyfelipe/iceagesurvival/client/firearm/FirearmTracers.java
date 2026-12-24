package dev.madebyfelipe.iceagesurvival.client.firearm;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.madebyfelipe.iceagesurvival.biotech.SilencerItem;
import dev.madebyfelipe.iceagesurvival.client.TracerRenderType;
import dev.madebyfelipe.iceagesurvival.client.control.Reticle;
import dev.madebyfelipe.iceagesurvival.core.firearms.Firearm;
import dev.madebyfelipe.iceagesurvival.entity.Blood;
import dev.madebyfelipe.iceagesurvival.firearm.FirearmShots;
import dev.madebyfelipe.iceagesurvival.firearm.Firearms;
import dev.madebyfelipe.iceagesurvival.item.GunKinematics;
import dev.madebyfelipe.iceagesurvival.network.FirearmShotPayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.event.TickEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Os traçantes das armas de fogo (D58): uma linha brilhante (mistura aditiva) da boca do cano ao ponto atingido, que
 * some em poucos ticks, mais a fumaça do cano, o eco e as faíscas no impacto (o clarão é do modelo da arma). Cor e espessura por arma: a bala
 * leve é fina e amarela, o chumbo da escopeta é curto e alaranjado, o antitanque é grosso e branco.
 */
public final class FirearmTracers {
    private static final int MAX_TRACERS = 64;

    /** O campo de visão (vertical, em graus) com que o vanilla desenha a mão, seja qual for o do jogador. */
    private static final double HAND_FOV = 70.0;
    /** Ticks entre dois ecos: na rajada, um só para vários tiros. */
    private static final int ECHO_INTERVAL = 5;

    private static long nextEcho;
    private static final List<Tracer> TRACERS = new ArrayList<>();

    private record Style(float coreWidth, float glowWidth, float red, float green, float blue, int life) {
    }

    private static final class Tracer {
        final Vec3 start;
        final Vec3 end;
        final Style style;
        int age;

        Tracer(Vec3 start, Vec3 end, Style style) {
            this.start = start;
            this.end = end;
            this.style = style;
        }
    }

    private FirearmTracers() {
    }

    private static Style style(Firearm gun) {
        return switch (gun) {
            case HANDGUN -> new Style(0.010F, 0.040F, 1.0F, 0.86F, 0.45F, 3);
            case SHOTGUN -> new Style(0.008F, 0.030F, 1.0F, 0.70F, 0.35F, 2);
            case SUBMACHINE_GUN -> new Style(0.008F, 0.030F, 1.0F, 0.90F, 0.55F, 2);
            case HEAVY_MACHINE_GUN -> new Style(0.014F, 0.055F, 1.0F, 0.75F, 0.30F, 3);
            case SOLID_CANNON -> new Style(0.020F, 0.080F, 0.45F, 1.0F, 0.95F, 3);
            case ANTI_TANK_RIFLE -> new Style(0.030F, 0.120F, 1.0F, 0.97F, 0.88F, 6);
        };
    }

    /** Quanto sangue um tiro tira: na medida do dano da arma. */
    private static int drops(Firearm gun) {
        return (int) Math.max(3, Math.round(gun.dc2Damage(0.0) / 70.0));
    }

    /** Chegou um tiro: guarda os traçantes, solta a fumaça do cano, o estojo e as faíscas no impacto, e a mata ecoa. */
    static void receive(FirearmShotPayload payload, boolean self) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }
        Vec3 start = payload.start();
        if (self && minecraft.player != null && minecraft.options.getCameraType().isFirstPerson()) {
            start = firstPersonMuzzle(minecraft.player, payload);
        }
        Style style = style(payload.gun());
        if (!(level.getEntity(payload.shooterId()) instanceof LivingEntity shooter
                && SilencerItem.on(shooter.getItemInHand(payload.mainHand() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND)))) {
            echo(level, payload);
        }
        Casings.eject(level, payload, self);
        for (FirearmShots.Segment segment : payload.segments()) {
            if (TRACERS.size() >= MAX_TRACERS) {
                TRACERS.remove(0);
            }
            TRACERS.add(new Tracer(start, segment.end(), style));
            Vec3 direction = segment.end().subtract(start).normalize();
            if (segment.impact() == FirearmShotPayload.Impact.BLOCK) {
                Vec3 back = segment.end().subtract(direction.scale(0.05));
                level.addParticle(ParticleTypes.SMOKE, back.x, back.y, back.z, 0.0, 0.02, 0.0);
                level.addParticle(ParticleTypes.CRIT, back.x, back.y, back.z, -direction.x * 0.1, 0.1,
                        -direction.z * 0.1);
            } else if (segment.impact() == FirearmShotPayload.Impact.ENTITY) {
                Blood.spray(level, segment.end(), direction, payload.gun().pellets() > 1 ? 3 : drops(payload.gun()));
            }
        }
        Vec3 look = payload.segments().isEmpty() ? Vec3.ZERO
                : payload.segments().get(0).end().subtract(start).normalize();
        int smoke = payload.gun() == Firearm.ANTI_TANK_RIFLE || payload.gun() == Firearm.SHOTGUN ? 6 : 2;
        for (int i = 0; i < smoke; i++) {
            double speed = 0.02 + 0.015 * i;
            level.addParticle(ParticleTypes.SMOKE, start.x, start.y, start.z, look.x * speed, look.y * speed + 0.01,
                    look.z * speed);
        }
    }

    /**
     * A boca do cano no mundo, no mesmo ponto da tela em que a arma a mostra. A mão é desenhada com um campo de visão fixo e
     * o mundo com o do jogador, que fecha na mira: a conta desfaz a diferença.
     */
    private static Vec3 firstPersonMuzzle(LocalPlayer player, FirearmShotPayload payload) {
        InteractionHand hand = payload.mainHand() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        Vector3f seen = IClientItemExtensions.of(player.getItemInHand(hand)).getCustomRenderer() instanceof FirearmRenderer gun
                ? gun.muzzle() : null;
        if (seen == null || seen.z() >= -0.1F) {
            return payload.start();
        }
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        double widen = Reticle.halfHeight() / Math.tan(Math.toRadians(HAND_FOV / 2.0));
        Vector3f left = new Vector3f(camera.getLeftVector()).mul((float) (-seen.x() * widen));
        Vector3f up = new Vector3f(camera.getUpVector()).mul((float) (seen.y() * widen));
        Vector3f ahead = new Vector3f(camera.getLookVector()).mul(-seen.z());
        return camera.getPosition().add(new Vec3(left.add(up).add(ahead)));
    }

    /** O que volta depois do tiro: o rolar pela mata, ou o estrondo curto entre paredes. */
    private static void echo(ClientLevel level, FirearmShotPayload payload) {
        if (level.getGameTime() < nextEcho && level.getGameTime() > nextEcho - 100) {
            return;
        }
        nextEcho = level.getGameTime() + ECHO_INTERVAL;
        Vec3 at = payload.start();
        boolean open = level.canSeeSky(net.minecraft.core.BlockPos.containing(at)) || level.getBrightness(LightLayer.SKY,
                net.minecraft.core.BlockPos.containing(at)) > 7;
        float loud = (float) (payload.gun().loudness() / 72.0);
        level.playLocalSound(at.x, at.y, at.z, open ? Firearms.TAIL_OPEN.get() : Firearms.TAIL_CLOSED.get(),
                SoundSource.PLAYERS, 0.75F * loud * loud, 1.12F - 0.16F * loud + level.random.nextFloat() * 0.06F, false);
    }

    static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || TRACERS.isEmpty() || Minecraft.getInstance().isPaused()) {
            return;
        }
        TRACERS.removeIf(tracer -> ++tracer.age >= tracer.style.life());
    }

    static void clear() {
        TRACERS.clear();
    }

    static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || TRACERS.isEmpty()) {
            return;
        }
        Camera camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        PoseStack pose = event.getPoseStack();
        Matrix4f matrix = pose.last().pose();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer consumer = buffers.getBuffer(TracerRenderType.TRACER);
        float partialTick = event.getPartialTick();
        for (Tracer tracer : TRACERS) {
            Style style = tracer.style;
            double age = tracer.age + partialTick;
            float alpha = GunKinematics.tracerAlpha(age, style.life());
            if (alpha <= 0.0F) {
                continue;
            }
            Vector3f from = relative(tracer.start, eye);
            Vector3f to = relative(tracer.end, eye);
            beam(consumer, matrix, from, to, style.glowWidth(), style.red(), style.green(), style.blue(), alpha * 0.35F);
            beam(consumer, matrix, from, to, style.coreWidth(), 1.0F, 0.98F, 0.9F, alpha);
        }
        buffers.endBatch(TracerRenderType.TRACER);
    }

    private static Vector3f relative(Vec3 point, Vec3 eye) {
        return new Vector3f((float) (point.x - eye.x), (float) (point.y - eye.y), (float) (point.z - eye.z));
    }

    private static void beam(VertexConsumer consumer, Matrix4f matrix, Vector3f from, Vector3f to, float halfWidth,
                             float red, float green, float blue, float alpha) {
        Vector3f along = new Vector3f(to).sub(from);
        Vector3f sideFrom = facingSide(along, from, halfWidth);
        Vector3f sideTo = facingSide(along, to, halfWidth);
        vertex(consumer, matrix, new Vector3f(from).add(sideFrom), red, green, blue, alpha);
        vertex(consumer, matrix, new Vector3f(from).sub(sideFrom), red, green, blue, alpha);
        vertex(consumer, matrix, new Vector3f(to).sub(sideTo), red, green, blue, alpha);
        vertex(consumer, matrix, new Vector3f(to).add(sideTo), red, green, blue, alpha);
    }

    private static Vector3f facingSide(Vector3f along, Vector3f point, float halfWidth) {
        Vector3f side = new Vector3f(along).cross(point);
        if (side.lengthSquared() < 1.0E-8F) {
            side.set(0.0F, 1.0F, 0.0F).cross(along);
            if (side.lengthSquared() < 1.0E-8F) {
                side.set(1.0F, 0.0F, 0.0F);
            }
        }
        return side.normalize(halfWidth);
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix, Vector3f at, float red, float green,
                               float blue, float alpha) {
        consumer.vertex(matrix, at.x(), at.y(), at.z()).color(red, green, blue, alpha).endVertex();
    }
}
