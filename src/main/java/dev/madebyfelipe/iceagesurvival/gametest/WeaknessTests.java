package dev.madebyfelipe.iceagesurvival.gametest;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.entity.LandCreature;
import dev.madebyfelipe.iceagesurvival.entity.ai.HuntGoal;
import dev.madebyfelipe.iceagesurvival.registry.ModEntities;
import dev.madebyfelipe.iceagesurvival.species.Species;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** As fraquezas dos três caçadores e o porte pelo status. */
@GameTestHolder(IceAgeSurvival.MODID)
@PrefixGameTestTemplate(false)
public class WeaknessTests {
    private static final String EMPTY = "empty";
    private static final String ARENA = "arena";
    private static final long STARVING = 20L * 3600;

    /** Uma piscina de um bloco de fundo, de x/z 2 a 10, cercada de pedra; fora dela, chão seco. */
    private static void pool(GameTestHelper helper) {
        for (int x = 1; x <= 11; x++) {
            for (int z = 1; z <= 11; z++) {
                boolean rim = x == 1 || x == 11 || z == 1 || z == 11;
                helper.setBlock(x, 1, z, rim ? Blocks.STONE : Blocks.WATER);
            }
        }
    }

    /** O Inostrancevia selvagem que cai na água sai dela; o domesticado não tem pavor. */
    @GameTest(template = ARENA, batch = "weak_water", timeoutTicks = 300, setupTicks = HuntTests.CHUNK_SETUP_TICKS)
    public static void aWildInostranceviaGetsOutOfTheWater(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        pool(helper);
        LandCreature inostrancevia = helper.spawn(ModEntities.INOSTRANCEVIA.get(), 6, 1, 6);
        helper.assertTrue(inostrancevia.fearsWater(), "o Inostrancevia selvagem deveria ter pavor de água");
        helper.runAtTickTime(10, () -> helper.assertTrue(inostrancevia.isInWater(), "a cena não pôs o Inostrancevia na água"));
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getTick() > 10, "cedo");
            helper.assertFalse(inostrancevia.isInWater(), "o Inostrancevia continua na água");
        });
    }

    /** Presa na água é refúgio contra o Inostrancevia selvagem: nem a caça nem a ataca; o domesticado ataca. */
    @GameTest(template = ARENA, batch = "weak_water_prey", timeoutTicks = 60, setupTicks = HuntTests.CHUNK_SETUP_TICKS)
    public static void preyInTheWaterIsSafeFromTheInostrancevia(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        pool(helper);
        LandCreature inostrancevia = helper.spawnWithNoFreeWill(ModEntities.INOSTRANCEVIA.get(), 14, 1, 6);
        inostrancevia.setTicksSinceMeal(STARVING);
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, 6, 1, 6);
        var prey = inostrancevia.behavior().orElseThrow().prey().orElseThrow();
        helper.runAtTickTime(10, () -> {
            helper.assertTrue(pig.isInWater(), "a cena não pôs o porco na água");
            helper.assertFalse(HuntGoal.isPrey(inostrancevia, pig, prey), "presa na água não deveria ser caçada");
            helper.assertFalse(inostrancevia.canAttack(pig), "o Inostrancevia selvagem não deveria atacar quem está na água");
            inostrancevia.tame(helper.makeMockSurvivalPlayer());
            helper.assertFalse(inostrancevia.fearsWater(), "o domesticado não tem pavor de água");
            helper.assertTrue(inostrancevia.canAttack(pig), "o domesticado ataca na água");
            helper.succeed();
        });
    }

    /** O Utahraptor não quebra folhas: o caminho contorna a copa, e quem sobe nas árvores o despista. */
    @GameTest(template = EMPTY, batch = "weak_leaves")
    public static void theUtahraptorCannotBreakLeaves(GameTestHelper helper) {
        var species = Species.of(helper.getLevel().registryAccess(), ModEntities.UTAHRAPTOR.get()).orElseThrow();
        helper.assertFalse(species.body().orElseThrow().breaksLeaves(), "o Utahraptor não deveria quebrar folhas");
        LandCreature utah = helper.spawnWithNoFreeWill(ModEntities.UTAHRAPTOR.get(), 1, 1, 1);
        helper.assertTrue(utah.getPathfindingMalus(BlockPathTypes.LEAVES) < 0.0F,
                "as folhas deveriam bloquear o caminho do Utahraptor");
        helper.succeed();
    }
}
