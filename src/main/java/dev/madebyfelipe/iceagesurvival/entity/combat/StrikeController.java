package dev.madebyfelipe.iceagesurvival.entity.combat;

import dev.madebyfelipe.iceagesurvival.core.combat.AttackTurns;
import dev.madebyfelipe.iceagesurvival.core.combat.StrikeMove;
import dev.madebyfelipe.iceagesurvival.core.combat.StrikeTimeline;
import dev.madebyfelipe.iceagesurvival.core.ecology.HuntSpecials;
import dev.madebyfelipe.iceagesurvival.entity.CreatureAction;
import dev.madebyfelipe.iceagesurvival.entity.PrehistoricCreature;
import dev.madebyfelipe.iceagesurvival.species.CombatProfile;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * O golpe de uma criatura no servidor: preparo, golpe e recuperação ({@link StrikeTimeline}). O dano só sai se o alvo
 * ainda estiver no alcance e no arco quando o golpe chega — dá para sair da frente.
 */
public final class StrikeController {
    private static final UUID MOVE_DAMAGE = UUID.fromString("7b0f6b9e-0f0b-4d3e-9a53-6c2f1f0b8f11");
    /** Quantos ticks antes do golpe a animação de ataque começa, para o dano cair no meio dela. */
    private static final int ANIMATION_LEAD = 7;
    /** Até quantos ticks à frente o bote prevê o caminho do alvo. */
    private static final double LUNGE_LEAD_TICKS = 6.0;
    /** Folga do golpe corpo a corpo quando ele chega, além do alcance da escolha. */
    private static final double REACH_SLACK = 0.45;
    private static final int KNOCKDOWN_TICKS = 24;

    /** A vez de atacar em volta de cada alvo. */
    private static final Map<LivingEntity, AttackTurns> TURNS = new WeakHashMap<>();

    private final PrehistoricCreature creature;
    private final CombatProfile profile;
    private final StrikeTimeline timeline;
    private final Set<LivingEntity> struck = new HashSet<>();
    @Nullable
    private LivingEntity target;
    private boolean animated;

    public StrikeController(PrehistoricCreature creature, CombatProfile profile) {
        this.creature = creature;
        this.profile = profile;
        this.timeline = new StrikeTimeline(profile.moves());
    }

    public CombatProfile profile() {
        return profile;
    }

    public StrikeTimeline.Phase phase() {
        return timeline.phase();
    }

    /** Em golpe ou cambaleando: não anda nem escolhe outro. */
    public boolean busy() {
        return timeline.phase() != StrikeTimeline.Phase.IDLE;
    }

    /** No ar, no meio do bote: quem leva um tiro agora perde o equilíbrio. */
    public boolean pouncing() {
        return timeline.phase() == StrikeTimeline.Phase.ACTIVE && timeline.current().shape() == StrikeMove.Shape.LUNGE;
    }

    /** Escolhe e começa um golpe contra o alvo; falso se nenhum serve agora. */
    public boolean tryStart(LivingEntity foe) {
        if (busy() || !creature.getSensing().hasLineOfSight(foe)) {
            return false;
        }
        StrikeMove move = timeline.choose(gap(creature, foe), creature.getRandom()::nextDouble);
        if (move == null || move.shape() == StrikeMove.Shape.LUNGE && (!creature.onGround() || creature.isInWater())) {
            return false;
        }
        return start(move, foe);
    }

    /** Começa este golpe, sem sorteio (a escolha normal é {@link #tryStart}). */
    public boolean start(StrikeMove move, LivingEntity foe) {
        if (!timeline.start(move)) {
            return false;
        }
        target = foe;
        struck.clear();
        animated = false;
        creature.setStalking(false);
        creature.getNavigation().stop();
        creature.startAction(move.shape() == StrikeMove.Shape.LUNGE ? CreatureAction.CROUCH : CreatureAction.WINDUP,
                move.windup());
        creature.strikeCue(move.id());
        if (move.windup() <= ANIMATION_LEAD) {
            animate();
        }
        return true;
    }

    /** Cambaleia com o golpe recebido; no ar, o bote continua. */
    public void stagger(int ticks) {
        if (ticks > 0 && timeline.stagger(ticks)) {
            passTurn();
            creature.getNavigation().stop();
            creature.startAction(CreatureAction.STAGGER, ticks);
            creature.strikeCue("stagger");
        }
    }

