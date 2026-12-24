package dev.madebyfelipe.iceagesurvival.gametest;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.core.command.Movement;
import dev.madebyfelipe.iceagesurvival.core.firearms.Firearm;
import dev.madebyfelipe.iceagesurvival.core.hunted.Wind;
import dev.madebyfelipe.iceagesurvival.entity.LandCreature;
import dev.madebyfelipe.iceagesurvival.hunted.Awareness;
import dev.madebyfelipe.iceagesurvival.hunted.Noise;
import dev.madebyfelipe.iceagesurvival.hunted.Quarry;
import dev.madebyfelipe.iceagesurvival.item.DungItem;
import dev.madebyfelipe.iceagesurvival.registry.ModEntities;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** A caçada à pessoa: faro com o vento, esterco, perder de vista e procurar, seguir o rastro, vir ver o barulho. */
@GameTestHolder(IceAgeSurvival.MODID)
@PrefixGameTestTemplate(false)
public class HuntedTests {
    private static final String ARENA = "arena";
    private static final long STARVING = 20L * 60 * 60;

    private static Player person(GameTestHelper helper, Vec3 at) {
        Player player = helper.makeMockSurvivalPlayer();
        Vec3 pos = helper.absoluteVec(at);
        player.moveTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
        return player;
    }

    /** De costas para a pessoa, só o faro serve: a favor do vento a encontra, contra não; o esterco a esconde. */
    @GameTest(template = ARENA, batch = "hunted_wind", setupTicks = HuntTests.CHUNK_SETUP_TICKS)
    public static void theWindCarriesTheScent(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        Player player = person(helper, new Vec3(12.5, 1, 12.5));
        long time = helper.getLevel().getGameTime();
        Vec3 blows = Vec3.directionFromRotation(0.0F, (float) Wind.heading(time));
        LandCreature hunter = helper.spawnWithNoFreeWill(ModEntities.ALLOSAURUS.get(), 12, 1, 12);
        hunter.setNoAi(true);
        double wind = Wind.strength(time, false);
        double reach = hunter.huntRadius();
        // Entre o que o faro alcança contra o vento e a favor dele.
        double middle = reach * (0.4 + 0.4 * wind * ((1.0 - 0.4) - (0.4 - 0.12)) / 2.0) + hunter.getBbWidth() / 2.0;
        stand(hunter, player, blows.scale(middle));
        helper.assertTrue(Awareness.notices(hunter, player, false), "a favor do vento não farejou a " + middle);
        stand(hunter, player, blows.scale(-middle));
        helper.assertFalse(Awareness.notices(hunter, player, false), "farejou contra o vento a " + middle);
        stand(hunter, player, blows.scale(middle));
        DungItem.smear(helper.getLevel(), player, 200);
        helper.assertFalse(Awareness.notices(hunter, player, false), "o esterco não escondeu o cheiro");
        hunter.discard();
        helper.succeed();
    }

    /** Põe o caçador a esse passo da pessoa, olhando para o outro lado. */
    private static void stand(LandCreature hunter, Player player, Vec3 offset) {
        Vec3 at = player.position().add(offset);
        float away = (float) Math.toDegrees(Math.atan2(-offset.x, offset.z));
        hunter.moveTo(at.x, at.y, at.z, away, 0.0F);
        hunter.setYHeadRot(away);
    }

