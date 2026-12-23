package dev.madebyfelipe.iceagesurvival.gametest;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.core.ecology.TailClub;
import dev.madebyfelipe.iceagesurvival.entity.LandCreature;
import dev.madebyfelipe.iceagesurvival.registry.ModEffects;
import dev.madebyfelipe.iceagesurvival.registry.ModEntities;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** O comportamento que a paleontologia sustenta ({@code docs/design/paleontologia.md}), visto em ação. */
@GameTestHolder(IceAgeSurvival.MODID)
@PrefixGameTestTemplate(false)
public class RealBehaviorTests {
    private static final String ARENA = "arena";
    private static final String DAY = "raptor_day";
    private static long savedTime;

    @BeforeBatch(batch = DAY)
    public static void noon(ServerLevel level) {
        savedTime = level.getDayTime();
        level.setDayTime(6_000L);
    }

    @AfterBatch(batch = DAY)
    public static void restoreTime(ServerLevel level) {
        level.setDayTime(savedTime);
    }

    private static Player survivalPlayer(GameTestHelper helper, double x, double z) {
        Player player = PredatorTests.survivalPlayer(helper);
        player.moveTo(helper.absoluteVec(new Vec3(x, 0, z)));
        return player;
    }

    // ---- Velocidade ----

    @GameTest(template = ARENA, batch = "run_rex", timeoutTicks = 100)
    public static void tyrannosaurusRunsAtItsRealSpeed(GameTestHelper helper) {
        runs(helper, ModEntities.TYRANNOSAURUS.get());
    }

    @GameTest(template = ARENA, batch = "run_raptor", timeoutTicks = 100)
    public static void velociraptorRunsAtItsRealSpeed(GameTestHelper helper) {
        runs(helper, ModEntities.VELOCIRAPTOR.get());
    }

    @GameTest(template = ARENA, batch = "run_stego", timeoutTicks = 100)
    public static void stegosaurusRunsAtItsRealSpeed(GameTestHelper helper) {
        runs(helper, ModEntities.STEGOSAURUS.get());
    }

    /** Solta numa reta plana, no máximo dela, corre os m/s da ficha. */
    private static void runs(GameTestHelper helper, EntityType<LandCreature> type) {
        HuntTests.clearStrays(helper);
        LandCreature runner = helper.spawn(type, 12, 0, 2);
        runner.goalSelector.removeAllGoals(goal -> true);
        runner.targetSelector.removeAllGoals(goal -> true);
        runner.setYRot(0.0F);
        double expected = runner.species().orElseThrow().movement().run();
        Vec3 finish = helper.absoluteVec(new Vec3(12.5, 0, 40));
        Vec3[] last = new Vec3[1];
        double[] run = new double[2];
        helper.onEachTick(() -> {
            runner.getMoveControl().setWantedPosition(finish.x, finish.y, finish.z, 1.0);
            if (last[0] != null && helper.getTick() > 10) {
                run[0] += runner.position().subtract(last[0]).horizontalDistance();
                run[1]++;
            }
            last[0] = runner.position();
            if (run[1] >= 12) {
                double speed = run[0] / run[1] * 20.0;
                helper.assertTrue(Math.abs(speed - expected) < expected * 0.1,
                        String.format("corre %.2f m/s; a ficha diz %.2f", speed, expected));
                helper.succeed();
            }
        });
    }

    /** Na água o Spinosaurus alcança quem nada (uma pessoa, no máximo 5,6 m/s), embora em terra corra menos. */
    @GameTest(template = ARENA, batch = "swim_spino", timeoutTicks = 100, setupTicks = HuntTests.CHUNK_SETUP_TICKS)
    public static void spinosaurusSwimsFasterThanAPerson(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        BaryonyxTests.tank(helper, 9, 15, 1, 23, 6);
        LandCreature swimmer = helper.spawn(ModEntities.SPINOSAURUS.get(), 12, 3, 4);
        swimmer.goalSelector.removeAllGoals(goal -> true);
        swimmer.targetSelector.removeAllGoals(goal -> true);
        swimmer.setYRot(0.0F);
        Vec3 finish = helper.absoluteVec(new Vec3(12.5, 3, 40));
        Vec3[] last = new Vec3[1];
        double[] fastest = {0.0};
        helper.onEachTick(() -> {
            swimmer.getMoveControl().setWantedPosition(finish.x, swimmer.getY(), finish.z, 1.0);
            if (last[0] != null) {
                fastest[0] = Math.max(fastest[0], swimmer.position().subtract(last[0]).horizontalDistance() * 20.0);
            }
            last[0] = swimmer.position();
        });
        helper.runAtTickTime(50, () -> {
            helper.assertTrue(fastest[0] > 5.8 && fastest[0] < 7.2, String.format("nada a %.2f m/s", fastest[0]));
            helper.succeed();
        });
    }

