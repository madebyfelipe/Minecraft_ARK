package dev.madebyfelipe.iceagesurvival.gametest;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.entity.LandCreature;
import dev.madebyfelipe.iceagesurvival.registry.ModEntities;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * Ecologia: como a fauna reage a jogadores, predadores e aos próprios filhotes. O Estegossauro é o
 * caso completo (rinoceronte: solitário, cauteloso, investe quando surpreendido ou com filhote).
 */
@GameTestHolder(IceAgeSurvival.MODID)
@PrefixGameTestTemplate(false)
public class WildlifeTests {
    private static final String EMPTY = "empty";
    private static final String ARENA = "arena";
    /** Um lote por cena: animais de testes vizinhos se enxergariam (os raios de alerta passam de 28 blocos). */
    private static final String BATCH = "wildlife";

    /** Chegar colado num Estegossauro sem ele ter visto: investida, com o golpe que joga para o alto. */
    @GameTest(template = ARENA, batch = BATCH + "_1", timeoutTicks = 200)
    public static void surprisedStegosaurusCharges(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature stego = helper.spawn(ModEntities.STEGOSAURUS.get(), 4, 0, 4);
        ServerPlayer player = PredatorTests.survivalPlayer(helper);
        player.moveTo(helper.absoluteVec(new Vec3(4.5, 0, 8.0)));
        float start = player.getHealth();
        helper.onEachTick(() -> {
            if (player.getHealth() < start) {
                helper.succeed();
            }
        });
    }

    /**
     * O jogador foge de um Tricerátopo em direção ao tricerátopo: o tricerátopo encara a ameaça maior (o Tricerátopo atrás
     * dele), não quem corre (pedido do Felipe, 2026-10-03). O Tricerátopo fica sem vontade própria, marcado como
     * agressivo atrás do jogador, para a cena não depender da investida dele.
     */
    @GameTest(template = ARENA, batch = BATCH + "_flee_to_mammoth", timeoutTicks = 200)
    public static void theTriceratopsFacesWhatChasesThePlayer(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature trike = helper.spawn(ModEntities.TRICERATOPS.get(), 4, 0, 10);
        ServerPlayer player = PredatorTests.survivalPlayer(helper);
        player.moveTo(helper.absoluteVec(new Vec3(10.5, 0, 10.5)));
        LandCreature allosaurus = helper.spawnWithNoFreeWill(ModEntities.ALLOSAURUS.get(), 20, 0, 10);
        // Adultos: o sorteio de família pode pôr filhote, e filhote não é ameaça para ninguém.
        trike.setAge(0);
        allosaurus.setAge(0);
        allosaurus.setTarget(player);
        allosaurus.setAggressive(true);
        helper.succeedWhen(() -> helper.assertTrue(trike.confronting() == allosaurus,
                "o tricerátopo encara " + trike.confronting() + ", não o Alossauro atrás do jogador"));
    }

    /** Agachado e a uma distância educada, o jogador passa: o faro conta mais que a vista. */
    @GameTest(template = ARENA, batch = BATCH + "_2", timeoutTicks = 120)
    public static void sneakingPastAtADistanceDoesNotProvoke(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature stego = helper.spawn(ModEntities.STEGOSAURUS.get(), 2, 0, 1);
        ServerPlayer player = PredatorTests.survivalPlayer(helper);
        player.setShiftKeyDown(true);
        // Alerta de 28 blocos; agachado, metade: a 21 blocos passa sem ser notado.
        player.moveTo(helper.absoluteVec(new Vec3(2.5, 0, 22.5)));
        float start = player.getHealth();
        helper.runAtTickTime(100, () -> {
            helper.assertTrue(player.getHealth() == start, "o jogador agachado foi atacado");
            helper.assertFalse(stego.isAggressive(), "o Estegossauro investiu contra quem passou agachado longe");
            helper.succeed();
        });
    }

    /** Ferir o filhote põe a mãe atrás de quem feriu. */
    @GameTest(template = EMPTY)
    public static void hurtingACalfBringsTheMother(GameTestHelper helper) {
        LandCreature mother = helper.spawnWithNoFreeWill(ModEntities.STEGOSAURUS.get(), 2, 2, 2);
        LandCreature calf = helper.spawnWithNoFreeWill(ModEntities.STEGOSAURUS.get(), 6, 2, 2);
        calf.setAge(-24000);
        ServerPlayer player = PredatorTests.survivalPlayer(helper);
        player.moveTo(helper.absoluteVec(new Vec3(8.5, 2, 2.5)));
        calf.hurt(helper.getLevel().damageSources().playerAttack(player), 1.0F);
        helper.assertTrue(mother.getTarget() == player, "a mãe deveria ir atrás de quem feriu o filhote");
        helper.assertTrue(mother.hasCalfNearby(14), "a mãe deveria perceber o filhote por perto");
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = BATCH + "_4", timeoutTicks = 160)
    public static void compyRunsFromAWolf(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        var raptor = helper.spawnWithNoFreeWill(ModEntities.VELOCIRAPTOR.get(), 8, 0, 8);
        LandCreature compy = helper.spawn(ModEntities.COMPSOGNATHUS.get(), 8, 0, 12);
        double start = compy.distanceTo(raptor);
        helper.runAtTickTime(140, () -> {
            helper.assertTrue(compy.distanceTo(raptor) > start + 3.0,
                    "o Compsognathus deveria ter fugido do raptor: " + start + " → " + compy.distanceTo(raptor));
            helper.succeed();
        });
    }

