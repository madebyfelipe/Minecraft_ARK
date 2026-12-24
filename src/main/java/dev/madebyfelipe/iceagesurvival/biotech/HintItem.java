package dev.madebyfelipe.iceagesurvival.biotech;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Um item que só precisa dizer para que serve. */
public class HintItem extends Item {
    HintItem(Properties properties) {
        super(properties);
    }

    public static void hint(Item item, List<Component> tooltip) {
        tooltip.add(Component.translatable(item.getDescriptionId() + ".tooltip").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        hint(this, tooltip);
    }
}
