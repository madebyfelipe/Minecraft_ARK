package dev.madebyfelipe.iceagesurvival.terminal;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/** O que os terminais sabem de cada pessoa: onde caiu o último corpo com amostras e quem já recebeu o crédito inicial. */
public final class TerminalRecords extends SavedData {
    private static final String NAME = "iceagesurvival_field_terminals";

    /** O último corpo de alguém que ainda guarda amostras. */
    public record Body(UUID entity, ResourceKey<Level> dimension, BlockPos pos, int samples) {
        public static void write(FriendlyByteBuf buf, Body body) {
            buf.writeUUID(body.entity);
            buf.writeResourceKey(body.dimension);
            buf.writeBlockPos(body.pos);
            buf.writeVarInt(body.samples);
        }

        public static Body read(FriendlyByteBuf buf) {
            return new Body(buf.readUUID(), buf.readResourceKey(Registries.DIMENSION), buf.readBlockPos(), buf.readVarInt());
        }
    }

    private final Map<UUID, Body> bodies = new HashMap<>();
    private final Set<UUID> credited = new HashSet<>();
    private boolean ruled;
    @Nullable
    private BlockPos camp;

    public static TerminalRecords get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TerminalRecords::load, TerminalRecords::new, NAME);
    }

    public Optional<Body> of(UUID player) {
        return Optional.ofNullable(bodies.get(player));
    }

    void fell(UUID player, Body body) {
        bodies.put(player, body);
        setDirty();
    }

    /** O corpo foi revistado: ninguém mais procura por ele. */
    void emptied(UUID player, UUID entity) {
        if (of(player).filter(body -> body.entity.equals(entity)).isPresent()) {
            bodies.remove(player);
            setDirty();
        }
    }

    /** Se esta é a primeira vez que a pessoa liga um terminal; só responde sim uma vez. */
    boolean credit(UUID player) {
        boolean first = credited.add(player);
        if (first) {
            setDirty();
        }
        return first;
    }

    /** Se o mundo ainda não teve a regra da morte acertada; só responde sim uma vez. */
    boolean rule() {
        boolean first = !ruled;
        ruled = true;
        if (first) {
            setDirty();
        }
        return first;
    }

    /** O terminal do começo do mundo; nulo se ainda não foi posto. */
    @Nullable
    BlockPos camp() {
        return camp;
    }

    void camp(BlockPos base) {
        camp = base;
        setDirty();
    }

    private static TerminalRecords load(CompoundTag tag) {
        TerminalRecords records = new TerminalRecords();
        records.ruled = tag.getBoolean("Ruled");
        records.camp = tag.contains("Camp") ? NbtUtils.readBlockPos(tag.getCompound("Camp")) : null;
        for (Tag entry : tag.getList("Credited", Tag.TAG_INT_ARRAY)) {
            records.credited.add(NbtUtils.loadUUID(entry));
        }
        for (Tag entry : tag.getList("Bodies", Tag.TAG_COMPOUND)) {
            CompoundTag body = (CompoundTag) entry;
            ResourceLocation dimension = ResourceLocation.tryParse(body.getString("Dimension"));
            if (dimension != null) {
                records.bodies.put(body.getUUID("Player"), new Body(body.getUUID("Entity"),
                        ResourceKey.create(Registries.DIMENSION, dimension), NbtUtils.readBlockPos(body.getCompound("Pos")),
                        body.getInt("Samples")));
            }
        }
        return records;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean("Ruled", ruled);
        if (camp != null) {
            tag.put("Camp", NbtUtils.writeBlockPos(camp));
        }
        ListTag known = new ListTag();
        credited.forEach(player -> known.add(NbtUtils.createUUID(player)));
        tag.put("Credited", known);
        ListTag list = new ListTag();
        bodies.forEach((player, body) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Player", player);
            entry.putUUID("Entity", body.entity);
            entry.putString("Dimension", body.dimension.location().toString());
            entry.put("Pos", NbtUtils.writeBlockPos(body.pos));
            entry.putInt("Samples", body.samples);
            list.add(entry);
        });
        tag.put("Bodies", list);
        return tag;
    }
}