    public void cancel() {
        timeline.cancel();
        passTurn();
        target = null;
    }

    public void tick() {
        if (creature.isUnconscious() || creature.isVehicle() || !creature.isAlive()) {
            if (busy()) {
                cancel();
            }
            timeline.tick();
            return;
        }
        StrikeMove move = timeline.current();
        switch (timeline.phase()) {
            case WINDUP -> {
                creature.getNavigation().stop();
                aim();
                if (!animated && timeline.windupLeft() <= ANIMATION_LEAD) {
                    animate();
                }
            }
            case ACTIVE -> {
                if (timeline.launching()) {
                    launch(move);
                } else if (charge(move)) {
                    drive(move.speed());
                }
                land(move);
            }
            case RECOVERY, STAGGER -> creature.getNavigation().stop();
            case IDLE -> {
            }
        }
        boolean wasActive = timeline.phase() == StrikeTimeline.Phase.ACTIVE;
        timeline.tick();
        if (wasActive && timeline.phase() != StrikeTimeline.Phase.ACTIVE) {
            passTurn();
        }
    }

    private void animate() {
        animated = true;
        creature.strikeAnimation();
    }

    /** No preparo o corpo acompanha o alvo, mas devagar: quem corre para o lado escapa do arco. */
    private void aim() {
        if (target == null || !target.isAlive()) {
            return;
        }
        creature.getLookControl().setLookAt(target, 30.0F, 30.0F);
        float wanted = yawTo(target.position());
        float turn = creature.getBbWidth() > 2.0F ? 5.0F : 11.0F;
        float yaw = Mth.approachDegrees(creature.getYRot(), wanted, turn);
        creature.setYRot(yaw);
        creature.yBodyRot = yaw;
    }

    private void launch(StrikeMove move) {
        if (move.shape() == StrikeMove.Shape.LUNGE) {
            creature.startAction(CreatureAction.LUNGE, move.active());
        }
        if (move.speed() <= 0.0 && move.lift() <= 0.0) {
            return;
        }
        if (charge(move)) {
            drive(move.speed());
            return;
        }
        Vec3 direction = Vec3.directionFromRotation(0.0F, creature.getYRot());
        double speed = move.speed();
        if (target != null && target.isAlive() && move.shape() == StrikeMove.Shape.LUNGE) {
            Vec3 to = target.position().add(target.getDeltaMovement().multiply(LUNGE_LEAD_TICKS, 0, LUNGE_LEAD_TICKS))
                    .subtract(creature.position()).multiply(1, 0, 1);
            if (to.lengthSqr() > 1.0E-4) {
                direction = to.normalize();
                // Perto, salta menos: o bote cai em cima do alvo, não atrás dele.
                speed = Math.min(speed, 0.25 + to.length() * 0.16);
            }
        }
        creature.setDeltaMovement(direction.x * speed, Math.max(creature.getDeltaMovement().y, move.lift()),
                direction.z * speed);
        creature.hasImpulse = true;
        creature.hurtMarked = true;
    }

    /** Investida: o bote rente ao chão, dos pesados demais para saltar. */
    private static boolean charge(StrikeMove move) {
        return move.shape() == StrikeMove.Shape.LUNGE && move.lift() <= 0.0;
    }

    /** Corre em linha reta para onde o corpo já aponta: quem sai da frente escapa. */
    private void drive(double speed) {
        Vec3 direction = Vec3.directionFromRotation(0.0F, creature.getYRot());
        creature.setDeltaMovement(direction.x * speed, creature.getDeltaMovement().y, direction.z * speed);
        creature.hasImpulse = true;
    }

    private void land(StrikeMove move) {
        double reach = move.shape() == StrikeMove.Shape.LUNGE ? 0.35 : move.reach() + REACH_SLACK;
        AABB area = creature.getBoundingBox().inflate(reach, move.shape() == StrikeMove.Shape.SWEEP ? 0.5 : reach, reach);
        for (LivingEntity hit : creature.level().getEntitiesOfClass(LivingEntity.class, area, this::isFoe)) {
            boolean everyone = move.shape() == StrikeMove.Shape.SWEEP;
            if (!everyone && hit != target || struck.contains(hit) || gap(creature, hit) > reach
                    || move.shape() != StrikeMove.Shape.LUNGE && !move.inArc(angleTo(hit))) {
                continue;
            }
            struck.add(hit);
            strike(move, hit);
        }
    }

