package dev.madebyfelipe.iceagesurvival.survivor;

import dev.madebyfelipe.iceagesurvival.core.motion.DodgeBreath;
import dev.madebyfelipe.iceagesurvival.firearm.GunControls;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;

/**
 * A esquiva no servidor: por um instante, mordida, garra e bote não pegam. Quem anda é o cliente
 * ({@code DodgeInput}); aqui ficam o fôlego, para o cliente não poder inventar, e a defesa.
 */
public final class Dodge {
    private static final Map<UUID, DodgeBreath> BREATHS = new HashMap<>();

    private Dodge() {
    }

    /** O jogador pediu um passo; devolve se ele saiu. */
    public static boolean step(Player player) {
        if (player.isSpectator() || !player.isAlive() || player.isPassenger()
                || !BREATHS.computeIfAbsent(player.getUUID(), id -> new DodgeBreath())
                        .dodge(player.level().getGameTime())) {
            return false;
        }
        GunControls.of(player).cancelReload(player);
        player.causeFoodExhaustion(0.4F);
        return true;
    }

    /** Se um golpe passa direto por este jogador agora. */
    public static boolean safe(Player player) {
        DodgeBreath breath = BREATHS.get(player.getUUID());
        return breath != null && breath.safe(player.level().getGameTime());
    }

    /** Só golpe de corpo: tiro, queda e fogo pegam do mesmo jeito. */
    public static void onAttack(LivingAttackEvent event) {
        if (event.getEntity() instanceof Player player && !player.level().isClientSide
                && event.getSource().getDirectEntity() instanceof LivingEntity && safe(player)) {
            event.setCanceled(true);
        }
    }

    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        BREATHS.remove(event.getEntity().getUUID());
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        BREATHS.clear();
    }
}
