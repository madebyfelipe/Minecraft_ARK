package dev.madebyfelipe.iceagesurvival.gametest;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.biotech.BaitBlock;
import dev.madebyfelipe.iceagesurvival.biotech.Biotech;
import dev.madebyfelipe.iceagesurvival.biotech.Project;
import dev.madebyfelipe.iceagesurvival.biotech.SilencerItem;
import dev.madebyfelipe.iceagesurvival.biotech.Studies;
import dev.madebyfelipe.iceagesurvival.block.ChemistryRecipe;
import dev.madebyfelipe.iceagesurvival.core.firearms.Firearm;
import dev.madebyfelipe.iceagesurvival.core.hunted.Wind;
import dev.madebyfelipe.iceagesurvival.defense.bench.BenchKind;
import dev.madebyfelipe.iceagesurvival.defense.bench.BenchMenu;
import dev.madebyfelipe.iceagesurvival.defense.bench.BenchRecipe;
import dev.madebyfelipe.iceagesurvival.defense.bench.Benches;
import dev.madebyfelipe.iceagesurvival.entity.LandCreature;
import dev.madebyfelipe.iceagesurvival.firearm.Firearms;
import dev.madebyfelipe.iceagesurvival.registry.ModEntities;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * A árvore de biotecnologia (D70, D74): só se fabrica o que o animal já ensinou, todo projeto tem o que fabricar, e o que
 * se fabrica faz o que promete. Escritos a partir da especificação.
 */
@GameTestHolder(IceAgeSurvival.MODID)
@PrefixGameTestTemplate(false)
public class BiotechTests {
    private static final String EMPTY = "empty";
    private static final String ARENA = "arena";
    private static final long STARVING = 20L * 60 * 60;

