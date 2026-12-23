package dev.madebyfelipe.iceagesurvival.gametest;

import com.github.darkpred.morehitboxes.api.MultiPart;
import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.core.combat.StrikeMove;
import dev.madebyfelipe.iceagesurvival.core.firearms.AmmoFamily;
import dev.madebyfelipe.iceagesurvival.core.firearms.Firearm;
import dev.madebyfelipe.iceagesurvival.core.motion.DodgeBreath;
import dev.madebyfelipe.iceagesurvival.entity.LandCreature;
import dev.madebyfelipe.iceagesurvival.entity.TitanovenatorBoss;
import dev.madebyfelipe.iceagesurvival.firearm.FirearmHits;
import dev.madebyfelipe.iceagesurvival.firearm.FirearmItem;
import dev.madebyfelipe.iceagesurvival.firearm.Firearms;
import dev.madebyfelipe.iceagesurvival.firearm.GunControls;
import dev.madebyfelipe.iceagesurvival.firearm.HandGun;
import dev.madebyfelipe.iceagesurvival.firearm.SolidCannonShot;
import dev.madebyfelipe.iceagesurvival.registry.ModEntities;
import dev.madebyfelipe.iceagesurvival.survivor.Dodge;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.PartEntity;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * As armas de fogo do estilo Dino Crisis 2 (D58): o dano convertido pela vida do bicho do DC2, o couro, a fúria, o
 * rifle que atravessa, a recarga, a esfera do canhão e o Titanovenator, que nenhuma arma derruba.
 */
@GameTestHolder(IceAgeSurvival.MODID)
@PrefixGameTestTemplate(false)
public class FirearmTests {
    private static final String EMPTY = "empty";
    private static final String ARENA = "arena";
    private static final float EPSILON = 0.01F;

    private static Player shooter(GameTestHelper helper, Vec3 at) {
        Player player = helper.makeMockSurvivalPlayer();
        player.moveTo(helper.absoluteVec(at));
        return player;
    }

    /** Os pés onde o olho fica na altura do meio de um porco no chão da arena: o raio corre reto, rente a ele. */
    private static Vec3 eyeLevelWithAPig(double x, double z) {
        return new Vec3(x, 1 + EntityType.PIG.getHeight() / 2 - 1.62, z);
    }

    /** Um tiro direto (sem o raio), à distância dada; devolve quanto de vida saiu. */
    private static float shot(GameTestHelper helper, Player player, LivingEntity target, Firearm gun, double distance) {
        float before = target.getHealth();
        FirearmHits.hit(helper.getLevel(), player, target, gun, distance, player.position());
        return before - target.getHealth();
    }

