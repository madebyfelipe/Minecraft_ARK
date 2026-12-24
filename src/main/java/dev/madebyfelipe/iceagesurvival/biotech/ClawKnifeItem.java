package dev.madebyfelipe.iceagesurvival.biotech;

import dev.madebyfelipe.iceagesurvival.effect.BleedingEffect;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeTier;

/**
 * Faca de garra: a garra curva do Velociraptor prende e rasga. Golpe rápido que abre um corte, e a melhor lâmina para
 * carnear ({@code FieldDressing.CLAW_KNIFE}).
 */
public class ClawKnifeItem extends SwordItem {
    private static final ForgeTier CLAW = new ForgeTier(2, 280, 6.0F, 2.0F, 14, null,
            () -> Ingredient.of(Biotech.CURVED_CLAW.get()));
    private static final int BLEED_CAP = 2;
    private static final int BLEED_TICKS = 80;

    public ClawKnifeItem() {
        super(CLAW, 2, -1.8F, new Item.Properties());
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        BleedingEffect.cut(target, attacker, 1, BLEED_CAP, BLEED_TICKS);
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.iceagesurvival.claw_knife.tooltip").withStyle(ChatFormatting.DARK_GRAY));
    }
}