    /** A faca de garra só sai da bancada depois do Velociraptor estudado duas vezes, e a recusa não gasta material. */
    @GameTest(template = EMPTY, batch = "biotech_bench")
    public static void theBenchOnlyMakesWhatTheAnimalTaught(GameTestHelper helper) {
        ServerPlayer player = PredatorTests.survivalPlayer(helper);
        List<BenchRecipe> recipes = BenchMenu.recipesFor(helper.getLevel().getRecipeManager(), BenchKind.ARMORY);
        int knife = -1;
        for (int i = 0; i < recipes.size(); i++) {
            knife = recipes.get(i).result().is(Biotech.CLAW_KNIFE.get()) ? i : knife;
        }
        helper.assertTrue(knife >= 0, "a faca de garra não está no armeiro");
        player.getInventory().add(new ItemStack(Biotech.CURVED_CLAW.get(), 2));
        player.getInventory().add(new ItemStack(Biotech.PLANT_FIBER.get(), 4));
        player.getInventory().add(new ItemStack(Items.IRON_INGOT, 2));
        BenchMenu menu = new BenchMenu(BenchKind.ARMORY, 1, player.getInventory(),
                ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1))));
        ResourceLocation raptor = IceAgeSurvival.id("velociraptor");

        helper.assertFalse(menu.clickMenuButton(player, BenchMenu.buttonId(knife, false)), "fabricou sem estudar nada");
        Studies.add(player, raptor, 1, 0);
        helper.assertFalse(menu.clickMenuButton(player, BenchMenu.buttonId(knife, false)), "fabricou com meio estudo");
        helper.assertTrue(player.getInventory().countItem(Biotech.CURVED_CLAW.get()) == 2, "a recusa gastou a garra");
        Studies.add(player, raptor, 1, 0);
        helper.assertTrue(menu.clickMenuButton(player, BenchMenu.buttonId(knife, false)), "estudou e não fabricou");
        helper.assertTrue(player.getInventory().countItem(Biotech.CLAW_KNIFE.get()) == 1, "a faca não veio");
        leave(helper, player);
        helper.succeed();
    }

    /** Todo projeto libera alguma receita, e toda receita com projeto aponta para um que existe. */
    @GameTest(template = EMPTY, batch = "biotech_projects")
    public static void everyProjectOpensSomething(GameTestHelper helper) {
        List<BenchRecipe> recipes = helper.getLevel().getRecipeManager().getAllRecipesFor(Benches.BENCH_RECIPE.get());
        List<Map.Entry<ResourceLocation, Project>> projects = Project.all(helper.getLevel().registryAccess());
        helper.assertTrue(projects.size() >= 15, "projetos: " + projects.size());
        for (Map.Entry<ResourceLocation, Project> project : projects) {
            helper.assertTrue(recipes.stream().anyMatch(recipe -> recipe.project().filter(project.getKey()::equals).isPresent()),
                    project.getKey() + " não libera nada");
            project.getValue().species().ifPresent(species -> helper.assertTrue(
                    net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.containsKey(species),
                    project.getKey() + " depende de " + species + ", que não existe"));
        }
        for (BenchRecipe recipe : recipes) {
            recipe.project().ifPresent(id -> helper.assertTrue(
                    Project.of(helper.getLevel().registryAccess(), id).isPresent(), recipe.getId() + " pede " + id));
        }
        ItemStack resin = new ItemStack(Biotech.RESIN.get(), 2);
        helper.assertTrue(ChemistryRecipe.find(new ItemStack(Items.COAL), resin)
                .filter(recipe -> recipe.output().is(Biotech.POLYMER.get())).isPresent(), "a mesa química não faz polímero");
        helper.succeed();
    }

    /** O Alossauro com fome, a favor do vento da isca, larga o que faz e vem comer até acabar. */
    @GameTest(template = ARENA, batch = "biotech_bait", timeoutTicks = 900)
    public static void aHungryPredatorDownwindComesToTheBait(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        BlockPos bait = new BlockPos(12, 1, 12);
        helper.setBlock(bait.below(), Blocks.STONE);
        helper.setBlock(bait, Biotech.BAIT_BLOCK.get().defaultBlockState());
        double heading = Math.toRadians(Wind.heading(helper.getLevel().getGameTime()));
        int x = 12 - (int) Math.round(8 * Math.sin(heading));
        int z = 12 + (int) Math.round(8 * Math.cos(heading));
        LandCreature hunter = helper.spawn(ModEntities.ALLOSAURUS.get(), x, 1, z);
        hunter.setGroupId(UUID.randomUUID());
        hunter.setTicksSinceMeal(STARVING);
        boolean[] bitten = {false};
        helper.onEachTick(() -> {
            var state = helper.getBlockState(bait);
            bitten[0] |= state.is(Biotech.BAIT_BLOCK.get()) && state.getValue(BaitBlock.BITTEN) > 0;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(bitten[0], "ninguém mordeu a isca; está a "
                    + Mth.sqrt((float) hunter.distanceToSqr(helper.absolutePos(bait).getCenter())) + " blocos");
            helper.assertTrue(helper.getBlockState(bait).isAir(), "a isca não acabou");
        });
    }

    /** Óculos ligam no escuro e desligam na luz; as botas só empurram quem corre; a placa pesa; o planador voa. */
    @GameTest(template = EMPTY, batch = "biotech_gear", timeoutTicks = 200)
    public static void theGearDoesWhatItSays(GameTestHelper helper) {
        ServerPlayer player = PredatorTests.survivalPlayer(helper);
        BlockPos feet = new BlockPos(3, 1, 3);
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-1, -1, -1), feet.offset(1, 2, 1))) {
            helper.setBlock(pos, Blocks.STONE);
        }
        helper.setBlock(feet, Blocks.AIR);
        helper.setBlock(feet.above(), Blocks.AIR);
        player.moveTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(helper.absolutePos(feet)));
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Biotech.NIGHT_GOGGLES.get()));
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Biotech.RUNNER_BOOTS.get()));
        double walking = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        helper.onEachTick(player::doTick);
        helper.startSequence()
                .thenIdle(30)
                .thenExecute(() -> {
                    helper.assertTrue(player.hasEffect(MobEffects.NIGHT_VISION), "os óculos não ligaram no escuro");
                    helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) == walking, "as botas empurram quem anda");
                    player.setSprinting(true);
                    helper.setBlock(feet.above(2), Blocks.GLOWSTONE);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertFalse(player.hasEffect(MobEffects.NIGHT_VISION), "os óculos ficaram ligados na luz");
                    player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Biotech.PLATE_CHEST.get()));
                    player.setSprinting(false);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) < walking, "a placa não pesa");
                    ItemStack glider = new ItemStack(Biotech.GLIDER.get());
                    helper.assertTrue(glider.canElytraFly(player), "o planador não abre");
                    helper.assertFalse(new ItemStack(Biotech.PLATE_CHEST.get()).canElytraFly(player), "o colete voa");
                    ItemStack handgun = new ItemStack(Firearms.gun(Firearm.HANDGUN));
                    ItemStack shotgun = new ItemStack(Firearms.gun(Firearm.SHOTGUN));
                    helper.assertTrue(SilencerItem.fits(handgun) && !SilencerItem.fits(shotgun), "o silenciador coube na escopeta");
                    leave(helper, player);
                })
                .thenSucceed();
    }

    private static void leave(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }
}