    /** Um Brontossauro em investida vira uma ameaça visível; o Velociraptor foge pelo porte. */
    @GameTest(template = ARENA, batch = BATCH + "_5", timeoutTicks = 160)
    public static void velociraptorFleesFromThreateningBrontosaurus(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature bronto = helper.spawnWithNoFreeWill(ModEntities.BRONTOSAURUS.get(), 8, 0, 4);
        bronto.setAggressive(true);
        LandCreature raptor = helper.spawn(ModEntities.VELOCIRAPTOR.get(), 8, 0, 10);
        Vec3 start = raptor.position();
        helper.runAtTickTime(120, () -> {
            helper.assertTrue(raptor.position().distanceTo(start) > 3.0,
                    "o Velociraptor não fugiu do Brontossauro agressivo: " + start + " → " + raptor.position());
            helper.succeed();
        });
    }

    private static void largeHerbivoreDrivesOffSatedVelociraptor(GameTestHelper helper,
                                                                  EntityType<LandCreature> herbivoreType) {
        HuntTests.clearStrays(helper);
        LandCreature herbivore = helper.spawn(herbivoreType, 8, 0, 4);
        LandCreature raptor = helper.spawn(ModEntities.VELOCIRAPTOR.get(), 8, 0, 12);
        raptor.setTicksSinceMeal(0);
        double start = raptor.distanceTo(herbivore);
        helper.onEachTick(() -> {
            // Encarar já basta para quem é bem maior: a investida nem sempre chega a vir.
            if ((herbivore.isAggressive() || raptor.isIntimidatedBy(herbivore))
                    && raptor.distanceTo(herbivore) > start + 3.0) {
                helper.succeed();
            }
        });
        helper.runAtTickTime(140, () -> helper.fail(herbivoreType.getDescriptionId()
                + " não afastou o Velociraptor saciado; distância " + start + " → "
                + raptor.distanceTo(herbivore) + ", agressivo=" + herbivore.isAggressive()));
    }

    /**
     * O Inostrancevia caça espreitando, e a espreita tinha a mesma prioridade da reação a ameaças: o
     * tricerátopo bufando e investindo não o tirava da presa.
     */
    @GameTest(template = ARENA, batch = BATCH + "_stalker", timeoutTicks = 240)
    public static void triceratopsDrivesOffStalkingInostrancevia(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature inostrancevia = helper.spawn(ModEntities.INOSTRANCEVIA.get(), 8, 0, 14);
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, 8, 0, 4);
        inostrancevia.setTicksSinceMeal(20L * 3600);
        LandCreature[] trike = {null};
        double[] start = {0};

