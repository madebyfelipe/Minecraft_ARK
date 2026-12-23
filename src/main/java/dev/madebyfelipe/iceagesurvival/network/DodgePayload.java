package dev.madebyfelipe.iceagesurvival.network;

import dev.madebyfelipe.iceagesurvival.survivor.Dodge;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/** Cliente → servidor: o jogador deu um passo de esquiva. */
public record DodgePayload() {
    public static void encode(DodgePayload message, FriendlyByteBuf buf) {
    }

    public static DodgePayload decode(FriendlyByteBuf buf) {
        return new DodgePayload();
    }

    public static void handle(DodgePayload message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                Dodge.step(player);
            }
        });
        context.setPacketHandled(true);
    }
}
