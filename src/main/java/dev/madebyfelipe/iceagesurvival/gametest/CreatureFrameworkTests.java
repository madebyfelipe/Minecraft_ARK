package dev.madebyfelipe.iceagesurvival.gametest;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.core.stats.Stat;
import dev.madebyfelipe.iceagesurvival.entity.LandCreature;
import dev.madebyfelipe.iceagesurvival.entity.TestCreature;
import dev.madebyfelipe.iceagesurvival.registry.ModEntities;
import dev.madebyfelipe.iceagesurvival.species.BehaviorProfile;
import dev.madebyfelipe.iceagesurvival.species.Species;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Só são registrados quando o jogo sobe com {@code neoforge.enabledGameTestNamespaces}. */
@GameTestHolder(IceAgeSurvival.MODID)
@PrefixGameTestTemplate(false)
public class CreatureFrameworkTests {
    private static final String EMPTY = "empty";

    @GameTest(template = EMPTY)
    public static void wildCreatureRollsLevelAndAppliesStats(GameTestHelper helper) {
        TestCreature creature = helper.spawnWithNoFreeWill(ModEntities.TEST_CREATURE.get(), 1, 2, 1);
        Species species = creature.species().orElseThrow();

        int level = creature.creatureLevel();
        helper.assertTrue(level >= 10 && level <= 100 && level % 10 == 0, "nível fora da escala: " + level);
        helper.assertTrue(creature.statPoints().level() == level, "nível sincronizado difere dos pontos");

        assertClose(helper, "vida máxima", species.stats().value(Stat.HEALTH, creature.statPoints()), creature.getMaxHealth());
        assertClose(helper, "vida atual", creature.getMaxHealth(), creature.getHealth());
        assertClose(helper, "ataque", species.stats().value(Stat.ATTACK, creature.statPoints()),
                creature.getAttributeValue(Attributes.ATTACK_DAMAGE));
        assertClose(helper, "torpor máximo", species.stats().value(Stat.TORPOR, creature.statPoints()), creature.maxTorpor());
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void statsAndOwnerSurviveSaveAndLoad(GameTestHelper helper) {
        TestCreature original = helper.spawnWithNoFreeWill(ModEntities.TEST_CREATURE.get(), 1, 2, 1);
        Player owner = helper.makeMockSurvivalPlayer();
        original.tame(owner);
        original.setHealth(original.getMaxHealth() / 2);

        CompoundTag saved = original.saveWithoutId(new CompoundTag());
        TestCreature loaded = ModEntities.TEST_CREATURE.get().create(helper.getLevel());
        loaded.load(saved);

        helper.assertTrue(loaded.statPoints().equals(original.statPoints()), "pontos de atributo não persistiram");
        helper.assertTrue(loaded.creatureLevel() == original.creatureLevel(), "nível não persistiu");
        assertClose(helper, "vida máxima", original.getMaxHealth(), loaded.getMaxHealth());
        assertClose(helper, "vida atual", original.getHealth(), loaded.getHealth());
        helper.assertTrue(loaded.isTame(), "estado domesticado não persistiu");
        helper.assertTrue(owner.getUUID().equals(loaded.getOwnerUUID()), "dono não persistiu");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void inostranceviaIsTerritorialUntilTamed(GameTestHelper helper) {
        LandCreature inostrancevia = helper.spawnWithNoFreeWill(ModEntities.INOSTRANCEVIA.get(), 1, 2, 1);
        BehaviorProfile behavior = inostrancevia.behavior().orElseThrow();
        helper.assertTrue(inostrancevia.hasRestriction(), "selvagem sem território");
        helper.assertTrue(inostrancevia.getRestrictCenter().equals(inostrancevia.blockPosition()), "território fora do ponto de origem");
        // O alcance do caminho cobre a caçada (o faro), que passa do raio de agressão ao jogador.
        assertClose(helper, "raio de percepção", Math.max(behavior.aggroRadius(), behavior.ecology().huntRadius()),
                inostrancevia.getAttributeValue(Attributes.FOLLOW_RANGE));

        inostrancevia.tame(helper.makeMockSurvivalPlayer());
        helper.assertTrue(!inostrancevia.hasRestriction(), "domesticado continua preso ao território");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void territorySurvivesSaveAndLoad(GameTestHelper helper) {
        LandCreature original = helper.spawnWithNoFreeWill(ModEntities.INOSTRANCEVIA.get(), 1, 2, 1);
        LandCreature loaded = ModEntities.INOSTRANCEVIA.get().create(helper.getLevel());
        loaded.load(original.saveWithoutId(new CompoundTag()));
        // O NBT carrega o UUID da original; o mundo recusaria duas entidades com o mesmo.
        loaded.setUUID(UUID.randomUUID());
        loaded.moveTo(original.getX() + 1, original.getY(), original.getZ());
        helper.assertTrue(helper.getLevel().addFreshEntity(loaded), "entidade recarregada não entrou no mundo");
        helper.assertTrue(loaded.getRestrictCenter().equals(original.getRestrictCenter()), "centro do território mudou ao recarregar");
        helper.succeed();
    }

    private static void assertClose(GameTestHelper helper, String what, double expected, double actual) {
        helper.assertTrue(Math.abs(expected - actual) < 1e-3, what + ": esperado " + expected + ", obtido " + actual);
    }
}
