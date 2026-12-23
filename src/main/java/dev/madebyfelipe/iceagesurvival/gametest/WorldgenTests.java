package dev.madebyfelipe.iceagesurvival.gametest;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.world.CaveMonsters;
import dev.madebyfelipe.iceagesurvival.world.WildSpawner;
import dev.madebyfelipe.iceagesurvival.world.gen.ModBiomes;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.WorldPresetTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** O mundo do Cretáceo: os biomas que ele pode dar, quem nasce neles e o que cresce. */
@GameTestHolder(IceAgeSurvival.MODID)
@PrefixGameTestTemplate(false)
public class WorldgenTests {
    private static final String EMPTY = "empty";

    /** O mundo novo de sempre é o Cretáceo: só os nossos biomas, todos eles, no relevo normal. */
    @GameTest(template = EMPTY)
    public static void theDefaultWorldIsTheCretaceous(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        for (var id : List.of(WorldPresets.NORMAL.location(), IceAgeSurvival.id("cretaceous"))) {
            WorldPreset preset = registries.registryOrThrow(Registries.WORLD_PRESET).get(id);
            helper.assertTrue(preset != null, "preset " + id + " não carregou");
            LevelStem overworld = preset.createWorldDimensions().dimensions().get(LevelStem.OVERWORLD);
            helper.assertTrue(((NoiseBasedChunkGenerator) overworld.generator()).generatorSettings()
                    .is(NoiseGeneratorSettings.OVERWORLD), id + " precisa usar o relevo minecraft:overworld");
            Set<ResourceKey<Biome>> biomes = overworld.generator().getBiomeSource().possibleBiomes().stream()
                    .map(biome -> biome.unwrapKey().orElseThrow()).collect(Collectors.toSet());
            helper.assertTrue(biomes.equals(Set.copyOf(ModBiomes.ALL)), id + " com biomas " + biomes);
        }
        helper.succeed();
    }

    /** O mundo do vanilla continua à escolha, com os biomas de hoje. */
    @GameTest(template = EMPTY)
    public static void thePresentDayWorldIsStillThere(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var presets = registries.registryOrThrow(Registries.WORLD_PRESET);
        WorldPreset preset = presets.get(IceAgeSurvival.id("present_day"));
        helper.assertTrue(preset != null, "preset present_day não carregou");
        LevelStem overworld = preset.createWorldDimensions().dimensions().get(LevelStem.OVERWORLD);
        helper.assertTrue(overworld.generator().getBiomeSource().possibleBiomes().stream()
                .anyMatch(biome -> biome.is(Biomes.PLAINS)), "o mundo de hoje deveria ter planície");
        var key = ResourceKey.create(Registries.WORLD_PRESET, IceAgeSurvival.id("present_day"));
        helper.assertTrue(presets.getHolderOrThrow(key).is(WorldPresetTags.NORMAL),
                "present_day deveria aparecer na tela de criar mundo");
        helper.succeed();
    }

    /**
     * Quem anda pela selva é dinossauro: nenhum bicho de terra do vanilla nos biomas do Cretáceo, e nenhum bioma de
     * terra sem um carnívoro e um herbívoro nossos. Os monstros existem, para as cavernas.
     */
    @GameTest(template = EMPTY)
    public static void onlyDinosaursWalkTheCretaceous(GameTestHelper helper) {
        var level = helper.getLevel();
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        for (ResourceKey<Biome> key : ModBiomes.ALL) {
            var spawns = biomes.getHolderOrThrow(key).value().getMobSettings();
            boolean carnivore = false;
            boolean herbivore = false;
            for (MobCategory category : MobCategory.values()) {
                for (var spawner : spawns.getMobs(category).unwrap()) {
                    var id = EntityType.getKey(spawner.type);
                    if (id.getNamespace().equals(IceAgeSurvival.MODID)) {
                        carnivore |= WildSpawner.isCarnivore(level, spawner.type);
                        herbivore |= !WildSpawner.isCarnivore(level, spawner.type);
                        continue;
                    }
                    helper.assertTrue(category != MobCategory.CREATURE, id + " nasce em " + key.location());
                }
            }
            helper.assertTrue(spawns.getMobs(MobCategory.MONSTER).unwrap().stream()
                    .anyMatch(spawner -> spawner.type == EntityType.CREEPER), key.location() + " sem Creeper: sem pólvora");
            helper.assertTrue(!ModBiomes.LAND.contains(key) || carnivore && herbivore,
                    key.location() + " sem dinossauros: carnívoro " + carnivore + ", herbívoro " + herbivore);
        }
        helper.succeed();
    }

