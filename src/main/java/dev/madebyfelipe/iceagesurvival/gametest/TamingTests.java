package dev.madebyfelipe.iceagesurvival.gametest;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.entity.CaptureNet;
import dev.madebyfelipe.iceagesurvival.entity.LandCreature;
import dev.madebyfelipe.iceagesurvival.entity.TestCreature;
import dev.madebyfelipe.iceagesurvival.entity.TranqArrow;
import dev.madebyfelipe.iceagesurvival.registry.ModEntities;
import dev.madebyfelipe.iceagesurvival.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(IceAgeSurvival.MODID)
@PrefixGameTestTemplate(false)
public class TamingTests {
    private static final String EMPTY = "empty";

    private static TestCreature spawn(GameTestHelper helper) {
        return helper.spawnWithNoFreeWill(ModEntities.TEST_CREATURE.get(), 1, 2, 1);
    }

    /** Criatura derrubada pelo jogador, que passa a ser quem a domestica. */
    private static TestCreature knockedOutBy(GameTestHelper helper, Player tamer) {
        TestCreature creature = spawn(helper);
        creature.addTorpor(creature.maxTorpor(), tamer);
        return creature;
    }

    // ---- Postura ----

    @GameTest(template = EMPTY)
    public static void torporBelowMaxDoesNotKnockOut(GameTestHelper helper) {
        TestCreature creature = spawn(helper);
        creature.addTorpor(creature.maxTorpor() / 2);
        helper.assertTrue(!creature.isUnconscious(), "caiu com metade do torpor");
        helper.assertTrue(Math.abs(creature.torporFraction() - 0.5F) < 0.01F, "fração de torpor: " + creature.torporFraction());
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void fullTorporKnocksOut(GameTestHelper helper) {
        TestCreature creature = spawn(helper);
        creature.addTorpor(creature.maxTorpor());
        helper.assertTrue(creature.isUnconscious(), "não caiu com torpor máximo");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void unconsciousCreatureCannotBeMoved(GameTestHelper helper) {
        TestCreature creature = spawn(helper);
        creature.setDeltaMovement(0.4, 0.0, 0.4);
        creature.addTorpor(creature.maxTorpor());

        helper.assertTrue(creature.getDeltaMovement().horizontalDistanceSqr() == 0, "manteve o impulso ao cair");
        helper.assertTrue(!creature.isPushable(), "continua empurrável");
        creature.knockback(1.0, 1.0, 0.0);
        helper.assertTrue(creature.getDeltaMovement().horizontalDistanceSqr() == 0, "sofreu recuo inconsciente");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void torporDecaysUntilCreatureWakes(GameTestHelper helper) {
        TestCreature creature = spawn(helper);
        creature.addTorpor(creature.maxTorpor());
        creature.setTorpor(0.1);
        helper.assertTrue(creature.isUnconscious(), "acordou antes do torpor zerar");
        helper.succeedWhen(() -> helper.assertTrue(!creature.isUnconscious() && creature.torpor() == 0, "ainda inconsciente"));
    }

    @GameTest(template = EMPTY)
    public static void tamedCreatureIgnoresTorpor(GameTestHelper helper) {
        TestCreature creature = spawn(helper);
        creature.tame(helper.makeMockSurvivalPlayer());
        creature.addTorpor(creature.maxTorpor());
        helper.assertTrue(!creature.isUnconscious() && creature.torpor() == 0, "criatura domesticada acumulou torpor");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void tranqArrowAppliesTorpor(GameTestHelper helper) {
        TestCreature creature = spawn(helper);
        // A área de teste tem teto de barreira logo acima; a flecha precisa nascer abaixo dele.
        Vec3 above = creature.position().add(0, 1.5, 0);
        TranqArrow arrow = new TranqArrow(helper.getLevel(), above.x, above.y, above.z,
                new ItemStack(ModItems.TRANQ_ARROW.get()), null);
        arrow.shoot(0, -1, 0, 1.5F, 0);
        helper.getLevel().addFreshEntity(arrow);
        helper.succeedWhen(() -> helper.assertTrue(creature.torpor() > 0, "flecha não aplicou torpor"));
    }

    @GameTest(template = EMPTY)
    public static void powerEnchantmentIncreasesArrowTorpor(GameTestHelper helper) {
        TestCreature plain = helper.spawnWithNoFreeWill(ModEntities.TEST_CREATURE.get(), 0, 2, 1);
        TestCreature boosted = helper.spawnWithNoFreeWill(ModEntities.TEST_CREATURE.get(), 2, 2, 1);
        ItemStack bow = new ItemStack(Items.BOW);
        bow.enchant(Enchantments.POWER_ARROWS, 5);
        for (var entry : new Object[][] {{plain, null}, {boosted, bow}}) {
            TestCreature target = (TestCreature) entry[0];
            Vec3 above = target.position().add(0, 1.5, 0);
            TranqArrow arrow = new TranqArrow(helper.getLevel(), above.x, above.y, above.z,
                    new ItemStack(ModItems.TRANQ_ARROW.get()), (ItemStack) entry[1]);
            arrow.shoot(0, -1, 0, 1.5F, 0);
            helper.getLevel().addFreshEntity(arrow);
        }
        helper.succeedWhen(() -> {
            helper.assertTrue(plain.torpor() > 0, "flecha comum não aplicou torpor");
            helper.assertTrue(boosted.torpor() > 0, "flecha com Força não aplicou torpor");
            helper.assertTrue(boosted.torpor() > plain.torpor() * 2.0,
                    "Força V não aumentou o torpor: " + boosted.torpor() + " vs " + plain.torpor());
        });
    }

    // ---- Inventário ----

    @GameTest(template = EMPTY)
    public static void wildInventoryStaysClosed(GameTestHelper helper) {
        Player tamer = helper.makeMockSurvivalPlayer();
        TestCreature creature = spawn(helper);
        helper.assertTrue(!creature.canAccessInventory(tamer), "inventário de criatura acordada acessível");
        creature.addTorpor(creature.maxTorpor(), tamer);
        helper.assertTrue(!creature.canAccessInventory(tamer), "a captura não passa pelo inventário");
        creature.setTorpor(0);
        helper.assertTrue(creature.tamerUUID() == null, "levantar não liberou a criatura");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void tamedInventoryIsOwnerOnly(GameTestHelper helper) {
        Player owner = helper.makeMockSurvivalPlayer();
        TestCreature creature = spawn(helper);
        creature.tame(owner);
        helper.assertTrue(creature.canAccessInventory(owner), "dono sem acesso");
        helper.assertTrue(!creature.canAccessInventory(helper.makeMockSurvivalPlayer()), "estranho com acesso");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void awakeCreatureDoesNotEatFromInventory(GameTestHelper helper) {
        TestCreature creature = spawn(helper);
        creature.inventory().addItem(new ItemStack(Items.CARROT, 8));
        helper.runAfterDelay(45, () -> {
            helper.assertTrue(creature.inventory().countItem(Items.CARROT) == 8, "criatura acordada comeu");
            helper.succeed();
        });
    }

    // ---- Captura ----

    /** Quem captura precisa estar no mundo, perto da criatura. */
    private static ServerPlayer captor(GameTestHelper helper) {
        ServerPlayer player = PredatorTests.survivalPlayer(helper);
        player.moveTo(helper.absoluteVec(new Vec3(2.5, 2, 2.5)));
        return player;
    }

    /** Sem rede, a caída se levanta ao fim da janela da espécie (12 s na criatura de teste). */
    @GameTest(template = EMPTY, timeoutTicks = 320)
    public static void withoutANetTheDownedCreatureGetsUp(GameTestHelper helper) {
        TestCreature creature = knockedOutBy(helper, helper.makeMockSurvivalPlayer());
        helper.runAfterDelay(180, () -> helper.assertTrue(creature.isUnconscious(), "levantou cedo demais"));
        helper.runAfterDelay(290, () -> {
            helper.assertTrue(!creature.isUnconscious() && !creature.isTame(), "continua no chão");
            helper.succeed();
        });
    }

    /** De pé ela não é presa; no chão, a rede prende e a captura se completa sozinha com quem a lançou por perto. */
    @GameTest(template = EMPTY, batch = "capture_complete", timeoutTicks = 260)
    public static void aNettedCreatureIsCapturedForWhoeverDownedIt(GameTestHelper helper) {
        ServerPlayer captor = captor(helper);
        TestCreature creature = spawn(helper);
        int wildLevel = creature.creatureLevel();
        helper.assertTrue(!creature.throwNet(captor), "prendeu uma criatura de pé");
        creature.addTorpor(creature.maxTorpor(), captor);
        for (int i = 0; i < 3; i++) {
            helper.assertTrue(creature.throwNet(captor), "a rede " + (i + 1) + " não prendeu");
        }
        helper.assertTrue(!creature.throwNet(captor), "aceitou uma quarta rede");
        helper.assertTrue(creature.nets() == 3, "redes: " + creature.nets());
        // Segura o cabo o tempo todo, como o clique segurado faria.
        helper.onEachTick(() -> {
            if (!creature.isTame()) {
                creature.mobInteract(captor, InteractionHand.MAIN_HAND);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(creature.isTame(), "ainda não capturada: " + creature.tamingProgress());
            helper.assertTrue(captor.getUUID().equals(creature.getOwnerUUID()), "dono errado");
            helper.assertTrue(!creature.isUnconscious() && creature.torpor() == 0 && creature.nets() == 0,
                    "continua presa ou no chão");
            helper.assertTrue(creature.creatureLevel() == wildLevel + wildLevel / 2,
                    "nível " + creature.creatureLevel() + " a partir de " + wildLevel);
            captor.discard();
        });
    }

    /** Longe de quem a prendeu, a captura não avança. */
    @GameTest(template = EMPTY, batch = "capture_far")
    public static void theCaptureStallsWithoutTheCaptor(GameTestHelper helper) {
        TestCreature creature = spawn(helper);
        Player absent = helper.makeMockSurvivalPlayer();
        creature.addTorpor(creature.maxTorpor(), absent);
        helper.assertTrue(creature.throwNet(absent), "a rede não prendeu");
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(creature.tamingProgress() == 0.0F && !creature.isTame(),
                    "avançou sozinha: " + creature.tamingProgress());
            helper.succeed();
        });
    }

    /** Apanhar no chão estraga o vínculo: menos níveis de bônus. */
    @GameTest(template = EMPTY, batch = "capture_damage")
    public static void hurtingADownedCreatureCostsBonusLevels(GameTestHelper helper) {
        ServerPlayer captor = captor(helper);
        TestCreature creature = knockedOutBy(helper, captor);
        helper.assertTrue(creature.capture().effectiveness() == 1.0, "vínculo já começou estragado");
        creature.hurt(helper.getLevel().damageSources().playerAttack(captor), creature.getMaxHealth() * 0.4F);
        helper.assertTrue(creature.capture().effectiveness() < 0.7, "vínculo " + creature.capture().effectiveness());
        captor.discard();
        helper.succeed();
    }

    /** Bater tira postura: antes de matar, uma sequência de golpes de mão derruba. */
    @GameTest(template = EMPTY, batch = "capture_posture")
    public static void playerHitsBreakThePostureBeforeKilling(GameTestHelper helper) {
        ServerPlayer captor = captor(helper);
        TestCreature creature = spawn(helper);
        creature.setHealth(creature.getMaxHealth());
        for (int i = 0; i < 9 && !creature.isUnconscious(); i++) {
            creature.invulnerableTime = 0;
            creature.hurt(helper.getLevel().damageSources().playerAttack(captor), creature.getMaxHealth() * 0.1F);
        }
        helper.assertTrue(creature.isAlive() && creature.isUnconscious(),
                "não caiu: postura " + creature.torporFraction() + ", vida " + creature.getHealth());
        helper.assertTrue(captor.getUUID().equals(creature.tamerUUID()), "caiu sem ser de ninguém");
        captor.discard();
        helper.succeed();
    }

    /** A rede leve não segura um Alossauro; a de contenção, sim. */
    @GameTest(template = "arena", batch = "capture_net_size", timeoutTicks = 120)
    public static void aLargeAnimalNeedsTheContainmentNet(GameTestHelper helper) {
        ServerPlayer captor = PredatorTests.survivalPlayer(helper);
        captor.moveTo(helper.absoluteVec(new Vec3(8.5, 1, 4.5)));
        LandCreature allosaurus = helper.spawnWithNoFreeWill(ModEntities.ALLOSAURUS.get(), 8, 1, 9);
        allosaurus.addTorpor(allosaurus.maxTorpor(), captor);
        throwAt(helper, captor, allosaurus, new ItemStack(ModItems.CAPTURE_NET.get()));
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(allosaurus.nets() == 0, "a rede de fibra segurou um Alossauro");
            throwAt(helper, captor, allosaurus, new ItemStack(ModItems.CONTAINMENT_NET.get()));
        });
        helper.runAfterDelay(45, () -> {
            helper.assertTrue(allosaurus.nets() == 1, "a rede de contenção não prendeu: " + allosaurus.nets());
            captor.discard();
            helper.succeed();
        });
    }

    private static void throwAt(GameTestHelper helper, ServerPlayer thrower, LandCreature target, ItemStack net) {
        CaptureNet thrown = new CaptureNet(helper.getLevel(), thrower);
        thrown.setItem(net);
        Vec3 aim = target.getBoundingBox().getCenter().subtract(thrown.position());
        thrown.shoot(aim.x, aim.y + 0.2, aim.z, 1.35F, 0.0F);
        helper.getLevel().addFreshEntity(thrown);
    }

    @GameTest(template = EMPTY, batch = "capture_save")
    public static void captureStateAndInventorySurviveSaveAndLoad(GameTestHelper helper) {
        ServerPlayer tamer = captor(helper);
        TestCreature original = knockedOutBy(helper, tamer);
        original.throwNet(tamer);
        original.throwNet(tamer);
        original.inventory().addItem(new ItemStack(Items.BEETROOT, 8));

        helper.runAfterDelay(30, () -> {
            TestCreature loaded = ModEntities.TEST_CREATURE.get().create(helper.getLevel());
            loaded.load(original.saveWithoutId(new CompoundTag()));

            helper.assertTrue(loaded.isUnconscious(), "a queda não persistiu");
            helper.assertTrue(loaded.torpor() == original.torpor(), "a postura não persistiu");
            helper.assertTrue(loaded.nets() == 2, "as redes não persistiram: " + loaded.nets());
            helper.assertTrue(loaded.tamingProgress() > 0
                            && Math.abs(loaded.tamingProgress() - original.capture().progress()) < 1.0E-4,
                    "progresso não persistiu: " + loaded.tamingProgress());
            helper.assertTrue(loaded.inventory().countItem(Items.BEETROOT) == 8, "inventário não persistiu");
            helper.assertTrue(tamer.getUUID().equals(loaded.tamerUUID()), "quem derrubou não persistiu");
            tamer.discard();
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY)
    public static void inventoryDropsOnDeath(GameTestHelper helper) {
        TestCreature creature = spawn(helper);
        creature.inventory().addItem(new ItemStack(Items.CARROT, 5));
        creature.kill();
        helper.assertItemEntityPresent(Items.CARROT, new BlockPos(1, 2, 1), 3.0);
        helper.succeed();
    }

    // ---- Corpo ----

    @GameTest(template = EMPTY)
    public static void largeSpeciesStepUpFullBlocks(GameTestHelper helper) {
        LandCreature inostrancevia = helper.spawnWithNoFreeWill(ModEntities.INOSTRANCEVIA.get(), 1, 2, 1);
        helper.assertTrue(inostrancevia.maxUpStep() >= 1.0F, "Inostrancevia não sobe um bloco");
        TestCreature small = spawn(helper);
        helper.assertTrue(small.maxUpStep() == 0.6F, "criatura pequena com degrau alterado");
        helper.succeed();
    }

    /** O localizador guarda a criatura domesticada com o dono certo, segue a posição e esquece a morta. */
    @GameTest(template = EMPTY)
    public static void locatorListsOwnedCreatures(GameTestHelper helper) {
        Player owner = helper.makeMockSurvivalPlayer();
        TestCreature creature = spawn(helper);
        creature.tame(owner);
        dev.madebyfelipe.iceagesurvival.world.CreatureLocator.update(creature);
        var server = helper.getLevel().getServer();
        var mine = dev.madebyfelipe.iceagesurvival.world.CreatureLocator.ownedBy(server, owner.getUUID());
        helper.assertTrue(mine.stream().anyMatch(entry -> entry.creature().equals(creature.getUUID())
                        && entry.pos().equals(creature.blockPosition())), "a criatura domesticada deveria estar na lista do dono");
        helper.assertTrue(dev.madebyfelipe.iceagesurvival.world.CreatureLocator.ownedBy(server, java.util.UUID.randomUUID())
                .stream().noneMatch(entry -> entry.creature().equals(creature.getUUID())), "nem na de outro jogador");
        creature.kill();
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(dev.madebyfelipe.iceagesurvival.world.CreatureLocator.ownedBy(server, owner.getUUID())
                    .stream().noneMatch(entry -> entry.creature().equals(creature.getUUID())), "morta, sai da lista");
            helper.succeed();
        });
    }

    /** Ferida, a domesticada aceita a comida da espécie da mão do dono e se cura com ela, sem esperar a fome. */
    @GameTest(template = EMPTY)
    public static void ownerHealsTamedCreatureWithItsFood(GameTestHelper helper) {
        Player owner = helper.makeMockSurvivalPlayer();
        TestCreature creature = spawn(helper);
        creature.tame(owner);
        creature.setHealth(creature.getMaxHealth() * 0.2F);
        owner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.CARROT, 4));
        float before = creature.getHealth();
        creature.mobInteract(owner, net.minecraft.world.InteractionHand.MAIN_HAND);
        float afterFirst = creature.getHealth();
        helper.assertTrue(afterFirst > before, "a cenoura não curou");
        helper.assertTrue(owner.getMainHandItem().getCount() == 3, "a porção não foi gasta");
        helper.runAfterDelay(15, () -> {
            // Ferida, não espera o intervalo da fome (30 s): come de novo meio segundo depois.
            creature.mobInteract(owner, net.minecraft.world.InteractionHand.MAIN_HAND);
            helper.assertTrue(creature.getHealth() > afterFirst, "ferida, deveria aceitar outra porção logo");
            helper.succeed();
        });
    }

    /** Domesticada e ferida, come sozinha a comida que estiver no inventário dela. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void tamedCreatureEatsFromInventoryToHeal(GameTestHelper helper) {
        TestCreature creature = spawn(helper);
        creature.tame(helper.makeMockPlayer());
        creature.setHealth(creature.getMaxHealth() * 0.2F);
        creature.inventory().addItem(new ItemStack(Items.CARROT, 8));
        float before = creature.getHealth();
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(creature.getHealth() > before, "não se curou com a comida do inventário");
            helper.assertTrue(creature.inventory().countItem(Items.CARROT) < 8, "não comeu do inventário");
            helper.succeed();
        });
    }
}
