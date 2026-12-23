package dev.madebyfelipe.iceagesurvival.entity.combat;

import dev.madebyfelipe.iceagesurvival.core.taming.CaptureHold;
import dev.madebyfelipe.iceagesurvival.entity.CreatureAction;
import dev.madebyfelipe.iceagesurvival.entity.PrehistoricCreature;
import dev.madebyfelipe.iceagesurvival.species.CaptureProfile;
import dev.madebyfelipe.iceagesurvival.species.Species;
import dev.madebyfelipe.iceagesurvival.species.TamingProfile;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;

/** A captura de uma criatura caída, no servidor: as redes, o cabo e os repelões ({@link CaptureHold}). */
public final class CreatureCapture {
    /** Mais longe que isto da criatura, quem a prendeu a perde aos poucos. */
    public static final double CAPTOR_RANGE = 16.0;
    /** Até onde dá para segurar o cabo. */
    public static final double HOLD_RANGE = 5.0;
    /** O clique segurado repete a cada 4 ticks; com folga, continua valendo como segurar. */
    private static final int HOLD_GRACE_TICKS = 7;
    private static final int STRUGGLE_MIN_TICKS = 35;
    private static final int STRUGGLE_SPREAD_TICKS = 40;

    private static final String TAG_NETS = "Nets";
    private static final String TAG_PROGRESS = "Progress";
    private static final String TAG_DAMAGE = "Damage";

    private final PrehistoricCreature creature;
    private CaptureHold hold = new CaptureHold();
    private long heldUntil;
    private int struggleIn = STRUGGLE_MIN_TICKS;

    public CreatureCapture(PrehistoricCreature creature) {
        this.creature = creature;
    }

    public CaptureProfile profile() {
        return creature.species().flatMap(Species::taming).map(TamingProfile::capture).orElse(CaptureProfile.DEFAULT);
    }

    public int nets() {
        return hold.nets();
    }

    public double progress() {
        return hold.progress();
    }

    public double effectiveness() {
        return hold.effectiveness();
    }

    public boolean held() {
        return creature.level().getGameTime() < heldUntil;
    }

    public void recordDamage(double fraction) {
        hold.recordDamage(fraction);
    }

    /** Uma rede caiu sobre a criatura no chão. */
    public boolean addNet() {
        return hold.addNet();
    }

    /** Alguém puxa o cabo agora. */
    public void grip() {
        heldUntil = creature.level().getGameTime() + HOLD_GRACE_TICKS;
    }

    public void reset() {
        hold = new CaptureHold();
        heldUntil = 0;
    }

    public double secondsRequired() {
        return CaptureHold.secondsRequired(profile().seconds(), creature.creatureLevel(),
                creature.getHealth() / creature.getMaxHealth());
    }

    /** @return se a captura se completou neste tick */
    public boolean tick(Player captor) {
        if (!hold.netted()) {
            return false;
        }
        boolean near = captor != null && captor.isAlive() && !captor.isSpectator()
                && captor.distanceTo(creature) <= CAPTOR_RANGE + creature.getBbWidth();
        if (--struggleIn <= 0) {
            struggleIn = STRUGGLE_MIN_TICKS + creature.getRandom().nextInt(STRUGGLE_SPREAD_TICKS);
            struggle();
        }
        return hold.tick(secondsRequired(), near, held());
    }

    private void struggle() {
        hold.struggle(held());
        creature.startAction(CreatureAction.STRUGGLE, 14);
        creature.playSound(SoundEvents.LEASH_KNOT_PLACE, 1.0F, 0.6F);
        creature.strikeCue("struggle");
        if (creature.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.CLOUD, creature.getX(), creature.getY() + 0.2, creature.getZ(), 8,
                    creature.getBbWidth() * 0.5, 0.1, creature.getBbWidth() * 0.5, 0.02);
        }
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt(TAG_NETS, hold.nets());
        tag.putDouble(TAG_PROGRESS, hold.progress());
        tag.putDouble(TAG_DAMAGE, hold.damageFraction());
        return tag;
    }

    public void load(CompoundTag tag) {
        hold = new CaptureHold(tag.getInt(TAG_NETS), tag.getDouble(TAG_PROGRESS), tag.getDouble(TAG_DAMAGE));
    }
}
