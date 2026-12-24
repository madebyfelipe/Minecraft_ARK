package dev.madebyfelipe.iceagesurvival.hunted;

import dev.madebyfelipe.iceagesurvival.biotech.GearEffects;
import dev.madebyfelipe.iceagesurvival.core.command.Movement;
import dev.madebyfelipe.iceagesurvival.core.hunted.Commotion;
import dev.madebyfelipe.iceagesurvival.core.hunted.Dread;
import dev.madebyfelipe.iceagesurvival.core.hunted.Senses;
import dev.madebyfelipe.iceagesurvival.core.terminal.TerminalRules;
import dev.madebyfelipe.iceagesurvival.entity.PrehistoricCreature;
import dev.madebyfelipe.iceagesurvival.registry.ModEffects;
import dev.madebyfelipe.iceagesurvival.registry.ModTags;
import dev.madebyfelipe.iceagesurvival.terminal.FieldTerminals;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Uma pessoa vista por quem a caça: quanto ela se mexe, cheira e aparece, o rastro dela e o ritmo do medo. */
public final class Quarry {
    /** Até onde quem tem a pessoa como alvo conta para o ritmo do medo. */
    private static final double HUNTERS_RANGE = 56.0;
    /** Encostado assim, ninguém espera respiro nenhum. */
    private static final double TOO_CLOSE = 10.0;
    /** Quanto dura a trégua de quem acabou de sair de perto de um terminal. */
    private static final int SHELTER_SECONDS = 12;
    /** Um barulho que se ouve além disto acaba com a trégua do terminal por este tempo, em segundos. */
    private static final double LOUD = 40.0;
    private static final int UPROAR_SECONDS = 45;
    /** Os bichos da pessoa a esta distância andam com ela. */
    private static final double COMPANY = 40.0;
    /** Quem respondeu segue o barulho por tanto tempo, de tantos em tantos segundos; depois, só com os próprios sentidos. */
    private static final int FOLLOWED = 40;
    private static final int FOLLOW_EVERY = 5;
    private static final String TAG_WARNED = "IceAgeSurvivalAnswered";
    private static final int WET_TICKS = 20 * 30;
    private static final int STILL_TICKS = 30;
    private static final Map<UUID, Quarry> ALL = new HashMap<>();

    private final Dread dread = new Dread();
    private final ScentTrail trail = new ScentTrail();
    private final Commotion commotion = new Commotion();
    private int uproar;
    @Nullable
    private PrehistoricCreature answer;
    private int answerSeconds;
    /** Só quem joga de verdade tem ritmo: sem ele (nos testes), tudo é permitido. */
    private boolean live;
    @Nullable
    private Vec3 last;
    private double speed;
    private int still;
    private long wetUntil;
    private boolean meat;
    private boolean covered;
    private double light = 1.0;
    private float lastHealth = -1.0F;
    private List<PrehistoricCreature> hunters = List.of();

    private Quarry() {
    }

    public static Quarry of(Player player) {
        return ALL.computeIfAbsent(player.getUUID(), id -> new Quarry());
    }

    static void forget(Player player) {
        ALL.remove(player.getUUID());
    }

    static void clear() {
        ALL.clear();
    }

    public Dread dread() {
        return dread;
    }

    public ScentTrail trail() {
        return trail;
    }

    public double speed() {
        return speed;
    }

    /** Entrou no mundo ou renasceu: um começo de respiro. */
    void begin(int seconds) {
        live = true;
        last = null;
        lastHealth = -1.0F;
        trail.clear();
        commotion.hush();
        uproar = 0;
        answer = null;
        dread.rest(seconds);
    }

    public Commotion commotion() {
        return commotion;
    }

    /** Quem ouviu a confusão e está vindo, ou nulo. */
    @Nullable
    public PrehistoricCreature answer() {
        return answer != null && answer.isAlive() && !answer.isTame() ? answer : null;
    }

    /** A pessoa fez um barulho que se ouve até tantos blocos. */
    void loud(double reach) {
        commotion.noise(reach);
        if (reach > LOUD) {
            uproar = UPROAR_SECONDS;
            dread.disturb((int) (reach / 4.0));
        }
    }

    /** Para testes: como se a pessoa andasse a esta velocidade, em blocos por segundo. */
    public void walk(double blocksPerSecond) {
        speed = blocksPerSecond;
    }

    /** Liga ou desliga o ritmo: sem ele não há trégua, e todo predador com fome ataca quando percebe a pessoa. */
    public void pace(boolean on) {
        live = on;
    }

    void tick(Player player) {
        long now = player.level().getGameTime();
        Vec3 pos = player.position();
        if (last != null) {
            double step = last.subtract(pos).horizontalDistance() * 20.0;
            speed = speed * 0.7 + step * 0.3;
            still = step < 0.2 ? still + 1 : 0;
        }
        last = pos;
        if (player.isInWater()) {
            wetUntil = now + WET_TICKS;
        }
        if (now % 5 == 0 && !player.isInWater() && player.onGround() && !masked(player)) {
            trail.leave(pos, now, player.level().isRainingAt(player.blockPosition()));
        }
        if (now % 20 == 0) {
            glance(player);
        }
    }

