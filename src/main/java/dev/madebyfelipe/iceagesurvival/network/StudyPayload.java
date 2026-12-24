package dev.madebyfelipe.iceagesurvival.network;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkEvent;

/**
 * Servidor → cliente, ao colher ou capturar um animal.
 *
 * @param species o animal estudado
 * @param study   quanto o jogador já estudou dele
 * @param samples quantas amostras renderam agora
 * @param opened  os projetos que isto abriu
 */
public record StudyPayload(ResourceLocation species, int study, int samples, List<ResourceLocation> opened) {
    private static Consumer<StudyPayload> clientHandler = payload -> { };

    public static void setClientHandler(Consumer<StudyPayload> handler) {
        clientHandler = handler;
    }

    public static void encode(StudyPayload message, FriendlyByteBuf buf) {
        buf.writeResourceLocation(message.species);
        buf.writeVarInt(message.study);
        buf.writeVarInt(message.samples);
        buf.writeCollection(message.opened, FriendlyByteBuf::writeResourceLocation);
    }

    public static StudyPayload decode(FriendlyByteBuf buf) {
        return new StudyPayload(buf.readResourceLocation(), buf.readVarInt(), buf.readVarInt(),
                buf.readList(FriendlyByteBuf::readResourceLocation));
    }

    public static void handle(StudyPayload message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> clientHandler.accept(message));
        context.setPacketHandled(true);
    }
}
