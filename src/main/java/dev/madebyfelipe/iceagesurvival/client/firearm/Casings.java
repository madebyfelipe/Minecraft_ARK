package dev.madebyfelipe.iceagesurvival.client.firearm;

import dev.madebyfelipe.iceagesurvival.core.firearms.Firearm;
import dev.madebyfelipe.iceagesurvival.firearm.Firearms;
import dev.madebyfelipe.iceagesurvival.network.FirearmShotPayload;
import dev.madebyfelipe.iceagesurvival.registry.ModParticles;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.event.TickEvent;

/** Os estojos vazios: saltam pela janela do ferrolho, quicam e tilintam no chão. O canhão sólido não tem nenhum. */
final class Casings {
    /** Quanto o estojo fica no chão, em ticks. */
    private static final int LIFE = 160;
    private static final int FADE = 20;
    /** Na escopeta e no antitanque ele só sai quando a bomba ou o ferrolho volta. */
    private static final int PUMP_DELAY = 5;
    private static final int BOLT_DELAY = 9;

    private static final List<Pending> PENDING = new ArrayList<>();

    private record Pending(long tick, int shooter, SimpleParticleType type) {
    }

    private Casings() {
    }

    static void eject(ClientLevel level, FirearmShotPayload payload, boolean self) {
        switch (payload.gun()) {
            case SOLID_CANNON -> {
            }
            case SHOTGUN -> later(level, payload, PUMP_DELAY, ModParticles.HULL.get());
            case ANTI_TANK_RIFLE -> later(level, payload, BOLT_DELAY, ModParticles.LONG_CASING.get());
            default -> later(level, payload, 0, ModParticles.CASING.get());
        }
    }

    private static void later(ClientLevel level, FirearmShotPayload payload, int delay, SimpleParticleType type) {
        PENDING.add(new Pending(level.getGameTime() + delay, payload.shooterId(), type));
    }

    static void onClientTick(TickEvent.ClientTickEvent event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (event.phase != TickEvent.Phase.END || level == null || PENDING.isEmpty()) {
            return;
        }
        long now = level.getGameTime();
        PENDING.removeIf(pending -> {
            if (pending.tick() > now) {
                return false;
            }
            Entity shooter = level.getEntity(pending.shooter());
            if (shooter != null) {
                spawn(level, shooter, pending.type());
            }
            return true;
        });
    }

    /** Perto da janela da arma, para a direita, um pouco para cima e para trás. */
    private static void spawn(ClientLevel level, Entity shooter, SimpleParticleType type) {
        Vec3 look = shooter.getViewVector(1.0F);
        Vec3 right = look.cross(new Vec3(0.0, 1.0, 0.0));
        right = right.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : right.normalize();
        Vec3 at = shooter.getEyePosition().add(look.scale(0.55)).add(right.scale(0.24)).add(0.0, -0.20, 0.0);
        double side = 0.10 + level.random.nextDouble() * 0.05;
        Vec3 speed = right.scale(side).add(look.scale(-0.02 + level.random.nextGaussian() * 0.012))
                .add(0.0, 0.10 + level.random.nextDouble() * 0.05, 0.0).add(shooter.getDeltaMovement().multiply(1.0, 0.0, 1.0));
        level.addParticle(type, at.x, at.y, at.z, speed.x, speed.y, speed.z);
    }

    static void clear() {
        PENDING.clear();
    }

    static void registerProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.CASING.get(), sprites -> new Provider(sprites, 0.034F, Firearms.CASING.get(), 1.0F));
        event.registerSpriteSet(ModParticles.LONG_CASING.get(),
                sprites -> new Provider(sprites, 0.075F, Firearms.CASING.get(), 0.62F));
        event.registerSpriteSet(ModParticles.HULL.get(), sprites -> new Provider(sprites, 0.050F, Firearms.HULL.get(), 1.0F));
    }

    private record Provider(SpriteSet sprites, float size, SoundEvent sound, float pitch)
            implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd,
                                       double yd, double zd) {
            return new Casing(level, new Vec3(x, y, z), new Vec3(xd, yd, zd), this);
        }
    }

    private static final class Casing extends TextureSheetParticle {
        private final SpriteSet sprites;
        private final SoundEvent sound;
        private final float pitch;
        private final float spin;
        private int bounces;

        private Casing(ClientLevel level, Vec3 at, Vec3 speed, Provider kind) {
            super(level, at.x, at.y, at.z);
            sprites = kind.sprites();
            sound = kind.sound();
            pitch = kind.pitch();
            xd = speed.x;
            yd = speed.y;
            zd = speed.z;
            quadSize = kind.size();
            setSize(0.05F, 0.05F);
            lifetime = LIFE + random.nextInt(60);
            gravity = 0.9F;
            friction = 0.98F;
            roll = random.nextFloat() * Mth.TWO_PI;
            oRoll = roll;
            spin = (random.nextBoolean() ? 1.0F : -1.0F) * (0.5F + random.nextFloat() * 0.5F);
            setSprite(sprites.get(random));
        }

        @Override
        public void tick() {
            double falling = yd;
            super.tick();
            oRoll = roll;
            if (onGround && falling < -0.06 && bounces < 3) {
                level.playLocalSound(x, y, z, sound, SoundSource.PLAYERS, 0.35F / (1 + bounces),
                        pitch * (0.92F + random.nextFloat() * 0.16F), false);
                bounces++;
                yd = -falling * 0.42;
                onGround = false;
                xd *= 0.6;
                zd *= 0.6;
            } else if (!onGround) {
                roll += spin / (1 + bounces);
            }
            alpha = Mth.clamp((lifetime - age) / (float) FADE, 0.0F, 1.0F);
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }
}
