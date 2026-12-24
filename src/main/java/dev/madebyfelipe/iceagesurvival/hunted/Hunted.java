package dev.madebyfelipe.iceagesurvival.hunted;

import dev.madebyfelipe.iceagesurvival.item.DungItem;
import dev.madebyfelipe.iceagesurvival.network.HushPayload;
import dev.madebyfelipe.iceagesurvival.network.ModPayloads;
import dev.madebyfelipe.iceagesurvival.registry.ModEffects;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/** Liga a caçada ao jogo: acompanha cada pessoa, espalha os barulhos dela e avisa o cliente quando a mata se cala. */
public final class Hunted {
    /** Respiro ao entrar no mundo e ao renascer, em segundos. */
    private static final int FIRST_REST = 120;
    /** Só avisa o cliente quando o silêncio muda ao menos isto. */
    private static final double HUSH_STEP = 0.08;
    private static final int MUD_TICKS = 20 * 60 * 3;
    private static final Map<UUID, Double> SENT = new HashMap<>();

    private Hunted() {
    }

    public static void register(IEventBus events) {
        events.addListener(Hunted::onPlayerTick);
        events.addListener(Hunted::onLogin);
        events.addListener(Hunted::onRespawn);
        events.addListener(Hunted::onLogout);
        events.addListener(Hunted::onBreak);
        events.addListener(Hunted::onUseBlock);
        events.addListener(Hunted::onExplosion);
        events.addListener(Hunted::onStopped);
    }

    private static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player) || player.isSpectator()) {
            return;
        }
        Quarry quarry = Quarry.of(player);
        quarry.tick(player);
        if (player.isInWater()) {
            player.removeEffect(ModEffects.SCENT_MASK.get());
        }
        if (player.tickCount % 20 == 0) {
            double hush = player.isAlive() ? quarry.second(player) : 0.0;
            double sent = SENT.getOrDefault(player.getUUID(), 0.0);
            if (Math.abs(hush - sent) >= HUSH_STEP || hush == 0.0 && sent != 0.0) {
                SENT.put(player.getUUID(), hush);
                ModPayloads.sendToPlayer(player, new HushPayload((float) hush));
            }
        }
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        Quarry.of(event.getEntity()).begin(FIRST_REST);
    }

    private static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        Quarry.of(event.getEntity()).begin(FIRST_REST);
    }

    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Quarry.forget(event.getEntity());
        SENT.remove(event.getEntity().getUUID());
    }

    private static void onStopped(ServerStoppedEvent event) {
        Quarry.clear();
        SENT.clear();
    }

    /** Agachado e de mão vazia, um punhado de lama no corpo: menos tempo que o esterco. */
    private static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (event.getHand() == InteractionHand.MAIN_HAND && player.isShiftKeyDown()
                && player.getMainHandItem().isEmpty() && !player.isInWater()
                && event.getLevel().getBlockState(event.getPos()).is(Blocks.MUD)) {
            DungItem.smear(event.getLevel(), player, MUD_TICKS);
            player.swing(InteractionHand.MAIN_HAND);
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        }
    }

    private static void onExplosion(ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level) {
            Noise.make(level, event.getExplosion().getPosition(), Noise.BLAST,
                    event.getExplosion().getIndirectSourceEntity() instanceof ServerPlayer player ? player : null);
        }
    }

    private static void onBreak(BlockEvent.BreakEvent event) {
        Player player = event.getPlayer();
        if (event.getLevel() instanceof ServerLevel level && player instanceof ServerPlayer && !player.isShiftKeyDown()
                && event.getState().getDestroySpeed(level, event.getPos()) > 0.0F) {
            Noise.make(level, Vec3.atCenterOf(event.getPos()), Noise.BLOCK, player);
        }
    }
}
