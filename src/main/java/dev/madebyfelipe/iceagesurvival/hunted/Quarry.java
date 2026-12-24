package dev.madebyfelipe.iceagesurvival.hunted;

import dev.madebyfelipe.iceagesurvival.biotech.GearEffects;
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
    private static final int WET_TICKS = 20 * 30;
    private static final int STILL_TICKS = 30;
    private static final Map<UUID, Quarry> ALL = new HashMap<>();

    private final Dread dread = new Dread();
    private final ScentTrail trail = new ScentTrail();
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
        dread.rest(seconds);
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
        if (player.level() instanceof ServerLevel level
                && FieldTerminals.near(level, player.blockPosition(), TerminalRules.REPEL_RADIUS)) {
            dread.shelter(SHELTER_SECONDS);
        }
        return dread.hush();
    }

    /**
     * Se este predador, sem ter sido provocado, pode começar a caçar a pessoa agora. Fora do respiro sim, mas um bando de
     * cada vez; quem está quase encostado não espera.
     */
    public boolean mayBegin(PrehistoricCreature creature, Player player) {
        if (!live || creature.distanceTo(player) < TOO_CLOSE + creature.getBbWidth() || creature.getLastHurtByMob() == player) {
            return true;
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
