package dev.madebyfelipe.iceagesurvival.biotech;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;

/** Do que é feito cada traje da biotecnologia: quanto protege, quanto dura e com que se conserta. */
public enum GearMaterial implements ArmorMaterial {
    /** Folhas e fibra costuradas: não segura mordida nenhuma. */
    FOLIAGE(new int[] {0, 0, 1, 0}, 12, 0.0F, 0.0F, SoundEvents.ARMOR_EQUIP_LEATHER, () -> Biotech.PLANT_FIBER.get()),
    GOGGLES(new int[] {1, 0, 0, 0}, 22, 0.0F, 0.0F, SoundEvents.ARMOR_EQUIP_CHAIN, () -> Biotech.POLYMER.get()),
    TENDON(new int[] {0, 0, 0, 2}, 26, 0.0F, 0.0F, SoundEvents.ARMOR_EQUIP_LEATHER, () -> Biotech.TENDON.get()),
    MEMBRANE(new int[] {0, 0, 1, 0}, 18, 0.0F, 0.0F, SoundEvents.ARMOR_EQUIP_ELYTRA, () -> Biotech.MEMBRANE.get()),
    /** Osso e metal: segura a pancada, pesa nas pernas. */
    COMPOSITE(new int[] {3, 6, 7, 0}, 30, 1.5F, 0.1F, SoundEvents.ARMOR_EQUIP_NETHERITE, () -> Biotech.BONE_ALLOY.get());

    /** Durabilidade por peça, na ordem capacete, calça, peito, bota (a do vanilla). */
    private static final int[] BASE = {11, 15, 16, 13};

    private final int[] defense;
    private final int durability;
    private final float toughness;
    private final float knockback;
    private final SoundEvent sound;
    private final Supplier<net.minecraft.world.item.Item> repair;

    /** @param defense na ordem capacete, calça, peito, bota */
    GearMaterial(int[] defense, int durability, float toughness, float knockback, SoundEvent sound,
                 Supplier<net.minecraft.world.item.Item> repair) {
        this.defense = defense;
        this.durability = durability;
        this.toughness = toughness;
        this.knockback = knockback;
        this.sound = sound;
        this.repair = repair;
    }

    private static int index(ArmorItem.Type type) {
        return switch (type) {
            case HELMET -> 0;
            case LEGGINGS -> 1;
            case CHESTPLATE -> 2;
            case BOOTS -> 3;
        };
    }

    @Override
    public int getDurabilityForType(ArmorItem.Type type) {
        return BASE[index(type)] * durability;
    }

    @Override
    public int getDefenseForType(ArmorItem.Type type) {
        return defense[index(type)];
    }

    @Override
    public int getEnchantmentValue() {
        return 10;
    }

    @Override
    public SoundEvent getEquipSound() {
        return sound;
    }

    @Override
    public Ingredient getRepairIngredient() {
        return Ingredient.of(repair.get());
    }

    @Override
    public String getName() {
        return IceAgeSurvival.MODID + ":" + name().toLowerCase(Locale.ROOT);
    }

    @Override
    public float getToughness() {
        return toughness;
    }

    @Override
    public float getKnockbackResistance() {
        return knockback;
    }
}
