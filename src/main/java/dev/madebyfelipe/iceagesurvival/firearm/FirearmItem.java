package dev.madebyfelipe.iceagesurvival.firearm;

import dev.madebyfelipe.iceagesurvival.biotech.SilencerItem;
import dev.madebyfelipe.iceagesurvival.client.firearm.FirearmClientExtensions;
import dev.madebyfelipe.iceagesurvival.core.firearms.Ballistics;
import dev.madebyfelipe.iceagesurvival.core.firearms.Firearm;
import java.util.List;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Uma arma de fogo do estilo Dino Crisis 2 (D58), com modelo 3D GeckoLib ({@code tools/gen_dc2_weapons.py}).
 *
 * <p>Pente no próprio item ({@link #ROUNDS_TAG}); a munição é da família da arma, um item por tiro. O botão esquerdo
 * atira e o direito mira ({@link GunControls}). Semiautomática: um tiro por clique, com a espera
 * {@link Firearm#interval()}. Automática: segurar o botão atira sem parar. Vazio o pente, recarrega sozinha se houver
 * munição; a tecla de recarga ({@code FirearmsClient}) completa o pente antes. O tiro em si é do servidor
 * ({@link FirearmShots}); o cliente só faz o coice e a animação na hora do clique.
 */
public class FirearmItem extends Item implements GeoItem, HandGun {
    public static final String ROUNDS_TAG = "Rounds";
    /** Quantos dos tiros no pente são de ponta serrilhada; saem antes dos comuns. */
    public static final String SERRATED_TAG = "Serrated";
    public static final String CONTROLLER = "main";
    /** Mirando enquanto o botão direito está apertado. */
    private static final int USE_DURATION = 72000;

    /** Avisado no cliente a cada tiro do jogador local (coice, animação e chute da câmera sem esperar o servidor). */
    private static ShotHook clientShotHook = (player, hand, stack, gun) -> { };

    private final Firearm gun;
    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    @FunctionalInterface
    public interface ShotHook {
        void shot(Player player, InteractionHand hand, ItemStack stack, Firearm gun);
    }

    public FirearmItem(Properties properties, Firearm gun) {
        super(properties.stacksTo(1));
        this.gun = gun;
    }

    public static void setClientShotHook(ShotHook hook) {
        clientShotHook = hook;
    }

    public Firearm gun() {
        return gun;
    }

    public static int rounds(ItemStack stack) {
        return stack.hasTag() ? stack.getTag().getInt(ROUNDS_TAG) : 0;
    }

    public static void setRounds(ItemStack stack, int rounds) {
        stack.getOrCreateTag().putInt(ROUNDS_TAG, rounds);
    }

    public static int serrated(ItemStack stack) {
        return stack.hasTag() ? stack.getTag().getInt(SERRATED_TAG) : 0;
    }

    /** Põe tiros no pente: {@code serrated} de ponta serrilhada e {@code plain} comuns. */
    static void load(ItemStack stack, int serrated, int plain) {
        setRounds(stack, rounds(stack) + serrated + plain);
        if (serrated > 0) {
            stack.getOrCreateTag().putInt(SERRATED_TAG, serrated(stack) + serrated);
        }
    }

    /** O botão direito mira. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        player.startUsingItem(hand);
        // consume, não success: o clique não balança o braço; a animação é a da arma.
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public boolean automatic() {
        return gun.automatic();
    }

    @Override
    public int interval() {
        return gun.interval();
    }

    @Override
    public double aimZoom() {
        return gun.aimZoom();
    }

    @Override
    public double aimPace() {
        return gun.aimPace();
    }

    @Override
    public boolean shoot(Level level, Player player, InteractionHand hand, ItemStack stack) {
        if (rounds(stack) <= 0) {
            return false;
        }
        // O cliente também desconta: o painel da arma muda no clique, e o servidor manda a conta certa logo depois.
        setRounds(stack, rounds(stack) - 1);
        int special = serrated(stack);
        if (special > 0) {
            stack.getTag().putInt(SERRATED_TAG, special - 1);
        }
        if (level instanceof ServerLevel server) {
            FirearmShots.fire(server, player, hand, gun, special > 0, SilencerItem.on(stack));
        } else {
            clientShotHook.shot(player, hand, stack, gun);
        }
        return true;
    }

    /** O botão esquerdo é o gatilho: a arma na mão não quebra bloco. */
    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return false;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return USE_DURATION;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level instanceof ServerLevel server) {
            GeoItem.getOrAssignId(stack, server);
        }
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack stack, ItemStack carried, Slot slot, ClickAction action, Player player,
                                            SlotAccess cursor) {
        return slot.allowModification(player) && SilencerItem.unscrew(stack, carried, action, player, cursor);
    }

    /** O pente e o id do GeckoLib mudam a cada tiro: isso não deve fazer a arma abaixar e subir na mão. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !oldStack.is(newStack.getItem());
    }

    /** A barra do item mostra o pente: âmbar cheio, vermelho no fim. */
    @Override
    public boolean isBarVisible(ItemStack stack) {
        return rounds(stack) < gun.magazine();
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * Mth.clamp(rounds(stack), 0, gun.magazine()) / gun.magazine());
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return rounds(stack) * 4 <= gun.magazine() ? 0xE0402A : 0xF2B036;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.iceagesurvival.firearm.magazine", rounds(stack), gun.magazine())
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.iceagesurvival.firearm.ammo",
                Firearms.ammo(gun.ammo()).getDescription()).withStyle(ChatFormatting.GRAY));
        if (serrated(stack) > 0) {
            tooltip.add(Component.translatable("item.iceagesurvival.firearm.serrated", serrated(stack))
                    .withStyle(ChatFormatting.GOLD));
        }
        if (SilencerItem.on(stack)) {
            tooltip.add(Component.translatable("item.iceagesurvival.firearm.silenced").withStyle(ChatFormatting.AQUA));
        }
        tooltip.add(Component.translatable("item.iceagesurvival.firearm.reach", (int) gun.fullRange(), (int) gun.range())
                .withStyle(ChatFormatting.GRAY));
        // Pela vida que cada um tem no DC2: o raptor marrom, o raptor vermelho e o Alossauro (couro).
        tooltip.add(Component.translatable("item.iceagesurvival.firearm.hits",
                Ballistics.hitsToKill(gun, 0.0, 800, false), Ballistics.hitsToKill(gun, 0.0, 1600, false),
                Ballistics.hitsToKill(gun, 0.0, 5000, true)).withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("item.iceagesurvival." + gun.id() + ".tooltip")
                .withStyle(ChatFormatting.DARK_GRAY));
    }

    /** Chamado ainda no construtor de {@link Item}: a extensão guarda o item e só lê a arma ao desenhar. */
    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new FirearmClientExtensions(this));
    }

    // ---- GeckoLib: em repouso, sem animação; o tiro e a recarga são disparados (triggerAnim) pelo cliente ----

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        String prefix = "animation." + gun.id() + ".";
        AnimationController<FirearmItem> controller = new AnimationController<>(this, CONTROLLER, 0,
                state -> state.setAndContinue(RawAnimation.begin().thenLoop(prefix + "idle")));
        controller.triggerableAnim("fire", RawAnimation.begin().thenPlay(prefix + "fire"));
        if (gun.loadsSingly()) {
            // Uma recarga para cada quantidade de cartuchos que falta: abre, põe um a um, fecha.
            for (int need = 1; need <= gun.magazine(); need++) {
                controller.triggerableAnim(reloadAnimation(gun, need), RawAnimation.begin()
                        .thenPlay(prefix + "reload_open").thenPlayXTimes(prefix + "reload_shell", need)
                        .thenPlay(prefix + "reload_close"));
            }
        } else {
            controller.triggerableAnim("reload", RawAnimation.begin().thenPlay(prefix + "reload"));
        }
        controllers.add(controller);
    }

    /** O nome da animação que recarrega {@code need} tiros. */
    public static String reloadAnimation(Firearm gun, int need) {
        return gun.loadsSingly() ? "reload_" + Math.max(1, Math.min(gun.magazine(), need)) : "reload";
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }
}
