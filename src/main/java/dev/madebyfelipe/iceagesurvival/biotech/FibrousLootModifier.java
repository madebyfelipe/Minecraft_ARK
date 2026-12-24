package dev.madebyfelipe.iceagesurvival.biotech;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.madebyfelipe.iceagesurvival.registry.ModTags;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;

/** Samambaia, capim e cipó ({@code iceagesurvival:fibrous}) rendem fibra ao serem arrancados. */
public class FibrousLootModifier extends LootModifier {
    static final Codec<FibrousLootModifier> CODEC = RecordCodecBuilder.create(instance -> codecStart(instance)
            .and(Codec.floatRange(0.0F, 1.0F).fieldOf("chance").forGetter(modifier -> modifier.chance))
            .apply(instance, FibrousLootModifier::new));

    private final float chance;

    public FibrousLootModifier(LootItemCondition[] conditions, float chance) {
        super(conditions);
        this.chance = chance;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        BlockState state = context.getParamOrNull(LootContextParams.BLOCK_STATE);
        if (state != null && state.is(ModTags.FIBROUS) && context.getRandom().nextFloat() < chance) {
            loot.add(new ItemStack(Biotech.PLANT_FIBER.get()));
        }
        return loot;
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
