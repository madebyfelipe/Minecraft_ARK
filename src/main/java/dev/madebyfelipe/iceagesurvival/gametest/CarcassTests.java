package dev.madebyfelipe.iceagesurvival.gametest;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.biotech.Biotech;
import dev.madebyfelipe.iceagesurvival.core.ecology.Hunger;
import dev.madebyfelipe.iceagesurvival.entity.LandCreature;
import dev.madebyfelipe.iceagesurvival.registry.ModEntities;
import dev.madebyfelipe.iceagesurvival.terminal.FieldTerminals;
import dev.madebyfelipe.iceagesurvival.world.DinoFileData;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * Carcaça (D45, D71): o selvagem morto fica caído com porções de carne; quem tem fome vem comer; o jogador tira a amostra
 * e carneia a sobra com lâmina.
 */
@GameTestHolder(IceAgeSurvival.MODID)
@PrefixGameTestTemplate(false)
public class CarcassTests {
    private static final String EMPTY = "empty";
    private static final String ARENA = "arena";
    private static final long STARVING = 20L * 60 * 60;

    /** Galimimo morto por um Alossauro: vira carcaça com 6 porções, caída e intocável. */
    @GameTest(template = EMPTY, batch = "carcass_left")
    public static void aBigPreyKilledByAPredatorLeavesACarcass(GameTestHelper helper) {
        LandCreature prey = helper.spawnWithNoFreeWill(ModEntities.GALLIMIMUS.get(), 2, 0, 2);
        LandCreature hunter = helper.spawnWithNoFreeWill(ModEntities.ALLOSAURUS.get(), 2, 0, 5);
        prey.hurt(helper.getLevel().damageSources().mobAttack(hunter), 10_000.0F);
        helper.runAtTickTime(5, () -> {
            helper.assertTrue(prey.isAlive(), "o Galimimo sumiu em vez de virar carcaça");
            helper.assertTrue(prey.isCarcass(), "deveria ser carcaça");
            helper.assertTrue(prey.carcassPortionsLeft() == 6, "porções: " + prey.carcassPortionsLeft());
            prey.hurt(helper.getLevel().damageSources().mobAttack(hunter), 10_000.0F);
            helper.assertTrue(prey.isAlive() && prey.isCarcass(), "a carcaça não se fere");
            helper.succeed();
        });
    }

    /** Morto pelo jogador, também fica o corpo para colher. O Compsognathus que o Alossauro engole não deixa nada. */
    @GameTest(template = EMPTY, batch = "carcass_player")
    public static void thePlayersKillLeavesABodyAndASwallowedOneDoesNot(GameTestHelper helper) {
        LandCreature prey = helper.spawnWithNoFreeWill(ModEntities.GALLIMIMUS.get(), 2, 0, 2);
        LandCreature compy = helper.spawnWithNoFreeWill(ModEntities.COMPSOGNATHUS.get(), 5, 0, 2);
        LandCreature hunter = helper.spawnWithNoFreeWill(ModEntities.ALLOSAURUS.get(), 2, 0, 5);
        ServerPlayer player = PredatorTests.survivalPlayer(helper);
        prey.hurt(helper.getLevel().damageSources().playerAttack(player), 10_000.0F);
        compy.hurt(helper.getLevel().damageSources().mobAttack(hunter), 10_000.0F);
        helper.runAtTickTime(5, () -> {
            helper.assertTrue(prey.isCarcass(), "morto pelo jogador, não deixou corpo");
            helper.assertFalse(compy.isCarcass(), "o Compsognathus engolido virou carcaça");
            helper.succeed();
        });
    }

