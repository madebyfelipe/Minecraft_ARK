package dev.madebyfelipe.iceagesurvival.world;

import dev.madebyfelipe.iceagesurvival.network.DinoFilePayload;
import dev.madebyfelipe.iceagesurvival.network.ModPayloads;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * A DINO FILE de cada jogador: as espécies que ele já escaneou com o Analisador, na ordem do registro, e quantos
 * registros já recuperou em cada série (postos, base, dossiê; cada série se destrava sempre na mesma ordem, então basta
 * a contagem; o texto fica no manual do cliente), e quanto estudou de cada espécie (amostras e capturas). Fica nos dados do Overworld (vale para o servidor todo) e não se perde
 * ao morrer.
 */
public final class DinoFileData extends SavedData {
    private static final String NAME = "iceagesurvival_dino_file";

    private final Map<UUID, Set<ResourceLocation>> registered = new HashMap<>();
    private final Map<UUID, Map<String, Integer>> records = new HashMap<>();
    private final Map<UUID, Map<ResourceLocation, Integer>> studies = new HashMap<>();

    @Nullable
    private static DinoFileData get(@Nullable MinecraftServer server) {
        ServerLevel overworld = server == null ? null : server.overworld();
        return overworld == null ? null
                : overworld.getDataStorage().computeIfAbsent(DinoFileData::load, DinoFileData::new, NAME);
    }

    /** Registra a espécie para o jogador; {@code true} se é registro novo. Manda a lista nova ao cliente. */
    public static boolean register(ServerPlayer player, ResourceLocation species) {
        DinoFileData data = get(player.getServer());
        if (data == null) {
            return false;
        }
        boolean added = data.registered.computeIfAbsent(player.getUUID(), id -> new LinkedHashSet<>()).add(species);
        if (added) {
            data.setDirty();
            sync(player);
        }
        return added;
    }

    /** As espécies que o jogador já registrou, na ordem. */
    public static List<ResourceLocation> registered(ServerPlayer player) {
        DinoFileData data = get(player.getServer());
        return data == null ? List.of() : List.copyOf(data.registered.getOrDefault(player.getUUID(), Set.of()));
    }

    /** Destrava o próximo registro da série; devolve quantos o jogador tem agora nela. Manda a DINO FILE ao cliente. */
    public static int unlockRecord(ServerPlayer player, String series) {
        DinoFileData data = get(player.getServer());
        if (data == null) {
            return 0;
        }
        int count = data.records.computeIfAbsent(player.getUUID(), id -> new HashMap<>()).merge(series, 1, Integer::sum);
        data.setDirty();
        sync(player);
        return count;
    }

    /** Soma pontos de estudo da espécie; devolve quantos o jogador tem agora. Manda a DINO FILE ao cliente. */
    public static int study(ServerPlayer player, ResourceLocation species, int points) {
        DinoFileData data = get(player.getServer());
        if (data == null) {
            return 0;
        }
        int now = data.studies.computeIfAbsent(player.getUUID(), id -> new HashMap<>()).merge(species, points, Integer::sum);
        data.setDirty();
        sync(player);
        return now;
    }

    /** Quanto o jogador já estudou da espécie: um por corpo ou amostra, dois por captura. */
    public static int studied(ServerPlayer player, ResourceLocation species) {
        return studiesOf(player).getOrDefault(species, 0);
    }

    private static Map<ResourceLocation, Integer> studiesOf(ServerPlayer player) {
        DinoFileData data = get(player.getServer());
        return data == null ? Map.of() : Map.copyOf(data.studies.getOrDefault(player.getUUID(), Map.of()));
    }

    /** Quantos registros da série o jogador já recuperou. */
    public static int records(ServerPlayer player, String series) {
        return recordsOf(player).getOrDefault(series, 0);
    }

    private static Map<String, Integer> recordsOf(ServerPlayer player) {
        DinoFileData data = get(player.getServer());
        return data == null ? Map.of() : Map.copyOf(data.records.getOrDefault(player.getUUID(), Map.of()));
    }

    public static void sync(ServerPlayer player) {
        ModPayloads.sendToPlayer(player, new DinoFilePayload(registered(player), recordsOf(player), studiesOf(player)));
    }

    private static DinoFileData load(CompoundTag tag) {
        DinoFileData data = new DinoFileData();
        for (Tag element : tag.getList("Players", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) element;
            if (!entry.hasUUID("Id")) {
                continue;
            }
            Set<ResourceLocation> species = new LinkedHashSet<>();
            for (Tag id : entry.getList("Species", Tag.TAG_STRING)) {
                ResourceLocation location = ResourceLocation.tryParse(id.getAsString());
                if (location != null) {
                    species.add(location);
                }
            }
            data.registered.put(entry.getUUID("Id"), species);
            Map<String, Integer> counts = new HashMap<>();
            CompoundTag series = entry.getCompound("Series");
            for (String key : series.getAllKeys()) {
                counts.put(key, series.getInt(key));
            }
            if (entry.getInt("Records") > 0) { // gravado antes das séries: eram só os postos
                counts.putIfAbsent(dev.madebyfelipe.iceagesurvival.core.wiki.Manual.POSTS, entry.getInt("Records"));
            }
            if (!counts.isEmpty()) {
                data.records.put(entry.getUUID("Id"), counts);
            }
            Map<ResourceLocation, Integer> studied = new HashMap<>();
            CompoundTag studies = entry.getCompound("Studies");
            for (String key : studies.getAllKeys()) {
                ResourceLocation location = ResourceLocation.tryParse(key);
                if (location != null) {
                    studied.put(location, studies.getInt(key));
                }
            }
            data.studies.put(entry.getUUID("Id"), studied);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag players = new ListTag();
        Set<UUID> ids = new LinkedHashSet<>(registered.keySet());
        ids.addAll(records.keySet());
        ids.addAll(studies.keySet());
        for (UUID id : ids) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Id", id);
            ListTag list = new ListTag();
            registered.getOrDefault(id, Set.of()).forEach(location -> list.add(StringTag.valueOf(location.toString())));
            entry.put("Species", list);
            CompoundTag series = new CompoundTag();
            records.getOrDefault(id, Map.of()).forEach(series::putInt);
            entry.put("Series", series);
            CompoundTag studied = new CompoundTag();
            studies.getOrDefault(id, Map.of()).forEach((species, points) -> studied.putInt(species.toString(), points));
            entry.put("Studies", studied);
            players.add(entry);
        }
        tag.put("Players", players);
        return tag;
    }
}
