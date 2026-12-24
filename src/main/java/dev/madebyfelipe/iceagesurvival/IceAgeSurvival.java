package dev.madebyfelipe.iceagesurvival;

import dev.madebyfelipe.iceagesurvival.compat.RevivalCleanup;
import net.minecraftforge.eventbus.api.EventPriority;
import com.mojang.logging.LogUtils;
import dev.madebyfelipe.iceagesurvival.command.DebugCommands;
import dev.madebyfelipe.iceagesurvival.client.IceAgeSurvivalClient;
import dev.madebyfelipe.iceagesurvival.config.ServerConfig;
import dev.madebyfelipe.iceagesurvival.network.ModPayloads;
import dev.madebyfelipe.iceagesurvival.registry.ModBlockEntities;
import dev.madebyfelipe.iceagesurvival.registry.ModBlocks;
import dev.madebyfelipe.iceagesurvival.registry.ModMenus;
import dev.madebyfelipe.iceagesurvival.registry.ModEffects;
import dev.madebyfelipe.iceagesurvival.registry.ModEntities;
import dev.madebyfelipe.iceagesurvival.registry.ModItems;
import dev.madebyfelipe.iceagesurvival.species.Species;
import dev.madebyfelipe.iceagesurvival.world.GroupSpacing;
import dev.madebyfelipe.iceagesurvival.world.VillageInteractions;
import dev.madebyfelipe.iceagesurvival.world.StarterApexKeeper;
import dev.madebyfelipe.iceagesurvival.world.WildSpawner;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModContainer;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(IceAgeSurvival.MODID)
public class IceAgeSurvival {
    public static final String MODID = "iceagesurvival";
    public static final Logger LOGGER = LogUtils.getLogger();

