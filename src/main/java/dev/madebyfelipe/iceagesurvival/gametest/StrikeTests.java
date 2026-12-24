package dev.madebyfelipe.iceagesurvival.gametest;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.core.combat.StrikeMove;
import dev.madebyfelipe.iceagesurvival.core.combat.StrikeTimeline.Phase;
import dev.madebyfelipe.iceagesurvival.entity.LandCreature;
import dev.madebyfelipe.iceagesurvival.registry.ModEntities;
import dev.madebyfelipe.iceagesurvival.species.Species;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** O golpe com preparo: avisa, dá para sair da frente, um golpe forte o interrompe, e o bando se reveza. */
@GameTestHolder(IceAgeSurvival.MODID)
@PrefixGameTestTemplate(false)
public class StrikeTests {
    private static final String ARENA = "arena";

    private static StrikeMove move(LandCreature creature, String id) {
        return creature.strikes().profile().moves().stream().filter(move -> move.id().equals(id)).findFirst().orElseThrow();
    }

    private static LandCreature raptor(GameTestHelper helper, float z) {
        LandCreature raptor = helper.spawnWithNoFreeWill(ModEntities.VELOCIRAPTOR.get(), 8, 1, 4);
        raptor.moveTo(helper.absoluteVec(new Vec3(8.5, 1, z)));
        face(raptor, helper.absoluteVec(new Vec3(8.5, 1, z + 5)));
        return raptor;
    }

    private static void face(LandCreature creature, Vec3 point) {
        float yaw = (float) Math.toDegrees(Math.atan2(point.z - creature.getZ(), point.x - creature.getX())) - 90.0F;
        creature.setYRot(yaw);
        creature.yBodyRot = yaw;
        creature.yHeadRot = yaw;
    }

