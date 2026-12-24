package dev.madebyfelipe.iceagesurvival.terminal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DataPackRegistryEvent;

/**
 * Uma linha da loja dos terminais, de {@code data/<ns>/iceagesurvival/offer/<nome>.json}.
 *
 * @param price em amostras biológicas
 * @param order a posição na prateleira
 * @param tag   o que vai gravado no item (a arma sai com o pente cheio)
 */
public record Offer(Shelf shelf, Item item, int count, int price, int order, Optional<CompoundTag> tag) {
    public enum Shelf implements StringRepresentable {
        WEAPON("weapon"), AMMO("ammo"), FIELD("field");

        static final Codec<Shelf> CODEC = StringRepresentable.fromEnum(Shelf::values);
        private final String id;

        Shelf(String id) {
            this.id = id;
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }

    public static final ResourceKey<Registry<Offer>> REGISTRY_KEY =
            ResourceKey.createRegistryKey(IceAgeSurvival.id("offer"));

    public static final Codec<Offer> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Shelf.CODEC.fieldOf("shelf").forGetter(Offer::shelf),
            BuiltInRegistries.ITEM.byNameCodec().fieldOf("item").forGetter(Offer::item),
            Codec.intRange(1, 64).optionalFieldOf("count", 1).forGetter(Offer::count),
            Codec.intRange(1, 9999).fieldOf("price").forGetter(Offer::price),
            Codec.INT.optionalFieldOf("order", 0).forGetter(Offer::order),
            CompoundTag.CODEC.optionalFieldOf("tag").forGetter(Offer::tag)
    ).apply(instance, Offer::new));

    static void registerRegistry(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(REGISTRY_KEY, CODEC, CODEC);
    }

    public ItemStack stack() {
        ItemStack stack = new ItemStack(item, count);
        tag.ifPresent(nbt -> stack.setTag(nbt.copy()));
        return stack;
    }

    static Optional<Offer> of(RegistryAccess registries, ResourceLocation id) {
        return registries.registry(REGISTRY_KEY).flatMap(registry -> registry.getOptional(id));
    }

    /** O que está à venda numa prateleira, na ordem dela. */
    public static List<Map.Entry<ResourceLocation, Offer>> on(RegistryAccess registries, Shelf shelf) {
        return registries.registry(REGISTRY_KEY).map(registry -> registry.entrySet().stream()
                .map(entry -> Map.entry(entry.getKey().location(), entry.getValue()))
                .filter(entry -> entry.getValue().shelf() == shelf)
                .sorted(Comparator.<Map.Entry<ResourceLocation, Offer>>comparingInt(e -> e.getValue().order())
                        .thenComparing(Map.Entry::getKey))
                .toList()).orElse(List.of());
    }
}
