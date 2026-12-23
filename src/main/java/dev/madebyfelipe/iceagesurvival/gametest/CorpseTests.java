package dev.madebyfelipe.iceagesurvival.gametest;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.entity.LandCreature;
import dev.madebyfelipe.iceagesurvival.entity.PrehistoricCreature;
import dev.madebyfelipe.iceagesurvival.item.ImplantItem;
import dev.madebyfelipe.iceagesurvival.registry.ModBlocks;
import dev.madebyfelipe.iceagesurvival.registry.ModEntities;
import dev.madebyfelipe.iceagesurvival.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** A domesticada que morre vira corpo com o implante; a mesa de reviver a traz de volta; a estação de preparação. */
@GameTestHolder(IceAgeSurvival.MODID)
@PrefixGameTestTemplate(false)
public class CorpseTests {
    private static final String EMPTY = "empty";

    private static LandCreature tamed(GameTestHelper helper, Player owner) {
        LandCreature inostrancevia = helper.spawnWithNoFreeWill(ModEntities.INOSTRANCEVIA.get(), 2, 2, 2);
        inostrancevia.tame(owner);
        inostrancevia.setAffinity(PrehistoricCreature.MAX_AFFINITY);
        return inostrancevia;
    }

    private static ItemStack implantIn(PrehistoricCreature creature) {
        for (int slot = 0; slot < creature.inventory().getContainerSize(); slot++) {
            if (creature.inventory().getItem(slot).is(ModItems.IMPLANT.get())) {
                return creature.inventory().getItem(slot);
            }
        }
        return ItemStack.EMPTY;
    }

    /** Morta, a domesticada fica no chão como corpo: invulnerável, com o implante no inventário. */
    @GameTest(template = EMPTY, batch = "corpse")
    public static void aTamedCreatureLeavesACorpseWithItsImplant(GameTestHelper helper) {
        Player owner = helper.makeMockSurvivalPlayer();
        LandCreature inostrancevia = tamed(helper, owner);
        inostrancevia.hurt(helper.getLevel().damageSources().generic(), 10_000.0F);
        helper.assertTrue(inostrancevia.isAlive() && inostrancevia.isCorpse(), "deveria ter virado corpo, não sumido");
        helper.assertTrue(inostrancevia.isUnconscious(), "o corpo fica caído");
        ItemStack implant = implantIn(inostrancevia);
        boolean onGround = !helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                inostrancevia.getBoundingBox().inflate(3), item -> item.getItem().is(ModItems.IMPLANT.get())).isEmpty();
        helper.assertTrue(!implant.isEmpty() || onGround, "sem implante no corpo nem no chão");
        helper.assertTrue(ImplantItem.holdsCreature(implant.isEmpty() ? ItemStack.EMPTY : implant) || onGround,
                "implante sem a criatura");
        float health = inostrancevia.getHealth();
        inostrancevia.hurt(helper.getLevel().damageSources().generic(), 50.0F);
        helper.assertTrue(inostrancevia.getHealth() == health && inostrancevia.isAlive(), "o corpo levou dano");
        helper.succeed();
    }

    /** A domesticada caída não é mais alvo: o selvagem que a atacava larga o corpo. */
    @GameTest(template = EMPTY, batch = "corpse_target")
    public static void wildCreaturesLeaveTheCorpseAlone(GameTestHelper helper) {
        Player owner = helper.makeMockSurvivalPlayer();
        LandCreature inostrancevia = tamed(helper, owner);
        LandCreature wild = helper.spawnWithNoFreeWill(ModEntities.UTAHRAPTOR.get(), 0, 2, 0);
        wild.setTarget(inostrancevia);
        inostrancevia.hurt(helper.getLevel().damageSources().mobAttack(wild), 10_000.0F);
        helper.assertTrue(inostrancevia.isCorpse(), "deveria ter virado corpo");
        helper.assertTrue(wild.getTarget() == null, "o selvagem continua atacando o corpo");
        helper.assertFalse(inostrancevia.canBeSeenAsEnemy(), "o corpo não deveria ser alvo");
        helper.assertFalse(wild.canAttack(inostrancevia), "o selvagem não deveria poder atacar o corpo");
        helper.succeed();
    }

    /** Tirado tudo (o implante inclusive), o corpo some. */
    @GameTest(template = EMPTY, batch = "corpse_empty", timeoutTicks = 120)
    public static void anEmptiedCorpseDisappears(GameTestHelper helper) {
        Player owner = helper.makeMockSurvivalPlayer();
        LandCreature inostrancevia = tamed(helper, owner);
        inostrancevia.hurt(helper.getLevel().damageSources().generic(), 10_000.0F);
        inostrancevia.inventory().clearContent();
        helper.succeedWhen(() -> helper.assertTrue(inostrancevia.isRemoved(), "o corpo vazio continua no chão"));
    }
}