        helper.onEachTick(() -> {
            if (trike[0] == null && inostrancevia.getTarget() == pig) {
                trike[0] = helper.spawn(ModEntities.TRICERATOPS.get(), 8, 0, 9);
                start[0] = inostrancevia.distanceTo(trike[0]);
            } else if (trike[0] != null && inostrancevia.getTarget() != pig && inostrancevia.isIntimidatedBy(trike[0])
                    && inostrancevia.distanceTo(trike[0]) > start[0] + 3.0) {
                helper.succeed();
            }
        });
        helper.runAtTickTime(220, () -> helper.fail("o Tricerátopo não afastou o Inostrancevia; alvo=" + inostrancevia.getTarget()
                + ", espreitando=" + inostrancevia.isStalking()
                + ", intimidado=" + (trike[0] != null && inostrancevia.isIntimidatedBy(trike[0]))
                + ", distância=" + (trike[0] == null ? "sem encontro" : inostrancevia.distanceTo(trike[0]))));
    }

    @GameTest(template = ARENA, batch = BATCH + "_hunted", timeoutTicks = 220)
    public static void largeHerbivoreDrivesOffPredatorThatIsAlreadyHunting(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature utahraptor = helper.spawn(ModEntities.UTAHRAPTOR.get(), 8, 0, 9);
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, 14, 0, 9);
        utahraptor.setTicksSinceMeal(20L * 3600);
        LandCreature[] trike = {null};
        Vec3[] predatorStart = {null};
        boolean[] confronted = {false};

        helper.onEachTick(() -> {
            if (trike[0] == null && utahraptor.getTarget() == pig) {
                predatorStart[0] = utahraptor.position();
                trike[0] = helper.spawn(ModEntities.TRICERATOPS.get(), 8, 0, 4);
            } else if (trike[0] != null) {
                // Bufar basta: o tricerátopo tem mais que o dobro da força do Utahraptor.
                confronted[0] |= trike[0].isAggressive() || utahraptor.isIntimidatedBy(trike[0]);
                if (confronted[0] && utahraptor.getTarget() != pig
                        && utahraptor.position().distanceTo(predatorStart[0]) > 3.0) {
                    helper.succeed();
                }
            }
        });
        helper.runAtTickTime(200, () -> helper.fail("o Tricerátopo não interrompeu a caça do Utahraptor; alvo="
                + utahraptor.getTarget() + ", distância="
                + (trike[0] == null ? "sem encontro" : utahraptor.distanceTo(trike[0]))
                + ", agressivo=" + (trike[0] != null && trike[0].isAggressive())));
    }

    @GameTest(template = ARENA, batch = BATCH + "_stegosaurus", timeoutTicks = 160)
    public static void stegosaurusDrivesOffSatedVelociraptor(GameTestHelper helper) {
        largeHerbivoreDrivesOffSatedVelociraptor(helper, ModEntities.STEGOSAURUS.get());
    }

    /** Depois de abater a presa, o predador come e para de caçar por um tempo. */
    @GameTest(template = EMPTY)
    public static void predatorIsSatedAfterAKill(GameTestHelper helper) {
        LandCreature raptor = helper.spawnWithNoFreeWill(ModEntities.VELOCIRAPTOR.get(), 3, 2, 3);
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, 5, 2, 3);
        raptor.setTicksSinceMeal(20L * 3600);
        helper.assertFalse(raptor.isSated(), "começa com fome");
        raptor.killedEntity(helper.getLevel(), pig);
        helper.assertTrue(raptor.isSated(), "deveria estar saciado depois de abater a presa");
        helper.succeed();
    }

    /** Ferido no chão, o Pteranodonte selvagem decola e ganha altura em vez de fugir a pé. */
    @GameTest(template = ARENA, batch = BATCH + "_ptero", timeoutTicks = 200)
    public static void wildPteranodonTakesOffWhenHurt(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature ptero = helper.spawn(ModEntities.PTERANODON.get(), 8, 0, 8);
        double startY = ptero.getY();
        helper.runAfterDelay(5, () -> ptero.hurt(helper.getLevel().damageSources().playerAttack(helper.makeMockPlayer()), 1.0F));
        helper.succeedWhen(() -> {
            helper.assertTrue(ptero.isFlying(), "o Pteranodonte deveria estar voando");
            helper.assertTrue(ptero.getY() > startY + 4.0, "deveria ter subido: " + startY + " → " + ptero.getY());
        });
    }

    /** Domesticado, não sai voando sozinho: o voo dele é o montado. */
    @GameTest(template = ARENA, batch = BATCH + "_ptero_tame", timeoutTicks = 120)
    public static void tamePteranodonStaysGrounded(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature ptero = helper.spawn(ModEntities.PTERANODON.get(), 8, 0, 8);
        ptero.tame(helper.makeMockPlayer());
        helper.runAfterDelay(5, () -> ptero.hurt(helper.getLevel().damageSources().playerAttack(helper.makeMockPlayer()), 1.0F));
        helper.runAtTickTime(100, () -> {
            helper.assertTrue(!ptero.isFlying(), "domesticado não deveria decolar sozinho");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = BATCH + "_galli", timeoutTicks = 200)
    public static void gallimimusRunsFromThePlayer(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature galli = helper.spawn(ModEntities.GALLIMIMUS.get(), 8, 0, 10);
        ServerPlayer player = PredatorTests.survivalPlayer(helper);
        player.moveTo(helper.absoluteVec(new Vec3(8.5, 0, 6.5)));
        double start = galli.distanceTo(player);
        helper.runAtTickTime(160, () -> {
            helper.assertTrue(galli.distanceTo(player) > start + 4.0,
                    "o Galimimo deveria ter corrido do jogador: " + start + " → " + galli.distanceTo(player));
            helper.succeed();
        });
    }

    /** Tricerátopo: herbívoro de manada que encara e afasta o predador, como o tricerátopo e o bronto. */
    @GameTest(template = ARENA, batch = BATCH + "_triceratops", timeoutTicks = 160)
    public static void triceratopsDrivesOffSatedVelociraptor(GameTestHelper helper) {
        largeHerbivoreDrivesOffSatedVelociraptor(helper, ModEntities.TRICERATOPS.get());
    }
}
