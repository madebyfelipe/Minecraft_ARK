package dev.madebyfelipe.iceagesurvival.client.skin;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import dev.madebyfelipe.iceagesurvival.client.TechStyle;
import dev.madebyfelipe.iceagesurvival.config.ClientConfig;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.AbstractPackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.slf4j.Logger;

/**
 * As telas do Minecraft com a cara do resto do jogo. Um pacote de recursos virtual entrega, no lugar das texturas de
 * interface, as mesmas repintadas por {@link SkinPainter}; os títulos escuros viram claros.
 */
public final class ScreenSkin {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String NAME = "extinction_protocol_screens";
    private static final Set<String> PANELS = Set.of("container/inventory", "container/generic_54",
            "container/crafting_table", "container/furnace", "container/blast_furnace", "container/smoker",
            "container/dispenser", "container/hopper", "container/shulker_box", "container/anvil", "container/smithing",
            "container/villager2", "container/enchanting_table", "container/brewing_stand", "container/horse",
            "container/cartography_table", "container/loom", "container/beacon", "container/grindstone",
            "container/stonecutter", "container/creative_inventory/tab_items",
            "container/creative_inventory/tab_item_search", "container/creative_inventory/tab_inventory",
            "container/creative_inventory/tabs", "container/bundle", "recipe_book", "recipe_button",
            "advancements/window", "advancements/tabs", "advancements/widgets", "toasts", "tab_button", "checkbox");
    private static final int TITLE = 0xE6EEF0;
    private static final Style TITLE_STYLE = Style.EMPTY.withColor(TITLE);
    private static boolean tabsPainted;

    private ScreenSkin() {
    }

    public static void init(IEventBus modEventBus) {
        modEventBus.addListener(ScreenSkin::onFindPacks);
        MinecraftForge.EVENT_BUS.addListener(ScreenSkin::onScreenInit);
        MinecraftForge.EVENT_BUS.addListener(ScreenSkin::onTooltip);
    }

    private static boolean on() {
        return ClientConfig.on(ClientConfig.FIELD_SCREENS);
    }

    private static void onFindPacks(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES || !on()) {
            return;
        }
        event.addRepositorySource(packs -> packs.accept(Pack.create(NAME, Component.literal("Extinction Protocol"), true,
                Skinned::new, new Pack.Info(Component.translatable("iceagesurvival.skin.description"),
                        SharedConstants.getCurrentVersion().getPackVersion(PackType.CLIENT_RESOURCES),
                        FeatureFlagSet.of()),
                PackType.CLIENT_RESOURCES, Pack.Position.TOP, false, PackSource.BUILT_IN)));
    }

    /** Os títulos das telas do Minecraft são escuros por código: num componente com cor própria, vale a cor dele. */
    private static void onScreenInit(ScreenEvent.Init.Pre event) {
        if (!on() || !(event.getScreen() instanceof AbstractContainerScreen<?> screen)
                || !screen.getClass().getName().startsWith("net.minecraft.")) {
            return;
        }
        paintTabs();
        try {
            // title e playerInventoryTitle: finais, mas de instância.
            ObfuscationReflectionHelper.setPrivateValue(Screen.class, screen,
                    screen.getTitle().copy().withStyle(style -> style.withColor(TITLE)), "f_96539_");
            Component inventory = ObfuscationReflectionHelper.getPrivateValue(AbstractContainerScreen.class, screen,
                    "f_169604_");
            if (inventory != null) {
                ObfuscationReflectionHelper.setPrivateValue(AbstractContainerScreen.class, screen,
                        inventory.copy().withStyle(TITLE_STYLE), "f_169604_");
            }
        } catch (RuntimeException e) {
            LOGGER.warn("Não deu para clarear o título de {}", screen.getClass().getSimpleName(), e);
        }
    }

    private static void paintTabs() {
        if (tabsPainted) {
            return;
        }
        tabsPainted = true;
        for (CreativeModeTab tab : BuiltInRegistries.CREATIVE_MODE_TAB) {
            try {
                ObfuscationReflectionHelper.setPrivateValue(CreativeModeTab.class, tab, TITLE, "labelColor");
            } catch (RuntimeException e) {
                LOGGER.warn("Não deu para clarear os nomes das abas do criativo", e);
                return;
            }
        }
    }

    private static void onTooltip(RenderTooltipEvent.Color event) {
        if (!on()) {
            return;
        }
        event.setBackground(0xF00A1A22);
        event.setBorderStart(TechStyle.METAL);
        event.setBorderEnd(TechStyle.METAL_DARK);
    }

    /** O pacote virtual: cada textura é a do Minecraft, repintada na hora em que o jogo a pede. */
    private static final class Skinned extends AbstractPackResources {
        private static final String FOLDER = "textures/gui/";

        Skinned(String name) {
            super(name, true);
        }

        @Nullable
        @Override
        public IoSupplier<InputStream> getRootResource(String... path) {
            return null;
        }

        @Nullable
        @Override
        public IoSupplier<InputStream> getResource(PackType type, ResourceLocation id) {
            if (type != PackType.CLIENT_RESOURCES || !id.getNamespace().equals("minecraft")
                    || !id.getPath().startsWith(FOLDER) || !id.getPath().endsWith(".png")) {
                return null;
            }
            String name = id.getPath().substring(FOLDER.length(), id.getPath().length() - 4);
            boolean panel = PANELS.contains(name);
            if (!panel && !name.equals("widgets") && !name.equals("slider") && !name.equals("options_background")
                    && !name.equals("light_dirt_background")) {
                return null;
            }
            IoSupplier<InputStream> original = Minecraft.getInstance().getVanillaPackResources().getResource(type, id);
            return original == null ? null : () -> {
                try (InputStream in = original.get(); NativeImage image = NativeImage.read(in)) {
                    switch (name) {
                        case "widgets" -> SkinPainter.widgets(image);
                        case "slider" -> SkinPainter.slider(image);
                        case "options_background", "light_dirt_background" -> SkinPainter.treadPlate(image);
                        default -> SkinPainter.steel(image, !name.startsWith("advancements/w") && !name.equals("toasts"));
                    }
                    return new ByteArrayInputStream(image.asByteArray());
                }
            };
        }

        @Override
        public void listResources(PackType type, String namespace, String path, ResourceOutput output) {
        }

        @Override
        public Set<String> getNamespaces(PackType type) {
            return type == PackType.CLIENT_RESOURCES ? Set.of("minecraft") : Set.of();
        }

        @Nullable
        @Override
        public <T> T getMetadataSection(net.minecraft.server.packs.metadata.MetadataSectionSerializer<T> section) {
            return null;
        }

        @Override
        public void close() {
        }
    }
}
