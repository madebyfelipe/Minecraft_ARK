package dev.madebyfelipe.iceagesurvival.client.ambience;

import dev.madebyfelipe.iceagesurvival.core.hunted.Wind;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/** Uma folha miúda levada pelo vento da caçada ({@link Wind}): cai devagar, balança e segue o rumo dele. */
public class DriftParticle extends TextureSheetParticle {
    private static final double FASTEST = 0.16;
    private static final int FADE = 12;

    private final float spin;
    private final float sway;

    DriftParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
        super(level, x, y, z);
        pickSprite(sprites);
        lifetime = 70 + random.nextInt(60);
        quadSize = 0.045F + random.nextFloat() * 0.045F;
        gravity = 0.0F;
        hasPhysics = true;
        alpha = 0.0F;
        roll = random.nextFloat() * Mth.TWO_PI;
        oRoll = roll;
        spin = (random.nextFloat() - 0.5F) * 0.22F;
        sway = random.nextFloat() * Mth.TWO_PI;
        float tone = 0.75F + random.nextFloat() * 0.25F;
        setColor(tone, tone, tone * 0.9F);
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        oRoll = roll;
        if (age++ >= lifetime || onGround) {
            remove();
            return;
        }
        long time = level.getGameTime();
        double radians = Math.toRadians(Wind.heading(time));
        double speed = FASTEST * Wind.strength(time, level.isRaining());
        double wave = Math.sin(age * 0.18 + sway);
        // Devagar até a velocidade do vento, com um balanço de lado.
        xd += (-Math.sin(radians) * speed + Math.cos(radians) * wave * 0.02 - xd) * 0.12;
        zd += (Math.cos(radians) * speed + Math.sin(radians) * wave * 0.02 - zd) * 0.12;
        yd = -0.022 + Math.cos(age * 0.18 + sway) * 0.016;
        move(xd, yd, zd);
        roll += spin * (1.0F + (float) wave * 0.6F);
        alpha = Mth.clamp(Math.min(age, lifetime - age) / (float) FADE, 0.0F, 1.0F);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double xd, double yd, double zd) {
            return new DriftParticle(level, x, y, z, sprites);
        }
    }
}
