package dev.madebyfelipe.iceagesurvival.gametest;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.item.SignalReceiverItem;
import dev.madebyfelipe.iceagesurvival.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** O Receptor de Sinal: onde se acha (o saque dos postos e o baú de comando do complexo), a mão e a mensagem do alvo. */
@GameTestHolder(IceAgeSurvival.MODID)
@PrefixGameTestTemplate(false)
public class SignalReceiverTests {
    private static final String EMPTY = "empty";

    @GameTest(template = EMPTY)
    public static void receiverWorksInEitherHand(GameTestHelper helper) {
        Player player = helper.makeMockSurvivalPlayer();
        helper.assertFalse(SignalReceiverItem.isHolding(player), "de mãos vazias não está segurando o receptor");
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.SIGNAL_RECEIVER.get()));
        helper.assertTrue(SignalReceiverItem.isHolding(player), "na mão esquerda o receptor devia contar");
        helper.assertTrue(helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE)
                .getTag(SignalReceiverItem.BASE).map(tag -> tag.size() == 1).orElse(false),
                "a tag de estrutura da base devia ter só a base");
        helper.succeed();
    }
}
