package dev.madebyfelipe.iceagesurvival.client.control;

import dev.madebyfelipe.iceagesurvival.firearm.GunControls;
import dev.madebyfelipe.iceagesurvival.firearm.HandGun;
import dev.madebyfelipe.iceagesurvival.network.ModPayloads;
import dev.madebyfelipe.iceagesurvival.network.TriggerPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.event.TickEvent;

/**
 * Os botões do mouse com uma arma na mão: o esquerdo é o gatilho, o direito mira. O cliente roda a mesma conta do
 * servidor ({@link GunControls}) para o coice sair no instante do clique, e avisa só quando o botão muda.
 */
public final class GunInput {
    /** Ticks para a arma chegar ao olho. */
    private static final float AIM_TICKS = 4.0F;
    /** Quanto da velocidade sobra enquanto se recarrega: não dá para correr. */
    private static final float RELOAD_PACE = 0.72F;
    /** O vanilla anda a isto com um item em uso; a mira tem o passo dela. */
    private static final float VANILLA_USE_PACE = 0.2F;

    private static GunControls controls = new GunControls();
    private static boolean down;
    private static long clock;
    private static float aim;
    private static float lastAim;
    private static double zoom = 1.0;
    private static long reloadEnd = Long.MIN_VALUE;

    private GunInput() {
    }

    /** Quanto a arma está no olho, de 0 a 1, já suavizado. */
    public static float aim(float partialTick) {
        float raw = lastAim + (aim - lastAim) * partialTick;
        return raw * raw * (3.0F - 2.0F * raw);
    }

    public static boolean reloading() {
        return clock < reloadEnd;
    }

    /** O servidor começou uma recarga deste jogador, de tantos ticks; 0 a interrompe. */
    public static void onReload(int ticks) {
        reloadEnd = ticks <= 0 ? Long.MIN_VALUE : clock + ticks;
        controls.expectReload(reloadEnd);
    }

    /** Antes de o vanilla olhar os botões, para o clique ser do gatilho e não do soco. */
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.isPaused()) {
            return;
        }
        if (event.phase == TickEvent.Phase.START) {
            InteractionHand hand = minecraft.screen == null && player.isAlive() && !player.isSpectator()
                    ? HandGun.trigger(player) : null;
            boolean pressed = false;
            while (hand != null && minecraft.options.keyAttack.consumeClick()) {
                pressed = true;
            }
            boolean held = hand != null && minecraft.options.keyAttack.isDown();
            if (pressed) {
                down = true;
                controls.trigger().press(clock);
                ModPayloads.sendToServer(new TriggerPayload(true));
            }
            if (down && !held) {
                down = false;
                controls.trigger().release();
                ModPayloads.sendToServer(new TriggerPayload(false));
            }
            return;
        }
        clock++;
        controls.tick(player, clock);
        lastAim = aim;
        boolean aiming = HandGun.aiming(player);
        if (aiming) {
            zoom = ((HandGun) player.getUseItem().getItem()).aimZoom();
            player.setSprinting(false);
        }
        aim = Math.max(0.0F, Math.min(1.0F, aim + (aiming ? 1.0F : -1.0F) / AIM_TICKS));
    }

    /** Segurar o botão esquerdo com a arma na mão não quebra bloco. */
    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (event.isAttack() && player != null && HandGun.trigger(player) != null) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    /** Com a arma na mão não se quebra bloco: o contorno dele só atrapalharia a mira. */
    public static void onHighlight(RenderHighlightEvent.Block event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && HandGun.held(player) != null) {
            event.setCanceled(true);
        }
    }

    public static void onFov(ComputeFovModifierEvent event) {
        if (HandGun.aiming(event.getPlayer())) {
            event.setNewFovModifier((float) (event.getNewFovModifier() * zoom));
        }
    }

    public static void onMovement(MovementInputUpdateEvent event) {
        float pace = 1.0F;
        if (HandGun.aiming(event.getEntity()) && !event.getEntity().isPassenger()) {
            pace = (float) ((HandGun) event.getEntity().getUseItem().getItem()).aimPace() / VANILLA_USE_PACE;
        } else if (reloading()) {
            pace = RELOAD_PACE;
        }
        event.getInput().forwardImpulse *= pace;
        event.getInput().leftImpulse *= pace;
    }

    static void clear() {
        controls = new GunControls();
        down = false;
        aim = 0.0F;
        lastAim = 0.0F;
        reloadEnd = Long.MIN_VALUE;
    }
}
