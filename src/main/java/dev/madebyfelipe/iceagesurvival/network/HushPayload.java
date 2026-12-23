package dev.madebyfelipe.iceagesurvival.network;

import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

/** Servidor → cliente: quanto a mata se calou em volta deste jogador, de 0 (os sons de sempre) a 1 (silêncio). */
public record HushPayload(float amount) {
    private static Consumer<HushPayload> clientHandler = payload -> { };

    public static void encode(HushPayload message, FriendlyByteBuf buf) {
        buf.writeFloat(message.amount);
    }

    public static HushPayload decode(FriendlyByteBuf buf) {
        return new HushPayload(buf.readFloat());
    }

    public static void setClientHandler(Consumer<HushPayload> handler) {
        clientHandler = handler;
    }

    public static void handle(HushPayload message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> clientHandler.accept(message));
        context.setPacketHandled(true);
    }
}