    /** Monstro só embaixo da terra: no chão da selva, mesmo no escuro e debaixo da copa, ele não nasce. */
    @GameTest(template = "arena", batch = "cave_monsters")
    public static void monstersStayUnderground(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos ground = helper.absolutePos(new BlockPos(12, 0, 12));
        setBiome(helper, ground, "iceagesurvival:dense_jungle");
        try {
            helper.assertTrue(level.getBiome(ground).is(CaveMonsters.CRETACEOUS), "o bioma não mudou");
            helper.setBlock(12, 5, 12, Blocks.JUNGLE_LEAVES);
            helper.assertFalse(naturally(helper, ground), "nasceu debaixo da copa");
            for (int up = 5; up <= 8; up++) {
                helper.setBlock(12, up, 12, Blocks.STONE);
            }
            helper.assertTrue(naturally(helper, ground), "não nasceu com terra por cima");
        } finally {
            for (int up = 5; up <= 8; up++) {
                helper.setBlock(12, up, 12, Blocks.AIR);
            }
            setBiome(helper, ground, "minecraft:plains");
        }
        helper.assertTrue(naturally(helper, ground), "o mundo de hoje não muda");
        helper.succeed();
    }

    private static boolean naturally(GameTestHelper helper, BlockPos pos) {
        var creeper = EntityType.CREEPER.create(helper.getLevel());
        creeper.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        var event = new MobSpawnEvent.PositionCheck(creeper, helper.getLevel(), MobSpawnType.NATURAL, null);
        MinecraftForge.EVENT_BUS.post(event);
        return event.getResult() != Event.Result.DENY;
    }

    private static void setBiome(GameTestHelper helper, BlockPos at, String biome) {
        var server = helper.getLevel().getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(helper.getLevel())
                .withSuppressedOutput(), String.format("fillbiome %d %d %d %d %d %d %s", at.getX() - 4, at.getY() - 4,
                at.getZ() - 4, at.getX() + 4, at.getY() + 8, at.getZ() + 4, biome));
    }

    /** Do Revival só entram os assets: minérios, estátua moai e estruturas dele não são gerados. */
    @GameTest(template = EMPTY)
    public static void revivalWorldgenIsDisabled(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var structureSets = registries.registryOrThrow(Registries.STRUCTURE_SET);
        for (String name : List.of("fossil_site", "tar_site", "aztec_temple", "aztec_weapon_shop", "egyptian_academy", "hell_boat")) {
            var set = structureSets.get(new net.minecraft.resources.ResourceLocation("fossil", name));
            helper.assertTrue(set != null, "conjunto fossil:" + name + " sumiu (o Revival mudou?)");
            helper.assertTrue(set.structures().isEmpty(), "fossil:" + name + " ainda gera estruturas");
        }
        var modifiers = registries.registryOrThrow(net.minecraftforge.registries.ForgeRegistries.Keys.BIOME_MODIFIERS);
        helper.assertTrue(modifiers.containsKey(IceAgeSurvival.id("remove_revival_features")),
                "biome modifier que tira os minérios do Revival não carregou");
        var oreKey = net.minecraft.resources.ResourceKey.create(Registries.PLACED_FEATURE,
                new net.minecraft.resources.ResourceLocation("fossil", "ore_fossil_block_middle"));
        var plains = registries.registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.PLAINS);
        boolean hasOre = plains.value().getGenerationSettings().features().stream()
                .flatMap(net.minecraft.core.HolderSet::stream)
                .anyMatch(feature -> feature.is(oreKey));
        helper.assertFalse(hasOre, "minério de fóssil do Revival continua na planície");
        helper.succeed();
    }
}
