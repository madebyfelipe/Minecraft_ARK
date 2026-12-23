package dev.madebyfelipe.iceagesurvival.entity.ai;

import dev.madebyfelipe.iceagesurvival.core.motion.Turning;
import dev.madebyfelipe.iceagesurvival.entity.PrehistoricCreature;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.control.MoveControl;

/** Anda no limite do corpo: o pesado gira devagar e freia na curva ({@link Turning}). */
public class BodyMoveControl extends MoveControl {
    private final PrehistoricCreature creature;

    public BodyMoveControl(PrehistoricCreature creature) {
        super(creature);
        this.creature = creature;
    }

    @Override
    protected float rotlerp(float from, float to, float max) {
        return super.rotlerp(from, to, Math.min(max, Turning.degreesPerTick(creature.getBbWidth())));
    }

    @Override
    public void tick() {
        boolean walking = operation == Operation.MOVE_TO;
        super.tick();
        if (walking && creature.zza > 0.0F) {
            float heading = (float) (Mth.atan2(wantedZ - creature.getZ(), wantedX - creature.getX())
                    * Mth.RAD_TO_DEG) - 90.0F;
            creature.setSpeed(creature.getSpeed()
                    * Mth.sqrt(Turning.speedFactor(Mth.wrapDegrees(heading - creature.getYRot()))));
        }
    }
}
