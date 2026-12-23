package dev.madebyfelipe.iceagesurvival.gametest;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.core.command.Movement;
import dev.madebyfelipe.iceagesurvival.entity.LandCreature;
import dev.madebyfelipe.iceagesurvival.entity.PrehistoricCreature;
import dev.madebyfelipe.iceagesurvival.registry.ModEntities;
import dev.madebyfelipe.iceagesurvival.species.MountProfile;
import dev.madebyfelipe.iceagesurvival.species.Species;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Etapa 7: sela, controle da montaria e o que a impede. */
@GameTestHolder(IceAgeSurvival.MODID)
@PrefixGameTestTemplate(false)
public class MountTests {
    private static final String EMPTY = "empty";

    private static Player playerAt(GameTestHelper helper, LandCreature near) {
        Player player = helper.makeMockSurvivalPlayer();
        player.setPos(near.position());
        return player;
    }

    /** Inostrancevia domesticado, selado e com afinidade cheia: pronto para montar. */
    private static LandCreature readyToRide(GameTestHelper helper, Player owner) {
        LandCreature inostrancevia = helper.spawnWithNoFreeWill(ModEntities.INOSTRANCEVIA.get(), 1, 2, 1);
        inostrancevia.tame(owner);
        inostrancevia.setAffinity(PrehistoricCreature.MAX_AFFINITY);
        inostrancevia.setSaddled(true);
        return inostrancevia;
    }

    // ---- Dados ----

