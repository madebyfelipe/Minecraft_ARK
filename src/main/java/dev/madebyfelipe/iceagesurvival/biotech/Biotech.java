package dev.madebyfelipe.iceagesurvival.biotech;

import com.mojang.serialization.Codec;
import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.item.ArmorItem.Type;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * A biotecnologia (seção 3 do plano): a amostra que serve de moeda, os materiais que saem da mata e dos corpos, os que se
 * processam, e o que se fabrica com eles. O que cada item exige está nos dados: {@code project} e as receitas de bancada,
 * gerados por {@code tools/gen_biotech_data.py}.
 */
public final class Biotech {
    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, IceAgeSurvival.MODID);
    private static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, IceAgeSurvival.MODID);
    private static final DeferredRegister<PoiType> POIS =
            DeferredRegister.create(ForgeRegistries.POI_TYPES, IceAgeSurvival.MODID);
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, IceAgeSurvival.MODID);
    private static final DeferredRegister<Codec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, IceAgeSurvival.MODID);

    static final RegistryObject<Codec<FibrousLootModifier>> FIBROUS =
            LOOT_MODIFIERS.register("fibrous", () -> FibrousLootModifier.CODEC);

    /** A moeda dos terminais: quanto mais perigoso o bicho, mais frascos rende. */
    public static final RegistryObject<Item> BIOLOGICAL_SAMPLE = material("biological_sample");

    // Da mata.
    public static final RegistryObject<Item> PLANT_FIBER = material("plant_fiber");
    public static final RegistryObject<Item> RESIN = material("resin");
    // Dos corpos (com o dente serrilhado, que é de ModItems).
    public static final RegistryObject<Item> TENDON = material("tendon");
    public static final RegistryObject<Item> THICK_HIDE = material("thick_hide");
    public static final RegistryObject<Item> BONE_PLATE = material("bone_plate");
    public static final RegistryObject<Item> CURVED_CLAW = material("curved_claw");
    public static final RegistryObject<Item> MEMBRANE = material("membrane");
    public static final RegistryObject<Item> GLAND = material("gland");
    // Processados.
    public static final RegistryObject<Item> POLYMER = material("polymer");
    public static final RegistryObject<Item> BONE_ALLOY = material("bone_alloy");
    public static final RegistryObject<Item> CIRCUIT = material("circuit");

    /** Faca de garra: carneia mais depressa e o corte sangra. */
    public static final RegistryObject<ClawKnifeItem> CLAW_KNIFE = item("claw_knife", ClawKnifeItem::new);
    public static final RegistryObject<SilencerItem> SILENCER = item("silencer", SilencerItem::new);
    /** Balas com a serra do dente do Allosaurus na ponta: o ferimento não fecha. */
    public static final RegistryObject<Item> SERRATED_ROUNDS = item("serrated_rounds", () -> new HintItem(new Item.Properties()));
    public static final RegistryObject<MotionTrackerItem> MOTION_TRACKER = item("motion_tracker", MotionTrackerItem::new);
    public static final RegistryObject<BoneShieldItem> BONE_SHIELD = item("bone_shield", BoneShieldItem::new);

    public static final RegistryObject<GearItem> FOLIAGE_SUIT = gear("foliage_suit", GearMaterial.FOLIAGE, Type.CHESTPLATE);
    public static final RegistryObject<GearItem> NIGHT_GOGGLES = gear("night_goggles", GearMaterial.GOGGLES, Type.HELMET);
    public static final RegistryObject<GearItem> RUNNER_BOOTS = gear("runner_boots", GearMaterial.TENDON, Type.BOOTS);
    public static final RegistryObject<GearItem> GLIDER = gear("glider", GearMaterial.MEMBRANE, Type.CHESTPLATE);
    public static final RegistryObject<GearItem> PLATE_HELMET = gear("plate_helmet", GearMaterial.COMPOSITE, Type.HELMET);
    public static final RegistryObject<GearItem> PLATE_CHEST = gear("plate_chest", GearMaterial.COMPOSITE, Type.CHESTPLATE);
    public static final RegistryObject<GearItem> PLATE_LEGS = gear("plate_legs", GearMaterial.COMPOSITE, Type.LEGGINGS);

    /** Isca de cheiro: o predador com fome a sotavento vem comer. */
    public static final RegistryObject<BaitBlock> BAIT_BLOCK = BLOCKS.register("bait", () -> new BaitBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(0.3F).sound(SoundType.SLIME_BLOCK)
                    .noOcclusion().pushReaction(PushReaction.DESTROY)));
    public static final RegistryObject<Item> BAIT = item("bait", () -> new BlockItem(BAIT_BLOCK.get(), new Item.Properties()) {
        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            HintItem.hint(this, tooltip);
        }
    });
    /** As iscas postas no mundo, para quem fareja achar sem vasculhar bloco por bloco. */
    public static final RegistryObject<PoiType> BAIT_POI = POIS.register("bait",
            () -> new PoiType(Set.copyOf(BAIT_BLOCK.get().getStateDefinition().getPossibleStates()), 0, 1));

    public static final RegistryObject<SoundEvent> SILENCED_SHOT = sound("firearm.shot.silenced");
    public static final RegistryObject<SoundEvent> TRACKER_BEEP = sound("tracker.beep");
    public static final RegistryObject<SoundEvent> TRACKER_SWEEP = sound("tracker.sweep");

    /** Os materiais e o que se faz com eles, na ordem das abas do criativo. */
    private static final List<RegistryObject<? extends Item>> MATERIALS = List.of(BIOLOGICAL_SAMPLE, PLANT_FIBER, RESIN,
            TENDON, THICK_HIDE, BONE_PLATE, CURVED_CLAW, MEMBRANE, GLAND, POLYMER, BONE_ALLOY, CIRCUIT);
    private static final List<RegistryObject<? extends Item>> GEAR = List.of(CLAW_KNIFE, BAIT, SILENCER,
            SERRATED_ROUNDS, MOTION_TRACKER, BONE_SHIELD, FOLIAGE_SUIT, NIGHT_GOGGLES, RUNNER_BOOTS, GLIDER, PLATE_HELMET,
            PLATE_CHEST, PLATE_LEGS);

    private static final double RESIN_CHANCE = 0.6;

    private Biotech() {
    }

    private static RegistryObject<Item> material(String name) {
        return ITEMS.register(name, () -> new Item(new Item.Properties()));
    }

    private static <T extends Item> RegistryObject<T> item(String name, Supplier<T> item) {
        return ITEMS.register(name, item);
    }

    private static RegistryObject<GearItem> gear(String name, GearMaterial material, Type type) {
        return ITEMS.register(name, () -> new GearItem(name, material, type));
    }

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(IceAgeSurvival.id(name)));
    }

    public static void register(IEventBus modEventBus, IEventBus forgeEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        POIS.register(modEventBus);
        SOUNDS.register(modEventBus);
        LOOT_MODIFIERS.register(modEventBus);
        modEventBus.addListener(Project::registerRegistry);
        modEventBus.addListener(Biotech::addToCreativeTabs);
        forgeEventBus.addListener(Biotech::onStrip);
        GearEffects.register(forgeEventBus);
    }

    private static void addToCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            MATERIALS.forEach(event::accept);
        } else if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            GEAR.forEach(event::accept);
        }
    }

    /** O tronco descascado chora resina. */
    private static void onStrip(BlockEvent.BlockToolModificationEvent event) {
        if (event.isSimulated() || event.getToolAction() != ToolActions.AXE_STRIP || !(event.getLevel() instanceof Level level)
                || level.isClientSide || level.random.nextDouble() >= RESIN_CHANCE
                || event.getState().getToolModifiedState(event.getContext(), ToolActions.AXE_STRIP, true) == null) {
            return;
        }
        Block.popResourceFromFace(level, event.getPos(), event.getContext().getClickedFace(), new ItemStack(RESIN.get()));
        level.playSound(null, event.getPos(), SoundEvents.HONEY_BLOCK_BREAK, SoundSource.BLOCKS, 0.6F, 1.2F);
    }
}
