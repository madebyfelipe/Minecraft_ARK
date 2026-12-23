package dev.madebyfelipe.iceagesurvival.gametest;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.entity.LandCreature;
import dev.madebyfelipe.iceagesurvival.registry.ModEntities;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Fôlego de voo: atributo só dos voadores, gasto no ar, recarregado no chão. */
@GameTestHolder(IceAgeSurvival.MODID)
@PrefixGameTestTemplate(false)
public class FlightStaminaTests {
    private static final String ARENA = "arena";

    /** Esgotado no ar, o Pteranodonte selvagem para de voar e plana até o chão; lá, recupera. */
    @GameTest(template = ARENA, batch = "flight_stamina_air", timeoutTicks = 400)
    public static void anExhaustedPteranodonGlidesDownAndRecovers(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature ptero = helper.spawn(ModEntities.PTERANODON.get(), 12, 8, 12);
        ptero.setWildFlying(true);
        ptero.setFlightStaminaFraction(0.002F);
        float[] landedAt = {-1};
        helper.onEachTick(() -> {
            if (landedAt[0] < 0 && ptero.onGround()) {
                helper.assertFalse(ptero.isFlying(), "chegou ao chão ainda voando");
                helper.assertTrue(ptero.isFlightExhausted(), "deveria estar esgotado ao pousar");
                landedAt[0] = ptero.flightStaminaFraction();
            } else if (landedAt[0] >= 0 && ptero.flightStaminaFraction() > landedAt[0] + 0.05F) {
                helper.assertFalse(ptero.isFlying(), "decolou ainda esgotado");
                helper.succeed();
            }
        });
    }
}