    /** O voo é decidido no cliente de quem monta; o servidor só aceita com sela e alguém em cima. */
    @GameTest(template = EMPTY)
    public static void flightStateNeedsRiderAndSaddle(GameTestHelper helper) {
        Player owner = PredatorTests.survivalPlayer(helper);
        LandCreature ptero = helper.spawnWithNoFreeWill(ModEntities.PTERANODON.get(), 4, 2, 4);
        ptero.tame(owner);
        ptero.setAffinity(PrehistoricCreature.MAX_AFFINITY);
        ptero.setFlying(true);
        helper.assertFalse(ptero.isFlying(), "sem ninguém em cima não voa");
        ptero.setSaddled(true);
        owner.setPos(ptero.position());
        helper.assertTrue(ptero.ride(owner), "deveria montar");
        ptero.setFlying(true);
        helper.assertTrue(ptero.isFlying() && ptero.isNoGravity(), "montado e selado deveria voar sem gravidade");
        owner.stopRiding();
        helper.assertFalse(ptero.isFlying(), "sem condutor deveria parar de voar");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void tyrannosaurusCanBeSaddled(GameTestHelper helper) {
        Player owner = helper.makeMockSurvivalPlayer();
        LandCreature rex = helper.spawnWithNoFreeWill(ModEntities.TYRANNOSAURUS.get(), 1, 2, 1);
        rex.tame(owner);
        owner.setPos(rex.position());
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SADDLE));
        helper.assertTrue(rex.canBeSaddled(), "T-Rex deveria aceitar sela");
        rex.interact(owner, InteractionHand.MAIN_HAND);
        helper.assertTrue(rex.isSaddled(), "T-Rex deveria ter sido selado");
        helper.succeed();
    }

    /** T-Rex domesticado, selado, virado para +z e montado pelo dono. */
    private static LandCreature mountedRex(GameTestHelper helper, Player owner) {
        return mounted(helper, owner, ModEntities.TYRANNOSAURUS.get());
    }

    private static LandCreature mounted(GameTestHelper helper, Player owner,
                                        net.minecraft.world.entity.EntityType<LandCreature> type) {
        // A mordida acerta o que estiver na frente: um bicho solto de uma cena vizinha roubava o golpe.
        var center = helper.absoluteVec(new net.minecraft.world.phys.Vec3(4, 0, 4));
        helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                new net.minecraft.world.phys.AABB(center, center).inflate(20.0), mob -> true)
                .forEach(net.minecraft.world.entity.Entity::discard);
        LandCreature rex = helper.spawnWithNoFreeWill(type, 4, 0, 4);
        rex.tame(owner);
        rex.setAffinity(PrehistoricCreature.MAX_AFFINITY);
        rex.setSaddled(true);
        rex.setYRot(0.0F);
        rex.yBodyRot = 0.0F;
        owner.setPos(rex.position());
        helper.assertTrue(rex.ride(owner), "deveria montar");
        return rex;
    }

    @GameTest(template = EMPTY, batch = "mount_clear_2")
    public static void riderCommandsTheMountToBite(GameTestHelper helper) {
        Player owner = PredatorTests.survivalPlayer(helper);
        LandCreature rex = mountedRex(helper, owner);
        net.minecraft.world.entity.animal.Pig far = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.PIG, 1, 2, 14);
        Player stranger = helper.makeMockSurvivalPlayer();
        helper.assertFalse(rex.attackAsMount(stranger, far), "quem não conduz não manda morder");
        helper.assertTrue(rex.attackAsMount(owner, far), "a mordida sai mesmo com o alvo longe");
        helper.assertTrue(far.getHealth() == far.getMaxHealth(), "alvo longe demais não deveria ser mordido");
        helper.assertFalse(rex.attackAsMount(owner, null), "segunda mordida no mesmo tick deveria esperar a recarga");

        // Sem ninguém na mira, a mordida pega quem estiver na frente.
        net.minecraft.world.entity.animal.Pig prey = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.PIG, 4, 2, 7);
        helper.runAfterDelay(21, () -> {
            helper.assertTrue(rex.attackAsMount(owner, null), "a recarga deveria ter passado");
            helper.assertTrue(prey.getHealth() < prey.getMaxHealth(), "quem está na frente deveria ser mordido");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, batch = "mount_clear_3")
    public static void bigMountBiteBreaksTheTerrainInFront(GameTestHelper helper) {
        Player owner = PredatorTests.survivalPlayer(helper);
        LandCreature rex = mountedRex(helper, owner);
        helper.setBlock(4, 2, 6, Blocks.DIRT);
        helper.setBlock(4, 3, 7, Blocks.STONE);
        helper.setBlock(3, 4, 6, Blocks.OAK_LOG);
        helper.setBlock(5, 2, 7, Blocks.OBSIDIAN);
        helper.setBlock(5, 3, 6, Blocks.CHEST);
        helper.setBlock(4, 2, 11, Blocks.DIRT);

        helper.assertTrue(rex.attackAsMount(owner, null), "a mordida deveria sair sem alvo");

        helper.assertBlockNotPresent(Blocks.DIRT, 4, 2, 6);
        helper.assertBlockNotPresent(Blocks.STONE, 4, 3, 7);
        // Madeira é a golpes (D44): o tronco leva o primeiro dos dois golpes de gigante.
        helper.assertBlockPresent(Blocks.OAK_LOG, 3, 4, 6);
        helper.assertTrue(dev.madebyfelipe.iceagesurvival.defense.DefenseDamage.hits(helper.getLevel(),
                helper.absolutePos(new BlockPos(3, 4, 6))) == 1, "o tronco deveria levar um golpe");
        helper.assertBlockPresent(Blocks.OBSIDIAN, 5, 2, 7);
        helper.assertBlockPresent(Blocks.CHEST, 5, 3, 6);
        helper.assertBlockPresent(Blocks.DIRT, 4, 2, 11);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void smallMountBiteLeavesTheTerrain(GameTestHelper helper) {
        Player owner = helper.makeMockSurvivalPlayer();
        LandCreature inostrancevia = readyToRide(helper, owner);
        inostrancevia.setYRot(0.0F);
        owner.setPos(inostrancevia.position());
        helper.assertTrue(inostrancevia.ride(owner), "deveria montar");
        helper.setBlock(1, 2, 3, Blocks.DIRT);
        helper.assertTrue(inostrancevia.attackAsMount(owner, null), "a mordida deveria sair sem alvo");
        helper.assertBlockPresent(Blocks.DIRT, 1, 2, 3);
        helper.succeed();
    }

    /** O Inostrancevia montado acerta, sem mira, o Compsognathus baixo à frente e na diagonal; o de trás, não. */
    @GameTest(template = EMPTY, batch = "mount_bite")
    public static void inostranceviaBiteReachesACompyInFront(GameTestHelper helper) {
        Player owner = PredatorTests.survivalPlayer(helper);
        LandCreature inostrancevia = mounted(helper, owner, ModEntities.INOSTRANCEVIA.get());
        LandCreature ahead = helper.spawnWithNoFreeWill(ModEntities.COMPSOGNATHUS.get(), 4, 0, 9);
        LandCreature behind = helper.spawnWithNoFreeWill(ModEntities.COMPSOGNATHUS.get(), 4, 0, 1);
        helper.assertTrue(inostrancevia.attackAsMount(owner, null), "a mordida deveria sair sem alvo");
        helper.assertTrue(ahead.getHealth() < ahead.getMaxHealth(), "Compsognathus 5 blocos à frente não foi mordido");
        helper.assertTrue(behind.getHealth() == behind.getMaxHealth(), "Compsognathus atrás foi mordido");

        LandCreature diagonal = helper.spawnWithNoFreeWill(ModEntities.COMPSOGNATHUS.get(), 7, 0, 8);
        ahead.discard();
        helper.runAfterDelay(21, () -> {
            helper.assertTrue(inostrancevia.attackAsMount(owner, null), "a recarga deveria ter passado");
            helper.assertTrue(diagonal.getHealth() < diagonal.getMaxHealth(), "Compsognathus na diagonal não foi mordido");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY)
    public static void seatComesFromTheSpeciesData(GameTestHelper helper) {
        Player owner = helper.makeMockSurvivalPlayer();
        LandCreature inostrancevia = readyToRide(helper, owner);
        MountProfile mount = inostrancevia.mountProfile().orElseThrow();

        double seat = inostrancevia.getPassengersRidingOffset();
        helper.assertTrue(Math.abs(seat - mount.seatHeight(inostrancevia.getBbHeight())) < 0.01,
                "assento em " + seat + ", esperado " + mount.seatHeight(inostrancevia.getBbHeight()));
        helper.succeed();
    }

    // ---- Selar ----

    @GameTest(template = EMPTY)
    public static void ownerSaddlesWithASaddleInHand(GameTestHelper helper) {
        Player owner = helper.makeMockSurvivalPlayer();
        LandCreature inostrancevia = helper.spawnWithNoFreeWill(ModEntities.INOSTRANCEVIA.get(), 1, 2, 1);
        inostrancevia.tame(owner);
        owner.setPos(inostrancevia.position());
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SADDLE));

        inostrancevia.mobInteract(owner, InteractionHand.MAIN_HAND);

        helper.assertTrue(inostrancevia.isSaddled(), "não selou");
        helper.assertTrue(owner.getItemInHand(InteractionHand.MAIN_HAND).isEmpty(), "a sela não foi consumida");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void wildCreatureRefusesTheSaddle(GameTestHelper helper) {
        LandCreature wild = helper.spawnWithNoFreeWill(ModEntities.INOSTRANCEVIA.get(), 1, 2, 1);
        Player player = playerAt(helper, wild);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SADDLE));

        wild.mobInteract(player, InteractionHand.MAIN_HAND);

        helper.assertTrue(!wild.isSaddled(), "criatura selvagem aceitou sela");
        helper.assertTrue(!wild.canBeRiddenBy(player), "criatura selvagem aceitou ser montada");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void unrideableSpeciesNeverAcceptsARider(GameTestHelper helper) {
        Player owner = helper.makeMockSurvivalPlayer();
        LandCreature raptor = helper.spawnWithNoFreeWill(ModEntities.VELOCIRAPTOR.get(), 1, 2, 1);
        raptor.tame(owner);
        raptor.setAffinity(PrehistoricCreature.MAX_AFFINITY);
        owner.setPos(raptor.position());

        helper.assertTrue(!raptor.canBeSaddled(), "raptor aceita sela");
        raptor.setSaddled(true);
        helper.assertTrue(!raptor.canBeRiddenBy(owner), "raptor aceitou ser montado com a sela forçada");
        helper.assertTrue(!raptor.ride(owner), "raptor deixou montar");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void saddleSurvivesSaveAndLoad(GameTestHelper helper) {
        Player owner = helper.makeMockSurvivalPlayer();
        LandCreature original = readyToRide(helper, owner);

        LandCreature loaded = ModEntities.INOSTRANCEVIA.get().create(helper.getLevel());
        loaded.load(original.saveWithoutId(new CompoundTag()));

        helper.assertTrue(loaded.isSaddled(), "a sela não persistiu");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void saddleDropsOnDeath(GameTestHelper helper) {
        Player owner = helper.makeMockSurvivalPlayer();
        LandCreature inostrancevia = readyToRide(helper, owner);
        inostrancevia.kill();
        helper.assertItemEntityPresent(Items.SADDLE, new BlockPos(1, 2, 1), 3.0);
        helper.succeed();
    }

    // ---- Montar ----

    @GameTest(template = EMPTY)
    public static void ownerRidesASaddledCreature(GameTestHelper helper) {
        Player owner = helper.makeMockSurvivalPlayer();
        LandCreature inostrancevia = readyToRide(helper, owner);
        owner.setPos(inostrancevia.position());

        helper.assertTrue(inostrancevia.canBeRiddenBy(owner), "dono não pode montar");
        helper.assertTrue(inostrancevia.ride(owner), "montaria recusada");
        helper.assertTrue(owner.getVehicle() == inostrancevia, "o jogador não subiu");
        helper.assertTrue(inostrancevia.getControllingPassenger() == owner, "quem monta não está no controle");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void ridingReleasesACreatureToldToStay(GameTestHelper helper) {
        Player owner = helper.makeMockSurvivalPlayer();
        LandCreature inostrancevia = readyToRide(helper, owner);
        owner.setPos(inostrancevia.position());
        inostrancevia.setMovement(Movement.STAY);

        helper.assertTrue(inostrancevia.ride(owner), "montaria recusada");
        helper.assertTrue(inostrancevia.movement() == Movement.FOLLOW && !inostrancevia.isOrderedToSit(),
                "continuou mandada ficar: " + inostrancevia.movement());
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void withoutSaddleTheCreatureRefuses(GameTestHelper helper) {
        Player owner = helper.makeMockSurvivalPlayer();
        LandCreature inostrancevia = helper.spawnWithNoFreeWill(ModEntities.INOSTRANCEVIA.get(), 1, 2, 1);
        inostrancevia.tame(owner);
        inostrancevia.setAffinity(PrehistoricCreature.MAX_AFFINITY);
        owner.setPos(inostrancevia.position());

        helper.assertTrue(!inostrancevia.ride(owner), "montou sem sela");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void lowAffinityRefusesTheRider(GameTestHelper helper) {
        Player owner = helper.makeMockSurvivalPlayer();
        LandCreature inostrancevia = readyToRide(helper, owner);
        owner.setPos(inostrancevia.position());
        inostrancevia.setAffinity(inostrancevia.mountProfile().orElseThrow().minAffinity() - 1.0F);

        helper.assertTrue(!inostrancevia.canBeRiddenBy(owner), "montou com afinidade abaixo do mínimo");
        helper.assertTrue(!inostrancevia.ride(owner), "montaria aceita com afinidade baixa");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void strangerCannotRide(GameTestHelper helper) {
        Player owner = helper.makeMockSurvivalPlayer();
        LandCreature inostrancevia = readyToRide(helper, owner);
        Player stranger = playerAt(helper, inostrancevia);

        helper.assertTrue(!inostrancevia.canBeRiddenBy(stranger), "estranho pode montar");
        helper.assertTrue(!inostrancevia.ride(stranger), "estranho montou");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void onlyOneRiderAtATime(GameTestHelper helper) {
        Player owner = helper.makeMockSurvivalPlayer();
        LandCreature inostrancevia = readyToRide(helper, owner);
        owner.setPos(inostrancevia.position());
        helper.assertTrue(inostrancevia.ride(owner), "montaria recusada");

        // Já ocupada: nem o próprio dono sobe duas vezes, nem um estranho entra na garupa.
        helper.assertTrue(!inostrancevia.ride(owner), "o dono montou duas vezes");
        helper.assertTrue(!inostrancevia.ride(playerAt(helper, inostrancevia)), "aceitou um segundo passageiro");
        helper.assertTrue(inostrancevia.getPassengers().size() == 1, "passageiros: " + inostrancevia.getPassengers().size());
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void knockoutThrowsTheRiderOff(GameTestHelper helper) {
        Player owner = helper.makeMockSurvivalPlayer();
        LandCreature inostrancevia = readyToRide(helper, owner);
        owner.setPos(inostrancevia.position());
        helper.assertTrue(inostrancevia.ride(owner), "montaria recusada");

        inostrancevia.setTorpor(inostrancevia.maxTorpor());

        helper.assertTrue(inostrancevia.isUnconscious(), "não caiu");
        helper.assertTrue(!owner.isPassenger(), "continuou montado numa criatura inconsciente");
        helper.assertTrue(inostrancevia.getControllingPassenger() == null, "criatura inconsciente ainda tem controlador");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void removingTheSaddleThrowsTheRiderOff(GameTestHelper helper) {
        Player owner = helper.makeMockSurvivalPlayer();
        LandCreature inostrancevia = readyToRide(helper, owner);
        owner.setPos(inostrancevia.position());
        helper.assertTrue(inostrancevia.ride(owner), "montaria recusada");

        inostrancevia.setSaddled(false);

        helper.assertTrue(!owner.isPassenger(), "continuou montado sem sela");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void debugTameGivesAUsableCreature(GameTestHelper helper) {
        Player owner = helper.makeMockSurvivalPlayer();
        LandCreature inostrancevia = helper.spawnWithNoFreeWill(ModEntities.INOSTRANCEVIA.get(), 1, 2, 1);
        owner.setPos(inostrancevia.position());
        int wildLevel = inostrancevia.creatureLevel();

        inostrancevia.debugTame(owner);

        helper.assertTrue(inostrancevia.isTame() && inostrancevia.isOwner(owner), "não domesticou para quem chamou");
        helper.assertTrue(inostrancevia.affinity() == PrehistoricCreature.MAX_AFFINITY,
                "afinidade " + inostrancevia.affinity());
        helper.assertTrue(inostrancevia.creatureLevel() > wildLevel, "sem os níveis bônus da domesticação perfeita");
        helper.assertTrue(inostrancevia.torpor() == 0 && !inostrancevia.isUnconscious(), "ficou inconsciente");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void setCreatureLevelRerollsTheStats(GameTestHelper helper) {
        LandCreature inostrancevia = helper.spawnWithNoFreeWill(ModEntities.INOSTRANCEVIA.get(), 1, 2, 1);
        inostrancevia.setCreatureLevel(150);
        helper.assertTrue(inostrancevia.creatureLevel() == 150, "nível " + inostrancevia.creatureLevel());
        helper.assertTrue(inostrancevia.getHealth() == inostrancevia.getMaxHealth(), "não veio com a vida cheia");
        helper.assertTrue(inostrancevia.torpor() <= inostrancevia.maxTorpor(), "torpor acima do novo máximo");
        helper.succeed();
    }
}
