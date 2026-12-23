package dev.madebyfelipe.iceagesurvival.gametest;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.core.ecology.HuntSpecials;
import dev.madebyfelipe.iceagesurvival.entity.LandCreature;
import dev.madebyfelipe.iceagesurvival.registry.ModEntities;
import dev.madebyfelipe.iceagesurvival.species.BehaviorProfile;
import dev.madebyfelipe.iceagesurvival.species.Species;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.Pig;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** A marca de cada caçador: emboscada do Inostrancevia, salto do Utahraptor. */
@GameTestHolder(IceAgeSurvival.MODID)
@PrefixGameTestTemplate(false)
public class HuntSpecialTests {
    private static final String EMPTY = "empty";
    private static final String ARENA = "arena";

    /** O bote do Inostrancevia arranca um pouco acima da corrida e o primeiro golpe agarra; a arrancada é curta. */
    @GameTest(template = ARENA, batch = "special_ambush", timeoutTicks = 140)
    public static void theInostranceviaAmbushBurstsAndGrabs(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature inostrancevia = helper.spawnWithNoFreeWill(ModEntities.INOSTRANCEVIA.get(), 4, 0, 4);
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, 6, 0, 4);
        double before = inostrancevia.getAttributeValue(Attributes.MOVEMENT_SPEED);
        inostrancevia.onPounce(pig);
        double burst = inostrancevia.getAttributeValue(Attributes.MOVEMENT_SPEED);
        helper.assertTrue(burst > before * 1.1, "sem arrancada: " + before + " → " + burst);
        inostrancevia.doHurtTarget(pig);
        helper.assertTrue(pig.isDeadOrDying() || pig.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "o golpe não agarrou");
        helper.runAtTickTime(HuntSpecials.AMBUSH_TICKS + 10, () -> {
            helper.assertTrue(Math.abs(inostrancevia.getAttributeValue(Attributes.MOVEMENT_SPEED) - before) < 1e-6,
                    "a arrancada deveria ter acabado");
            helper.succeed();
        });
    }

    /** O bote do Utahraptor a média distância é um salto na direção da presa. */
    @GameTest(template = ARENA, batch = "special_leap", timeoutTicks = 40)
    public static void theUtahraptorLeapsOnItsPrey(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature utah = helper.spawnWithNoFreeWill(ModEntities.UTAHRAPTOR.get(), 4, 0, 4);
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, 10, 0, 4);
        helper.runAtTickTime(5, () -> {
            helper.assertTrue(utah.onGround(), "o Utahraptor deveria estar no chão");
            utah.onPounce(pig);
            var v = utah.getDeltaMovement();
            helper.assertTrue(v.y > 0.3, "não saltou: " + v);
            helper.assertTrue(v.x * (pig.getX() - utah.getX()) > 0, "saltou para o lado errado: " + v);
            helper.succeed();
        });
    }
}
