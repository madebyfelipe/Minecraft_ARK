package dev.madebyfelipe.iceagesurvival.firearm;

import dev.madebyfelipe.iceagesurvival.core.firearms.Firearm;
import dev.madebyfelipe.iceagesurvival.core.firearms.Trigger;
import dev.madebyfelipe.iceagesurvival.network.FirearmReloadPayload;
import dev.madebyfelipe.iceagesurvival.network.ModPayloads;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.fml.LogicalSide;

/**
 * O que um jogador faz com a arma na mão: o gatilho, a espera entre os tiros e a recarga em andamento. O servidor tem
 * um por jogador e é quem manda; o cliente tem o do jogador local, para o coice sair no mesmo instante do clique.
 *
 * <p>A recarga não prende: atirar, esquivar ou trocar de arma a interrompe, e a munição só sai da mochila quando entra
 * no pente. Na escopeta entra uma por uma; nas de pente, todas de uma vez, perto do fim.
 */
public final class GunControls {
    private static final Map<UUID, GunControls> SERVER = new HashMap<>();
    /** Sem munição, o clique seco não repete antes disto. */
    private static final int EMPTY_INTERVAL = 10;

    private final Trigger trigger = new Trigger();
    private long readyAt = Long.MIN_VALUE;
    @Nullable
    private Reload reload;
    @Nullable
    private Item item;
    private int slot = -1;
    /** Só no cliente: até quando vai a recarga que o servidor começou. */
    private long reloadEnd = Long.MIN_VALUE;

    private static final class Reload {
        private final InteractionHand hand;
        private final Firearm gun;
        private final long start;
        private final int need;
        private int loaded;

        private Reload(InteractionHand hand, Firearm gun, long start, int need) {
            this.hand = hand;
            this.gun = gun;
            this.start = start;
            this.need = need;
        }
    }

    /** O do jogador, no servidor. */
    public static GunControls of(Player player) {
        return SERVER.computeIfAbsent(player.getUUID(), id -> new GunControls());
    }

    public Trigger trigger() {
        return trigger;
    }

    public boolean reloading() {
        return reload != null;
    }

    /** No cliente: o servidor começou uma recarga que vai até {@code until}, ou a largou. */
    public void expectReload(long until) {
        reloadEnd = until;
    }

    /** Se a arma pode atirar agora, sem contar a recarga (que o tiro interrompe). */
    public boolean ready(long now) {
        return now >= readyAt;
    }

    /**
     * Um tick com a arma na mão.
     *
     * @param now o relógio de quem chama; só precisa andar de um em um
     */
    public void tick(Player player, long now) {
        InteractionHand held = HandGun.held(player);
        ItemStack stack = held == null ? ItemStack.EMPTY : player.getItemInHand(held);
        int current = held == InteractionHand.OFF_HAND ? -2 : player.getInventory().selected;
        if (stack.getItem() != item || current != slot) {
            if (item != null) {
                trigger.reset();
                cancelReload(player);
            }
            item = stack.getItem();
            slot = current;
        }
        if (reload != null) {
            tickReload(player, now);
        }
        InteractionHand hand = HandGun.trigger(player);
        if (hand == null || player.isSpectator() || !player.isAlive()) {
            return;
        }
        ItemStack gun = player.getItemInHand(hand);
        HandGun type = (HandGun) gun.getItem();
        // Segurar o gatilho espera a recarga acabar; só um clique novo a interrompe, e só se há com que atirar.
        boolean free = ready(now) && !player.getCooldowns().isOnCooldown(gun.getItem())
                && (reload == null && now >= reloadEnd || trigger.waiting(now) && FirearmItem.rounds(gun) > 0);
        if (!trigger.pull(now, type.automatic(), free)) {
            return;
        }
        cancelReload(player);
        boolean fired = type.shoot(player.level(), player, hand, gun);
        boolean server = !player.level().isClientSide;
        readyAt = now + (fired ? type.interval() : server ? EMPTY_INTERVAL : 0);
        if (server && gun.getItem() instanceof FirearmItem && FirearmItem.rounds(gun) <= 0) {
            startReload(player, hand, now);
        }
    }

    /** A tecla de recarga, ou o pente que esvaziou; só no servidor. Sem munição, o clique seco. */
    public void startReload(Player player, InteractionHand hand, long now) {
        ItemStack stack = player.getItemInHand(hand);
        if (reload != null || !(stack.getItem() instanceof FirearmItem firearm)) {
            return;
        }
        Firearm gun = firearm.gun();
        int need = gun.magazine() - FirearmItem.rounds(stack);
        if (need <= 0) {
            return;
        }
        if (!player.getAbilities().instabuild) {
            need = Math.min(need, player.getInventory().countItem(Firearms.ammo(gun.ammo())));
        }
        if (need <= 0) {
            FirearmShots.dryClick(player, gun);
            return;
        }
        reload = new Reload(hand, gun, now, need);
        if (HandGun.aiming(player)) {
            player.stopUsingItem();
        }
        sound(player, Firearms.RELOAD_SOUNDS.get(gun).get());
        ModPayloads.sendToTrackingAndSelf(player, new FirearmReloadPayload(player.getId(), gun,
                hand == InteractionHand.MAIN_HAND, gun.reloadTicks(need), need));
    }

    private void tickReload(Player player, long now) {
        ItemStack stack = player.getItemInHand(reload.hand);
        int elapsed = (int) (now - reload.start);
        int due = reload.gun.loaded(elapsed, reload.need) - reload.loaded;
        if (due > 0) {
            int taken = player.getAbilities().instabuild ? due
                    : FirearmShots.take(player, Firearms.ammo(reload.gun.ammo()), due);
            reload.loaded += due;
            FirearmItem.setRounds(stack, FirearmItem.rounds(stack) + taken);
            if (reload.gun.loadsSingly()) {
                sound(player, Firearms.SHELL_IN.get());
            }
        }
        if (reload.gun.loadsSingly() && elapsed == reload.gun.closesAt(reload.need)) {
            sound(player, Firearms.PUMP.get());
        }
        if (elapsed >= reload.gun.reloadTicks(reload.need)) {
            reload = null;
        }
    }

    /** Larga a recarga no meio; o que já entrou no pente fica. */
    public void cancelReload(Player player) {
        reloadEnd = Long.MIN_VALUE;
        if (reload == null) {
            return;
        }
        ModPayloads.sendToTrackingAndSelf(player, new FirearmReloadPayload(player.getId(), reload.gun,
                reload.hand == InteractionHand.MAIN_HAND, 0, 0));
        reload = null;
    }

    private static void sound(Player player, SoundEvent sound) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, 0.9F,
                0.97F + player.getRandom().nextFloat() * 0.06F);
    }

    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.side == LogicalSide.SERVER
                && event.player instanceof ServerPlayer player) {
            of(player).tick(player, player.level().getGameTime());
        }
    }

    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        SERVER.remove(event.getEntity().getUUID());
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        SERVER.clear();
    }
}
