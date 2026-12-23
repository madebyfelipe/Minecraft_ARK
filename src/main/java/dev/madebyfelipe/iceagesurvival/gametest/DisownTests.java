package dev.madebyfelipe.iceagesurvival.gametest;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.core.command.Stance;
import dev.madebyfelipe.iceagesurvival.entity.LandCreature;
import dev.madebyfelipe.iceagesurvival.entity.PrehistoricCreature;
import dev.madebyfelipe.iceagesurvival.registry.ModEntities;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Deserdar (MC-18): a criatura fica sem dono e mansa, larga sela e carga, e qualquer um a reivindica. */
@GameTestHolder(IceAgeSurvival.MODID)
@PrefixGameTestTemplate(false)
public class DisownTests {
    private static final String EMPTY = "empty";

    private static LandCreature tamedInostrancevia(GameTestHelper helper, Player owner) {
        LandCreature inostrancevia = helper.spawnWithNoFreeWill(ModEntities.INOSTRANCEVIA.get(), 1, 2, 1);
        inostrancevia.tame(owner);
        inostrancevia.setAffinity(PrehistoricCreature.MAX_AFFINITY);
        return inostrancevia;
    }

    @GameTest(template = EMPTY, batch = "disown")
    public static void onlyTheOwnerDisownsAndTheGearDrops(GameTestHelper helper) {
        Player owner = helper.makeMockSurvivalPlayer();
        Player stranger = helper.makeMockSurvivalPlayer();
        LandCreature inostrancevia = tamedInostrancevia(helper, owner);
        inostrancevia.setSaddled(true);
        inostrancevia.inventory().setItem(0, new ItemStack(Items.BONE, 7));

        helper.assertFalse(inostrancevia.disown(stranger), "um estranho deserdou a criatura");
        helper.assertTrue(inostrancevia.isOwner(owner), "perdeu o dono pela mão de um estranho");
        helper.assertTrue(inostrancevia.disown(owner), "o dono não conseguiu deserdar");

        helper.assertTrue(inostrancevia.isAbandoned() && inostrancevia.getOwnerUUID() == null && inostrancevia.isTame(),
                "não ficou mansa e sem dono");
        helper.assertTrue(inostrancevia.stance() == Stance.PASSIVE, "postura: " + inostrancevia.stance());
        helper.assertFalse(inostrancevia.isSaddled(), "a sela continua nela");
        helper.assertTrue(inostrancevia.inventory().isEmpty(), "o inventário continua nela");
        List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                new AABB(inostrancevia.blockPosition()).inflate(4));
        helper.assertTrue(drops.stream().anyMatch(drop -> drop.getItem().is(Items.SADDLE)), "a sela não caiu");
        helper.assertTrue(drops.stream().anyMatch(drop -> drop.getItem().is(Items.BONE)
                && drop.getItem().getCount() == 7), "o inventário não caiu");
        helper.assertFalse(inostrancevia.canCommand(owner), "o antigo dono ainda comanda");
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = "disown")
    public static void theAbandonedStateSurvivesReload(GameTestHelper helper) {
        Player owner = helper.makeMockSurvivalPlayer();
        LandCreature inostrancevia = tamedInostrancevia(helper, owner);
        inostrancevia.disown(owner);

        LandCreature loaded = ModEntities.INOSTRANCEVIA.get().create(helper.getLevel());
        loaded.load(inostrancevia.saveWithoutId(new CompoundTag()));
        loaded.setUUID(UUID.randomUUID());
        helper.assertTrue(loaded.isAbandoned(), "voltou selvagem ao recarregar: tame=" + loaded.isTame()
                + " dono=" + loaded.getOwnerUUID());
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = "disown")
    public static void anyoneClaimsTheAbandonedCreatureWithAClick(GameTestHelper helper) {
        Player owner = helper.makeMockSurvivalPlayer();
        Player finder = helper.makeMockSurvivalPlayer();
        LandCreature inostrancevia = tamedInostrancevia(helper, owner);
        inostrancevia.disown(owner);
        finder.setPos(inostrancevia.position());

        inostrancevia.mobInteract(finder, InteractionHand.MAIN_HAND);
        helper.assertTrue(inostrancevia.isOwner(finder) && !inostrancevia.isAbandoned(), "o clique não deu a criatura");
        helper.assertTrue(inostrancevia.stance() != Stance.PASSIVE, "ficou passiva com o dono novo");
        helper.succeed();
    }
}
