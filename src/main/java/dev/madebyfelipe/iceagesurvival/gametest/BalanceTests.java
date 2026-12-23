package dev.madebyfelipe.iceagesurvival.gametest;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.entity.LandCreature;
import dev.madebyfelipe.iceagesurvival.entity.PrehistoricCreature;
import dev.madebyfelipe.iceagesurvival.menu.CreatureStorageMenu;
import dev.madebyfelipe.iceagesurvival.registry.ModEntities;
import dev.madebyfelipe.iceagesurvival.species.Species;
import dev.madebyfelipe.iceagesurvival.core.stats.Stat;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * Força e porte pela biologia real, bônus de bando dos predadores de bando, sexo à vista e o slot de sela.
 */
@GameTestHolder(IceAgeSurvival.MODID)
@PrefixGameTestTemplate(false)
public class BalanceTests {
    private static final String EMPTY = "empty";

    private static double base(GameTestHelper helper, EntityType<?> type, Stat stat) {
        return Species.of(helper.getLevel().registryAccess(), type).orElseThrow().stats().entry(stat).base();
    }

    /** O teto de 1024 do vanilla subiu: em nível alto o Brontossauro passa do Triceratops, que também passa de 1024. */
    @GameTest(template = EMPTY, batch = "balance")
    public static void highLevelHealthIsNotCappedAt1024(GameTestHelper helper) {
        LandCreature bronto = helper.spawnWithNoFreeWill(ModEntities.BRONTOSAURUS.get(), 1, 2, 1);
        LandCreature trike = helper.spawnWithNoFreeWill(ModEntities.TRICERATOPS.get(), 4, 2, 1);
        // Nível 400: uns 100 pontos caem na vida (desvio de ~9), bem acima do teto antigo para os dois.
        bronto.setCreatureLevel(400);
        trike.setCreatureLevel(400);
        helper.assertTrue(trike.getMaxHealth() > 1024.0F, "vida do Triceratops presa: " + trike.getMaxHealth());
        helper.assertTrue(bronto.getMaxHealth() > trike.getMaxHealth(),
                "Brontossauro " + bronto.getMaxHealth() + " contra Triceratops " + trike.getMaxHealth());
        helper.succeed();
    }

    /** Com nome, o sexo aparece ao lado dele. */
    @GameTest(template = EMPTY, batch = "balance")
    public static void aNamedCreatureShowsItsSex(GameTestHelper helper) {
        LandCreature creature = helper.spawnWithNoFreeWill(ModEntities.COMPSOGNATHUS.get(), 1, 2, 1);
        creature.setFemale(true);
        creature.setCustomName(Component.literal("Dida"));
        helper.assertTrue(creature.getDisplayName().getString().equals("Dida ♀"),
                "nome exibido: " + creature.getDisplayName().getString());
        creature.setFemale(false);
        helper.assertTrue(creature.getDisplayName().getString().endsWith("♂"), "macho sem ♂");
        helper.succeed();
    }

    /** O slot de sela do inventário sela e desela a criatura. */
    @GameTest(template = EMPTY, batch = "balance")
    public static void theSaddleSlotSaddlesAndUnsaddles(GameTestHelper helper) {
        LandCreature trike = helper.spawnWithNoFreeWill(ModEntities.TRICERATOPS.get(), 2, 2, 2);
        Player owner = helper.makeMockSurvivalPlayer();
        owner.setPos(trike.position());
        trike.tame(owner);
        CreatureStorageMenu menu = new CreatureStorageMenu(0, owner.getInventory(), trike);
        helper.assertTrue(menu.hasSaddleSlot(), "o Tricerátopo usa sela: deveria ter o slot");
        var saddle = menu.slots.get(menu.slots.size() - 1);
        helper.assertTrue(saddle.mayPlace(new ItemStack(PrehistoricCreature.SADDLE_ITEM)), "o slot não aceita sela");
        helper.assertFalse(saddle.mayPlace(new ItemStack(net.minecraft.world.item.Items.DIRT)), "o slot aceita qualquer coisa");
        saddle.set(new ItemStack(PrehistoricCreature.SADDLE_ITEM));
        helper.assertTrue(trike.isSaddled(), "pôr a sela no slot deveria selar");
        ItemStack taken = saddle.remove(1);
        helper.assertTrue(taken.is(PrehistoricCreature.SADDLE_ITEM) && !trike.isSaddled(), "tirar a sela deveria deselar");
        LandCreature compy = helper.spawnWithNoFreeWill(ModEntities.COMPSOGNATHUS.get(), 5, 2, 5);
        compy.tame(owner);
        helper.assertFalse(new CreatureStorageMenu(1, owner.getInventory(), compy).hasSaddleSlot(),
                "o Compsognathus não usa sela");
        helper.succeed();
    }
}
