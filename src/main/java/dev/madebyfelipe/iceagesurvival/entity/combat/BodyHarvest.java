package dev.madebyfelipe.iceagesurvival.entity.combat;

import dev.madebyfelipe.iceagesurvival.biotech.Biotech;
import dev.madebyfelipe.iceagesurvival.biotech.Studies;
import dev.madebyfelipe.iceagesurvival.core.biotech.FieldDressing;
import dev.madebyfelipe.iceagesurvival.entity.Blood;
import dev.madebyfelipe.iceagesurvival.entity.PrehistoricCreature;
import dev.madebyfelipe.iceagesurvival.firearm.HandGun;
import dev.madebyfelipe.iceagesurvival.item.AnalyzerItem;
import dev.madebyfelipe.iceagesurvival.item.CaptureNetItem;
import dev.madebyfelipe.iceagesurvival.registry.ModItems;
import dev.madebyfelipe.iceagesurvival.registry.ModTags;
import dev.madebyfelipe.iceagesurvival.species.HarvestProfile;
import dev.madebyfelipe.iceagesurvival.species.Species;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * Colher num animal ({@link FieldDressing}), segurando o botão de usar em cima dele. No corpo, a amostra e depois o corte
 * com lâmina; no desmaiado sem rede e no que dorme (agachado), só a amostra, uma vez por animal, e ele continua vivo.
 */
public final class BodyHarvest {
    /** O que dá para fazer agora. */
    public enum Stage { NONE, SAMPLE, CUT, NEEDS_BLADE, HANDS_FULL, ON_FOOT }

    /** O clique segurado repete a cada 4 ticks; com folga, continua valendo como segurar. */
    private static final int HOLD_GRACE_TICKS = 7;
    private static final int SOUND_TICKS = 9;
    /** Vira e mexe a mão escapa: longe demais, para. */
    private static final double REACH = 6.0;

    private final PrehistoricCreature creature;
    private boolean sampled;
    private Stage stage = Stage.NONE;
    private int progress;
    private long heldUntil = Long.MIN_VALUE;
    @Nullable
    private UUID who;
    private InteractionHand hand = InteractionHand.MAIN_HAND;

    public BodyHarvest(PrehistoricCreature creature) {
        this.creature = creature;
    }

    public boolean sampled() {
        return sampled;
    }

    public void setSampled(boolean sampled) {
        this.sampled = sampled;
        creature.syncHarvest(sampled, 0.0F);
    }

    /** O que esta pessoa pode fazer neste animal com o que tem na mão; vale no cliente e no servidor. */
    public static Stage stage(PrehistoricCreature creature, Player player, ItemStack held) {
        if (creature.isTame() || held.getItem() instanceof AnalyzerItem) {
            return Stage.NONE;
        }
        if (player.isPassenger()) {
            // Amostra se colhe a pé: em cima do bicho, ninguém alcança.
            return creature.isCarcass() ? Stage.ON_FOOT : Stage.NONE;
        }
        if (creature.isCarcass()) {
            if (held.getItem() instanceof HandGun) {
                return Stage.HANDS_FULL; // com a arma na mão, o botão mira
            }
            return !creature.isSampled() ? Stage.SAMPLE : held.is(ModTags.BLADES) ? Stage.CUT : Stage.NEEDS_BLADE;
        }
        if (creature.isSampled() || creature.isCorpse() || !creature.leavesBody()) {
            return Stage.NONE;
        }
        if (creature.isUnconscious()) {
            boolean other = creature.nets() > 0 || held.getItem() instanceof HandGun
                    || held.getItem() instanceof ProjectileWeaponItem || held.getItem() instanceof CaptureNetItem
                    || held.is(ModItems.NARCOTIC.get()) || held.is(ModItems.STIMULANT.get());
            return other ? Stage.NONE : Stage.SAMPLE;
        }
        return creature.isResting() && player.isShiftKeyDown() ? Stage.SAMPLE : Stage.NONE;
    }

