package dev.madebyfelipe.iceagesurvival.species;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.core.motion.Gait;
import dev.madebyfelipe.iceagesurvival.core.stats.Stat;
import dev.madebyfelipe.iceagesurvival.core.stats.StatProfile;
import java.util.Optional;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.registries.DataPackRegistryEvent;

/**
 * Definição de uma espécie, carregada de
 * {@code data/<namespace>/iceagesurvival/species/<nome>.json} e sincronizada para os clientes.
 *
 * <p>A espécie de uma entidade é a que tem o mesmo id do seu {@link EntityType}.
 */
public record Species(
        StatProfile stats,
        Optional<BodyProfile> body,
        Optional<TamingProfile> taming,
        Optional<BehaviorProfile> behavior,
        Optional<MountProfile> mount,
        Optional<SpawnProfile> spawn,
        Optional<SoundProfile> sounds,
        Optional<BreedingProfile> breeding,
        Optional<StorageProfile> storage,
        Optional<Gait> gait,
        Optional<Double> mass,
        Optional<DungProfile> dung,
        Optional<FirearmProfile> firearm,
        Optional<CombatProfile> combat,
        Optional<HarvestProfile> harvest) {
    /** A velocidade do atributo vem da andadura. */
    public Species {
        if (gait.isPresent()) {
            stats = stats.withSpeed(gait.get().attribute());
        }
    }

    public static final ResourceKey<Registry<Species>> REGISTRY_KEY =
            ResourceKey.createRegistryKey(IceAgeSurvival.id("species"));

    private static final Codec<Stat> STAT_CODEC = Codec.STRING.comapFlatMap(Species::parseStat, Stat::id);

    private static final Codec<StatProfile.Entry> ENTRY_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.doubleRange(0, Double.MAX_VALUE).fieldOf("base").forGetter(StatProfile.Entry::base),
            Codec.doubleRange(0, Double.MAX_VALUE).optionalFieldOf("per_point", 0.0).forGetter(StatProfile.Entry::perPoint)
    ).apply(instance, StatProfile.Entry::new));

    /** {@code "gait": {"walk": 1.3, "run": 8.0}}, em metros por segundo. */
    private static final Codec<Gait> GAIT_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.doubleRange(0.1, 30).fieldOf("walk").forGetter(Gait::walk),
            Codec.doubleRange(0.1, 30).fieldOf("run").forGetter(Gait::run)
    ).apply(instance, Gait::new));

    private static final Codec<StatProfile> STATS_CODEC = Codec.unboundedMap(STAT_CODEC, ENTRY_CODEC)
            .comapFlatMap(entries -> {
                try {
                    return DataResult.success(new StatProfile(entries));
                } catch (IllegalArgumentException e) {
                    return DataResult.error(e::getMessage);
                }
            }, StatProfile::entries);

    public static final Codec<Species> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            STATS_CODEC.fieldOf("stats").forGetter(Species::stats),
            BodyProfile.CODEC.optionalFieldOf("body").forGetter(Species::body),
            TamingProfile.CODEC.optionalFieldOf("taming").forGetter(Species::taming),
            BehaviorProfile.CODEC.optionalFieldOf("behavior").forGetter(Species::behavior),
            MountProfile.CODEC.optionalFieldOf("mount").forGetter(Species::mount),
            SpawnProfile.CODEC.optionalFieldOf("spawn").forGetter(Species::spawn),
            SoundProfile.CODEC.optionalFieldOf("sounds").forGetter(Species::sounds),
            BreedingProfile.CODEC.optionalFieldOf("breeding").forGetter(Species::breeding),
            StorageProfile.CODEC.optionalFieldOf("storage").forGetter(Species::storage),
            GAIT_CODEC.optionalFieldOf("gait").forGetter(Species::gait),
            Codec.doubleRange(0.001, 200).optionalFieldOf("mass").forGetter(Species::mass),
            DungProfile.CODEC.optionalFieldOf("dung").forGetter(Species::dung),
            FirearmProfile.CODEC.optionalFieldOf("firearm").forGetter(Species::firearm),
            CombatProfile.CODEC.optionalFieldOf("combat").forGetter(Species::combat),
            HarvestProfile.CODEC.optionalFieldOf("harvest").forGetter(Species::harvest)
    ).apply(instance, Species::new));

    public static void registerRegistry(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(REGISTRY_KEY, CODEC, CODEC);
    }

    public static Optional<Species> of(RegistryAccess registries, EntityType<?> type) {
        return registries.registry(REGISTRY_KEY)
                .flatMap(registry -> registry.getOptional(BuiltInRegistries.ENTITY_TYPE.getKey(type)));
    }

    /** A andadura; a espécie que não a declara corre no atributo de velocidade. */
    public Gait movement() {
        return gait.orElseGet(() -> Gait.ofAttribute(stats.entry(Stat.SPEED).base()));
    }

    private static DataResult<Stat> parseStat(String id) {
        try {
            return DataResult.success(Stat.byId(id));
        } catch (IllegalArgumentException e) {
            return DataResult.error(e::getMessage);
        }
    }
}
