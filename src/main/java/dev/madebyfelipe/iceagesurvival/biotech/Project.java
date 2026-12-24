package dev.madebyfelipe.iceagesurvival.biotech;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.core.biotech.ResearchLine;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DataPackRegistryEvent;

/**
 * Um projeto da árvore de biotecnologia, de {@code data/<ns>/iceagesurvival/project/<nome>.json}: o que se estuda para
 * abri-lo e o item que ele libera na bancada (a receita aponta para ele em {@code "project"}).
 *
 * @param species o animal que ensina a tecnologia; vazio quando quem ensina são os registros militares
 * @param study   quantos pontos de estudo da espécie (ou quantos registros dos postos) abrem o projeto
 * @param level   de 1 a 5: até onde no Minecraft o jogador já foi
 * @param known   verdade se a ciência sustenta a ligação; falso se é invenção a partir do jeito do bicho
 */
public record Project(Optional<ResourceLocation> species, int study, int level, ResearchLine line, Item icon,
                      boolean known) {
    public static final ResourceKey<Registry<Project>> REGISTRY_KEY =
            ResourceKey.createRegistryKey(IceAgeSurvival.id("project"));

    private static final Codec<ResearchLine> LINE_CODEC = Codec.STRING.comapFlatMap(id -> {
        try {
            return DataResult.success(ResearchLine.byId(id));
        } catch (IllegalArgumentException e) {
            return DataResult.error(e::getMessage);
        }
    }, ResearchLine::id);

    public static final Codec<Project> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.optionalFieldOf("species").forGetter(Project::species),
            Codec.intRange(1, 99).fieldOf("study").forGetter(Project::study),
            Codec.intRange(1, 5).fieldOf("level").forGetter(Project::level),
            LINE_CODEC.fieldOf("line").forGetter(Project::line),
            BuiltInRegistries.ITEM.byNameCodec().fieldOf("icon").forGetter(Project::icon),
            Codec.BOOL.optionalFieldOf("known", false).forGetter(Project::known)
    ).apply(instance, Project::new));

    public static void registerRegistry(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(REGISTRY_KEY, CODEC, CODEC);
    }

    public static Optional<Project> of(RegistryAccess registries, ResourceLocation id) {
        return registries.registry(REGISTRY_KEY).flatMap(registry -> registry.getOptional(id));
    }

    /** Todos, na ordem da tela: linha, nível, estudo e nome. */
    public static List<Map.Entry<ResourceLocation, Project>> all(RegistryAccess registries) {
        return registries.registry(REGISTRY_KEY).map(registry -> registry.entrySet().stream()
                .map(entry -> Map.entry(entry.getKey().location(), entry.getValue()))
                .sorted(Comparator.<Map.Entry<ResourceLocation, Project>, ResearchLine>comparing(e -> e.getValue().line())
                        .thenComparingInt(e -> e.getValue().level()).thenComparingInt(e -> e.getValue().study())
                        .thenComparing(Map.Entry::getKey))
                .toList()).orElse(List.of());
    }

    /** O nome, em {@code project.<ns>.<id>}; a explicação, em {@code project.<ns>.<id>.text}. */
    public static String key(ResourceLocation id) {
        return "project." + id.getNamespace() + "." + id.getPath();
    }
}