    private static Cow victim(GameTestHelper helper, float z) {
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, 8, 1, 6);
        cow.moveTo(helper.absoluteVec(new Vec3(8.5, 1, z)));
        cow.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
        cow.setHealth(200);
        return cow;
    }

    @GameTest(template = ARENA, batch = "strike_telegraph")
    public static void theBiteOnlyLandsAfterItsWindup(GameTestHelper helper) {
        LandCreature raptor = raptor(helper, 4.5F);
        Cow cow = victim(helper, 6.0F);
        StrikeMove bite = move(raptor, "bite");
        helper.assertTrue(raptor.strikes().start(bite, cow), "o golpe não começou");
        helper.runAfterDelay(bite.windup() - 2, () -> helper.assertTrue(cow.getHealth() == 200, "mordeu sem preparo"));
        helper.runAfterDelay(bite.totalTicks() + 2, () -> {
            helper.assertTrue(cow.getHealth() < 200, "a mordida não acertou quem ficou na frente");
            helper.succeed();
        });
    }

    /** Pescoço e cabeça passam muito da caixa de colisão: quem está debaixo do focinho está ao alcance. */
    @GameTest(template = ARENA, batch = "strike_reach")
    public static void theRexBitesWithItsSnoutNotItsChest(GameTestHelper helper) {
        LandCreature rex = helper.spawnWithNoFreeWill(ModEntities.TYRANNOSAURUS.get(), 8, 1, 4);
        rex.moveTo(helper.absoluteVec(new Vec3(8.5, 1, 4.5)));
        face(rex, helper.absoluteVec(new Vec3(8.5, 1, 9.5)));
        Cow cow = victim(helper, 11.5F);
        StrikeMove bite = move(rex, "bite");
        rex.strikes().start(bite, cow);
        helper.runAfterDelay(bite.totalTicks() + 2, () -> {
            helper.assertTrue(cow.getHealth() < 200, "não alcançou quem estava a sete blocos, debaixo do focinho");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = "strike_dodge")
    public static void steppingAsideDodgesTheBite(GameTestHelper helper) {
        LandCreature raptor = raptor(helper, 4.5F);
        Cow cow = victim(helper, 6.0F);
        StrikeMove bite = move(raptor, "bite");
        raptor.strikes().start(bite, cow);
        helper.runAfterDelay(bite.windup() - 2, () -> cow.moveTo(helper.absoluteVec(new Vec3(12.5, 1, 8.5))));
        helper.runAfterDelay(bite.totalTicks() + 2, () -> {
            helper.assertTrue(cow.getHealth() == 200, "acertou quem já tinha saído da frente");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = "strike_lunge")
    public static void theLungeCrossesTheGapAndKnocksDown(GameTestHelper helper) {
        LandCreature raptor = raptor(helper, 3.5F);
        Cow cow = victim(helper, 8.5F);
        StrikeMove lunge = move(raptor, "lunge");
        Vec3 start = raptor.position();
        raptor.strikes().start(lunge, cow);
        helper.succeedWhen(() -> {
            helper.assertTrue(raptor.position().distanceTo(start) > 2.0, "não saiu do lugar");
            helper.assertTrue(cow.getHealth() < 200, "o bote não acertou");
            helper.assertTrue(cow.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "o bote não derrubou");
        });
    }

    @GameTest(template = ARENA, batch = "strike_stagger")
    public static void aHardHitInterruptsTheStrike(GameTestHelper helper) {
        LandCreature raptor = raptor(helper, 4.5F);
        Cow cow = victim(helper, 6.0F);
        StrikeMove bite = move(raptor, "bite");
        raptor.strikes().start(bite, cow);
        helper.runAfterDelay(3, () -> {
            raptor.hurt(helper.getLevel().damageSources().generic(), raptor.getMaxHealth() * 0.3F);
            helper.assertTrue(raptor.strikes().phase() == Phase.STAGGER, "não cambaleou: " + raptor.strikes().phase());
        });
        helper.runAfterDelay(bite.totalTicks(), () -> {
            helper.assertTrue(cow.getHealth() == 200, "o golpe interrompido acertou mesmo assim");
            helper.succeed();
        });
    }

    /** Quatro raptores num jogador: nunca mais de dois investem ao mesmo tempo, e mais de um chega a atacar. */
    @GameTest(template = ARENA, batch = "strike_pack", timeoutTicks = 420, setupTicks = HuntTests.CHUNK_SETUP_TICKS)
    public static void aPackTakesTurnsAgainstThePlayer(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        ServerPlayer player = PredatorTests.survivalPlayer(helper);
        player.moveTo(helper.absoluteVec(new Vec3(8.5, 1, 8.5)));
        List<LandCreature> pack = new ArrayList<>();
        for (int[] at : new int[][] {{3, 3}, {13, 3}, {3, 13}, {13, 13}}) {
            LandCreature raptor = helper.spawn(ModEntities.VELOCIRAPTOR.get(), at[0], 1, at[1]);
            raptor.setTarget(player);
            pack.add(raptor);
        }
        java.util.Set<LandCreature> attacked = new java.util.HashSet<>();
        helper.onEachTick(() -> {
            player.setHealth(player.getMaxHealth());
            int striking = 0;
            for (LandCreature raptor : pack) {
                Phase phase = raptor.strikes().phase();
                if (phase == Phase.WINDUP || phase == Phase.ACTIVE) {
                    striking++;
                    attacked.add(raptor);
                }
            }
            helper.assertTrue(striking <= 2, striking + " raptores no golpe ao mesmo tempo");
        });
        helper.runAfterDelay(360, () -> {
            helper.assertTrue(attacked.size() >= 3, "só " + attacked.size() + " do bando atacou");
            player.discard();
            helper.succeed();
        });
    }

    /** Toda espécie que caça tem golpes, e cada golpe com id próprio. */
    @GameTest(template = ARENA, batch = "strike_data")
    public static void everyCarnivoreHasMoves(GameTestHelper helper) {
        for (var type : ModEntities.LAND_CREATURES) {
            Species species = Species.of(helper.getLevel().registryAccess(), type.get()).orElseThrow();
            boolean hunts = species.behavior().flatMap(behavior -> behavior.prey()).isPresent();
            var moves = species.combat().map(combat -> combat.moves()).orElse(List.of());
            helper.assertTrue(moves.stream().map(StrikeMove::id).distinct().count() == moves.size(),
                    type.getId() + " com dois golpes de mesmo id");
            // O boss e o que pesca do alto têm ataques próprios.
            if (hunts && species.firearm().isPresent() && !type.getId().getPath().equals("titanovenator")
                    && !type.getId().getPath().equals("quetzalcoatlus")
                    && !type.getId().getPath().equals("pteranodon")) {
                helper.assertTrue(!moves.isEmpty(), type.getId() + " caça e não tem golpes");
            }
        }
        helper.succeed();
    }
}
