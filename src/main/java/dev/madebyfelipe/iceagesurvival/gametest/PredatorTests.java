package dev.madebyfelipe.iceagesurvival.gametest;

import com.mojang.authlib.GameProfile;
import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.entity.LandCreature;
import dev.madebyfelipe.iceagesurvival.entity.ai.HuntGoal;
import dev.madebyfelipe.iceagesurvival.hunted.Quarry;
import dev.madebyfelipe.iceagesurvival.registry.ModEntities;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Predadores selvagens de verdade: com IA, contra um jogador em sobrevivência. */
@GameTestHolder(IceAgeSurvival.MODID)
@PrefixGameTestTemplate(false)
public class PredatorTests {
    private static final String ARENA = "arena";
    private static final long STARVING = 20L * 3600;

    /** Como {@code makeMockServerPlayerInLevel}, mas em sobrevivência: o do vanilla é criativo e nenhum mob o ataca. */
    static ServerPlayer survivalPlayer(GameTestHelper helper) {
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "test-survivor")) {
            @Override
            public boolean isSpectator() {
                return false;
            }

            @Override
            public boolean isCreative() {
                return false;
            }
        };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player);
        player.setGameMode(GameType.SURVIVAL);
        // Sem a trégua de quem acabou de entrar no mundo.
        Quarry.of(player).pace(false);
        return player;
    }

    private static void huntsThePlayer(GameTestHelper helper, EntityType<LandCreature> type) {
        huntsThePlayer(helper, type, false);
    }

    /** @param alreadyHunting o predador já tem o jogador como alvo (a mata tapa a visão para escolhê-lo) */
    private static void huntsThePlayer(GameTestHelper helper, EntityType<LandCreature> type, boolean alreadyHunting) {
        HuntTests.clearStrays(helper);
        LandCreature predator = helper.spawn(type, 6, 0, 4);
        predator.setTicksSinceMeal(STARVING);
        Player player = survivalPlayer(helper);
        player.moveTo(helper.absoluteVec(new Vec3(6.5, 0, 14.5)));
        if (alreadyHunting) {
            predator.setTarget(player);
        }
        float start = player.getHealth();
        helper.onEachTick(() -> {
            if (player.getHealth() < start) {
                helper.succeed();
            }
        });
        helper.runAtTickTime(390, () -> helper.fail(type.getDescriptionId() + " não feriu o jogador; alvo "
                + predator.getTarget() + ", distância " + predator.distanceTo(player)
                + ", nav parada " + predator.getNavigation().isDone()
                + ", dificuldade " + helper.getLevel().getDifficulty()
                + ", metas " + predator.targetSelector.getAvailableGoals().stream()
                        .map(g -> g.getGoal().getClass().getSimpleName() + (g.isRunning() ? "*" : "")).toList()
                + ", pode atacar " + predator.canAttack(player) + ", inimigo " + player.canBeSeenAsEnemy()
                + ", follow " + predator.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE)
                + ", visto " + predator.getSensing().hasLineOfSight(player)));
    }

    @GameTest(template = ARENA, batch = "predator_1", timeoutTicks = 400)
    public static void tyrannosaurusHuntsThePlayer(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        huntsThePlayer(helper, ModEntities.TYRANNOSAURUS.get());
    }

    /** Mata fechada entre o T-Rex e o jogador: troncos soltos, sem passagem de 3 blocos de largura. */
    @GameTest(template = ARENA, batch = "predator_hunt_forest", timeoutTicks = 400)
    public static void tyrannosaurusHuntsThroughTheForest(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        for (int x = 0; x < 24; x += 2) {
            for (int y = 0; y < 4; y++) {
                helper.setBlock(x, y, 9, net.minecraft.world.level.block.Blocks.OAK_LOG);
            }
            helper.setBlock(x + 1, 0, 11, net.minecraft.world.level.block.Blocks.STONE);
        }
        huntsThePlayer(helper, ModEntities.TYRANNOSAURUS.get(), true);
    }

    private static final net.minecraft.tags.TagKey<EntityType<?>> REX_PREY = net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.ENTITY_TYPE, IceAgeSurvival.id("tyrannosaurus_prey"));
    private static final net.minecraft.tags.TagKey<EntityType<?>> RAPTOR_PREY = net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.ENTITY_TYPE, IceAgeSurvival.id("velociraptor_prey"));

    @GameTest(template = ARENA, batch = "rex_prey", setupTicks = HuntTests.CHUNK_SETUP_TICKS)
    public static void rexOnlyHuntsABrontosaurusOutOfItsHerd(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature rex = helper.spawnWithNoFreeWill(ModEntities.TYRANNOSAURUS.get(), 2, 0, 2);
        rex.setTicksSinceMeal(STARVING);
        LandCreature bronto = helper.spawnWithNoFreeWill(ModEntities.BRONTOSAURUS.get(), 16, 0, 16);
        helper.assertTrue(HuntGoal.wouldHunt(rex, bronto, REX_PREY), "bronto desgarrado deveria ser presa");
        helper.spawnWithNoFreeWill(ModEntities.BRONTOSAURUS.get(), 18, 0, 18);
        helper.assertFalse(HuntGoal.wouldHunt(rex, bronto, REX_PREY), "bronto na manada não deveria ser presa do T-Rex");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void raptorPackHuntsATriceratopsTogether(GameTestHelper helper) {
        LandCreature first = helper.spawnWithNoFreeWill(ModEntities.VELOCIRAPTOR.get(), 2, 0, 2);
        LandCreature second = helper.spawnWithNoFreeWill(ModEntities.VELOCIRAPTOR.get(), 4, 0, 2);
        LandCreature trike = helper.spawnWithNoFreeWill(ModEntities.TRICERATOPS.get(), 14, 0, 14);
        helper.spawnWithNoFreeWill(ModEntities.TRICERATOPS.get(), 16, 0, 14);
        helper.assertTrue(HuntGoal.isPrey(first, trike, RAPTOR_PREY), "tricerátopo é presa do bando");
        first.setTarget(trike);
        first.rallyPack(trike);
        helper.assertTrue(second.getTarget() == trike, "o resto do bando não partiu atrás da presa");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void predatorsLeaveTamedCreaturesAlone(GameTestHelper helper) {
        LandCreature rex = helper.spawnWithNoFreeWill(ModEntities.TYRANNOSAURUS.get(), 2, 0, 2);
        LandCreature trike = helper.spawnWithNoFreeWill(ModEntities.TRICERATOPS.get(), 14, 0, 14);
        trike.tame(helper.makeMockPlayer());
        helper.assertFalse(HuntGoal.isPrey(rex, trike, REX_PREY), "T-Rex caçando tricerátopo domesticado");
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = "predator_hunt_raptor", timeoutTicks = 400)
    public static void velociraptorHuntsThePlayer(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        huntsThePlayer(helper, ModEntities.UTAHRAPTOR.get());
    }

    /** Um carnívoro saciado não caça o jogador, mas um faminto o considera presa como qualquer animal. */
    @GameTest(template = ARENA, batch = "predator_hunt_hungry", timeoutTicks = 120)
    public static void carnivoreOnlyHuntsPlayerWhenHungry(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature predator = helper.spawn(ModEntities.ALLOSAURUS.get(), 6, 0, 4);
        var prey = predator.behavior().orElseThrow().prey().orElseThrow();
        Player player = survivalPlayer(helper);
        player.moveTo(helper.absoluteVec(new Vec3(6.5, 0, 12.5)));

        predator.setTicksSinceMeal(0);
        helper.assertFalse(HuntGoal.wouldHunt(predator, player, prey), "Alossauro saciado escolheu o jogador");
        helper.runAtTickTime(30, () -> helper.assertTrue(predator.getTarget() != player,
                "Alossauro saciado perseguiu o jogador"));

        helper.runAtTickTime(35, () -> {
            predator.setTicksSinceMeal(STARVING);
            helper.assertTrue(HuntGoal.wouldHunt(predator, player, prey),
                    "Alossauro faminto não considerou o jogador como presa");
        });
        helper.onEachTick(() -> {
            if (predator.getTarget() == player) {
                helper.succeed();
            }
        });
    }

    /** Mesmo saciado, revida quando o jogador o fere. */
    @GameTest(template = ARENA, batch = "predator_2", timeoutTicks = 80)
    public static void carnivoreRetaliatesAgainstPlayerWithoutHuntingThem(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature predator = helper.spawn(ModEntities.UTAHRAPTOR.get(), 6, 0, 4);
        predator.setTicksSinceMeal(0);
        ServerPlayer player = survivalPlayer(helper);
        player.moveTo(helper.absoluteVec(new Vec3(6.5, 0, 8.0)));
        predator.hurt(helper.getLevel().damageSources().playerAttack(player), 1.0F);
        helper.runAtTickTime(10, () -> {
            helper.assertTrue(predator.getTarget() == player, "não revidou ao jogador que o feriu");
            helper.assertFalse(predator.isHunting(), "revide foi tratado como caçada por fome");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = "predator_3", timeoutTicks = 400)
    public static void allosaurusHuntsThePlayer(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        huntsThePlayer(helper, ModEntities.ALLOSAURUS.get());
    }

    @GameTest(template = ARENA, batch = "predator_5", timeoutTicks = 400)
    public static void spinosaurusHuntsThePlayer(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        huntsThePlayer(helper, ModEntities.SPINOSAURUS.get());
    }

    /**
     * O Brontossauro é pacífico: não vai atrás do jogador. Lote próprio: solto na arena comum, ele
     * encarava os predadores das cenas vizinhas e os tirava do jogador.
     */
    @GameTest(template = ARENA, batch = "bronto_player", timeoutTicks = 200)
    public static void brontosaurusLeavesThePlayerAlone(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature bronto = helper.spawn(ModEntities.BRONTOSAURUS.get(), 6, 0, 4);
        Player player = survivalPlayer(helper);
        player.moveTo(helper.absoluteVec(new Vec3(6.5, 0, 14.5)));
        helper.runAtTickTime(150, () -> {
            helper.assertTrue(bronto.getTarget() == null, "brontossauro escolheu um alvo: " + bronto.getTarget());
            helper.succeed();
        });
    }

    /** Velocidade de corrida do jogador, em blocos por segundo. */
    private static final double PLAYER_SPRINT = 5.612;

    // Batch próprio: na arena compartilhada, bichos e jogadores dos testes vizinhos viravam alvo
    // do T-Rex no meio da medida.
    @GameTest(template = ARENA, batch = "rex_speed", timeoutTicks = 100)
    public static void tyrannosaurusOutrunsASprintingPlayer(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature rex = helper.spawn(ModEntities.TYRANNOSAURUS.get(), 6, 0, 2);
        Player player = survivalPlayer(helper);
        player.moveTo(helper.absoluteVec(new Vec3(6.5, 0, 22.5)));
        // Olhando para o T-Rex: visto, ele não espreita, dispara (StalkGoal). Aqui mede-se a corrida.
        player.setYRot(180.0F);
        player.setYHeadRot(180.0F);
        player.setXRot(0.0F);
        rex.setTarget(player);
        // Só os ticks de corrida contam: na investida ele para para se preparar e depois vai mais rápido.
        Vec3[] last = new Vec3[1];
        double[] run = new double[2];
        helper.onEachTick(() -> {
            if (last[0] != null && helper.getTick() > 10 && !rex.strikes().busy()) {
                run[0] += rex.position().subtract(last[0]).horizontalDistance();
                run[1]++;
            }
            last[0] = rex.position();
            if (run[1] >= 12) {
                double speed = run[0] / run[1] * 20.0;
                helper.assertTrue(speed > PLAYER_SPRINT, String.format("T-Rex corre %.2f blocos/s; o jogador corre %.2f",
                        speed, PLAYER_SPRINT));
                helper.succeed();
            }
        });
    }

    /** Jogador de costas: o Inostrancevia espreita, devagar, e só dá o bote quando chega perto. */
    @GameTest(template = ARENA, batch = "inostrancevia_stalk", timeoutTicks = 400)
    public static void inostranceviaStalksAPlayerWhoIsNotLooking(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature inostrancevia = helper.spawn(ModEntities.INOSTRANCEVIA.get(), 6, 0, 2);
        Player player = survivalPlayer(helper);
        player.moveTo(helper.absoluteVec(new Vec3(6.5, 0, 20.5)));
        // Olha sempre para o lado oposto ao Inostrancevia.
        helper.onEachTick(() -> player.lookAt(EntityAnchorArgument.Anchor.EYES,
                player.getEyePosition().scale(2.0).subtract(inostrancevia.getEyePosition())));
        inostrancevia.setTarget(player);
        helper.runAtTickTime(20, () -> helper.assertTrue(inostrancevia.isStalking(), "deveria estar espreitando"));
        helper.onEachTick(() -> {
            if (player.getHealth() < player.getMaxHealth()) {
                helper.assertFalse(inostrancevia.isStalking(), "mordeu ainda espreitando");
                helper.succeed();
            }
        });
    }

    /** Jogador olhando para ele: acaba a espreita e vem o bote. */
    @GameTest(template = ARENA, batch = "predator_8", timeoutTicks = 100)
    public static void inostranceviaPouncesWhenSeen(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature inostrancevia = helper.spawn(ModEntities.INOSTRANCEVIA.get(), 6, 0, 2);
        Player player = survivalPlayer(helper);
        player.moveTo(helper.absoluteVec(new Vec3(6.5, 0, 20.5)));
        helper.onEachTick(() -> player.lookAt(EntityAnchorArgument.Anchor.EYES, inostrancevia.getEyePosition()));
        inostrancevia.setTarget(player);
        helper.runAtTickTime(10, () -> {
            helper.assertFalse(inostrancevia.isStalking(), "visto, deveria ter partido para o ataque");
            helper.assertTrue(inostrancevia.getTarget() == player, "perdeu o alvo");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = "predator_9", timeoutTicks = 400)
    public static void inostranceviaHuntsThePlayer(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        huntsThePlayer(helper, ModEntities.INOSTRANCEVIA.get());
    }
}
