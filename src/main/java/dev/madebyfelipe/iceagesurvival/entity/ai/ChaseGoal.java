package dev.madebyfelipe.iceagesurvival.entity.ai;

import dev.madebyfelipe.iceagesurvival.core.combat.Encirclement;
import dev.madebyfelipe.iceagesurvival.core.ecology.HuntSpecials;
import dev.madebyfelipe.iceagesurvival.core.ecology.TailClub;
import dev.madebyfelipe.iceagesurvival.entity.PrehistoricCreature;
import dev.madebyfelipe.iceagesurvival.entity.TailClubStrike;
import dev.madebyfelipe.iceagesurvival.entity.combat.StrikeController;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/**
 * Persegue e morde o alvo. Difere do {@code MeleeAttackGoal} do vanilla em um ponto: sem
 * caminho completo até o alvo — mato fechado, um bicho largo demais para o vão entre as
 * árvores — a criatura não desiste nem fica parada; vai em linha reta e, se atravessa a
 * vegetação ({@link PrehistoricCreature#plows()}), abre caminho quebrando.
 *
 * <p>Com o bloco {@code combat} na espécie, o golpe é do {@link StrikeController}: preparo, golpe e recuperação. Contra
 * um jogador ou uma criatura dele, o bando se reveza: uns investem e os outros cercam.
 */
public class ChaseGoal extends Goal {
    private static final int REPATH_TICKS = 10;
    private static final int ATTACK_INTERVAL = 20;
    /** Fim do caminho mais longe que isto do alvo = caminho incompleto. */
    private static final double PATH_END_TOLERANCE_SQR = 4.0;
    /** A clava: para de chegar perto a esta folga dentro do alcance da cauda, e gira. */
    private static final double TAIL_MARGIN = 0.75;
    /** Até onde um membro conta como parte do cerco. */
    private static final double PACK_RADIUS = 28.0;
    private static final int BACK_OFF_DISTANCE = 10;
    /** Cercando, anda mais devagar que na investida. */
    private static final double CIRCLE_SPEED = 0.8;

    private final PrehistoricCreature creature;
    private final double speedModifier;
    private int ticksUntilRepath;
    private int ticksUntilAttack;
    private boolean direct;

    public ChaseGoal(PrehistoricCreature creature, double speedModifier) {
        this.creature = creature;
        this.speedModifier = speedModifier;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return validTarget() != null && !creature.isStalking() && !creature.isVehicle();
    }

    @Override
    public boolean canContinueToUse() {
        LivingEntity target = validTarget();
        if (target == null || creature.isStalking() || creature.isVehicle()) {
            return false;
        }
        if (creature.isHunting()) {
            // Caçada: segue a presa para fora do território, mas o fôlego e o alcance acabam.
            return creature.huntTicks() < creature.ecology().chaseSeconds() * 20L
                    && !HuntGoal.escaped(creature, target);
        }
        if (target instanceof PrehistoricCreature rival && rival.yieldingFrom() == creature) {
            // O macho da mesma espécie desistiu e foi embora: a disputa acabou.
            return false;
        }
        if (target == creature.territorialFoe()) {
            // Intruso expulso: saiu do território (duas vezes o raio de defesa), a briga acabou.
            return creature.distanceTo(target) < creature.defendRadius() * 2.0;
        }
        return creature.isTame() || creature.isWithinRestriction(target.blockPosition())
                || creature.isRival(target) && creature.distanceTo(target) < creature.ecology().rivalRadius()
                || creature.distanceToSqr(target) < 16 * 16;
    }

    private LivingEntity validTarget() {
        LivingEntity target = creature.getTarget();
        return target != null && target.isAlive() && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(target) ? target : null;
    }

    @Override
    public void start() {
        creature.setAggressive(true);
        ticksUntilRepath = 0;
        ticksUntilAttack = 0;
        direct = false;
    }

