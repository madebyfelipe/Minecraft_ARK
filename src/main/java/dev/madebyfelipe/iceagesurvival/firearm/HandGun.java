package dev.madebyfelipe.iceagesurvival.firearm;

import dev.madebyfelipe.iceagesurvival.entity.PrehistoricCreature;
import javax.annotation.Nullable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Uma arma de gatilho: o botão esquerdo atira e o direito mira ({@link GunControls}). Vale para as armas de fogo e
 * para as tranquilizantes.
 */
public interface HandGun {
    /** Segurar o botão atira sem parar. */
    boolean automatic();

    /** Ticks entre um tiro e o próximo. */
    int interval();

    /** Fração do campo de visão que sobra ao mirar. */
    double aimZoom();

    /** Fração da velocidade de quem anda mirando. */
    double aimPace();

    /**
     * Um tiro, nos dois lados: o servidor atira, o cliente só faz o coice.
     *
     * @return se saiu tiro; {@code false} sem munição
     */
    boolean shoot(Level level, Player player, InteractionHand hand, ItemStack stack);

    /** Se o jogador está mirando com uma arma: segurando o botão direito. */
    static boolean aiming(Player player) {
        return player.isUsingItem() && player.getUseItem().getItem() instanceof HandGun;
    }

    /**
     * A mão cuja arma o botão esquerdo dispara: a que está mirando ou a principal. Montado, o botão esquerdo é a
     * mordida da montaria; mirando, é o tiro.
     */
    @Nullable
    static InteractionHand trigger(Player player) {
        if (aiming(player)) {
            return player.getUsedItemHand();
        }
        boolean rider = player.getVehicle() instanceof PrehistoricCreature mount
                && mount.getControllingPassenger() == player;
        return !rider && player.getMainHandItem().getItem() instanceof HandGun ? InteractionHand.MAIN_HAND : null;
    }

    /** A arma na mão, a principal primeiro; {@code null} sem nenhuma. */
    @Nullable
    static InteractionHand held(Player player) {
        return player.getMainHandItem().getItem() instanceof HandGun ? InteractionHand.MAIN_HAND
                : player.getOffhandItem().getItem() instanceof HandGun ? InteractionHand.OFF_HAND : null;
    }
}
