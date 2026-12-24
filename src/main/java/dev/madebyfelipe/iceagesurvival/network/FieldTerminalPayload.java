package dev.madebyfelipe.iceagesurvival.network;

import dev.madebyfelipe.iceagesurvival.terminal.TerminalRecords;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

/**
 * Abre a tela do terminal de campo.
 *
 * @param base   a metade de baixo do terminal
 * @param linked se a volta passou a ser aqui agora (antes era em outro lugar)
 * @param credit amostras dadas agora a quem nunca tinha usado um terminal
 * @param body   o último corpo que ainda guarda amostras
 */
public record FieldTerminalPayload(BlockPos base, boolean linked, int credit, Optional<TerminalRecords.Body> body) {
    private static Consumer<FieldTerminalPayload> clientHandler = payload -> { };

    public static void setClientHandler(Consumer<FieldTerminalPayload> handler) {
        clientHandler = handler;
    }

    public static void encode(FieldTerminalPayload message, FriendlyByteBuf buf) {
        buf.writeBlockPos(message.base);
        buf.writeBoolean(message.linked);
        buf.writeVarInt(message.credit);
        buf.writeOptional(message.body, TerminalRecords.Body::write);
    }

    public static FieldTerminalPayload decode(FriendlyByteBuf buf) {
        return new FieldTerminalPayload(buf.readBlockPos(), buf.readBoolean(), buf.readVarInt(),
                buf.readOptional(TerminalRecords.Body::read));
    }

    public static void handle(FieldTerminalPayload message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> clientHandler.accept(message));
        context.setPacketHandled(true);
    }
}
