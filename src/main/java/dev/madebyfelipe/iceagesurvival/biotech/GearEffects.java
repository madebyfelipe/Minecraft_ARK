package dev.madebyfelipe.iceagesurvival.biotech;

import dev.madebyfelipe.iceagesurvival.core.biotech.ShieldRule;
import dev.madebyfelipe.iceagesurvival.entity.PrehistoricCreature;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/** O que os trajes da biotecnologia fazem em quem os veste. */
public final class GearEffects {
    private static final UUID SPRINT = UUID.fromString("3b6f8b0a-8e0b-4d5a-9a59-7c3a2f7d1e10");
    /** O tendão devolve a passada: só correndo. */
    private static final double SPRINT_BONUS = 0.16;
    private static final float SOFT_LANDING = 0.5F;
    private static final float SOFT_BLOCKS = 2.0F;
    /** Com menos luz que isto, os óculos ligam. */
    public static final int DARK = 7;
    /** Mais que os 10 s em que o Minecraft faz a visão piscar no fim. */
    private static final int SIGHT_TICKS = 300;

    private GearEffects() {
    }

    static void register(IEventBus bus) {
        bus.addListener(GearEffects::onPlayerTick);
        bus.addListener(GearEffects::onFall);
        bus.addListener(GearEffects::onShield);
    }

    public static boolean wears(LivingEntity entity, EquipmentSlot slot, GearItem item) {
        return entity.getItemBySlot(slot).is(item);
    }

    /** De folhagem dos ombros aos pés: some no mato. */
    public static boolean disguised(LivingEntity entity) {
        return wears(entity, EquipmentSlot.CHEST, Biotech.FOLIAGE_SUIT.get());
    }

    /** Se os óculos estão acesos, no cliente: lá a claridade do céu não acompanha a noite, então vale o que o servidor ligou. */
    public static boolean gogglesLit(LivingEntity entity) {
        return wears(entity, EquipmentSlot.HEAD, Biotech.NIGHT_GOGGLES.get()) && entity.hasEffect(MobEffects.NIGHT_VISION);
    }

    /** Se os óculos estão no rosto e a claridade pede que liguem. Só no servidor (ver {@link #gogglesLit}). */
    public static boolean seesInTheDark(LivingEntity entity) {
        return wears(entity, EquipmentSlot.HEAD, Biotech.NIGHT_GOGGLES.get())
                && entity.level().getMaxLocalRawBrightness(BlockPos.containing(entity.getEyePosition())) < DARK;
    }

    private static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        Player player = event.player;
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        boolean springs = player.isSprinting() && wears(player, EquipmentSlot.FEET, Biotech.RUNNER_BOOTS.get());
        if (speed != null && springs != (speed.getModifier(SPRINT) != null)) {
            if (springs) {
                speed.addTransientModifier(new AttributeModifier(SPRINT, "botas de corrida", SPRINT_BONUS,
                        AttributeModifier.Operation.MULTIPLY_TOTAL));
            } else {
                speed.removeModifier(SPRINT);
            }
        }
        if (player.level().isClientSide || player.tickCount % 10 != 0) {
            return;
        }
        MobEffectInstance sight = player.getEffect(MobEffects.NIGHT_VISION);
        boolean ours = sight != null && sight.isAmbient() && !sight.isVisible() && !sight.showIcon();
        if (seesInTheDark(player)) {
            if (sight == null || ours && sight.getDuration() < SIGHT_TICKS - 60) {
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, SIGHT_TICKS, 0, true, false, false));
            }
        } else if (ours) {
            player.removeEffect(MobEffects.NIGHT_VISION);
        }
    }

    private static void onFall(LivingFallEvent event) {
        if (wears(event.getEntity(), EquipmentSlot.FEET, Biotech.RUNNER_BOOTS.get())) {
            event.setDistance(Math.max(0.0F, event.getDistance() - SOFT_BLOCKS));
            event.setDamageMultiplier(event.getDamageMultiplier() * SOFT_LANDING);
        }
    }

    /** Escudo não para um dinossauro inteiro: segura até onde aguenta, e o resto passa ({@link ShieldRule}). */
    private static void onShield(ShieldBlockEvent event) {
        if (!(event.getDamageSource().getEntity() instanceof PrehistoricCreature)) {
            return;
        }
        boolean bone = event.getEntity().getUseItem().getItem() instanceof BoneShieldItem;
        float held = (float) ShieldRule.held(event.getOriginalBlockedDamage(), bone);
        event.setBlockedDamage(held);
        if (bone && held > 0.0F) {
            event.getEntity().playSound(SoundEvents.SHIELD_BLOCK, 1.0F, 0.7F);
        }
    }
}
