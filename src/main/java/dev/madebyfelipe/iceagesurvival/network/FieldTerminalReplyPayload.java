package dev.madebyfelipe.iceagesurvival.network;

import dev.madebyfelipe.iceagesurvival.terminal.FieldTerminals;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

/** O que o terminal respondeu a um pedido, para a linha de baixo da tela. */
public record FieldTerminalReplyPayload(FieldTerminals.Reply reply) {
    private static Consumer<FieldTerminals.Reply> clientHandler = reply -> { };

    public static void setClientHandler(Consumer<FieldTerminals.Reply> handler) {
        clientHandler = handler;
    }

    public static void encode(FieldTerminalReplyPayload message, FriendlyByteBuf buf) {
        buf.writeEnum(message.reply);
    }

    public static FieldTerminalReplyPayload decode(FriendlyByteBuf buf) {
        return new FieldTerminalReplyPayload(buf.readEnum(FieldTerminals.Reply.class));
    }

    public static void handle(FieldTerminalReplyPayload message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> clientHandler.accept(message.reply));
        context.setPacketHandled(true);
    }
}