    // ---- Sono ----

    /** De dia o raptor dorme; quem passa andando o acorda, quem passa agachado não. */
    @GameTest(template = ARENA, batch = DAY, timeoutTicks = 600)
    public static void footstepsWakeTheSleepingRaptor(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature raptor = helper.spawn(ModEntities.VELOCIRAPTOR.get(), 12, 0, 12);
        raptor.setTicksSinceMeal(0);
        Player player = survivalPlayer(helper, 12.5, 23.0);
        player.setShiftKeyDown(true);
        int[] asleepAt = {-1};
        helper.onEachTick(() -> {
            int now = (int) helper.getTick();
            if (asleepAt[0] < 0) {
                asleepAt[0] = raptor.isResting() ? now : -1;
                return;
            }
            int since = now - asleepAt[0];
            if (since < 60) {
                // Agachado, de um lado para o outro a 4 blocos.
                player.moveTo(raptor.getX() - 3.0 + since * 0.1, raptor.getY(), raptor.getZ() + 4.0);
                helper.assertTrue(raptor.isResting(), "acordou com alguém agachado");
                return;
            }
            player.setShiftKeyDown(false);
            player.moveTo(raptor.getX() + 3.0 - (since - 60) % 40 * 0.2, player.getY(), raptor.getZ() + 4.0);
            if (!raptor.isResting()) {
                helper.succeed();
            }
        });
    }

    // ---- Ataque e defesa ----

    /** O Allosaurus morde e abre distância enquanto a presa sangra. */
    @GameTest(template = ARENA, batch = "allo_hit_and_run", timeoutTicks = 400)
    public static void allosaurusBitesAndBacksOff(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature hunter = helper.spawn(ModEntities.ALLOSAURUS.get(), 12, 0, 6);
        LandCreature prey = helper.spawnWithNoFreeWill(ModEntities.STEGOSAURUS.get(), 12, 0, 14);
        prey.setNoAi(true);
        hunter.setTarget(prey);
        double[] atBite = {-1.0};
        helper.succeedWhen(() -> {
            helper.assertTrue(prey.hasEffect(ModEffects.BLEEDING.get()), "a mordida não cortou");
            helper.assertTrue(hunter.backingOff() || atBite[0] >= 0.0, "não recuou");
            if (atBite[0] < 0.0) {
                atBite[0] = hunter.distanceTo(prey);
            }
            helper.assertTrue(hunter.distanceTo(prey) > atBite[0] + 2.0, "continua em cima da presa");
        });
    }

    /** Sem fome, o Allosaurus nem chega perto; faminto, insiste, e os espinhos da cauda furam. */
    @GameTest(template = ARENA, batch = "stego_thagomizer", timeoutTicks = 500)
    public static void stegosaurusMeetsTheAllosaurusWithItsTail(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature stegosaurus = helper.spawn(ModEntities.STEGOSAURUS.get(), 12, 0, 12);
        LandCreature hunter = helper.spawn(ModEntities.ALLOSAURUS.get(), 12, 0, 20);
        hunter.setTicksSinceMeal(20L * 3600);
        helper.succeedWhen(() -> {
            helper.assertTrue(hunter.hasEffect(ModEffects.BLEEDING.get()), "os espinhos não acertaram o caçador; ângulo "
                    + TailClub.angleFromRear(stegosaurus.getYRot(), hunter.getX() - stegosaurus.getX(),
                    hunter.getZ() - stegosaurus.getZ()));
        });
    }

    /** Alimentado, o T-Rex encara quem chega perto antes de atacar: não sai à caça dele. */
    @GameTest(template = ARENA, batch = "rex_warns", timeoutTicks = 200)
    public static void theFedTyrannosaurusWarnsFirst(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature rex = helper.spawn(ModEntities.TYRANNOSAURUS.get(), 12, 0, 4);
        rex.setTicksSinceMeal(0);
        Player player = survivalPlayer(helper, 12.5, 18.5);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
        player.setHealth(200.0F);
        helper.succeedWhen(() -> {
            helper.assertTrue(rex.getTarget() == null, "saiu à caça de barriga cheia");
            helper.assertTrue(rex.confronting() == player, "não encarou o intruso");
        });
    }
}
