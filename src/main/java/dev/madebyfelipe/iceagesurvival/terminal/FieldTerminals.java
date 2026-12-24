package dev.madebyfelipe.iceagesurvival.terminal;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.biotech.Biotech;
import dev.madebyfelipe.iceagesurvival.core.terminal.TerminalRules;
import dev.madebyfelipe.iceagesurvival.entity.PrehistoricCreature;
import dev.madebyfelipe.iceagesurvival.item.ImplantItem;
import dev.madebyfelipe.iceagesurvival.network.FieldTerminalPayload;
import dev.madebyfelipe.iceagesurvival.network.ModPayloads;
import dev.madebyfelipe.iceagesurvival.registry.ModEffects;
import dev.madebyfelipe.iceagesurvival.species.HarvestProfile;
import dev.madebyfelipe.iceagesurvival.species.Species;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Os terminais de campo (D67): guardam a volta de quem os usou por último, vendem, tratam e refazem o animal de um
 * implante, tudo pago em amostra biológica. O servidor confere cada pedido; a tela só mostra.
 */
public final class FieldTerminals {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, IceAgeSurvival.MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, IceAgeSurvival.MODID);
    private static final DeferredRegister<PoiType> POIS = DeferredRegister.create(ForgeRegistries.POI_TYPES, IceAgeSurvival.MODID);
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, IceAgeSurvival.MODID);
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, IceAgeSurvival.MODID);

    public static final RegistryObject<FieldTerminalBlock> BLOCK = BLOCKS.register("field_terminal",
            () -> new FieldTerminalBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5.0F, 1200.0F)
                    .sound(SoundType.NETHERITE_BLOCK).noOcclusion().requiresCorrectToolForDrops()
                    .lightLevel(state -> state.getValue(FieldTerminalBlock.HALF) == DoubleBlockHalf.UPPER ? 13 : 5)));
    public static final RegistryObject<Item> ITEM = ITEMS.register("field_terminal",
            () -> new BlockItem(BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<PoiType> POI = POIS.register("field_terminal",
            () -> new PoiType(BLOCK.get().getStateDefinition().getPossibleStates().stream()
                    .filter(state -> state.getValue(FieldTerminalBlock.HALF) == DoubleBlockHalf.LOWER)
                    .collect(Collectors.toUnmodifiableSet()), 0, 1));

    /** Atadura: estanca e fecha dois corações; kit médico: quase tudo, e conserta a perna. */
    public static final RegistryObject<MedicineItem> BANDAGE = ITEMS.register("bandage",
            () -> new MedicineItem(16, 32, 4.0F, () -> Set.of(ModEffects.BLEEDING.get())));
    public static final RegistryObject<MedicineItem> MED_KIT = ITEMS.register("med_kit",
            () -> new MedicineItem(8, 44, 14.0F, FieldTerminals::wounds));

    public static final RegistryObject<EntityType<FallenSurvivor>> FALLEN_SURVIVOR = ENTITIES.register("fallen_survivor",
            () -> EntityType.Builder.<FallenSurvivor>of(FallenSurvivor::new, MobCategory.MISC).sized(1.3F, 0.5F)
                    .clientTrackingRange(8).updateInterval(20).fireImmune().build("fallen_survivor"));

    public static final RegistryObject<SoundEvent> HUM = sound("terminal.hum");
    public static final RegistryObject<SoundEvent> OPEN = sound("terminal.open");
    public static final RegistryObject<SoundEvent> SELECT = sound("terminal.select");
    public static final RegistryObject<SoundEvent> DENY = sound("terminal.deny");
    public static final RegistryObject<SoundEvent> BUY = sound("terminal.buy");
    public static final RegistryObject<SoundEvent> TREAT = sound("terminal.treat");
    public static final RegistryObject<SoundEvent> REVIVE = sound("terminal.revive");

    /** O que o primeiro terminal da vida de alguém credita: dá para a pistola e um curativo. */
    private static final int FIRST_CREDIT = 15;
    /** De quão longe a tela ainda obedece. */
    private static final double REACH = 7.0;
    private static final double LINK_RADIUS = 4.5;
    /** Até onde procurar lugar para o corpo de um animal refeito. */
    private static final int REVIVE_RADIUS = 12;

    /** O que se pede à tela. O argumento: a oferta, ou o espaço do inventário onde está o implante. */
    public enum Order { BUY, TREAT, REVIVE }

    /** O que o terminal responde. */
    public enum Reply {
        BOUGHT, TREATED, REVIVED, TOO_EXPENSIVE, HEALTHY, NO_ROOM, FAILED;

        public boolean done() {
            return this == BOUGHT || this == TREATED || this == REVIVED;
        }

        public Component text() {
            return Component.translatable("iceagesurvival.field_terminal.reply." + name().toLowerCase(Locale.ROOT));
        }
    }

    private FieldTerminals() {
    }

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(IceAgeSurvival.id(name)));
    }

    public static void register(IEventBus modEventBus, IEventBus forgeEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        POIS.register(modEventBus);
        ENTITIES.register(modEventBus);
        SOUNDS.register(modEventBus);
        modEventBus.addListener(Offer::registerRegistry);
        modEventBus.addListener(FieldTerminals::addToCreativeTabs);
        Fallen.register(forgeEventBus);
        FirstCamp.register(forgeEventBus);
    }

    private static void addToCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(ITEM);
        } else if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(BANDAGE);
            event.accept(MED_KIT);
        }
    }

    // ---- O que a tela e o servidor calculam igual ----

    static Set<MobEffect> wounds() {
        return Set.of(ModEffects.BLEEDING.get(), ModEffects.BROKEN_LEG.get(), MobEffects.POISON, MobEffects.WITHER);
    }

    public static int samples(Player player) {
        return player.getInventory().countItem(Biotech.BIOLOGICAL_SAMPLE.get());
    }

    public static int treatmentPrice(Player player) {
        return TerminalRules.treatment(player.getMaxHealth() - player.getHealth(),
                (int) wounds().stream().filter(player::hasEffect).count());
    }

    /** O preço de refazer o animal deste implante; vazio se o implante não guarda nenhum. */
    public static Optional<Integer> revivalPrice(RegistryAccess registries, ItemStack implant) {
        return ImplantItem.type(implant).map(type -> {
            Optional<Species> species = Species.of(registries, type);
            return TerminalRules.revival(species.flatMap(Species::harvest).orElse(HarvestProfile.DEFAULT).samples(),
                    species.flatMap(Species::mass).orElse(0.1));
        });
    }

    // ---- No servidor ----

    /** Liga a pessoa a este terminal e abre a tela dele. */
    public static void open(ServerPlayer player, BlockPos base) {
        boolean linked = link(player, base);
        TerminalRecords records = TerminalRecords.get(player.server);
        int credit = records.credit(player.getUUID()) ? FIRST_CREDIT : 0;
        if (credit > 0) {
            ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(Biotech.BIOLOGICAL_SAMPLE.get(), credit));
        }
        player.level().playSound(null, base.above(), OPEN.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
        ModPayloads.sendToPlayer(player, new FieldTerminalPayload(base, linked, credit, records.of(player.getUUID())));
    }

    /** A volta de quem morre passa a ser aqui; devolve se antes era em outro lugar. */
    public static boolean link(ServerPlayer player, BlockPos base) {
        ServerLevel level = player.serverLevel();
        Direction facing = level.getBlockState(base).getValue(FieldTerminalBlock.FACING);
        BlockPos spot = standingSpot(level, base, facing);
        boolean fresh = !spot.equals(player.getRespawnPosition()) || player.getRespawnDimension() != level.dimension();
        player.setRespawnPosition(level.dimension(), spot, facing.toYRot(), true, false);
        return fresh;
    }

    /** O terminal sumiu: quem voltava nele passa a voltar no do começo do mundo. */
    static void unlink(ServerLevel level, BlockPos base) {
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            BlockPos spot = player.getRespawnPosition();
            if (spot != null && player.getRespawnDimension() == level.dimension() && spot.closerThan(base, LINK_RADIUS)) {
                player.setRespawnPosition(level.dimension(), null, 0.0F, false, false);
                player.displayClientMessage(Component.translatable("iceagesurvival.field_terminal.lost"), true);
            }
        }
    }

    /** Onde se fica de pé para usar o terminal: na frente dele, ou no lugar livre mais perto. */
    private static BlockPos standingSpot(ServerLevel level, BlockPos base, Direction facing) {
        BlockPos front = base.relative(facing);
        BlockPos best = front;
        double nearest = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(front.offset(-2, -1, -2), front.offset(2, 1, 2))) {
            BlockState feet = level.getBlockState(pos);
            BlockState head = level.getBlockState(pos.above());
            double distance = pos.distSqr(front);
            if (distance < nearest && feet.getBlock().isPossibleToRespawnInThis(feet)
                    && head.getBlock().isPossibleToRespawnInThis(head) && feet.getFluidState().isEmpty()
                    && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) {
                nearest = distance;
                best = pos.immutable();
            }
        }
        return best;
    }

    /** Atende um pedido da tela. */
    public static Reply order(ServerPlayer player, BlockPos base, Order order, @Nullable ResourceLocation offer, int slot) {
        if (!player.isAlive() || player.isSpectator() || !base.equals(FieldTerminalBlock.base(player.level(), base))
                || player.distanceToSqr(Vec3.atCenterOf(base)) > REACH * REACH) {
            return Reply.FAILED;
        }
        Reply reply = switch (order) {
            case BUY -> buy(player, offer);
            case TREAT -> treat(player);
            case REVIVE -> revive(player, base, slot);
        };
        SoundEvent sound = switch (reply) {
            case BOUGHT -> BUY.get();
            case TREATED -> TREAT.get();
            case REVIVED -> REVIVE.get();
            default -> DENY.get();
        };
        player.level().playSound(null, base.above(), sound, SoundSource.BLOCKS, 0.8F, 1.0F);
        return reply;
    }

    private static boolean pay(ServerPlayer player, int price) {
        if (player.getAbilities().instabuild) {
            return true;
        }
        if (samples(player) < price) {
            return false;
        }
        player.getInventory().clearOrCountMatchingItems(stack -> stack.is(Biotech.BIOLOGICAL_SAMPLE.get()), price,
                player.inventoryMenu.getCraftSlots());
        player.inventoryMenu.broadcastChanges();
        return true;
    }

    private static Reply buy(ServerPlayer player, @Nullable ResourceLocation id) {
        Offer offer = id == null ? null : Offer.of(player.server.registryAccess(), id).orElse(null);
        if (offer == null) {
            return Reply.FAILED;
        }
        if (!pay(player, offer.price())) {
            return Reply.TOO_EXPENSIVE;
        }
        ItemHandlerHelper.giveItemToPlayer(player, offer.stack());
        return Reply.BOUGHT;
    }

    private static Reply treat(ServerPlayer player) {
        int price = treatmentPrice(player);
        if (price == 0) {
            return Reply.HEALTHY;
        }
        if (!pay(player, price)) {
            return Reply.TOO_EXPENSIVE;
        }
        wounds().forEach(player::removeEffect);
        player.setHealth(player.getMaxHealth());
        return Reply.TREATED;
    }

    private static Reply revive(ServerPlayer player, BlockPos base, int slot) {
        ItemStack implant = slot < 0 || slot >= player.getInventory().getContainerSize() ? ItemStack.EMPTY
                : player.getInventory().getItem(slot);
        EntityType<?> type = ImplantItem.type(implant).orElse(null);
        if (type == null) {
            return Reply.FAILED;
        }
        Vec3 place = room(player.serverLevel(), base, type);
        if (place == null) {
            return Reply.NO_ROOM;
        }
        if (!pay(player, revivalPrice(player.server.registryAccess(), implant).orElse(0))) {
            return Reply.TOO_EXPENSIVE;
        }
        PrehistoricCreature creature = ImplantItem.revive(player.serverLevel(), implant, place).orElse(null);
        if (creature == null) {
            return Reply.FAILED;
        }
        // Implante sem dono: o animal voltaria selvagem, e um selvagem fora da zona dele some no primeiro tick.
        if (creature.getOwnerUUID() == null) {
            creature.tame(player);
        }
        implant.shrink(1);
        return Reply.REVIVED;
    }

    /**
     * Um chão livre para o corpo, do mais perto ao mais longe; nulo se não cabe. Primeiro procura onde também cabem a
     * cabeça e a cauda, que passam da caixa de colisão: um raptor refeito no abrigo saía com a cabeça na parede.
     */
    @Nullable
    private static Vec3 room(ServerLevel level, BlockPos base, EntityType<?> type) {
        List<BlockPos> spots = BlockPos.betweenClosedStream(base.offset(-REVIVE_RADIUS, -2, -REVIVE_RADIUS),
                        base.offset(REVIVE_RADIUS, 3, REVIVE_RADIUS)).map(BlockPos::immutable)
                .filter(pos -> pos.distManhattan(base) > 1)
                .sorted(Comparator.comparingDouble(pos -> pos.distSqr(base))).toList();
        Vec3 tight = null;
        for (BlockPos spot : spots) {
            Vec3 feet = Vec3.atBottomCenterOf(spot);
            AABB body = type.getDimensions().makeBoundingBox(feet);
            if (level.getBlockState(spot.below()).isFaceSturdy(level, spot.below(), Direction.UP)
                    && level.noCollision(body.deflate(1.0E-3)) && !level.containsAnyLiquid(body)) {
                double reach = body.getXsize();
                // O degrau do chão não conta: a cabeça e a cauda passam por cima dele.
                if (level.noCollision(body.inflate(reach, 0.0, reach).setMinY(Math.min(feet.y + 1.0, body.maxY - 0.1)))) {
                    return feet;
                }
                tight = tight == null ? feet : tight;
            }
        }
        return tight;
    }

    /** Se há um terminal aceso a menos de {@code radius} blocos. */
    public static boolean near(ServerLevel level, BlockPos pos, int radius) {
        return level.getPoiManager().findClosest(type -> type.value() == POI.get(), pos, radius,
                PoiManager.Occupancy.ANY).isPresent();
    }
}
