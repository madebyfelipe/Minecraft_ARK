package dev.madebyfelipe.iceagesurvival.entity.ai;

import dev.madebyfelipe.iceagesurvival.biotech.BaitBlock;
import dev.madebyfelipe.iceagesurvival.biotech.Biotech;
import dev.madebyfelipe.iceagesurvival.entity.CreatureAction;
import dev.madebyfelipe.iceagesurvival.core.biotech.Lure;
import dev.madebyfelipe.iceagesurvival.core.ecology.Hunger;
import dev.madebyfelipe.iceagesurvival.core.hunted.Wind;
import dev.madebyfelipe.iceagesurvival.entity.PrehistoricCreature;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.phys.Vec3;

/** O predador com fome que sente a isca ({@link BaitBlock}) segue o cheiro até ela e come. */
public class BaitGoal extends Goal {
    private static final int SCAN_INTERVAL = 50;
    private static final double REACH = 1.8;
    private static final int GIVE_UP_TICKS = 700;

    private final PrehistoricCreature creature;
    private final double speed;
    @Nullable
    private BlockPos bait;
    private int ticks;
    private int chewing;
    private int scanCooldown;

    public BaitGoal(PrehistoricCreature creature, double speed) {
        this.creature = creature;
        this.speed = speed;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        scanCooldown = creature.getRandom().nextInt(SCAN_INTERVAL);
    }

    private boolean able() {
        return !creature.isTame() && !creature.isBaby() && !creature.isUnconscious() && !creature.isVehicle()
                && creature.getTarget() == null && creature.yieldingFrom() == null && !creature.isResting()
                && creature.hungerDrive() != Hunger.Drive.SATED;
    }

    @Override
    public boolean canUse() {
        if (--scanCooldown > 0 || !able()) {
            return false;
        }
        scanCooldown = SCAN_INTERVAL / 2;
        bait = smelled();
        return bait != null;
    }

    @Override
    public boolean canContinueToUse() {
        return bait != null && ticks < GIVE_UP_TICKS && able()
                && creature.level().getBlockState(bait).getBlock() instanceof BaitBlock;
    }

    @Override
    public void start() {
        ticks = 0;
        chewing = 0;
        approach();
    }

    @Override
    public void stop() {
        bait = null;
        creature.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (bait == null) {
            return;
        }
        ticks++;
        Vec3 meat = Vec3.atBottomCenterOf(bait);
        creature.getLookControl().setLookAt(meat.x, meat.y, meat.z);
        if (meat.subtract(creature.position()).horizontalDistance() - creature.getBbWidth() / 2.0 > REACH) {
            chewing = 0;
            if (ticks % 20 == 0 || creature.getNavigation().isDone()) {
                approach();
            }
            return;
        }
        creature.getNavigation().stop();
        if (chewing++ % Lure.BITE_TICKS != 0) {
            return;
        }
        creature.startAction(CreatureAction.EAT, Lure.BITE_TICKS);
        creature.playSound(SoundEvents.GENERIC_EAT, 0.8F, 0.8F + creature.getRandom().nextFloat() * 0.2F);
        if (!BaitBlock.bite(creature.level(), bait, creature)) {
            creature.eatCarrion();
            bait = null;
        }
    }

    private void approach() {
        creature.getNavigation().moveTo(bait.getX() + 0.5, bait.getY(), bait.getZ() + 0.5, speed);
    }

    @Nullable
    private BlockPos smelled() {
        ServerLevel level = (ServerLevel) creature.level();
        long time = level.getGameTime();
        double wind = Wind.strength(time, level.isRaining());
        double heading = Wind.heading(time);
        return level.getPoiManager().findClosest(type -> type.is(Biotech.BAIT_POI.getKey()), pos ->
                Lure.smelt(Math.sqrt(pos.distToCenterSqr(creature.position())), wind, Wind.downwind(heading,
                        creature.getX() - pos.getX() - 0.5, creature.getZ() - pos.getZ() - 0.5)),
                creature.blockPosition(), Lure.FARTHEST, PoiManager.Occupancy.ANY).orElse(null);
    }
}
