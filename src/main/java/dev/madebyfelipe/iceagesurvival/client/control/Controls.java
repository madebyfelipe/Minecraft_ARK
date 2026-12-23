package dev.madebyfelipe.iceagesurvival.client.control;

import dev.madebyfelipe.iceagesurvival.client.firearm.ScopeOverlay;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;

/** Liga os comandos do sobrevivente: gatilho e mira, esquiva, giro, câmera do ombro e o ponto da mira. */
public final class Controls {
    private Controls() {
    }

    public static void init(IEventBus modEventBus) {
        modEventBus.addListener(MoveInput::registerKeys);
        modEventBus.addListener(Controls::registerOverlays);
        IEventBus game = MinecraftForge.EVENT_BUS;
        game.addListener(GunInput::onClientTick);
        game.addListener(GunInput::onInteraction);
        game.addListener(GunInput::onFov);
        game.addListener(GunInput::onHighlight);
        game.addListener(GunInput::onMovement);
        game.addListener(MoveInput::onClientTick);
        game.addListener(MoveInput::onCameraAngles);
        game.addListener(ShoulderCamera::onCameraAngles);
        game.addListener(ViewKick::onRenderTick);
        game.addListener(Reticle::onRenderLevel);
        game.addListener(Reticle::onOverlay);
        game.addListener(Controls::onLoggingOut);
    }

    private static void registerOverlays(RegisterGuiOverlaysEvent event) {
        event.registerBelowAll("scope", ScopeOverlay::render);
        event.registerAbove(VanillaGuiOverlay.CROSSHAIR.id(), "reticle", Reticle::render);
    }

    private static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        GunInput.clear();
        ViewKick.clear();
        MoveInput.clear();
    }
}
