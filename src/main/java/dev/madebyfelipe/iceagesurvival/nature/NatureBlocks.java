package dev.madebyfelipe.iceagesurvival.nature;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.nature.block.ColumnPlantBlock;
import dev.madebyfelipe.iceagesurvival.nature.block.GroundPieceBlock;
import dev.madebyfelipe.iceagesurvival.nature.block.SoilBlock;
import dev.madebyfelipe.iceagesurvival.nature.block.StemBlock;
import dev.madebyfelipe.iceagesurvival.nature.block.UndergrowthBlock;
import dev.madebyfelipe.iceagesurvival.nature.block.WoodBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PlaceOnWaterBlockItem;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.SandBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.WaterlilyBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

/**
 * A natureza do Cretáceo em blocos: cinco madeiras, três rochas de construção, os solos antigos dos barrancos, a cinza dos
 * vulcões e a flora do chão. Texturas, modelos, receitas e textos saem de {@code tools/gen_nature.py}; onde cada coisa
 * nasce, de {@code tools/gen_world.py}.
 */
public final class NatureBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, IceAgeSurvival.MODID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, IceAgeSurvival.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, IceAgeSurvival.MODID);

    // ---- Madeiras ----

    /** Emergente da selva: copa de guarda-chuva, pinhão e resina. */
    public static final WoodFamily ARAUCARIA =
            new WoodFamily("araucaria", MapColor.SAND, MapColor.PODZOL, MapColor.PLANT, 160);
    /** O gigante das matas úmidas: 40 m ou mais. */
    public static final WoodFamily METASEQUOIA =
            new WoodFamily("metasequoia", MapColor.TERRACOTTA_RED, MapColor.COLOR_BROWN, MapColor.PLANT, 120);
    /** De pé na água do charco, com os joelhos de fora. */
    public static final WoodFamily SWAMP_CYPRESS =
            new WoodFamily("swamp_cypress", MapColor.WOOD, MapColor.STONE, MapColor.PLANT, 110);
    /** Dourado, no dique dos rios. */
    public static final WoodFamily GINKGO =
            new WoodFamily("ginkgo", MapColor.SAND, MapColor.STONE, MapColor.COLOR_YELLOW, 28);
    /** O dossel: a árvore de flor de folha larga que tomava as várzeas no fim do período. */
    public static final WoodFamily SYCAMORE =
            new WoodFamily("sycamore", MapColor.DIRT, MapColor.QUARTZ, MapColor.PLANT, 110);
    public static final List<WoodFamily> WOODS = List.of(ARAUCARIA, METASEQUOIA, SWAMP_CYPRESS, GINKGO, SYCAMORE);

    public static final RegistryObject<Block> CHARRED_LOG = BLOCKS.register("charred_log",
            () -> new WoodBlocks.Log(Properties.copy(Blocks.OAK_LOG).mapColor(MapColor.COLOR_BLACK), null));

    // ---- Rochas ----

    /** Uma rocha e o que se faz dela. */
    public record Rock(RegistryObject<Block> block, RegistryObject<Block> stairs, RegistryObject<Block> slab,
                       RegistryObject<Block> wall) {
    }

    private static final List<RegistryObject<Block>> STONES = new ArrayList<>();
    public static final List<Rock> RIVER_SANDSTONE = rocks("river_sandstone", MapColor.SAND, 1.1F, SoundType.STONE);
    public static final List<Rock> MUDSTONE = rocks("mudstone", MapColor.TERRACOTTA_LIGHT_GRAY, 1.2F, SoundType.STONE);
    /** Creta, em latim: o giz que deu nome ao período. */
    public static final List<Rock> CHALK = rocks("chalk", MapColor.QUARTZ, 0.9F, SoundType.CALCITE);

    public static final RegistryObject<Block> FLINT_CHALK = stone("flint_chalk", MapColor.QUARTZ, 0.9F, SoundType.CALCITE);
    public static final RegistryObject<Block> RED_PALEOSOL = stone("red_paleosol", MapColor.TERRACOTTA_RED, 0.8F, SoundType.PACKED_MUD);
    public static final RegistryObject<Block> OCHRE_PALEOSOL = stone("ochre_paleosol", MapColor.TERRACOTTA_YELLOW, 0.8F, SoundType.PACKED_MUD);
    public static final RegistryObject<Block> PURPLE_PALEOSOL = stone("purple_paleosol", MapColor.TERRACOTTA_PURPLE, 0.8F, SoundType.PACKED_MUD);
    public static final RegistryObject<Block> GLEY = stone("gley", MapColor.TERRACOTTA_CYAN, 0.8F, SoundType.PACKED_MUD);
    /** Cinza de vulcão que virou argila: a faixa clara entre as escuras. */
    public static final RegistryObject<Block> BENTONITE = stone("bentonite", MapColor.TERRACOTTA_WHITE, 0.7F, SoundType.PACKED_MUD);
    /** Turfa que virou carvão mole: queima, e é nela que o âmbar aparece. */
    public static final RegistryObject<Block> LIGNITE = stone("lignite", MapColor.COLOR_BLACK, 1.0F, SoundType.TUFF);
    public static final RegistryObject<Block> AMBER_LIGNITE = keep(BLOCKS.register("amber_lignite",
            () -> new DropExperienceBlock(rock(MapColor.COLOR_BLACK, 1.4F, SoundType.TUFF),
                    net.minecraft.util.valueproviders.UniformInt.of(1, 3))));
    public static final RegistryObject<Block> SCORIA = stone("scoria", MapColor.TERRACOTTA_BROWN, 1.0F, SoundType.BASALT);
    public static final RegistryObject<Block> AMBER_BLOCK = BLOCKS.register("amber_block",
            () -> new HalfTransparentBlock(Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(0.6F).sound(SoundType.GLASS)
                    .noOcclusion().lightLevel(state -> 3).isValidSpawn((state, level, pos, type) -> false)
                    .isViewBlocking((state, level, pos) -> false)));

    // ---- Chão ----

    public static final RegistryObject<Block> ALLUVIUM = BLOCKS.register("alluvium",
            () -> new SoilBlock(Properties.of().mapColor(MapColor.DIRT).strength(0.5F).sound(SoundType.GRAVEL)));
    public static final RegistryObject<Block> FOREST_LITTER = BLOCKS.register("forest_litter",
            () -> new SoilBlock(Properties.of().mapColor(MapColor.PODZOL).strength(0.5F).sound(SoundType.ROOTED_DIRT)));
    public static final RegistryObject<Block> BLACK_SAND = BLOCKS.register("black_sand",
            () -> new SandBlock(0x35353B, Properties.copy(Blocks.SAND).mapColor(MapColor.COLOR_GRAY)));
    public static final RegistryObject<Block> VOLCANIC_ASH = BLOCKS.register("volcanic_ash",
            () -> new SandBlock(0x78736C, Properties.copy(Blocks.SAND).mapColor(MapColor.STONE).strength(0.4F)
                    .sound(SoundType.SNOW)));

    // ---- Flora do chão ----

    public static final RegistryObject<Block> TALL_PRAIRIE_FERN = BLOCKS.register("tall_prairie_fern",
            () -> new UndergrowthBlock.Tall(plant(SoundType.GRASS).replaceable().offsetType(BlockBehaviour.OffsetType.XZ)));
    public static final RegistryObject<Block> PRAIRIE_FERN = BLOCKS.register("prairie_fern",
            () -> new UndergrowthBlock(plant(SoundType.GRASS).replaceable().offsetType(BlockBehaviour.OffsetType.XZ), 12, 12,
                    TALL_PRAIRIE_FERN));
    /** Também é a "grama" do período, junto com a samambaia miúda que forma o tapete. */
    public static final RegistryObject<Block> FERN_TURF = BLOCKS.register("fern_turf",
            () -> new SoilBlock.Turf(Properties.of().mapColor(MapColor.GRASS).randomTicks().strength(0.6F)
                    .sound(SoundType.GRASS), ALLUVIUM, PRAIRIE_FERN));
    public static final RegistryObject<Block> ROYAL_FERN = BLOCKS.register("royal_fern",
            () -> new UndergrowthBlock(plant(SoundType.AZALEA).offsetType(BlockBehaviour.OffsetType.XZ), 14, 15, null));
    public static final RegistryObject<Block> BROADLEAF_SHRUB = BLOCKS.register("broadleaf_shrub",
            () -> new UndergrowthBlock(plant(SoundType.BIG_DRIPLEAF).offsetType(BlockBehaviour.OffsetType.XZ), 14, 14, null));
    public static final RegistryObject<Block> ARCHAEANTHUS = BLOCKS.register("archaeanthus",
            () -> new UndergrowthBlock(plant(SoundType.GRASS).offsetType(BlockBehaviour.OffsetType.XZ), 8, 14, null));
    public static final RegistryObject<Block> BENNETTITE = BLOCKS.register("bennettite",
            () -> new UndergrowthBlock(Properties.of().mapColor(MapColor.PLANT).strength(0.8F).sound(SoundType.WOOD)
                    .noOcclusion().pushReaction(PushReaction.DESTROY), 12, 10, null));
    public static final RegistryObject<Block> HORSETAIL = BLOCKS.register("horsetail",
            () -> new ColumnPlantBlock(plant(SoundType.BAMBOO).randomTicks().offsetType(BlockBehaviour.OffsetType.NONE),
                    Direction.UP, 4));
    public static final RegistryObject<Block> BEARD_LICHEN = BLOCKS.register("beard_lichen",
            () -> new ColumnPlantBlock(plant(SoundType.HANGING_ROOTS).randomTicks(), Direction.DOWN, 5));
    public static final RegistryObject<Block> NYMPHAEA = BLOCKS.register("nymphaea",
            () -> new WaterlilyBlock(Properties.copy(Blocks.LILY_PAD)));

    /** Xaxim: o caule da samambaia arbórea. */
    public static final RegistryObject<Block> XAXIM = BLOCKS.register("xaxim",
            () -> new StemBlock(Properties.of().mapColor(MapColor.PODZOL).strength(1.2F).sound(SoundType.WOOD).noOcclusion()
                    .instrument(NoteBlockInstrument.BASS)));
    public static final RegistryObject<Block> TREE_FERN_CROWN = BLOCKS.register("tree_fern_crown",
            () -> new StemBlock.Crown(plant(SoundType.AZALEA), XAXIM, 8));
    public static final RegistryObject<Block> CYCAD_STEM = BLOCKS.register("cycad_stem",
            () -> new StemBlock(Properties.of().mapColor(MapColor.PODZOL).strength(1.4F).sound(SoundType.WOOD).noOcclusion()
                    .instrument(NoteBlockInstrument.BASS)));
    public static final RegistryObject<Block> CYCAD_CROWN = BLOCKS.register("cycad_crown",
            () -> new StemBlock.Crown(plant(SoundType.AZALEA), CYCAD_STEM, 3));
    public static final RegistryObject<Block> GINKGO_LITTER = BLOCKS.register("ginkgo_litter",
            () -> new GroundPieceBlock(Properties.of().mapColor(MapColor.COLOR_YELLOW).noCollission().strength(0.1F)
                    .replaceable().sound(SoundType.PINK_PETALS).ignitedByLava().pushReaction(PushReaction.DESTROY)));
    public static final RegistryObject<Block> CYPRESS_KNEE = BLOCKS.register("cypress_knee",
            () -> new GroundPieceBlock.Knee(Properties.of().mapColor(MapColor.STONE).strength(1.0F).sound(SoundType.WOOD)
                    .noOcclusion().ignitedByLava()));

    /** O que se corta com tesoura e some com a mão, na ordem da aba criativa. */
    public static final List<RegistryObject<Block>> PLANTS = List.of(PRAIRIE_FERN, TALL_PRAIRIE_FERN, ROYAL_FERN,
            BROADLEAF_SHRUB, ARCHAEANTHUS, BENNETTITE, HORSETAIL, NYMPHAEA, BEARD_LICHEN, TREE_FERN_CROWN, XAXIM,
            CYCAD_CROWN, CYCAD_STEM, CYPRESS_KNEE, GINKGO_LITTER);
    public static final List<RegistryObject<Block>> GROUND = List.of(FERN_TURF, FOREST_LITTER, ALLUVIUM, BLACK_SAND,
            VOLCANIC_ASH);

    // ---- Itens ----

    public static final RegistryObject<Item> ARAUCARIA_NUT = ITEMS.register("araucaria_nut", () -> new Item(
            new Item.Properties().food(new FoodProperties.Builder().nutrition(2).saturationMod(0.3F).fast().build())));
    public static final RegistryObject<Item> ROASTED_ARAUCARIA_NUT = ITEMS.register("roasted_araucaria_nut", () -> new Item(
            new Item.Properties().food(new FoodProperties.Builder().nutrition(5).saturationMod(0.8F).fast().build())));
    public static final RegistryObject<Item> AMBER = ITEMS.register("amber", () -> new Item(new Item.Properties()));

    /** Os blocos que têm item, na ordem da aba criativa. */
    private static final List<RegistryObject<Block>> LISTED = new ArrayList<>();

    static {
        WOODS.forEach(wood -> wood.all().forEach(LISTED::add));
        LISTED.add(CHARRED_LOG);
        LISTED.addAll(GROUND);
        LISTED.addAll(STONES);
        LISTED.add(AMBER_BLOCK);
        LISTED.addAll(PLANTS);
        LISTED.forEach(NatureBlocks::item);
        TABS.register("cretaceous_nature", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.iceagesurvival.cretaceous_nature"))
                .icon(() -> new ItemStack(CYCAD_CROWN.get()))
                .displayItems((parameters, output) -> {
                    LISTED.forEach(block -> output.accept(block.get()));
                    output.accept(ARAUCARIA_NUT.get());
                    output.accept(ROASTED_ARAUCARIA_NUT.get());
                    output.accept(AMBER.get());
                }).build());
    }

    private NatureBlocks() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TABS.register(modBus);
        modBus.addListener(NatureBlocks::setup);
    }

    private static void item(RegistryObject<Block> block) {
        String name = block.getId().getPath();
        ITEMS.register(name, () -> block.get() instanceof DoorBlock ? new DoubleHighBlockItem(block.get(), new Item.Properties())
                : block == NYMPHAEA ? new PlaceOnWaterBlockItem(block.get(), new Item.Properties())
                : block == LIGNITE ? new Fuel(block.get(), 1600) : new BlockItem(block.get(), new Item.Properties()));
    }

    private static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            for (WoodFamily wood : WOODS) {
                ComposterBlock.COMPOSTABLES.put(wood.leaves.get().asItem(), 0.3F);
                ComposterBlock.COMPOSTABLES.put(wood.sapling.get().asItem(), 0.3F);
            }
            for (RegistryObject<Block> plant : PLANTS) {
                ComposterBlock.COMPOSTABLES.put(plant.get().asItem(), 0.5F);
            }
            ComposterBlock.COMPOSTABLES.put(ARAUCARIA_NUT.get(), 0.65F);
        });
    }

    private static Properties plant(SoundType sound) {
        return Properties.of().mapColor(MapColor.PLANT).noCollission().instabreak().sound(sound).ignitedByLava()
                .pushReaction(PushReaction.DESTROY);
    }

    private static Properties rock(MapColor color, float hardness, SoundType sound) {
        return Properties.of().mapColor(color).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops()
                .strength(hardness, hardness * 4).sound(sound);
    }

    private static RegistryObject<Block> keep(RegistryObject<Block> block) {
        STONES.add(block);
        return block;
    }

    private static RegistryObject<Block> stone(String name, MapColor color, float hardness, SoundType sound) {
        return keep(BLOCKS.register(name, () -> new Block(rock(color, hardness, sound))));
    }

    /** Bruta, polida e em tijolo; cada uma com escada, laje e muro. */
    private static List<Rock> rocks(String name, MapColor color, float hardness, SoundType sound) {
        List<Rock> cuts = new ArrayList<>();
        for (String cut : List.of(name, "polished_" + name, name + "_bricks")) {
            RegistryObject<Block> block = stone(cut, color, hardness, sound);
            // "tijolos" no plural, "escada de tijolo" no singular, como no Minecraft.
            String part = cut.endsWith("_bricks") ? cut.substring(0, cut.length() - 1) : cut;
            Supplier<Properties> same = () -> rock(color, hardness, sound);
            cuts.add(new Rock(block,
                    keep(BLOCKS.register(part + "_stairs", () -> new StairBlock(() -> block.get().defaultBlockState(), same.get()))),
                    keep(BLOCKS.register(part + "_slab", () -> new SlabBlock(same.get()))),
                    keep(BLOCKS.register(part + "_wall", () -> new WallBlock(same.get())))));
        }
        return List.copyOf(cuts);
    }

    /** Bloco que alimenta a fornalha. */
    private static final class Fuel extends BlockItem {
        private final int ticks;

        Fuel(Block block, int ticks) {
            super(block, new Item.Properties());
            this.ticks = ticks;
        }

        @Override
        public int getBurnTime(ItemStack stack, @Nullable RecipeType<?> type) {
            return ticks;
        }
    }
}