    private void glance(Player player) {
        meat = false;
        for (ItemStack stack : player.getInventory().items) {
            meat |= stack.is(ModTags.CARRION);
        }
        covered = PrehistoricCreature.coverBlocksAt(player.level(), player.blockPosition()) >= 3;
        light = player.level().getMaxLocalRawBrightness(player.blockPosition()) / 15.0;
        if (torch(player.getMainHandItem()) || torch(player.getOffhandItem())) {
            light = 1.0;
        }
    }

    private static boolean torch(ItemStack stack) {
        return stack.is(Items.TORCH) || stack.is(Items.LANTERN) || stack.is(Items.SOUL_LANTERN)
                || stack.is(Items.SOUL_TORCH);
    }

    private static boolean masked(Player player) {
        return player.hasEffect(ModEffects.SCENT_MASK.get());
    }

    public Senses.Odor odor(Player player) {
        return new Senses.Odor(player.hasEffect(ModEffects.BLEEDING.get()) || player.getHealth() < player.getMaxHealth() * 0.4F,
                meat, player.isInWater() || player.level().getGameTime() < wetUntil, masked(player));
    }

    public Senses.Look look(Player player) {
        return new Senses.Look(player.isShiftKeyDown(), still >= STILL_TICKS, covered, light,
                GearEffects.disguised(player));
    }

    /** O medo anda de segundo em segundo; devolve quanto a mata se cala. */
    double second(Player player) {
        hunters = player.level().getEntitiesOfClass(PrehistoricCreature.class,
                player.getBoundingBox().inflate(HUNTERS_RANGE, 24.0, HUNTERS_RANGE),
                creature -> creature.getTarget() == player && !creature.isTame() && creature.isAlive()
                        && !creature.isUnconscious());
        int stalkers = 0;
        for (PrehistoricCreature hunter : hunters) {
            if (hunter.isStalking()) {
                stalkers++;
            }
        }
        double lost = lastHealth < 0.0F ? 0.0 : Math.max(0.0F, lastHealth - player.getHealth()) / player.getMaxHealth();
        lastHealth = player.getHealth();
        dread.second(stalkers, hunters.size() - stalkers, lost, player.getRandom().nextDouble());
        if (uproar > 0) {
            uproar--;
        }
        if (player.level() instanceof ServerLevel level) {
            if (uproar == 0 && FieldTerminals.near(level, player.blockPosition(), TerminalRules.REPEL_RADIUS)) {
                dread.shelter(SHELTER_SECONDS);
            }
            stir(level, player);
        }
        return dread.hush();
    }

    /** O alvoroço anda um segundo, e quem ouviu vem vindo. */
    public void stir(ServerLevel level, Player player) {
        double tonnes = 0.0;
        double heaviest = 0.0;
        int companionLevel = 0;
        for (PrehistoricCreature companion : level.getEntitiesOfClass(PrehistoricCreature.class,
                player.getBoundingBox().inflate(COMPANY), creature -> creature.isTame() && creature.isOwner(player)
                        && creature.isAlive() && !creature.isCorpse() && !creature.isUnconscious()
                        && (creature.movement() == Movement.FOLLOW || player.getVehicle() == creature))) {
            // Com fome, reclama: faz o barulho de um bicho maior.
            double weighs = companion.massTonnes();
            tonnes += companion.isUnderfed() ? weighs * 1.5 : weighs;
            if (weighs > heaviest) {
                heaviest = weighs;
                companionLevel = companion.creatureLevel();
            }
        }
        commotion.second(tonnes, speed > 1.0);
        PrehistoricCreature coming = answer();
        if (coming != null && answerSeconds++ < FOLLOWED && answerSeconds % FOLLOW_EVERY == 0) {
            Answer.follow(coming, player);
        }
        if (!live || !commotion.calls() || player.isCreative()) {
            return;
        }
        PrehistoricCreature came = Answer.come(level, player, Commotion.answerMass(heaviest), companionLevel);
        commotion.answered(came != null);
        if (came != null) {
            answer = came;
            answerSeconds = 0;
            if (!player.getPersistentData().getBoolean(TAG_WARNED)) {
                player.getPersistentData().putBoolean(TAG_WARNED, true);
                player.displayClientMessage(Component.translatable("iceagesurvival.hunted.answered"), true);
            }
        }
    }

    /**
     * Se este predador, sem ter sido provocado, pode começar a caçar a pessoa agora. Fora do respiro sim, mas um bando de
     * cada vez; quem está quase encostado não espera.
     */
    public boolean mayBegin(PrehistoricCreature creature, Player player) {
        if (!live || creature.distanceTo(player) < TOO_CLOSE + creature.getBbWidth() || creature.getLastHurtByMob() == player) {
            return true;
        }
        if (creature == answer) {
            return true; // foi a própria pessoa que chamou
        }
        if (!dread.mayBegin()) {
            return false;
        }
        for (PrehistoricCreature hunter : hunters) {
            if (hunter != creature && hunter.isAlive() && hunter.getTarget() == player && !hunter.sameGroup(creature)) {
                return false;
            }
        }
        return true;
    }

    /** Se quem espreita já pode dar o bote sem ter sido visto. */
    public boolean mayPounce() {
        return !live || dread.mayPounce();
    }
}
