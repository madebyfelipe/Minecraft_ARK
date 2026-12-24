package dev.madebyfelipe.iceagesurvival.terminal;

import dev.madebyfelipe.iceagesurvival.biotech.Biotech;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.network.NetworkHooks;

/**
 * O corpo de quem morreu, caído onde caiu, com metade das amostras (D67). Fica enquanto guardar alguma; revistado ou
 * vazio, some em alguns minutos. Quem achar leva: o dono, só de encostar; os outros, revistando.
 */
public class FallenSurvivor extends Entity {
    private static final EntityDataAccessor<Optional<UUID>> OWNER =
            SynchedEntityData.defineId(FallenSurvivor.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<String> OWNER_NAME =
            SynchedEntityData.defineId(FallenSurvivor.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> SAMPLES =
            SynchedEntityData.defineId(FallenSurvivor.class, EntityDataSerializers.INT);
    private static final int EMPTY_TICKS = 20 * 60 * 5;

    private int emptyFor;

    public FallenSurvivor(EntityType<? extends FallenSurvivor> type, Level level) {
        super(type, level);
    }

    /** Deixa o corpo da pessoa onde ela está. */
    static FallenSurvivor leave(ServerPlayer player, int samples) {
        FallenSurvivor body = new FallenSurvivor(FieldTerminals.FALLEN_SURVIVOR.get(), player.level());
        body.entityData.set(OWNER, Optional.of(player.getUUID()));
        body.entityData.set(OWNER_NAME, player.getGameProfile().getName());
        body.entityData.set(SAMPLES, samples);
        body.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0.0F);
        player.serverLevel().addFreshEntity(body);
        return body;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(OWNER, Optional.empty());
        entityData.define(OWNER_NAME, "");
        entityData.define(SAMPLES, 0);
    }

    @Nullable
    public UUID owner() {
        return entityData.get(OWNER).orElse(null);
    }

    public int samples() {
        return entityData.get(SAMPLES);
    }

    @Override
    public Component getName() {
        return Component.translatable(samples() > 0 ? "iceagesurvival.fallen.name_samples" : "iceagesurvival.fallen.name",
                entityData.get(OWNER_NAME), samples());
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 motion = getDeltaMovement();
        boolean afloat = isInWater() || isInLava();
        double fall = afloat ? Math.min(0.04, motion.y + 0.02) : motion.y - 0.04;
        setDeltaMovement(new Vec3(motion.x * 0.8, fall, motion.z * 0.8));
        move(MoverType.SELF, getDeltaMovement());
        if (onGround()) {
            setDeltaMovement(Vec3.ZERO);
        }
        if (!level().isClientSide && samples() == 0 && ++emptyFor > EMPTY_TICKS) {
            discard();
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (samples() == 0) {
            return InteractionResult.PASS;
        }
        search(player);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    /** Na mata o corpo cai no meio das folhas, onde a mira não chega. */
    @Override
    public void playerTouch(Player player) {
        if (samples() > 0 && player.isAlive() && player.getUUID().equals(owner())) {
            search(player);
        }
    }

    private void search(Player player) {
        if (level() instanceof ServerLevel level) {
            int found = samples();
            entityData.set(SAMPLES, 0);
            ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(Biotech.BIOLOGICAL_SAMPLE.get(), found));
            player.displayClientMessage(Component.translatable("iceagesurvival.fallen.recovered", found), true);
            if (owner() != null) {
                TerminalRecords.get(level.getServer()).emptied(owner(), getUUID());
            }
        }
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(OWNER, tag.hasUUID("Owner") ? Optional.of(tag.getUUID("Owner")) : Optional.empty());
        entityData.set(OWNER_NAME, tag.getString("OwnerName"));
        entityData.set(SAMPLES, tag.getInt("Samples"));
        emptyFor = tag.getInt("EmptyFor");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (owner() != null) {
            tag.putUUID("Owner", owner());
        }
        tag.putString("OwnerName", entityData.get(OWNER_NAME));
        tag.putInt("Samples", samples());
        tag.putInt("EmptyFor", emptyFor);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
