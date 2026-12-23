package dev.madebyfelipe.iceagesurvival.entity;

import dev.madebyfelipe.iceagesurvival.item.CaptureNetItem;
import dev.madebyfelipe.iceagesurvival.registry.ModEntities;
import dev.madebyfelipe.iceagesurvival.registry.ModItems;
import dev.madebyfelipe.iceagesurvival.species.CaptureProfile;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.entity.PartEntity;

/**
 * A rede no ar. Na criatura caída, prende; na que está de pé, embaraça quem a rede segura por um instante. Errou, ou
 * a rede é fraca para o bicho, ela cai no chão e dá para recolher.
 */
public class CaptureNet extends ThrowableItemProjectile {
    private static final int TANGLE_TICKS = 50;
    /** O quanto embaraçar uma criatura de pé tira da postura dela. */
    private static final double TANGLE_POSTURE = 0.2;

    public CaptureNet(EntityType<? extends CaptureNet> type, Level level) {
        super(type, level);
    }

    public CaptureNet(Level level, Player thrower) {
        super(ModEntities.CAPTURE_NET.get(), thrower, level);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.CAPTURE_NET.get();
    }

    private CaptureProfile.Net net() {
        return getItem().getItem() instanceof CaptureNetItem item ? item.net() : CaptureProfile.Net.LIGHT;
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        Entity hit = result.getEntity() instanceof PartEntity<?> part ? part.getParent() : result.getEntity();
        if (level().isClientSide || !(getOwner() instanceof Player thrower)
                || !(hit instanceof PrehistoricCreature creature) || creature.isTame()) {
            return;
        }
        boolean strongEnough = net().holds(creature.capture().profile().net());
        if (!strongEnough) {
            thrower.displayClientMessage(Component.translatable("iceagesurvival.capture.net_too_weak",
                    creature.getDisplayName()), true);
            return;
        }
        if (creature.isUnconscious()) {
            if (creature.throwNet(thrower)) {
                discardUsed();
            }
            return;
        }
        creature.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, TANGLE_TICKS, 2, false, false), thrower);
        creature.losePosture(TANGLE_POSTURE, thrower);
        discardUsed();
    }

    /** A rede ficou no bicho. */
    private void discardUsed() {
        playSound(SoundEvents.LEASH_KNOT_PLACE, 1.4F, 0.7F);
        discard();
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!level().isClientSide && isAlive()) {
            // Não prendeu ninguém: fica no chão para recolher.
            ItemStack stack = getItem().copyWithCount(1);
            if (!(getOwner() instanceof Player player && player.getAbilities().instabuild)) {
                spawnAtLocation(stack);
            }
            ((ServerLevel) level()).playSound(null, blockPosition(), SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 0.8F, 0.8F);
            discard();
        }
    }
}
