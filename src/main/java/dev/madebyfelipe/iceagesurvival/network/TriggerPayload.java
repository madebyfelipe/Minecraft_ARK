package dev.madebyfelipe.iceagesurvival.network;

import dev.madebyfelipe.iceagesurvival.firearm.GunControls;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/** Cliente → servidor: o gatilho da arma na mão foi apertado ou solto. */
public record TriggerPayload(boolean down) {
    public static void encode(TriggerPayload message, FriendlyByteBuf buf) {
        buf.writeBoolean(message.down);
    }

    public static TriggerPayload decode(FriendlyByteBuf buf) {
        return new TriggerPayload(buf.readBoolean());
    }

    public static void handle(TriggerPayload message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null || player.isSpectator()) {
                return;
            }
            if (message.down) {
                GunControls.of(player).trigger().press(player.level().getGameTime());
            } else {
                GunControls.of(player).trigger().release();
            }
        });
        context.setPacketHandled(true);
    }
}