    /** A pessoa some: o predador larga o alvo, guarda onde a viu e vai até lá. */
    @GameTest(template = ARENA, batch = "hunted_search", timeoutTicks = 400, setupTicks = HuntTests.CHUNK_SETUP_TICKS)
    public static void aPredatorThatLosesYouSearchesTheLastPlace(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature hunter = helper.spawn(ModEntities.VELOCIRAPTOR.get(), 3, 1, 3);
        hunter.setTicksSinceMeal(STARVING);
        Player player = person(helper, new Vec3(19.5, 1, 19.5));
        Vec3 last = player.position();
        hunter.setTarget(player);
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(hunter.getTarget() == player, "largou a pessoa à vista");
            player.moveTo(last.x + 400, last.y, last.z);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(hunter.getTarget() == null, "ainda persegue quem sumiu");
            helper.assertTrue(hunter.awareness().searching(), "não procura");
            helper.assertTrue(hunter.position().distanceTo(last) < 5.0, "não foi ao último lugar: a "
                    + hunter.position().distanceTo(last));
        });
    }

    /** O focinho acha o rastro e o segue até o fim dele. */
    @GameTest(template = ARENA, batch = "hunted_trail", timeoutTicks = 500, setupTicks = HuntTests.CHUNK_SETUP_TICKS)
    public static void theTrailLeadsToYou(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature hunter = helper.spawn(ModEntities.VELOCIRAPTOR.get(), 3, 1, 3);
        hunter.setTicksSinceMeal(STARVING);
        Player player = person(helper, new Vec3(400, 1, 400));
        long now = helper.getLevel().getGameTime();
        Vec3[] steps = {new Vec3(5, 1, 6), new Vec3(5, 1, 11), new Vec3(6, 1, 16), new Vec3(11, 1, 19), new Vec3(16, 1, 20),
                new Vec3(20, 1, 20)};
        for (int i = 0; i < steps.length; i++) {
            Quarry.of(player).trail().leave(helper.absoluteVec(steps[i]), now - 60 + i * 10L, false);
        }
        hunter.awareness().follow(new Awareness.Clue(helper.absoluteVec(steps[0]), Vec3.ZERO, Awareness.Sense.SCENTED, now,
                player));
        Vec3 end = helper.absoluteVec(steps[steps.length - 1]);
        helper.succeedWhen(() -> helper.assertTrue(hunter.position().distanceTo(end) < 4.5,
                "não seguiu o rastro até o fim: faltam " + hunter.position().distanceTo(end)));
    }

    /** Na trégua ninguém começa a caçada, a não ser que a pessoa esteja quase encostada; ferido, o bicho revida. */
    @GameTest(template = ARENA, batch = "hunted_respite", setupTicks = HuntTests.CHUNK_SETUP_TICKS)
    public static void duringTheRespiteNobodyBegins(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature hunter = helper.spawnWithNoFreeWill(ModEntities.VELOCIRAPTOR.get(), 3, 1, 3);
        Player player = person(helper, new Vec3(20.5, 1, 20.5));
        Quarry quarry = Quarry.of(player);
        quarry.pace(true);
        quarry.dread().rest(60);
        helper.assertFalse(quarry.mayBegin(hunter, player), "começou no meio da trégua");
        helper.assertFalse(quarry.mayPounce(), "bote no meio da trégua");
        hunter.setLastHurtByMob(player);
        helper.assertTrue(quarry.mayBegin(hunter, player), "ferido, não revidou");
        hunter.setLastHurtByMob(null);
        hunter.moveTo(player.getX() - 5, player.getY(), player.getZ());
        helper.assertTrue(quarry.mayBegin(hunter, player), "encostado, não atacou");
        hunter.discard();
        helper.succeed();
    }

    /** O tiro chama quem tem fome; o saciado fica onde está, e quem dorme perto acorda. */
    @GameTest(template = ARENA, batch = "hunted_noise", setupTicks = HuntTests.CHUNK_SETUP_TICKS)
    public static void aGunshotBringsTheHungry(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature hungry = helper.spawnWithNoFreeWill(ModEntities.ALLOSAURUS.get(), 4, 1, 4);
        hungry.setTicksSinceMeal(STARVING);
        LandCreature sated = helper.spawnWithNoFreeWill(ModEntities.TYRANNOSAURUS.get(), 18, 1, 5);
        sated.setTicksSinceMeal(0);
        LandCreature asleep = helper.spawnWithNoFreeWill(ModEntities.TRICERATOPS.get(), 12, 1, 19);
        asleep.setResting(true);
        Noise.make(helper.getLevel(), helper.absoluteVec(new Vec3(12, 1, 12)), 56.0, null);
        helper.assertTrue(hungry.awareness().searching(), "o faminto não ouviu o tiro");
        helper.assertFalse(sated.awareness().searching(), "o saciado foi ver o barulho");
        helper.assertFalse(asleep.isResting(), "continuou dormindo com o tiro ao lado");
        hungry.discard();
        sated.discard();
        asleep.discard();
        helper.succeed();
    }

    /** Alguns tiros de arma pesada: o predador solto do porte pedido ouve e vem, e o pequeno não. */
    @GameTest(template = ARENA, batch = "hunted_answer", setupTicks = HuntTests.CHUNK_SETUP_TICKS)
    public static void heavyGunsCallSomethingBig(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        Player player = person(helper, new Vec3(3.5, 2, 3.5));
        Quarry quarry = Quarry.of(player);
        quarry.pace(true);
        quarry.dread().rest(60);
        helper.assertFalse(quarry.mayBegin(hunter, player), "começou no meio da trégua");
        helper.assertFalse(quarry.mayPounce(), "bote no meio da trégua");
        hunter.setLastHurtByMob(player);
        helper.assertTrue(quarry.mayBegin(hunter, player), "ferido, não revidou");
        hunter.setLastHurtByMob(null);
        hunter.moveTo(player.getX() - 5, player.getY(), player.getZ());
        helper.assertTrue(quarry.mayBegin(hunter, player), "encostado, não atacou");
        hunter.discard();
        helper.succeed();
    }

    /** O tiro chama quem tem fome; o saciado fica onde está, e quem dorme perto acorda. */
    @GameTest(template = ARENA, batch = "hunted_noise", setupTicks = HuntTests.CHUNK_SETUP_TICKS)
    public static void aGunshotBringsTheHungry(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature hungry = helper.spawnWithNoFreeWill(ModEntities.ALLOSAURUS.get(), 4, 1, 4);
        hungry.setTicksSinceMeal(STARVING);
        LandCreature sated = helper.spawnWithNoFreeWill(ModEntities.TYRANNOSAURUS.get(), 18, 1, 5);
        sated.setTicksSinceMeal(0);
        LandCreature asleep = helper.spawnWithNoFreeWill(ModEntities.TRICERATOPS.get(), 12, 1, 19);
        asleep.setResting(true);
        Noise.make(helper.getLevel(), helper.absoluteVec(new Vec3(12, 1, 12)), 56.0, null);
        helper.assertTrue(hungry.awareness().searching(), "o faminto não ouviu o tiro");
        helper.assertFalse(sated.awareness().searching(), "o saciado foi ver o barulho");
        helper.assertFalse(asleep.isResting(), "continuou dormindo com o tiro ao lado");
        hungry.discard();
        sated.discard();
        asleep.discard();
        helper.succeed();
    }

    /** Alguns tiros de arma pesada: o predador solto do porte pedido ouve e vem, e o pequeno não. */
    @GameTest(template = ARENA, batch = "hunted_answer", setupTicks = HuntTests.CHUNK_SETUP_TICKS)
    public static void heavyGunsCallSomethingBig(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        net.minecraft.server.level.ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        Vec3 pos = helper.absoluteVec(new Vec3(3.5, 2, 3.5));
        player.moveTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
        Quarry quarry = Quarry.of(player);
        quarry.pace(true);
        quarry.commotion().hush();
        quarry.dread().rest(200);
        LandCreature small = helper.spawnWithNoFreeWill(ModEntities.VELOCIRAPTOR.get(), 10, 2, 10);
        LandCreature big = helper.spawnWithNoFreeWill(ModEntities.ALLOSAURUS.get(), 20, 2, 20);
        big.setTicksSinceMeal(0);
        try {
            for (int second = 0; second < 3; second++) {
                Noise.make(helper.getLevel(), player.position(), Firearm.ANTI_TANK_RIFLE.loudness(), player);
                quarry.stir(helper.getLevel(), player);
            }
            helper.assertTrue(quarry.answer() == null, "dois tiros já chamaram");
            helper.assertFalse(quarry.mayBegin(big, player), "sem barulho bastante, a trégua devia valer");
            for (int second = 0; second < 3; second++) {
                Noise.make(helper.getLevel(), player.position(), Firearm.ANTI_TANK_RIFLE.loudness(), player);
                quarry.stir(helper.getLevel(), player);
            }
            helper.assertTrue(quarry.answer() == big, "quem respondeu foi " + quarry.answer());
            helper.assertTrue(big.awareness().clue() != null, "o Alossauro não vem ver o barulho");
            helper.assertFalse(big.isSated(), "veio de barriga cheia");
            helper.assertTrue(quarry.mayBegin(big, player), "chamado, ainda respeita a trégua");
            helper.assertFalse(quarry.mayBegin(small, player), "o pequeno pegou carona no chamado");
            helper.assertTrue(quarry.commotion().value() < 60.0, "o alvoroço não baixou");
        } finally {
            Quarry.of(player).pace(false);
            quarry.commotion().hush();
            small.discard();
            big.discard();
        }
        helper.succeed();
    }

    /** O bicho grande que anda com a pessoa conta; o que ficou de guarda, não. Com fome, conta mais. */
    @GameTest(template = ARENA, batch = "hunted_tread", setupTicks = HuntTests.CHUNK_SETUP_TICKS)
    public static void aGiantAtYourSideShakesTheGround(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        Player player = person(helper, new Vec3(4.5, 2, 4.5));
        LandCreature rex = helper.spawnWithNoFreeWill(ModEntities.TYRANNOSAURUS.get(), 14, 2, 14);
        rex.debugTame(player);
        rex.setTicksSinceMeal(0);
        double following = stirred(helper, player, rex, Movement.FOLLOW);
        double waiting = stirred(helper, player, rex, Movement.STAY);
        rex.setTicksSinceMeal(30_000);
        helper.assertTrue(rex.isUnderfed(), "um dia sem comer e não tem fome");
        double hungry = stirred(helper, player, rex, Movement.FOLLOW);
        helper.assertTrue(following > 40.0 && following < 60.0, "seguindo, " + following);
        helper.assertTrue(waiting == 0.0, "de guarda, " + waiting);
        helper.assertTrue(hungry > following, "com fome, " + hungry + ", e sem, " + following);

        rex.inventory().addItem(new ItemStack(Items.BEEF, 4));
        rex.eatIfNeeded();
        helper.assertTrue(rex.inventory().countItem(Items.BEEF) == 3 && !rex.isUnderfed(), "não comeu do que carrega");
        rex.discard();
        helper.succeed();
    }

    private static double stirred(GameTestHelper helper, Player player, LandCreature companion, Movement order) {
        companion.setMovement(order);
        Quarry quarry = Quarry.of(player);
        quarry.commotion().hush();
        for (int second = 0; second < 300; second++) {
            quarry.walk(4.0);
            quarry.stir(helper.getLevel(), player);
        }
        return quarry.commotion().value();
    }
}