    public IceAgeSurvival() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModContainer modContainer = ModLoadingContext.get().getActiveContainer();
        dev.madebyfelipe.iceagesurvival.entity.HealthCap.raise();
        ModBlocks.BLOCKS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);
        ModEntities.ENTITY_TYPES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        dev.madebyfelipe.iceagesurvival.registry.ModSounds.SOUNDS.register(modEventBus);
        dev.madebyfelipe.iceagesurvival.world.gen.ModFeatures.FEATURES.register(modEventBus);
        dev.madebyfelipe.iceagesurvival.world.gen.StrataRule.RULES.register(modEventBus);
        ModEffects.EFFECTS.register(modEventBus);
        dev.madebyfelipe.iceagesurvival.registry.ModParticles.PARTICLES.register(modEventBus);
        // Os blocos do mundo cretáceo (nature/) ficam fora do jogo até a etapa do mapa voltar: ainda não têm textura.
        dev.madebyfelipe.iceagesurvival.defense.Defenses.register(modEventBus);
        dev.madebyfelipe.iceagesurvival.outpost.Outposts.register(modEventBus);
        dev.madebyfelipe.iceagesurvival.terminal.FieldTerminals.register(modEventBus, MinecraftForge.EVENT_BUS);
        dev.madebyfelipe.iceagesurvival.firearm.Firearms.register(modEventBus);
        dev.madebyfelipe.iceagesurvival.compat.ExternalFaunaCleanup.register(modEventBus);

        modEventBus.addListener(Species::registerRegistry);
        dev.madebyfelipe.iceagesurvival.biotech.Biotech.register(modEventBus, MinecraftForge.EVENT_BUS);
        modEventBus.addListener(ModEntities::registerAttributes);
        modEventBus.addListener(ModEntities::registerSpawnPlacements);
        modEventBus.addListener(ModItems::addToCreativeTabs);
        modEventBus.addListener(EventPriority.LOWEST, RevivalCleanup::hideRevivalItems);
        ModPayloads.register();
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> IceAgeSurvivalClient.init(modEventBus, modContainer));

        MinecraftForge.EVENT_BUS.addListener(dev.madebyfelipe.iceagesurvival.item.AnalyzerItem::onLoggedIn);
        MinecraftForge.EVENT_BUS.addListener(dev.madebyfelipe.iceagesurvival.item.AnalyzerItem::onLoggedOut);
        MinecraftForge.EVENT_BUS.addListener(dev.madebyfelipe.iceagesurvival.item.CryoCapsuleItem::onLoggedIn);
        MinecraftForge.EVENT_BUS.addListener(dev.madebyfelipe.iceagesurvival.item.AnalyzerSlot::onPlayerTick);
        MinecraftForge.EVENT_BUS.addListener(dev.madebyfelipe.iceagesurvival.item.AnalyzerSlot::onDeath);
        MinecraftForge.EVENT_BUS.addListener(dev.madebyfelipe.iceagesurvival.item.AnalyzerSlot::onDrops);
        MinecraftForge.EVENT_BUS.addListener(dev.madebyfelipe.iceagesurvival.item.AnalyzerSlot::onToss);
        MinecraftForge.EVENT_BUS.addListener(dev.madebyfelipe.iceagesurvival.item.AnalyzerSlot::onContainerOpen);
        MinecraftForge.EVENT_BUS.addListener(dev.madebyfelipe.iceagesurvival.item.AnalyzerSlot::onEntityInteract);
        MinecraftForge.EVENT_BUS.addListener(dev.madebyfelipe.iceagesurvival.item.AnalyzerSlot::onLoggedIn);
        MinecraftForge.EVENT_BUS.addListener(dev.madebyfelipe.iceagesurvival.item.AnalyzerSlot::onLoggedOut);
        MinecraftForge.EVENT_BUS.addListener(dev.madebyfelipe.iceagesurvival.item.SignalReceiverItem::onPlayerTick);
        MinecraftForge.EVENT_BUS.addListener(dev.madebyfelipe.iceagesurvival.item.SignalReceiverItem::onLoggedOut);
        MinecraftForge.EVENT_BUS.addListener(dev.madebyfelipe.iceagesurvival.survivor.Dodge::onAttack);
        MinecraftForge.EVENT_BUS.addListener(dev.madebyfelipe.iceagesurvival.survivor.Dodge::onLoggedOut);
        MinecraftForge.EVENT_BUS.addListener(dev.madebyfelipe.iceagesurvival.survivor.Dodge::onServerStopped);
        MinecraftForge.EVENT_BUS.addListener(WildSpawner::onServerTick);
        dev.madebyfelipe.iceagesurvival.hunted.Hunted.register(MinecraftForge.EVENT_BUS);
        MinecraftForge.EVENT_BUS.addListener(dev.madebyfelipe.iceagesurvival.world.CaveMonsters::onPosition);
        MinecraftForge.EVENT_BUS.addListener(dev.madebyfelipe.iceagesurvival.world.CaveMonsters::onFinalize);
        MinecraftForge.EVENT_BUS.addListener(StarterApexKeeper::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(GroupSpacing::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(VillageInteractions::onEntityJoin);
        MinecraftForge.EVENT_BUS.addListener(GroupSpacing::onLevelLoad);
        MinecraftForge.EVENT_BUS.addListener(GroupSpacing::onLevelUnload);
        MinecraftForge.EVENT_BUS.addListener(StarterApexKeeper::onDeath);
        MinecraftForge.EVENT_BUS.addListener(dev.madebyfelipe.iceagesurvival.entity.SwallowStrike::onAttack);
        MinecraftForge.EVENT_BUS.addListener(dev.madebyfelipe.iceagesurvival.entity.TailClubStrike::onHurt);
        MinecraftForge.EVENT_BUS.addListener(dev.madebyfelipe.iceagesurvival.entity.HuntHits::onHurt);
        MinecraftForge.EVENT_BUS.addListener(dev.madebyfelipe.iceagesurvival.effect.BrokenLegEffect::onJump);
        MinecraftForge.EVENT_BUS.addListener(DebugCommands::register);

        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT,
                dev.madebyfelipe.iceagesurvival.config.ClientConfig.SPEC);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