    /** O Alossauro faminto fareja a carcaça, vai até ela e come: a carne diminui e a fome passa. */
    @GameTest(template = ARENA, batch = "carcass_eat", timeoutTicks = 600)
    public static void aHungryPredatorEatsFromTheCarcass(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature prey = helper.spawnWithNoFreeWill(ModEntities.TRICERATOPS.get(), 6, 0, 6);
        LandCreature killer = helper.spawnWithNoFreeWill(ModEntities.COMPSOGNATHUS.get(), 1, 0, 1);
        prey.hurt(helper.getLevel().damageSources().mobAttack(killer), 10_000.0F);
        killer.discard();
        LandCreature hunter = helper.spawn(ModEntities.ALLOSAURUS.get(), 20, 0, 20);
        hunter.setTicksSinceMeal(STARVING);
        hunter.setGroupId(UUID.randomUUID());
        helper.succeedWhen(() -> {
            helper.assertTrue(prey.isCarcass(), "o Tricerátopo não virou carcaça");
            helper.assertTrue(prey.carcassPortionsLeft() < 30, "ninguém comeu: alvo " + hunter.getTarget()
                    + ", comendo " + hunter.feedingOn());
            helper.assertTrue(hunter.hungerDrive() == Hunger.Drive.SATED, "comeu e continua com fome: "
                    + hunter.hungerDrive() + ", porções " + prey.carcassPortionsLeft());
        });
    }

    /**
     * A carne segue o porte da criatura (tools/gen_meat_loot.py): a vaca larga 1–3, o T-Rex carneado bem
     * mais (o mínimo da regra é 14), e o Alossauro, que antes não largava nada, agora larga carne.
     */
    @GameTest(template = EMPTY, batch = "carcass_meat")
    public static void aBigKillDropsFarMoreMeatThanACow(GameTestHelper helper) {
        ServerPlayer player = PredatorTests.survivalPlayer(helper);
        LandCreature rex = helper.spawnWithNoFreeWill(ModEntities.TYRANNOSAURUS.get(), 4, 2, 4);
        rex.hurt(helper.getLevel().damageSources().playerAttack(player), 100_000.0F);
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(rex.isCarcass(), "o T-Rex morto não deixou corpo");
            rex.butcher(player, InteractionHand.MAIN_HAND);
            int beef = meatAround(helper, rex, Items.BEEF);
            helper.assertTrue(beef >= 10, "o T-Rex deveria largar bem mais que a vaca (1–3): " + beef);
            helper.succeed();
        });
    }

    private static int meatAround(GameTestHelper helper, LandCreature creature, net.minecraft.world.item.Item meat) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, creature.getBoundingBox().inflate(6.0)).stream()
                .filter(drop -> drop.getItem().is(meat)).mapToInt(drop -> drop.getItem().getCount()).sum();
    }

    /**
     * Colher é segurar o botão no corpo: primeiro a amostra, de mão vazia; depois o corte, só com lâmina, que dá o loot e
     * acaba com a carcaça. A amostra rende os frascos da espécie e um ponto de estudo dela, uma vez por animal.
     */
    @GameTest(template = EMPTY, batch = "carcass_butcher", timeoutTicks = 400)
    public static void holdingOnTheBodyTakesTheSampleAndThenTheMeat(GameTestHelper helper) {
        LandCreature prey = helper.spawnWithNoFreeWill(ModEntities.GALLIMIMUS.get(), 2, 0, 2);
        ServerPlayer player = PredatorTests.survivalPlayer(helper);
        player.moveTo(prey.getX() + 1.5, prey.getY(), prey.getZ());
        prey.hurt(helper.getLevel().damageSources().playerAttack(player), 10_000.0F);
        ResourceLocation species = IceAgeSurvival.id("gallimimus");
        helper.onEachTick(() -> {
            if (prey.isCarcass() && prey.isAlive()) {
                prey.interact(player, InteractionHand.MAIN_HAND);
            }
        });
        helper.runAtTickTime(20, () -> helper.assertFalse(prey.isSampled(), "a amostra saiu na hora"));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(prey.isSampled(), "segurou e não tirou a amostra"))
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertTrue(prey.isAlive(), "carneou de mão vazia");
                    helper.assertTrue(FieldTerminals.samples(player) == 3, "amostras: " + FieldTerminals.samples(player));
                    helper.assertTrue(DinoFileData.studied(player, species) == 1, "estudo: "
                            + DinoFileData.studied(player, species));
                    player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
                })
                .thenWaitUntil(() -> helper.assertFalse(prey.isAlive(), "a carcaça carneada continua lá"))
                .thenExecute(() -> {
                    helper.assertTrue(meatAround(helper, prey, Biotech.TENDON.get()) > 0, "carneou e não saiu tendão");
                    helper.assertTrue(DinoFileData.studied(player, species) == 1, "o corte também contou como estudo");
                    helper.getLevel().getServer().getPlayerList().remove(player);
                })
                .thenSucceed();
    }
}