    /** A quem o golpe acerta: o alvo e, na varredura, quem é dele ou é jogador. Nunca o próprio bando. */
    private boolean isFoe(LivingEntity other) {
        if (other == creature || !other.isAlive()) {
            return false;
        }
        if (other == target) {
            return true;
        }
        return !creature.isAlliedTo(other) && !(other instanceof PrehistoricCreature kin && creature.sameGroup(kin))
                && creature.canAttack(other)
                && (other instanceof Player player ? !player.isCreative() && !player.isSpectator()
                        && !creature.canCommand(player) : other.getLastHurtMob() == creature
                        || other instanceof net.minecraft.world.entity.Mob mob && mob.getTarget() == creature);
    }

    private void strike(StrikeMove move, LivingEntity hit) {
        AttributeInstance attack = creature.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack != null) {
            attack.removeModifier(MOVE_DAMAGE);
            attack.addTransientModifier(new AttributeModifier(MOVE_DAMAGE, "strike_move", move.damage() - 1.0,
                    AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        boolean landed;
        try {
            landed = creature.strikeTarget(hit);
        } finally {
            if (attack != null) {
                attack.removeModifier(MOVE_DAMAGE);
            }
        }
        if (!landed) {
            return;
        }
        double resistance = 1.0 - hit.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        if (move.knockback() > 0.0 && resistance > 0.0) {
            Vec3 push = hit.position().subtract(creature.position()).multiply(1, 0, 1);
            push = push.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0F, creature.getYRot()) : push.normalize();
            hit.push(push.x * move.knockback() * resistance, Math.min(0.45, move.knockback() * 0.35) * resistance,
                    push.z * move.knockback() * resistance);
            hit.hurtMarked = true;
        }
        if (hit.isAlive() && !creature.isTame() && creature.getRandom().nextDouble() < profile.disengage()) {
            creature.backOff(move.recovery() + HuntSpecials.BACK_OFF_TICKS);
        }
        if (move.knockdown() && hit.getBbWidth() <= creature.getBbWidth() * 1.3F) {
            knockDown(hit);
        }
    }

    /** Derrubado: por pouco mais de um segundo quase não anda nem salta. */
    private void knockDown(LivingEntity victim) {
        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, KNOCKDOWN_TICKS, 5, false, false, false), creature);
        victim.addEffect(new MobEffectInstance(MobEffects.JUMP, KNOCKDOWN_TICKS, 128, false, false, false), creature);
        if (creature.level() instanceof ServerLevel level) {
            level.playSound(null, victim.blockPosition(), SoundEvents.PLAYER_BIG_FALL, creature.getSoundSource(), 0.9F, 0.7F);
        }
    }

    // ---- Bando ----

    /** Se é a vez desta criatura investir contra o alvo. */
    public boolean myTurn(LivingEntity foe) {
        AttackTurns turns = TURNS.computeIfAbsent(foe, ignored -> new AttackTurns());
        return turns.request(creature.getUUID(), creature.level().getGameTime(), profile.attackers());
    }

    private void passTurn() {
        AttackTurns turns = target == null ? null : TURNS.get(target);
        if (turns != null) {
            turns.release(creature.getUUID(), creature.level().getGameTime());
        }
    }

    // ---- Geometria ----

    /** Distância horizontal de borda a borda; infinita se um está bem acima do outro. */
    public static double gap(LivingEntity a, LivingEntity b) {
        AABB first = a.getBoundingBox();
        AABB second = b.getBoundingBox();
        if (first.minY > second.maxY + 1.5 || second.minY > first.maxY + 1.0) {
            return Double.POSITIVE_INFINITY;
        }
        double dx = Math.max(0.0, Math.max(first.minX - second.maxX, second.minX - first.maxX));
        double dz = Math.max(0.0, Math.max(first.minZ - second.maxZ, second.minZ - first.maxZ));
        return Math.sqrt(dx * dx + dz * dz);
    }

    private float yawTo(Vec3 point) {
        return (float) (Mth.atan2(point.z - creature.getZ(), point.x - creature.getX()) * Mth.RAD_TO_DEG) - 90.0F;
    }

    private double angleTo(LivingEntity other) {
        // Encostado, o ângulo entre os centros não quer dizer nada: conta como na frente.
        return creature.getBoundingBox().intersects(other.getBoundingBox()) ? 0.0
                : Mth.wrapDegrees(yawTo(other.position()) - creature.getYRot());
    }
}