    /** O jogador com a arma carregada na mão, mirando o centro do alvo. */
    private static ItemStack armed(Player player, Firearm gun, LivingEntity target) {
        ItemStack stack = new ItemStack(Firearms.gun(gun));
        FirearmItem.setRounds(stack, gun.magazine());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, target.getBoundingBox().getCenter());
        return stack;
    }

    /** Mira e puxa o gatilho, como quem segura o botão direito e clica no esquerdo. */
    private static void pull(Player player) {
        pull(player, player.level().getGameTime());
    }

    private static void pull(Player player, long now) {
        GunControls controls = GunControls.of(player);
        controls.tick(player, now); // a arma já está na mão antes do clique
        player.startUsingItem(InteractionHand.MAIN_HAND);
        controls.trigger().press(now);
        controls.tick(player, now);
        controls.trigger().release();
    }

    /** No raptor (800 de vida no DC2, 32 aqui) a pistola tira 16: dois tiros no nível 1, como no DC2. */
    @GameTest(template = EMPTY, batch = "firearms")
    public static void theHandgunTakesHalfOfALevelOneRaptor(GameTestHelper helper) {
        LandCreature raptor = helper.spawnWithNoFreeWill(ModEntities.VELOCIRAPTOR.get(), 2, 2, 2);
        raptor.setCreatureLevel(1); // nível 1: a calibração do DC2, sem o fator de nível
        Player player = shooter(helper, new Vec3(0.5, 2, 0.5));
        float dealt = shot(helper, player, raptor, Firearm.HANDGUN, 4.0);
        helper.assertTrue(Math.abs(dealt - 16.0F) < EPSILON, "a pistola deveria tirar 16 do raptor: " + dealt);
        raptor.discard();
        helper.succeed();
    }

    /** O couro do Alossauro (5000 no DC2) segura 80% da pistola; o antitanque passa inteiro. */
    @GameTest(template = ARENA, batch = "firearms", setupTicks = HuntTests.CHUNK_SETUP_TICKS)
    public static void theAllosaurusHideHoldsTheHandgunButNotTheAntiTankRifle(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature allosaurus = helper.spawnWithNoFreeWill(ModEntities.ALLOSAURUS.get(), 12, 1, 12);
        allosaurus.setCreatureLevel(1);
        Player player = shooter(helper, new Vec3(3.5, 1, 12.5));
        float handgun = shot(helper, player, allosaurus, Firearm.HANDGUN, 9.0);
        float antiTank = shot(helper, player, allosaurus, Firearm.ANTI_TANK_RIFLE, 9.0);
        helper.assertTrue(Math.abs(handgun - 400 * 0.2F * 170 / 5000) < EPSILON, "pistola no couro: " + handgun);
        helper.assertTrue(Math.abs(antiTank - 2000F * 170 / 5000) < EPSILON, "antitanque no Alossauro: " + antiTank);
        allosaurus.discard();
        helper.succeed();
    }

    /** A escopeta colada no bicho é outra arma: no fim do alcance passa pouco mais de um quarto. */
    @GameTest(template = EMPTY, batch = "firearms")
    public static void theShotgunHitsHarderUpClose(GameTestHelper helper) {
        LandCreature brontosaurus = helper.spawnWithNoFreeWill(ModEntities.BRONTOSAURUS.get(), 2, 2, 2);
        Player player = shooter(helper, new Vec3(0.5, 2, 0.5));
        float close = shot(helper, player, brontosaurus, Firearm.SHOTGUN, 3.0);
        float far = shot(helper, player, brontosaurus, Firearm.SHOTGUN, Firearm.SHOTGUN.range());
        helper.assertTrue(Math.abs(close / far - 1200F / 320F) < 0.01F, "perto/longe deveria ser 1200/320: " + close + "/" + far);
        brontosaurus.discard();
        helper.succeed();
    }

    /** Seis tiros seguidos enfurecem: dali em diante o bicho segura 75%. O antitanque não provoca. */
    @GameTest(template = EMPTY, batch = "firearms")
    public static void sprayingABigBeastEnragesItButTheAntiTankRifleDoesNot(GameTestHelper helper) {
        LandCreature sprayed = helper.spawnWithNoFreeWill(ModEntities.BRONTOSAURUS.get(), 2, 2, 2);
        LandCreature sniped = helper.spawnWithNoFreeWill(ModEntities.BRONTOSAURUS.get(), 6, 2, 6);
        Player player = shooter(helper, new Vec3(0.5, 2, 0.5));
        float calm = shot(helper, player, sprayed, Firearm.HEAVY_MACHINE_GUN, 8.0);
        for (int i = 1; i < 6; i++) {
            shot(helper, player, sprayed, Firearm.HEAVY_MACHINE_GUN, 8.0);
        }
        helper.assertTrue(FirearmHits.enraged(sprayed), "seis tiros seguidos deveriam enfurecer");
        float enraged = shot(helper, player, sprayed, Firearm.HEAVY_MACHINE_GUN, 8.0);
        helper.assertTrue(Math.abs(enraged - calm * 0.25F) < EPSILON, "na fúria passa 25%: " + enraged + " de " + calm);
        for (int i = 0; i < 4; i++) {
            shot(helper, player, sniped, Firearm.ANTI_TANK_RIFLE, 8.0);
        }
        helper.assertTrue(sniped.isAlive() && !FirearmHits.enraged(sniped), "o antitanque não deveria enfurecer");
        sprayed.discard();
        sniped.discard();
        helper.succeed();
    }

    /** O clique de verdade: a pistola acerta na hora, gasta um tiro do pente e entra na espera. */
    @GameTest(template = ARENA, batch = "firearms", setupTicks = HuntTests.CHUNK_SETUP_TICKS)
    public static void firingSpendsARoundAndHitsInstantly(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, 12, 1, 12);
        Player player = shooter(helper, new Vec3(4.5, 1, 12.5));
        ItemStack stack = armed(player, Firearm.HANDGUN, pig);
        pull(player);
        helper.assertTrue(pig.getHealth() <= pig.getMaxHealth() - 8.0F + EPSILON, "o tiro não acertou: " + pig.getHealth());
        helper.assertTrue(FirearmItem.rounds(stack) == Firearm.HANDGUN.magazine() - 1, "não gastou um tiro do pente");
        helper.assertFalse(GunControls.of(player).ready(helper.getLevel().getGameTime()), "sem espera entre os tiros");
        pig.discard();
        helper.succeed();
    }

    /** O último tiro do pente já começa a recarga, e a munição só sai da mochila quando o pente encaixa. */
    @GameTest(template = ARENA, batch = "firearms", setupTicks = HuntTests.CHUNK_SETUP_TICKS)
    public static void theLastRoundStartsTheReloadByItself(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, 12, 1, 12);
        Player player = shooter(helper, new Vec3(4.5, 1, 12.5));
        ItemStack stack = armed(player, Firearm.ANTI_TANK_RIFLE, pig);
        FirearmItem.setRounds(stack, 1);
        Item shells = Firearms.ammo(AmmoFamily.HEAVY_ROUNDS);
        player.getInventory().add(new ItemStack(shells, 3));
        pull(player);
        GunControls controls = GunControls.of(player);
        helper.assertTrue(controls.reloading(), "não começou a recarregar depois do último tiro");
        helper.assertTrue(player.getInventory().countItem(shells) == 3, "tirou a munição antes de o pente encaixar");
        long now = helper.getLevel().getGameTime();
        controls.tick(player, now + Firearm.ANTI_TANK_RIFLE.reloadTicks());
        helper.assertTrue(FirearmItem.rounds(stack) == 3, "não recarregou: " + FirearmItem.rounds(stack));
        helper.assertTrue(player.getInventory().countItem(shells) == 0, "a recarga não gastou os projéteis");
        helper.assertFalse(controls.reloading(), "a recarga não acabou");
        pig.discard();
        helper.succeed();
    }

    /** Um clique adiantado sai assim que a arma pode atirar, em vez de se perder. */
    @GameTest(template = EMPTY, batch = "firearms")
    public static void aClickJustBeforeTheGunIsReadyStillFires(GameTestHelper helper) {
        Player player = shooter(helper, new Vec3(0.5, 2, 0.5));
        ItemStack stack = new ItemStack(Firearms.gun(Firearm.HANDGUN));
        FirearmItem.setRounds(stack, 15);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        GunControls controls = GunControls.of(player);
        long now = 1000;
        controls.trigger().press(now);
        controls.tick(player, now);
        controls.trigger().release();
        helper.assertTrue(FirearmItem.rounds(stack) == 14, "o primeiro tiro não saiu");
        long early = now + Firearm.HANDGUN.interval() - 2;
        controls.trigger().press(early);
        controls.trigger().release();
        for (long tick = early; tick < now + Firearm.HANDGUN.interval(); tick++) {
            controls.tick(player, tick);
            helper.assertTrue(FirearmItem.rounds(stack) == 14, "atirou antes da hora");
        }
        controls.tick(player, now + Firearm.HANDGUN.interval());
        helper.assertTrue(FirearmItem.rounds(stack) == 13, "o clique adiantado se perdeu");
        helper.succeed();
    }

    /** Na escopeta os cartuchos entram um a um, e um clique larga a recarga: atira com o que já entrou. */
    @GameTest(template = EMPTY, batch = "firearms")
    public static void aShotInterruptsTheShotgunReload(GameTestHelper helper) {
        Player player = shooter(helper, new Vec3(0.5, 2, 0.5));
        ItemStack stack = new ItemStack(Firearms.gun(Firearm.SHOTGUN));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        Item shells = Firearms.ammo(AmmoFamily.SHELLS);
        player.getInventory().add(new ItemStack(shells, 20));
        GunControls controls = GunControls.of(player);
        long now = 1000;
        controls.tick(player, now);
        controls.startReload(player, InteractionHand.MAIN_HAND, now);
        now += Firearm.SHOTGUN.reloadTicks() / 2;
        controls.tick(player, now);
        int loaded = FirearmItem.rounds(stack);
        helper.assertTrue(loaded > 0 && loaded < 8, "no meio da recarga deveria haver parte dos cartuchos: " + loaded);
        controls.trigger().press(now + 1);
        controls.tick(player, now + 1);
        helper.assertFalse(controls.reloading(), "o tiro não largou a recarga");
        helper.assertTrue(FirearmItem.rounds(stack) == loaded - 1, "não atirou: " + FirearmItem.rounds(stack));
        helper.assertTrue(player.getInventory().countItem(shells) == 20 - loaded, "a mochila não bate com o pente");
        helper.succeed();
    }

    /** Montado, o botão esquerdo é a mordida da montaria; mirando, é o tiro. */
    @GameTest(template = EMPTY, batch = "firearms")
    public static void ridersOnlyShootWhileAiming(GameTestHelper helper) {
        Player player = shooter(helper, new Vec3(0.5, 2, 0.5));
        LandCreature mount = helper.spawnWithNoFreeWill(ModEntities.UTAHRAPTOR.get(), 3, 2, 3);
        mount.tame(player);
        mount.setSaddled(true);
        ItemStack stack = new ItemStack(Firearms.gun(Firearm.HANDGUN));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        helper.assertTrue(HandGun.trigger(player) == InteractionHand.MAIN_HAND, "a pé, o gatilho é da arma");
        player.startRiding(mount, true);
        helper.assertTrue(mount.getControllingPassenger() == player, "não montou");
        helper.assertTrue(HandGun.trigger(player) == null, "montado sem mirar, o clique é da montaria");
        player.startUsingItem(InteractionHand.MAIN_HAND);
        helper.assertTrue(HandGun.trigger(player) == InteractionHand.MAIN_HAND, "mirando, o clique é da arma");
        player.stopRiding();
        mount.discard();
        helper.succeed();
    }

    /** O tiro no meio do bote derruba o raptor que, no chão, ainda estaria de pé. Lote próprio: leva alguns ticks. */
    @GameTest(template = ARENA, batch = "firearms_pounce", setupTicks = HuntTests.CHUNK_SETUP_TICKS, timeoutTicks = 80)
    public static void shootingAPouncingRaptorBringsItDown(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature raptor = helper.spawnWithNoFreeWill(ModEntities.VELOCIRAPTOR.get(), 14, 1, 12);
        raptor.setCreatureLevel(1);
        Player player = shooter(helper, new Vec3(8.5, 1, 12.5));
        helper.runAfterDelay(5, () -> {
            shot(helper, player, raptor, Firearm.HANDGUN, 5.0);
            helper.assertFalse(raptor.isUnconscious(), "um tiro de pistola não derruba quem está no chão");
        });
        // Depois de cambalear, inteiro de novo.
        helper.runAfterDelay(40, () -> {
            raptor.setHealth(raptor.getMaxHealth());
            raptor.setTorpor(0.0);
            StrikeMove pounce = raptor.strikes().profile().moves().stream()
                    .filter(move -> move.shape() == StrikeMove.Shape.LUNGE).findFirst().orElseThrow();
            helper.assertTrue(raptor.strikes().start(pounce, player), "o bote não começou");
            for (int tick = 0; tick <= pounce.windup() + 1 && !raptor.pouncing(); tick++) {
                raptor.strikes().tick();
            }
            helper.assertTrue(raptor.pouncing(), "não está no bote: " + raptor.strikes().phase());
            shot(helper, player, raptor, Firearm.HANDGUN, 3.0);
            helper.assertTrue(raptor.isUnconscious(), "o tiro no bote não derrubou: " + raptor.torporFraction());
            raptor.discard();
            helper.succeed();
        });
    }

    /** A esquiva: no passo a mordida não pega; logo depois, pega. */
    @GameTest(template = EMPTY, batch = "firearms", timeoutTicks = 40)
    public static void biteMissesDuringTheDodge(GameTestHelper helper) {
        Player player = shooter(helper, new Vec3(0.5, 2, 0.5));
        LandCreature raptor = helper.spawnWithNoFreeWill(ModEntities.VELOCIRAPTOR.get(), 3, 2, 3);
        helper.assertTrue(Dodge.step(player), "o passo não saiu");
        helper.assertFalse(player.hurt(helper.getLevel().damageSources().mobAttack(raptor), 4.0F),
                "a mordida pegou no meio do passo");
        helper.assertTrue(player.hurt(helper.getLevel().damageSources().lava(), 1.0F), "a lava não respeita a esquiva");
        helper.runAfterDelay(DodgeBreath.SAFE_TICKS + 12, () -> {
            helper.assertTrue(player.hurt(helper.getLevel().damageSources().mobAttack(raptor), 4.0F),
                    "a mordida não pegou depois do passo");
            raptor.discard();
            helper.succeed();
        });
    }

    /** O antitanque atravessa a linha; a pistola para no primeiro. */
    @GameTest(template = ARENA, batch = "firearms", setupTicks = HuntTests.CHUNK_SETUP_TICKS)
    public static void theAntiTankRiflePiercesTheLine(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        Pig front = helper.spawnWithNoFreeWill(EntityType.PIG, 10, 1, 12);
        Pig back = helper.spawnWithNoFreeWill(EntityType.PIG, 16, 1, 12);
        Player player = shooter(helper, eyeLevelWithAPig(3.5, 12.5));
        armed(player, Firearm.HANDGUN, back);
        pull(player);
        helper.assertTrue(front.getHealth() < front.getMaxHealth(), "a pistola não pegou o da frente");
        helper.assertTrue(back.getHealth() == back.getMaxHealth(), "a pistola atravessou");
        front.setHealth(front.getMaxHealth());
        armed(player, Firearm.ANTI_TANK_RIFLE, back);
        pull(player, helper.getLevel().getGameTime() + Firearm.HANDGUN.interval());
        helper.assertTrue(front.isDeadOrDying() || front.getHealth() < front.getMaxHealth(), "o antitanque errou o da frente");
        helper.assertTrue(back.isDeadOrDying() || back.getHealth() < back.getMaxHealth(), "o antitanque não atravessou");
        front.discard();
        back.discard();
        helper.succeed();
    }

    /** O tiro instantâneo acerta os bichos grandes, que têm as partes do More Hitboxes. */
    @GameTest(template = ARENA, batch = "firearms", setupTicks = HuntTests.CHUNK_SETUP_TICKS)
    public static void hitscanShotsHitBigMultipartCreatures(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature brontosaurus = helper.spawnWithNoFreeWill(ModEntities.BRONTOSAURUS.get(), 15, 1, 12);
        brontosaurus.setCreatureLevel(1);
        Player player = shooter(helper, new Vec3(3.5, 1, 12.5));
        ItemStack stack = armed(player, Firearm.ANTI_TANK_RIFLE, brontosaurus);
        float before = brontosaurus.getHealth();
        pull(player);
        float expected = 2000F * 600 / 10000;
        helper.assertTrue(Math.abs(before - brontosaurus.getHealth() - expected) < 0.05F,
                "o antitanque deveria tirar " + expected + " do Brontossauro: " + (before - brontosaurus.getHealth()));
        brontosaurus.discard();
        helper.succeed();
    }

    /** Mirar na cabeça vale a pena, e na cauda não: o raio sabe em que parte do corpo pegou. */
    @GameTest(template = ARENA, batch = "firearms_zones", setupTicks = HuntTests.CHUNK_SETUP_TICKS, timeoutTicks = 60)
    public static void aShotToTheHeadHurtsMoreThanOneToTheTail(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature brontosaurus = helper.spawnWithNoFreeWill(ModEntities.BRONTOSAURUS.get(), 15, 1, 12);
        brontosaurus.setCreatureLevel(1);
        helper.runAfterDelay(10, () -> {
            float head = shotAt(helper, brontosaurus, "head");
            float tail = shotAt(helper, brontosaurus, "tail");
            float body = 400F * 600 / 10000;
            helper.assertTrue(Math.abs(head - body * 1.75F) < 0.05F, "na cabeça a pistola deveria tirar 1,75x: " + head);
            helper.assertTrue(Math.abs(tail - body * 0.65F) < 0.05F, "na cauda, 0,65x: " + tail);
            brontosaurus.discard();
            helper.succeed();
        });
    }

    /** Um tiro de pistola, de perto, na primeira parte do corpo que tem este nome. */
    private static float shotAt(GameTestHelper helper, LandCreature creature, String name) {
        for (PartEntity<?> part : creature.getParts()) {
            if (part instanceof MultiPart<?> multi && multi.getPartName().contains(name)) {
                Vec3 center = part.getBoundingBox().getCenter();
                Player player = helper.makeMockSurvivalPlayer();
                // De lado para o bicho, que olha para +Z: de frente ou de trás o tronco entraria no caminho.
                Vec3 side = center.add(part.getBbWidth() / 2 + 1.5, -player.getEyeHeight(), 0.0);
                player.moveTo(side);
                ItemStack stack = new ItemStack(Firearms.gun(Firearm.HANDGUN));
                FirearmItem.setRounds(stack, 15);
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                player.lookAt(EntityAnchorArgument.Anchor.EYES, center);
                float before = creature.getHealth();
                pull(player);
                return before - creature.getHealth();
            }
        }
        throw new GameTestAssertException("o bicho não tem a parte " + name);
    }

    /** O tiro passa pela criatura domesticada de quem atira e pega o bicho de trás. */
    @GameTest(template = ARENA, batch = "firearms", setupTicks = HuntTests.CHUNK_SETUP_TICKS)
    public static void shotsPassThroughTheShootersOwnCreatures(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        Player player = shooter(helper, eyeLevelWithAPig(3.5, 12.5));
        LandCreature pet = helper.spawnWithNoFreeWill(ModEntities.VELOCIRAPTOR.get(), 8, 1, 12);
        pet.tame(player);
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, 14, 1, 12);
        ItemStack stack = armed(player, Firearm.HANDGUN, pig);
        pull(player);
        helper.assertTrue(pet.getHealth() == pet.getMaxHealth(), "o tiro feriu a criatura do próprio atirador");
        helper.assertTrue(pig.getHealth() < pig.getMaxHealth(), "o tiro não passou para o porco");
        pet.discard();
        pig.discard();
        helper.succeed();
    }

    /** A recarga tira a munição da família da arma do inventário; sem ela, o pente fica vazio. */
    @GameTest(template = EMPTY, batch = "firearms")
    public static void reloadingTakesTheRightAmmoFromTheInventory(GameTestHelper helper) {
        Player player = shooter(helper, new Vec3(0.5, 2, 0.5));
        ItemStack gun = new ItemStack(Firearms.gun(Firearm.HANDGUN));
        player.setItemInHand(InteractionHand.MAIN_HAND, gun);
        player.getInventory().add(new ItemStack(Firearms.ammo(AmmoFamily.SHELLS), 20));
        GunControls controls = GunControls.of(player);
        controls.tick(player, 1000);
        controls.startReload(player, InteractionHand.MAIN_HAND, 1000);
        helper.assertFalse(controls.reloading(), "recarregou a pistola com cartuchos de escopeta");
        player.getInventory().add(new ItemStack(Firearms.ammo(AmmoFamily.LIGHT_ROUNDS), 20));
        controls.startReload(player, InteractionHand.MAIN_HAND, 1001);
        controls.tick(player, 1001 + Firearm.HANDGUN.reloadTicks());
        helper.assertTrue(FirearmItem.rounds(gun) == Firearm.HANDGUN.magazine(), "o pente não encheu: " + FirearmItem.rounds(gun));
        helper.assertTrue(player.getInventory().countItem(Firearms.ammo(AmmoFamily.LIGHT_ROUNDS)) == 5,
                "deveriam sobrar 5 balas");
        helper.succeed();
    }

    /**
     * A esfera do canhão voa e estoura no bicho, com o dano do DC2. Lote próprio: a esfera leva alguns ticks, e o
     * {@code clearStrays} dos testes vizinhos tiraria o alvo da arena no meio do voo.
     */
    @GameTest(template = ARENA, batch = "firearms_cannon", setupTicks = HuntTests.CHUNK_SETUP_TICKS, timeoutTicks = 60)
    public static void theSolidCannonSphereFliesAndBursts(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature brontosaurus = helper.spawnWithNoFreeWill(ModEntities.BRONTOSAURUS.get(), 15, 1, 12);
        brontosaurus.setCreatureLevel(1);
        Player player = shooter(helper, new Vec3(3.5, 1, 12.5));
        ItemStack stack = armed(player, Firearm.SOLID_CANNON, brontosaurus);
        float before = brontosaurus.getHealth();
        pull(player);
        Vec3 corner = helper.absoluteVec(Vec3.ZERO);
        helper.assertFalse(helper.getLevel().getEntitiesOfClass(SolidCannonShot.class,
                new AABB(corner, corner.add(24, 12, 24))).isEmpty(), "a esfera não saiu");
        float expected = 1500F * 600 / 10000;
        helper.succeedWhen(() -> helper.assertTrue(Math.abs(before - brontosaurus.getHealth() - expected) < 0.05F,
                "a esfera deveria tirar " + expected + ": " + (before - brontosaurus.getHealth())));
    }

    /** O Titanovenator é o Giganotossauro do DC2: o couro blindado segura até o antitanque. */
    @GameTest(template = EMPTY, batch = "firearms")
    public static void noFirearmHurtsTheTitanovenator(GameTestHelper helper) {
        TitanovenatorBoss boss = (TitanovenatorBoss) helper.spawnWithNoFreeWill(ModEntities.TITANOVENATOR.get(), 3, 2, 3);
        Player player = shooter(helper, new Vec3(0.5, 2, 0.5));
        for (Firearm gun : Firearm.values()) {
            shot(helper, player, boss, gun, 6.0);
        }
        helper.assertTrue(boss.getHealth() == boss.getMaxHealth(), "uma arma de fogo feriu o boss: " + boss.getHealth());
        boss.discard();
        helper.succeed();
    }
}
