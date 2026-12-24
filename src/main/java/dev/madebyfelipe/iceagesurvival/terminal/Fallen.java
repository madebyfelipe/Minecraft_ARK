package dev.madebyfelipe.iceagesurvival.terminal;

import dev.madebyfelipe.iceagesurvival.biotech.Biotech;
import dev.madebyfelipe.iceagesurvival.core.terminal.TerminalRules;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerSetSpawnEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;

/**
 * Morrer (D67): volta-se ao último terminal com o equipamento, e metade das amostras fica no corpo. O equipamento fica
 * porque todo mundo novo nasce com {@code keepInventory}; quem preferir a queda do vanilla desliga a regra.
 */
public final class Fallen {
    private Fallen() {
    }

    static void register(IEventBus events) {
        events.addListener(Fallen::onServerStarted);
        events.addListener(EventPriority.LOWEST, Fallen::onDeath);
        events.addListener(Fallen::onSetSpawn);
    }

    private static void onServerStarted(ServerStartedEvent event) {
        if (TerminalRecords.get(event.getServer()).rule()) {
            event.getServer().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY).set(true, event.getServer());
        }
    }

    private static void onDeath(LivingDeathEvent event) {
        // No vazio não há onde o corpo cair: nada fica para trás.
        if (event.getEntity() instanceof ServerPlayer player && !player.isSpectator()
                && player.getY() > player.level().getMinBuildHeight()) {
            fall(player);
        }
    }

    /** O corpo cai aqui com metade das amostras; devolve o corpo. */
    public static FallenSurvivor fall(ServerPlayer player) {
        int left = TerminalRules.leftBehind(FieldTerminals.samples(player));
        if (left > 0) {
            player.getInventory().clearOrCountMatchingItems(stack -> stack.is(Biotech.BIOLOGICAL_SAMPLE.get()), left,
                    player.inventoryMenu.getCraftSlots());
        }
        FallenSurvivor body = FallenSurvivor.leave(player, left);
        if (left > 0) {
            TerminalRecords.get(player.server).fell(player.getUUID(), new TerminalRecords.Body(body.getUUID(),
                    player.level().dimension(), player.blockPosition(), left));
        }
        return body;
    }

    /** Cama e âncora só passam a noite: quem guarda a volta é o terminal (e o {@code /spawnpoint}). */
    private static void onSetSpawn(PlayerSetSpawnEvent event) {
        BlockPos spawn = event.getNewSpawn();
        if (spawn != null && !event.isForced()) {
            event.setCanceled(true);
        }
    }
}