    @Override
    public void stop() {
        LivingEntity target = creature.getTarget();
        if (creature.isHunting()) {
            // A presa abriu distância ou o fôlego acabou: escapou.
            if (target != null && target.isAlive()) {
                creature.setTarget(null);
                creature.huntFailed();
            } else {
                creature.endHunt();
            }
        } else if (target != null && (!EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(target)
                || target instanceof PrehistoricCreature rival && rival.yieldingFrom() == creature)) {
            creature.setTarget(null);
        }
        creature.setAggressive(false);
        creature.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity target = creature.getTarget();
        if (target == null) {
            return;
        }
        StrikeController strikes = creature.strikes();
        if (strikes != null && strikes.busy()) {
            ticksUntilRepath = 0; // no golpe quem manda no corpo é ele
            return;
        }
        if (creature.backingOff()) {
            backOff(target);
            return;
        }
        if (strikes != null && waitsTurn(strikes, target)) {
            return;
        }
        boolean tailClub = TailClubStrike.has(creature);
        if (tailClub && TailClubStrike.edgeDistance(creature, target) <= TailClub.reach(creature.getBbWidth()) - TAIL_MARGIN) {
            // A clava: perto, não morde de frente — vira a cauda, e o reflexo golpeia (TailClubStrike).
            TailClubStrike.turnTail(creature, target);
            ticksUntilRepath = 0;
            return;
        }
        creature.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (--ticksUntilRepath <= 0) {
            ticksUntilRepath = REPATH_TICKS + creature.getRandom().nextInt(5);
            Path path = creature.getNavigation().createPath(target, 0);
            direct = !reaches(path, target);
            if (direct) {
                creature.getNavigation().stop();
            } else {
                creature.getNavigation().moveTo(path, speedModifier);
            }
        }
        if (direct) {
            creature.getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), speedModifier);
        }

        if (strikes != null && !tailClub) {
            strikes.tryStart(target);
            return;
        }
        ticksUntilAttack = Math.max(ticksUntilAttack - 1, 0);
        if (!tailClub && ticksUntilAttack <= 0 && creature.isWithinMeleeAttackRange(target)) {
            ticksUntilAttack = adjustedTickDelay(ATTACK_INTERVAL);
            creature.swing(InteractionHand.MAIN_HAND);
            creature.doHurtTarget(target);
        }
    }

    /** Mordeu e abre distância, de olho no alvo: espera o corte fazer efeito em vez de trocar golpes. */
    private void backOff(LivingEntity target) {
        creature.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (--ticksUntilRepath <= 0) {
            ticksUntilRepath = HuntSpecials.BACK_OFF_TICKS;
            Vec3 away = DefaultRandomPos.getPosAway(creature, BACK_OFF_DISTANCE, 5, target.position());
            if (away != null) {
                creature.getNavigation().moveTo(away.x, away.y, away.z, speedModifier);
            }
        }
    }

    /** Sem a vez de investir, cerca o alvo no anel do bando, de olho nele. Devolve se está esperando. */
    private boolean waitsTurn(StrikeController strikes, LivingEntity target) {
        if (creature.isTame() || !(target instanceof Player
                || target instanceof PrehistoricCreature pet && pet.isTame())) {
            return false;
        }
        List<PrehistoricCreature> pack = creature.groupMembers(PACK_RADIUS).stream()
                .filter(member -> member.getTarget() == target && !member.isUnconscious()).toList();
        if (pack.size() + 1 <= strikes.profile().attackers() || strikes.myTurn(target)) {
            return false;
        }
        int index = (int) pack.stream().filter(member -> member.getId() < creature.getId()).count();
        double radius = strikes.profile().ring() + target.getBbWidth() * 0.5;
        double[] offset = Encirclement.offset(index, target.getYRot(), radius);
        double x = target.getX() + offset[0];
        double z = target.getZ() + offset[1];
        creature.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (--ticksUntilRepath <= 0) {
            ticksUntilRepath = REPATH_TICKS;
            if (creature.distanceToSqr(x, creature.getY(), z) > 2.25) {
                creature.getNavigation().moveTo(x, target.getY(), z, speedModifier * CIRCLE_SPEED);
            } else {
                creature.getNavigation().stop();
            }
        }
        return true;
    }

    /** Se o caminho chega ao alvo; um caminho parcial deixaria a criatura parada na frente do mato. */
    private boolean reaches(Path path, LivingEntity target) {
        if (path == null) {
            return false;
        }
        Node end = path.getEndNode();
        return end != null && target.distanceToSqr(end.x + 0.5, end.y, end.z + 0.5) <= PATH_END_TOLERANCE_SQR;
    }
}
