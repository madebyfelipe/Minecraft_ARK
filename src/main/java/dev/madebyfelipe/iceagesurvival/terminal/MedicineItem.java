package dev.madebyfelipe.iceagesurvival.terminal;

import dev.madebyfelipe.iceagesurvival.biotech.HintItem;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/** Curativo que se usa parado, segurando o botão: fecha feridas e devolve vida de uma vez. */
public class MedicineItem extends Item {
    private final int ticks;
    private final float health;
    private final Supplier<Set<MobEffect>> cures;

    MedicineItem(int stacksTo, int ticks, float health, Supplier<Set<MobEffect>> cures) {
        super(new Properties().stacksTo(stacksTo));
        this.ticks = ticks;
        this.health = health;
        this.cures = cures;
    }

    private boolean needed(Player player) {
        return player.getHealth() < player.getMaxHealth() || cures.get().stream().anyMatch(player::hasEffect);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return needed(player) ? ItemUtils.startUsingInstantly(level, player, hand)
                : InteractionResultHolder.pass(player.getItemInHand(hand));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide) {
            cures.get().forEach(entity::removeEffect);
            entity.heal(health);
        }
        if (!(entity instanceof Player player) || !player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return stack;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return ticks;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BRUSH;
    }

    @Override
    public SoundEvent getEatingSound() {
        return SoundEvents.WOOL_PLACE;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        HintItem.hint(this, tooltip);
    }
}
