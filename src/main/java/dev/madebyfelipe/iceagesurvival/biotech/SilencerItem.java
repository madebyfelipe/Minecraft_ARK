package dev.madebyfelipe.iceagesurvival.biotech;

import dev.madebyfelipe.iceagesurvival.core.firearms.Firearm;
import dev.madebyfelipe.iceagesurvival.firearm.FirearmItem;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * Silenciador: solto em cima da pistola ou da submetralhadora, no inventário, rosqueia no cano; o clique direito na arma,
 * de mão vazia, tira. O estampido passa a se ouvir de perto só.
 */
public class SilencerItem extends Item {
    public static final String TAG = "Silencer";
    /** Quanto sobra do estampido: a mata ouve de uns 17 blocos em vez de 56. */
    public static final double LOUDNESS = 0.3;

    public SilencerItem() {
        super(new Item.Properties().stacksTo(16));
    }

    public static boolean fits(ItemStack gun) {
        return gun.getItem() instanceof FirearmItem firearm
                && (firearm.gun() == Firearm.HANDGUN || firearm.gun() == Firearm.SUBMACHINE_GUN);
    }

    public static boolean on(ItemStack gun) {
        return gun.hasTag() && gun.getTag().getBoolean(TAG);
    }

    @Override
    public boolean overrideStackedOnOther(ItemStack stack, Slot slot, ClickAction action, Player player) {
        ItemStack gun = slot.getItem();
        if (!fits(gun) || on(gun) || !slot.allowModification(player)) {
            return false;
        }
        gun.getOrCreateTag().putBoolean(TAG, true);
        slot.setChanged();
        stack.shrink(1);
        player.playSound(SoundEvents.SPYGLASS_USE, 0.8F, 0.8F);
        return true;
    }

    /** O clique direito, sem nada na mão, numa arma com silenciador: ele sai para o cursor. */
    public static boolean unscrew(ItemStack gun, ItemStack carried, ClickAction action, Player player, SlotAccess cursor) {
        if (action != ClickAction.SECONDARY || !carried.isEmpty() || !on(gun)) {
            return false;
        }
        gun.getTag().remove(TAG);
        cursor.set(new ItemStack(Biotech.SILENCER.get()));
        player.playSound(SoundEvents.SPYGLASS_STOP_USING, 0.8F, 0.8F);
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.iceagesurvival.silencer.tooltip").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.iceagesurvival.silencer.tooltip.how").withStyle(ChatFormatting.DARK_GRAY));
    }
}
