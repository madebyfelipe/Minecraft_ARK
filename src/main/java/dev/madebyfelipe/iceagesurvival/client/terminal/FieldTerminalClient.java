package dev.madebyfelipe.iceagesurvival.client.terminal;

import dev.madebyfelipe.iceagesurvival.network.FieldTerminalPayload;
import dev.madebyfelipe.iceagesurvival.network.FieldTerminalReplyPayload;
import dev.madebyfelipe.iceagesurvival.terminal.FieldTerminals;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

/** O lado do cliente dos terminais de campo: a tela e o corpo caído. */
public final class FieldTerminalClient {
    private FieldTerminalClient() {
    }

    public static void init(IEventBus modEventBus) {
        modEventBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(FieldTerminals.FALLEN_SURVIVOR.get(), FallenSurvivorRenderer::new));
        MinecraftForge.EVENT_BUS.addListener(FieldTerminalClient::onScreenOpening);
        FieldTerminalPayload.setClientHandler(FieldTerminalScreen::open);
        FieldTerminalReplyPayload.setClientHandler(FieldTerminalScreen::reply);
    }

    /** A tela de morte do Minecraft sai; a causa da morte passa para a nossa. */
    private static void onScreenOpening(ScreenEvent.Opening event) {
        if (event.getNewScreen() instanceof DeathScreen vanilla && Minecraft.getInstance().level != null) {
            Component cause = ObfuscationReflectionHelper.getPrivateValue(DeathScreen.class, vanilla, "f_95907_");
            event.setNewScreen(new DownScreen(cause, Minecraft.getInstance().level.getLevelData().isHardcore()));
        }
    }
}