    /** O clique de usar no animal; nulo se não é com a colheita. */
    @Nullable
    public InteractionResult interact(Player player, InteractionHand hand) {
        Stage next = stage(creature, player, player.getItemInHand(hand));
        if (next == Stage.NONE || next == Stage.HANDS_FULL || next == Stage.ON_FOOT) {
            return null;
        }
        if (next == Stage.NEEDS_BLADE) {
            // A outra mão pode ter a lâmina.
            if (hand == InteractionHand.MAIN_HAND && player.getOffhandItem().is(ModTags.BLADES)) {
                return InteractionResult.PASS;
            }
            if (!player.level().isClientSide && !held()) {
                player.displayClientMessage(Component.translatable("iceagesurvival.harvest.needs_blade"), true);
            }
            return InteractionResult.CONSUME;
        }
        if (!player.level().isClientSide) {
            hold(player, hand, next);
        }
        return next == Stage.CUT ? InteractionResult.sidedSuccess(player.level().isClientSide) : InteractionResult.CONSUME;
    }

    private boolean held() {
        return creature.level().getGameTime() < heldUntil;
    }

    private void hold(Player player, InteractionHand hand, Stage next) {
        if (held() && !player.getUUID().equals(who)) {
            return; // um de cada vez
        }
        if (next != stage || !player.getUUID().equals(who)) {
            progress = 0;
        }
        stage = next;
        who = player.getUUID();
        this.hand = hand;
        heldUntil = creature.level().getGameTime() + HOLD_GRACE_TICKS;
    }

    private double mass() {
        return creature.species().flatMap(Species::mass).orElse(0.1);
    }

    /** Quantos ticks a etapa pede a quem está nela. */
    private int needed(Player player) {
        if (stage == Stage.CUT) {
            return FieldDressing.cutTicks(mass(), player.getItemInHand(hand).is(Biotech.CLAW_KNIFE.get()));
        }
        return (int) Math.round(FieldDressing.sampleTicks(mass()) * (creature.isCorpse() || creature.isUnconscious()
                ? 1.0 : FieldDressing.ASLEEP));
    }

    /** Roda no servidor, a cada tick. */
    public void tick() {
        if (stage == Stage.NONE) {
            return;
        }
        if (!held()) {
            if (creature.level().getGameTime() - heldUntil > FieldDressing.FORGET_TICKS) {
                stop();
            }
            return;
        }
        Player player = creature.level().getPlayerByUUID(who);
        if (!(player instanceof ServerPlayer hunter) || !player.isAlive()
                || player.distanceTo(creature) > REACH + creature.getBbWidth()
                || stage(creature, player, player.getItemInHand(hand)) != stage) {
            stop();
            return;
        }
        progress++;
        int needed = needed(player);
        if (progress % SOUND_TICKS == 1) {
            if (creature.isCorpse()) {
                Blood.spill(hunter.serverLevel(), creature.position().add(0.0, creature.getBbHeight() * 0.35, 0.0),
                        stage == Stage.CUT ? 10 : 3, creature.getBbWidth() * 0.25);
            }
            creature.playSound(stage == Stage.CUT ? SoundEvents.SHEEP_SHEAR : SoundEvents.BOTTLE_FILL, 0.6F,
                    stage == Stage.CUT ? 0.6F : 1.5F);
        }
        creature.syncHarvest(sampled, (stage == Stage.CUT ? 1.0F : 0.0F) + Math.min(1.0F, progress / (float) needed));
        if (progress < needed) {
            return;
        }
        Stage done = stage;
        stop();
        if (done == Stage.CUT) {
            creature.butcher(hunter, hand);
        } else {
            sample(hunter);
        }
    }

    private void stop() {
        stage = Stage.NONE;
        progress = 0;
        who = null;
        creature.syncHarvest(sampled, 0.0F);
    }

    private void sample(ServerPlayer player) {
        setSampled(true);
        reward(creature, player, FieldDressing.STUDY);
        creature.playSound(SoundEvents.BOTTLE_FILL_DRAGONBREATH, 0.8F, 1.3F);
        if (!creature.isCorpse() && !creature.isUnconscious()) {
            // A agulha acorda; o que ele faz depois é da índole dele.
            creature.hurt(creature.damageSources().playerAttack(player), 1.0F);
        }
    }

    /** As amostras e o estudo de um animal, tantas vezes quanto vale o jeito de consegui-los. */
    public static void reward(PrehistoricCreature creature, ServerPlayer player, int times) {
        int value = creature.species().flatMap(Species::harvest).orElse(HarvestProfile.DEFAULT).samples();
        int samples = FieldDressing.samples(value, creature.isBaby(), times);
        ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(Biotech.BIOLOGICAL_SAMPLE.get(), samples));
        Studies.add(player, BuiltInRegistries.ENTITY_TYPE.getKey(creature.getType()), times, samples);
    }
}
