package dev.madebyfelipe.iceagesurvival.biotech;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import dev.madebyfelipe.iceagesurvival.client.item.GearExtensions;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Um traje da biotecnologia, com modelo 3D no corpo ({@code tools/gen_biotech_gear.py}). O que ele faz além de proteger
 * está em {@link GearEffects}; o voo do planador é daqui.
 */
public class GearItem extends ArmorItem implements GeoItem {
    private static final double GLIDE_SINK = 0.012;
    private static final double GLIDE_TOP_SPEED = 0.95;
    private static final int GLIDE_WEAR_TICKS = 20;
    private static final double WEIGHT = -0.03;
    private static final UUID[] WEIGHT_IDS = {
            UUID.fromString("0f6c1c0e-5a0c-4a38-9d0e-6f0e7a5b1c01"), UUID.fromString("0f6c1c0e-5a0c-4a38-9d0e-6f0e7a5b1c02"),
            UUID.fromString("0f6c1c0e-5a0c-4a38-9d0e-6f0e7a5b1c03"), UUID.fromString("0f6c1c0e-5a0c-4a38-9d0e-6f0e7a5b1c04")};

    private final String model;
    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    public GearItem(String model, GearMaterial material, Type type) {
        super(material, type, new Item.Properties());
        this.model = model;
    }

    public String model() {
        return model;
    }

    private boolean glider() {
        return material == GearMaterial.MEMBRANE;
    }

    /** A placa pesa: um pouco mais devagar por peça. */
    @Override
    public Multimap<Attribute, AttributeModifier> getAttributeModifiers(EquipmentSlot slot, ItemStack stack) {
        Multimap<Attribute, AttributeModifier> base = super.getAttributeModifiers(slot, stack);
        if (material != GearMaterial.COMPOSITE || slot != getEquipmentSlot()) {
            return base;
        }
        return ImmutableMultimap.<Attribute, AttributeModifier>builder().putAll(base).put(Attributes.MOVEMENT_SPEED,
                new AttributeModifier(WEIGHT_IDS[slot.getIndex()], "peso da placa", WEIGHT,
                        AttributeModifier.Operation.MULTIPLY_BASE)).build();
    }

    /** O jogo pede uma textura plana de armadura antes de desenhar o modelo: aponta para a do traje. */
    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
        return "iceagesurvival:textures/gear/" + model + ".png";
    }

    // ---- Planador: abre no ar como o élitro, mas só desce, e devagar ----

    @Override
    public boolean canElytraFly(ItemStack stack, LivingEntity entity) {
        return glider() && stack.getDamageValue() < stack.getMaxDamage() - 1;
    }

    @Override
    public boolean elytraFlightTick(ItemStack stack, LivingEntity entity, int flightTicks) {
        if (entity.isControlledByLocalInstance()) {
            Vec3 motion = entity.getDeltaMovement();
            double speed = motion.horizontalDistance();
            double brake = speed > GLIDE_TOP_SPEED ? GLIDE_TOP_SPEED / speed : 1.0;
            entity.setDeltaMovement(motion.x * brake, motion.y - GLIDE_SINK, motion.z * brake);
        }
        if (!entity.level().isClientSide && (flightTicks + 1) % GLIDE_WEAR_TICKS == 0) {
            stack.hurtAndBreak(1, entity, wearer -> wearer.broadcastBreakEvent(EquipmentSlot.CHEST));
        }
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.iceagesurvival." + model + ".tooltip").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** Chamado ainda no construtor de {@link Item}: a extensão guarda o item e só lê o modelo ao desenhar. */
    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(GearExtensions.worn(this));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        if (glider()) {
            RawAnimation open = RawAnimation.begin().thenPlay("animation.glider.open").thenLoop("animation.glider.fly");
            RawAnimation folded = RawAnimation.begin().thenLoop("animation.glider.folded");
            controllers.add(new AnimationController<>(this, "wings", 4, state -> state.setAndContinue(
                    GearExtensions.flying(state) ? open : folded)));
        }
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }
}
