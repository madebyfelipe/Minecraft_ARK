package dev.madebyfelipe.iceagesurvival.species;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Como uma espécie é capturada e o que come. Espécie sem este bloco não perde a postura nem é domesticada.
 *
 * @param torporMultiplier multiplica toda perda de postura
 * @param capture          a captura depois da queda
 * @param foods            alimentos que a curam e ganham afinidade depois de domesticada; o primeiro que casar vale
 */
public record TamingProfile(double torporMultiplier, CaptureProfile capture, List<Food> foods) {

    /**
     * @param items   item, lista de itens ou tag ({@code "#namespace:tag"})
     * @param value   quanto cada unidade cura
     * @param quality de 0 a 1; quanto a criatura gosta, para a afinidade
     */
    public record Food(LazyHolderSet<Item> items, double value, double quality) {
        public static final Codec<Food> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                LazyHolderSet.codec(Registries.ITEM).fieldOf("items").forGetter(Food::items),
                Codec.doubleRange(Double.MIN_VALUE, Double.MAX_VALUE).fieldOf("value").forGetter(Food::value),
                Codec.doubleRange(0, 1).optionalFieldOf("quality", 1.0).forGetter(Food::quality)
        ).apply(instance, Food::new));
    }

    public static final Codec<TamingProfile> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.doubleRange(0, Double.MAX_VALUE).optionalFieldOf("torpor_multiplier", 1.0).forGetter(TamingProfile::torporMultiplier),
            CaptureProfile.CODEC.optionalFieldOf("capture", CaptureProfile.DEFAULT).forGetter(TamingProfile::capture),
            Food.CODEC.listOf().fieldOf("foods").forGetter(TamingProfile::foods)
    ).apply(instance, TamingProfile::new));

    public Optional<Food> foodFor(ItemStack stack) {
        return foods.stream().filter(food -> stack.is(food.items()::contains)).findFirst();
    }
}
