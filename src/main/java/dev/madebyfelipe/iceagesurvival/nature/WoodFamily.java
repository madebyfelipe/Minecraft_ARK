package dev.madebyfelipe.iceagesurvival.nature;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.nature.block.CanopyLeavesBlock;
import dev.madebyfelipe.iceagesurvival.nature.block.WoodBlocks;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.grower.AbstractMegaTreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.RegistryObject;

/**
 * Uma madeira do Cretáceo, com tudo que a do Minecraft tem: do tronco à porta. A muda sozinha dá uma árvore nova; quatro
 * juntas, a gigante.
 */
public final class WoodFamily {
    public final String name;
    public final WoodType type;
    public final RegistryObject<Block> strippedLog;
    public final RegistryObject<Block> strippedWood;
    public final RegistryObject<Block> log;
    public final RegistryObject<Block> wood;
    public final RegistryObject<Block> planks;
    public final RegistryObject<Block> stairs;
    public final RegistryObject<Block> slab;
    public final RegistryObject<Block> fence;
    public final RegistryObject<Block> gate;
    public final RegistryObject<Block> door;
    public final RegistryObject<Block> trapdoor;
    public final RegistryObject<Block> pressurePlate;
    public final RegistryObject<Block> button;
    public final RegistryObject<Block> leaves;
    public final RegistryObject<Block> sapling;

    WoodFamily(String name, MapColor plank, MapColor bark, MapColor foliage, int shedding) {
        this.name = name;
        BlockSetType set = BlockSetType.register(new BlockSetType(IceAgeSurvival.MODID + ":" + name));
        type = WoodType.register(new WoodType(IceAgeSurvival.MODID + ":" + name, set));
        strippedLog = block("stripped_" + name + "_log", () -> new WoodBlocks.Log(logs(plank, plank), null));
        strippedWood = block("stripped_" + name + "_wood", () -> new WoodBlocks.Log(logs(plank, plank), null));
        log = block(name + "_log", () -> new WoodBlocks.Log(logs(plank, bark), strippedLog));
        wood = block(name + "_wood", () -> new WoodBlocks.Log(logs(bark, bark), strippedWood));
        planks = block(name + "_planks", () -> new WoodBlocks.Planks(planks(plank)));
        stairs = block(name + "_stairs", () -> new WoodBlocks.Stairs(() -> planks.get().defaultBlockState(), planks(plank)));
        slab = block(name + "_slab", () -> new WoodBlocks.Slab(planks(plank)));
        fence = block(name + "_fence", () -> new WoodBlocks.Fence(planks(plank)));
        gate = block(name + "_fence_gate", () -> new WoodBlocks.Gate(planks(plank), type));
        door = block(name + "_door", () -> new DoorBlock(Properties.copy(Blocks.OAK_DOOR).mapColor(plank), set));
        trapdoor = block(name + "_trapdoor", () -> new TrapDoorBlock(Properties.copy(Blocks.OAK_TRAPDOOR).mapColor(plank), set));
        pressurePlate = block(name + "_pressure_plate", () -> new PressurePlateBlock(PressurePlateBlock.Sensitivity.EVERYTHING,
                Properties.copy(Blocks.OAK_PRESSURE_PLATE).mapColor(plank), set));
        button = block(name + "_button", () -> new ButtonBlock(Properties.copy(Blocks.OAK_BUTTON), set, 30, true));
        leaves = block(name + "_leaves", () -> new CanopyLeavesBlock(Properties.copy(Blocks.OAK_LEAVES).mapColor(foliage),
                shedding));
        sapling = block(name + "_sapling", () -> new SaplingBlock(new Grower(name), Properties.copy(Blocks.OAK_SAPLING)
                .mapColor(foliage)));
    }

    private static RegistryObject<Block> block(String name, Supplier<Block> block) {
        return NatureBlocks.BLOCKS.register(name, block);
    }

    private static Properties logs(MapColor top, MapColor side) {
        return Properties.copy(Blocks.OAK_LOG).mapColor(state -> state.getValue(RotatedPillarBlock.AXIS)
                == Direction.Axis.Y ? top : side);
    }

    private static Properties planks(MapColor color) {
        return Properties.copy(Blocks.OAK_PLANKS).mapColor(color);
    }

    /** Tudo, na ordem da aba criativa. */
    public Stream<RegistryObject<Block>> all() {
        return List.of(log, wood, strippedLog, strippedWood, planks, stairs, slab, fence, gate, door, trapdoor, pressurePlate,
                button, leaves, sapling).stream();
    }

    /** A árvore que a muda dá: {@code young_<nome>} sozinha, {@code giant_<nome>} em quadrado. */
    private static final class Grower extends AbstractMegaTreeGrower {
        private final ResourceKey<ConfiguredFeature<?, ?>> young;
        private final ResourceKey<ConfiguredFeature<?, ?>> giant;

        Grower(String name) {
            young = ResourceKey.create(Registries.CONFIGURED_FEATURE, IceAgeSurvival.id("young_" + name));
            giant = ResourceKey.create(Registries.CONFIGURED_FEATURE, IceAgeSurvival.id("giant_" + name));
        }

        @Override
        protected ResourceKey<ConfiguredFeature<?, ?>> getConfiguredFeature(RandomSource random, boolean hives) {
            return young;
        }

        @Override
        protected ResourceKey<ConfiguredFeature<?, ?>> getConfiguredMegaFeature(RandomSource random) {
            return giant;
        }
    }
}
