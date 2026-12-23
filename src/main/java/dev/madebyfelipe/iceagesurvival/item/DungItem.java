package dev.madebyfelipe.iceagesurvival.item;

import dev.madebyfelipe.iceagesurvival.registry.ModEffects;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Esterco: no chão, aduba; usado no ar, passa-se no corpo e o faro dos predadores se perde por alguns minutos. */
public class DungItem extends BoneMealItem {
    public static final int MASK_TICKS = 20 * 60 * 6;

    public DungItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isInWater()) {
            return InteractionResultHolder.fail(stack);
        }
        smear(level, player, MASK_TICKS);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /** Lambuza a pessoa: o cheiro dela some por {@code ticks}. */
    public static void smear(Level level, Player player, int ticks) {
        level.playSound(player, player.getX(), player.getY(), player.getZ(), SoundEvents.MUD_STEP,
                player.getSoundSource(), 1.0F, 0.8F);
        if (!level.isClientSide) {
            player.addEffect(new MobEffectInstance(ModEffects.SCENT_MASK.get(), ticks, 0, false, false, true));
        }
    }
}
