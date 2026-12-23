package dev.madebyfelipe.iceagesurvival.gametest;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.core.ecology.Stress;
import dev.madebyfelipe.iceagesurvival.entity.LandCreature;
import dev.madebyfelipe.iceagesurvival.entity.ai.HuntGoal;
import dev.madebyfelipe.iceagesurvival.entity.ai.RivalryGoal;
import dev.madebyfelipe.iceagesurvival.registry.ModEntities;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * Ecologia dinâmica num servidor de verdade: a fome leva às caçadas, a presa e a manada disparam,
 * o estresse sobe e desce, rivais disputam e quem perde vai embora.
 *
 * <p>Cada cena tem lote próprio: os raios de caça e de alerta passam do tamanho da arena, e os
 * bichos de uma cena veriam os da vizinha.
 */
@GameTestHolder(IceAgeSurvival.MODID)
@PrefixGameTestTemplate(false)
public class HuntTests {
    private static final String EMPTY = "empty";
    private static final String ARENA = "arena";
    /** Uma hora sem comer: com fome de verdade (20 ticks por segundo). */
    private static final long STARVING = 20L * 60 * 60;

    /** Raio da limpeza: o maior raio de caça, com folga. */
    private static final double STRAY_RADIUS = 128.0;

    /**
     * Tira do mundo do gametest os bichos e jogadores de teste que sobraram de cenas anteriores
     * (o gametest só limpa a própria estrutura). Sem isto, a caçada de uma cena pode escolher um
     * alvo de outra. Só para cenas com lote próprio: num lote compartilhado apagaria a cena vizinha.
     */
    /**
     * Espera de montagem das cenas de arena que dependem de entidades vivas desde o tick 0. Os testes ficam em fila
     * no eixo X e a arena pode cruzar a borda de um chunk recém-forçado, que demora alguns ticks para aceitar
     * entidades: sem a espera, a busca por vizinhos não acha quem nasceu do outro lado (o bronto "sem manada").
     */
    static final int CHUNK_SETUP_TICKS = 20;

