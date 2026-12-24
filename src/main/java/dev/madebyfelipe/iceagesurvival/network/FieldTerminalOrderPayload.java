package dev.madebyfelipe.iceagesurvival.network;

import dev.madebyfelipe.iceagesurvival.terminal.FieldTerminals;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/**
 * Um pedido feito na tela do terminal de campo; o servidor confere tudo.
 *
 * @param offer o que comprar
 * @param slot  o espaço do inventário onde está o implante a refazer
 */
public record FieldTerminalOrderPayload(BlockPos base, FieldTerminals.Order order, Optional<ResourceLocation> offer, int slot) {
    public static FieldTerminalOrderPayload buy(BlockPos base, ResourceLocation offer) {
        return new FieldTerminalOrderPayload(base, FieldTerminals.Order.BUY, Optional.of(offer), -1);
    }

    public static FieldTerminalOrderPayload treat(BlockPos base) {
        return new FieldTerminalOrderPayload(base, FieldTerminals.Order.TREAT, Optional.empty(), -1);
    }

    public static FieldTerminalOrderPayload revive(BlockPos base, int slot) {
        return new FieldTerminalOrderPayload(base, FieldTerminals.Order.REVIVE, Optional.empty(), slot);
    }

    public static void encode(FieldTerminalOrderPayload message, FriendlyByteBuf buf) {
        buf.writeBlockPos(message.base);
        buf.writeEnum(message.order);
        buf.writeOptional(message.offer, FriendlyByteBuf::writeResourceLocation);
        buf.writeVarInt(message.slot + 1);
    }

    public static FieldTerminalOrderPayload decode(FriendlyByteBuf buf) {
        return new FieldTerminalOrderPayload(buf.readBlockPos(), buf.readEnum(FieldTerminals.Order.class),
                buf.readOptional(FriendlyByteBuf::readResourceLocation), buf.readVarInt() - 1);
    }

    public static void handle(FieldTerminalOrderPayload message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        ServerPlayer player = context.getSender();
        context.enqueueWork(() -> {
            if (player != null) {
                ModPayloads.sendToPlayer(player, new FieldTerminalReplyPayload(FieldTerminals.order(player, message.base,
                        message.order, message.offer.orElse(null), message.slot)));
            }
        });
        context.setPacketHandled(true);
    }
}
