package dev.madebyfelipe.iceagesurvival.network;

import dev.madebyfelipe.iceagesurvival.core.firearms.Firearm;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

/**
 * Servidor → cliente: alguém começou a recarregar (D58), ou largou a recarga no meio. O cliente toca a animação de
 * recarga da arma e, se for ele mesmo, abaixa a arma na primeira pessoa até o fim da espera. Vai para quem rastreia o
 * atirador e para ele mesmo.
 *
 * @param ticks quanto a recarga dura; 0 = foi interrompida
 * @param need  quantos tiros faltam no pente: na escopeta, quantos cartuchos a animação põe
 */
public record FirearmReloadPayload(int shooterId, Firearm gun, boolean mainHand, int ticks, int need) {
    private static Consumer<FirearmReloadPayload> clientHandler = payload -> { };

    public static void encode(FirearmReloadPayload message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.shooterId);
        buf.writeEnum(message.gun);
        buf.writeBoolean(message.mainHand);
        buf.writeVarInt(message.ticks);
        buf.writeVarInt(message.need);
    }

    public static FirearmReloadPayload decode(FriendlyByteBuf buf) {
        return new FirearmReloadPayload(buf.readVarInt(), buf.readEnum(Firearm.class), buf.readBoolean(),
                buf.readVarInt(), buf.readVarInt());
    }

    public static void setClientHandler(Consumer<FirearmReloadPayload> handler) {
        clientHandler = handler;
    }

    public static void handle(FirearmReloadPayload message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> clientHandler.accept(message));
        context.setPacketHandled(true);
    }
}