    static void clearStrays(GameTestHelper helper) {
        var center = helper.absoluteVec(new Vec3(12, 0, 12));
        List.copyOf(helper.getLevel().players()).forEach(player -> player.discard());
        for (var stray : helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                new net.minecraft.world.phys.AABB(center, center).inflate(STRAY_RADIUS, 64, STRAY_RADIUS),
                mob -> true)) {
            stray.discard();
        }
        // Carne largada por testes vizinhos (o saque de um boss, por exemplo) atrai os carniceiros daqui.
        for (var item : helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(center, center).inflate(STRAY_RADIUS, 64, STRAY_RADIUS))) {
            item.discard();
        }
    }

    private static LandCreature hungry(GameTestHelper helper, EntityType<LandCreature> type, int x, int z) {
        LandCreature hunter = helper.spawn(type, x, 0, z);
        hunter.setTicksSinceMeal(STARVING);
        return hunter;
    }

    /**
     * Manada que se defende conta inteira: o bando de Alossauros com fome não vai atrás de dois tricerátopos
     * juntos (a manada de brontos, tricerátopos, é grande demais para ele).
     */
    @GameTest(template = ARENA, batch = "hunt_allosaurus_herd", timeoutTicks = 60)
    public static void allosaurusLeavesADefendedHerdAlone(GameTestHelper helper) {
        clearStrays(helper);
        LandCreature hunter = hungry(helper, ModEntities.ALLOSAURUS.get(), 7, 3);
        LandCreature first = helper.spawnWithNoFreeWill(ModEntities.TRICERATOPS.get(), 9, 0, 17);
        helper.spawnWithNoFreeWill(ModEntities.TRICERATOPS.get(), 12, 0, 17);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(!first.isIsolated() && first.fightingGroup() >= 2, "a manada deveria estar junta");
            helper.assertTrue(!HuntGoal.wouldHunt(hunter, first, hunter.behavior().orElseThrow().prey().orElseThrow()),
                    "o Alossauro não deveria encarar a manada de tricerátopos");
            helper.succeed();
        });
    }

    /** A perseguição que deve acontecer: o bando de Alossauros com fome vai atrás do Galimimo, que dispara. */
    @GameTest(template = ARENA, batch = "hunt_allosaurus_galli", timeoutTicks = 300)
    public static void allosaurusPackChasesAGallimimus(GameTestHelper helper) {
        clearStrays(helper);
        List<LandCreature> pack = List.of(hungry(helper, ModEntities.ALLOSAURUS.get(), 4, 3),
                hungry(helper, ModEntities.ALLOSAURUS.get(), 7, 3));
        // Um bando de verdade: sem isto, dois machos sorteados disputariam o território em vez de caçar.
        java.util.UUID group = java.util.UUID.randomUUID();
        pack.forEach(allosaurus -> allosaurus.setGroupId(group));
        LandCreature galli = helper.spawn(ModEntities.GALLIMIMUS.get(), 12, 0, 18);
        Vec3 start = galli.position();
        helper.onEachTick(() -> {
            boolean chasing = pack.stream().anyMatch(allo -> allo.getTarget() == galli);
            if (chasing && galli.isHunted() && galli.position().distanceTo(start) > 3.0) {
                helper.succeed();
            }
        });
        helper.runAtTickTime(290, () -> helper.fail("sem perseguição: alvos "
                + pack.stream().map(a -> String.valueOf(a.getTarget())).toList() + " fome " + pack.get(0).hungerDrive()
                + " caçado " + galli.isHunted() + " andou " + galli.position().distanceTo(start)));
    }

    /**
     * O T-Rex faminto vai atrás do Estegossauro. Espreita primeiro (o Estegossauro solitário não se desgarra
     * de ninguém): até o bote, a presa não se sabe caçada.
     */
    @GameTest(template = ARENA, batch = "hunt_rex", timeoutTicks = 300)
    public static void tyrannosaurusHuntsAnStegosaurus(GameTestHelper helper) {
        clearStrays(helper);
        LandCreature rex = hungry(helper, ModEntities.TYRANNOSAURUS.get(), 4, 3);
        LandCreature stego = helper.spawn(ModEntities.STEGOSAURUS.get(), 14, 0, 18);
        helper.assertTrue(HuntGoal.wouldHunt(rex, stego,
                        rex.behavior().orElseThrow().prey().orElseThrow()),
                "o T-Rex faminto não considerou o Estegossauro isolado uma presa");
        helper.onEachTick(() -> {
            if (rex.getTarget() == stego && rex.isHunting()) {
                helper.assertTrue(!rex.isStalking() || !stego.isHunted(), "a presa se sabe caçada antes do bote");
                helper.succeed();
            }
        });
        helper.runAtTickTime(290, () -> helper.fail("T-Rex não iniciou caçada: alvo=" + rex.getTarget()
                + ", fome=" + rex.hungerDrive() + ", ticks desde refeição=" + rex.ticksSinceMeal()
                + ", caça ativa=" + rex.isHunting() + ", presa avisada=" + stego.isHunted()
                + ", navegação parada=" + rex.getNavigation().isDone()
                + ", goals=" + rex.targetSelector.getAvailableGoals().stream()
                        .map(goal -> goal.getGoal().getClass().getSimpleName() + (goal.isRunning() ? "*" : ""))
                        .toList()));
    }

    /** Barriga cheia: o predador ignora a presa que passa ao lado. */
    @GameTest(template = ARENA, batch = "hunt_sated", timeoutTicks = 120)
    public static void satedPredatorLeavesPreyAlone(GameTestHelper helper) {
        clearStrays(helper);
        LandCreature raptor = helper.spawn(ModEntities.VELOCIRAPTOR.get(), 4, 0, 4);
        raptor.setTicksSinceMeal(0);
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, 8, 0, 4);
        helper.onEachTick(() -> helper.assertTrue(raptor.getTarget() != pig, "saciado e caçando mesmo assim"));
        helper.runAtTickTime(110, helper::succeed);
    }

    /** Ferir um tricerátopo estressa ele e a manada; com o tempo, passa. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void hurtingATriceratopsStressesTheHerdAndItFades(GameTestHelper helper) {
        LandCreature hurt = helper.spawnWithNoFreeWill(ModEntities.TRICERATOPS.get(), 1, 2, 1);
        LandCreature herdmate = helper.spawnWithNoFreeWill(ModEntities.TRICERATOPS.get(), 4, 2, 1);
        hurt.hurt(helper.getLevel().damageSources().generic(), 2.0F);
        hurt.invulnerableTime = 0;
        hurt.hurt(helper.getLevel().damageSources().generic(), 2.0F);
        double peak = hurt.stress();
        helper.assertTrue(peak >= 15.0, "ferido e calmo: " + peak);
        helper.assertTrue(hurt.mood() != Stress.Mood.CALM, "humor não mudou");
        helper.assertTrue(herdmate.stress() > 0.0, "a manada não sentiu");
        helper.runAtTickTime(160, () -> {
            helper.assertTrue(hurt.stress() < peak, "o estresse não baixou: " + hurt.stress());
            helper.succeed();
        });
    }

    /** Machos da mesma espécie disputam território mesmo sem fêmea próxima; o mais fraco cede. */
    @GameTest(template = EMPTY)
    public static void sameSpeciesMalesYieldAndFightsAreNotToTheDeath(GameTestHelper helper) {
        LandCreature rex = helper.spawnWithNoFreeWill(ModEntities.TYRANNOSAURUS.get(), 1, 2, 1);
        LandCreature rival = helper.spawnWithNoFreeWill(ModEntities.TYRANNOSAURUS.get(), 5, 2, 5);
        rex.setFemale(false);
        rival.setFemale(false);
        LandCreature allo = helper.spawnWithNoFreeWill(ModEntities.ALLOSAURUS.get(), 10, 2, 1);
        helper.assertTrue(rex.isRival(rival) && rival.isRival(rex), "machos T-Rex da mesma espécie deveriam rivalizar");
        helper.assertFalse(rex.isRival(allo), "T-Rex e Alossauro não são rivais entre espécies");
        // Os níveis são sorteados: iguala os dois, e aí o ferido é sem dúvida o mais fraco.
        rex.setGenome(rival.genome());
        rex.setHealth(rex.getMaxHealth());
        rival.setHealth(rival.getMaxHealth() * 0.4F);
        helper.assertTrue(rex.dominance() > rival.dominance(), "o T-Rex deveria ser o dominante");
        RivalryGoal goal = new RivalryGoal(rex);
        boolean challenged = false;
        for (int attempt = 0; attempt < 2400 && !challenged; attempt++) {
            challenged = goal.canUse();
        }
        helper.assertTrue(challenged, "não houve disputa territorial entre machos sem fêmea próxima");
        goal.start();
        helper.assertTrue(rival.yieldingFrom() == rex, "o macho mais fraco deveria ter cedido");

        LandCreature other = helper.spawnWithNoFreeWill(ModEntities.TYRANNOSAURUS.get(), 1, 2, 5);
        other.setFemale(false);
        rex.setTarget(other);
        other.hurt(helper.getLevel().damageSources().mobAttack(rex), other.getMaxHealth() * 0.6F);
        helper.assertTrue(other.isAlive() && other.yieldingFrom() == rex, "quem perdeu a briga não desistiu");
        helper.assertTrue(rex.getTarget() != other, "o vencedor seguiu atrás de quem desistiu");
        helper.succeed();
    }
}
